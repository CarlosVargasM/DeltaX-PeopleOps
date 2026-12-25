"""Export a DeltaX multiview reconstruction to COLMAP text format, locally."""
import argparse
import hashlib
import json
import math
from pathlib import Path
import cv2
import numpy as np


def quaternion(R):
    R=np.asarray(R,dtype=float)
    if R.shape!=(3,3) or not np.isfinite(R).all() or not np.allclose(R.T@R,np.eye(3),atol=1e-5) or abs(np.linalg.det(R)-1)>1e-5:
        raise ValueError("Invalid rotation")
    v=cv2.Rodrigues(R)[0].reshape(3)
    a=np.linalg.norm(v)
    if a<1e-12: return [1.,0.,0.,0.]
    return [float(math.cos(a/2)),*(v/a*math.sin(a/2)).tolist()]


def build(report, images):
    """Return COLMAP text files; images are RGB arrays in report order."""
    if report.get("schema")!="deltax-multiview-v1": raise ValueError("Unsupported report")
    views=report["views"]; tracks=report["tracks"]; w,h=report["width"],report["height"]
    if type(w) is not int or type(h) is not int or w<1 or h<1 or not 3<=len(views) or len(images)!=len(views) or not 16<=len(tracks) or report["points"]!=len(tracks):
        raise ValueError("Invalid scene size")
    K=np.asarray(report["K"],dtype=float)
    if K.shape!=(3,3) or not np.isfinite(K).all() or K[0,0]<=0 or K[1,1]<=0 or not np.allclose(K[2],[0,0,1]) or abs(K[0,1])+abs(K[1,0])>1e-9:
        raise ValueError("Invalid intrinsics")
    poses=[]; image_rows=[[] for _ in views]; points=[]
    for v,im in zip(views,images):
        if im.shape!=(h,w,3) or im.dtype!=np.uint8: raise ValueError("Image dimensions or type mismatch")
        R=np.asarray(v["R"],dtype=float); t=np.asarray(v["t"],dtype=float)
        q=quaternion(R)
        if t.shape!=(3,) or not np.isfinite(t).all(): raise ValueError("Invalid translation")
        poses.append((R,t,q))
    def fmt(x): return format(float(x),".12g")
    for pid,track in enumerate(tracks,1):
        X=np.asarray(track["xyz"],dtype=float); obs=track["observations"]
        if X.shape!=(3,) or not np.isfinite(X).all() or not 2<=len(obs)<=len(views): raise ValueError("Invalid point track")
        seen=set(); links=[]; colors=[]; errors=[]
        for ob in obs:
            v=ob["view"]; uv=np.asarray(ob["uv"],dtype=float)
            if type(v) is not int or not 0<=v<len(views) or v in seen or uv.shape!=(2,) or not np.isfinite(uv).all() or not(0<=uv[0]<w and 0<=uv[1]<h):
                raise ValueError("Invalid observation")
            seen.add(v); R,t,_=poses[v]; Y=R@X+t
            if Y[2]<=0: raise ValueError("Point behind camera")
            p=K@Y; err=float(np.linalg.norm(p[:2]/p[2]-uv))
            if not math.isfinite(err) or err>2.01: raise ValueError("Reprojection exceeds threshold")
            errors.append(err)
            links.extend([str(v+1),str(len(image_rows[v]))])
            image_rows[v].append(f"{fmt(uv[0])} {fmt(uv[1])} {pid}")
            colors.append(images[v][min(h-1,int(uv[1])),min(w-1,int(uv[0]))])
        rgb=np.rint(np.median(colors,axis=0)).astype(int)
        points.append(" ".join([str(pid),*map(fmt,X),*map(str,rgb),fmt(np.mean(errors)),*links]))
    cameras="1 PINHOLE "+str(w)+" "+str(h)+" "+" ".join(map(fmt,[K[0,0],K[1,1],K[0,2],K[1,2]]))+"\n"
    rows=[]
    for i,((R,t,q),obs) in enumerate(zip(poses,image_rows),1):
        if len(obs)<16: raise ValueError("Insufficient observations in exported camera")
        rows.extend([" ".join([str(i),*map(fmt,q),*map(fmt,t),"1",f"view_{i:03d}.png"])," ".join(obs)])
    return {"cameras.txt":cameras,"images.txt":"\n".join(rows)+"\n","points3D.txt":"\n".join(points)+"\n"}


def export(report_path, sources, target):
    p=Path(report_path)
    if p.stat().st_size>25_000_000: raise ValueError("Report too large")
    report=json.loads(p.read_text())
    if not 3<=len(sources) or len(sources)!=len(report["views"]): raise ValueError("Supply all source photographs in original order")
    if len({v["image_sha256"] for v in report["views"]})!=len(sources): raise ValueError("Duplicate source photographs")
    images=[]
    for src,v in zip(sources,report["views"]):
        f=Path(src)
        raw=f.read_bytes()
        if hashlib.sha256(raw).hexdigest()!=v["image_sha256"]: raise ValueError("Source photograph hash mismatch")
        im=cv2.imdecode(np.frombuffer(raw,dtype=np.uint8),cv2.IMREAD_COLOR|cv2.IMREAD_IGNORE_ORIENTATION)
        if im is None or im.size>48_000_000: raise ValueError("Invalid image")
        images.append(cv2.cvtColor(im,cv2.COLOR_BGR2RGB))
    files=build(report,images)
    dst=Path(target); dst.mkdir(parents=True,exist_ok=False)
    sparse=dst/"sparse"/"0"; sparse.mkdir(parents=True)
    imgdir=dst/"images"; imgdir.mkdir()
    for i,im in enumerate(images,1):
        if not cv2.imwrite(str(imgdir/f"view_{i:03d}.png"),cv2.cvtColor(im,cv2.COLOR_RGB2BGR)): raise IOError("Image write failed")
    for name,body in files.items(): (sparse/name).write_text(body,encoding="utf-8")
    (dst/"deltax-provenance.json").write_text(json.dumps({"schema":"deltax-colmap-export-v1","source_report_sha256":hashlib.sha256(p.read_bytes()).hexdigest(),"source_image_sha256":[v["image_sha256"] for v in report["views"]],"scale_verified":False,"gaussian_trained":False},indent=2))


if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--report",required=True);p.add_argument("--images",nargs="+",required=True);p.add_argument("--output",required=True)
    args=p.parse_args();export(args.report,args.images,args.output)
