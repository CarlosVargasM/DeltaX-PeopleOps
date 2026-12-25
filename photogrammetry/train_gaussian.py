"""Launch an explicitly requested local gsplat training run from a DeltaX COLMAP export."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

REVISION="512d366b67073d77ca099ede742683c165dfc23b"

def check_scene(root):
    root=Path(root).resolve(strict=True)
    manifest=root/"deltax-provenance.json"
    meta=json.loads(manifest.read_text())
    if meta.get("schema")!="deltax-colmap-export-v1" or meta.get("gaussian_trained") is not False: raise ValueError("DeltaX COLMAP export required")
    hashes=meta["source_image_sha256"]
    if not 3<=len(hashes) or any(not isinstance(x,str) or len(x)!=64 or any(c not in "0123456789abcdef" for c in x) for x in hashes): raise ValueError("Invalid provenance")
    model=root/"sparse"/"0"; imgs=root/"images"
    for name in ("cameras.txt","images.txt","points3D.txt"):
        p=model/name
        if not p.is_file() or p.stat().st_size<1: raise ValueError("Invalid COLMAP model")
    # Avoid pycolmap preferentially reading unrelated binary model files.
    if any((model/name).exists() for name in ("cameras.bin","images.bin","points3D.bin")): raise ValueError("Unexpected binary model")
    expected=[f"view_{i:03d}.png" for i in range(1,len(hashes)+1)]
    if sorted(p.name for p in imgs.iterdir())!=expected: raise ValueError("Image set mismatch")
    for name in expected:
        p=imgs/name
        if p.is_symlink() or not p.is_file() or p.stat().st_size<1: raise ValueError("Invalid image")
    return root,meta

def command(source,scene,dest,steps,factor):
    if type(steps) is not int or steps<1 or factor not in (1,2,4): raise ValueError("Invalid training settings")
    return [sys.executable,str(Path(source)/"examples"/"simple_trainer.py"),"default",
            "--data-dir",str(scene),"--result-dir",str(dest),"--data-factor",str(factor),
            "--disable-viewer","--save-ply","--no-normalize-world-space",
            "--max-steps",str(steps),"--save-steps",str(steps),"--ply-steps",str(steps),
            "--eval-steps",str(steps),"--test-every","8","--disable-video"]

def git(source,*args):
    return subprocess.check_output(["git","-C",str(source),*args],text=True,timeout=30).strip()

def digest(p):
    with p.open("rb") as f: return hashlib.file_digest(f,"sha256").hexdigest()

def run(args):
    source=Path(args.gsplat).resolve(strict=True)
    scene,meta=check_scene(args.scene)
    dst=Path(args.output).resolve()
    if dst.exists() or scene==dst or scene in dst.parents or source==dst or source in dst.parents: raise ValueError("Choose a new separate output directory")
    cmd=command(source,scene,dst,args.steps,args.factor)
    if git(source,"rev-parse","HEAD")!=REVISION or git(source,"status","--porcelain","--untracked-files=no"):
        raise ValueError("Expected clean pinned gsplat revision")
    if not args.execute:
        print(json.dumps({"status":"plan_only","command":cmd,"revision":REVISION,"gpu_required":True},indent=2));return
    import torch
    import pycolmap
    if not torch.cuda.is_available(): raise RuntimeError("CUDA GPU unavailable")
    # Validate the exported model with COLMAP's actual reader before training.
    reconstruction=pycolmap.Reconstruction(str(scene/"sparse"/"0"))
    if reconstruction.num_reg_images()<3 or reconstruction.num_points3D()<16: raise ValueError("Insufficient registered cameras or points")
    dst.mkdir(parents=True,exist_ok=False)
    provenance={"schema":"deltax-gaussian-run-v1","gsplat_revision":REVISION,
                "source_manifest_sha256":digest(scene/"deltax-provenance.json"),
                "gpu":torch.cuda.get_device_name(0),"steps":args.steps,"data_factor":args.factor,
                "normalized_world_space":False,"scale_verified":False,"status":"started"}
    record=dst/"deltax-run.json"
    record.write_text(json.dumps(provenance,indent=2))
    env=os.environ.copy()
    env.update(CUDA_VISIBLE_DEVICES="0",HF_HUB_OFFLINE="1",TRANSFORMERS_OFFLINE="1",WANDB_MODE="offline")
    try:
        subprocess.run(cmd,cwd=source/"examples",env=env,check=True)
        final=dst/"ply"/f"point_cloud_{args.steps-1}.ply"
        if not final.is_file() or final.stat().st_size<=0: raise RuntimeError("Expected final PLY not found")
        provenance.update(status="completed",ply=final.relative_to(dst).as_posix(),ply_sha256=digest(final),ply_bytes=final.stat().st_size)
    except BaseException:
        provenance["status"]="failed_or_interrupted"
        raise
    finally:
        record.write_text(json.dumps(provenance,indent=2))

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--gsplat",required=True);p.add_argument("--scene",required=True)
    p.add_argument("--output",required=True);p.add_argument("--steps",type=int,default=7000)
    p.add_argument("--factor",type=int,choices=[1,2,4],default=2)
    p.add_argument("--execute",action="store_true",help="Explicitly start training; otherwise show plan")
    run(p.parse_args())
