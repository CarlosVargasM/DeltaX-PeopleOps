"""Local-only adapter for already authorized SAM3/DINOv3 snapshots.
No download, credentials, remote requests or automatic publication.
"""
import argparse
import hashlib
import json
import math
import os
from pathlib import Path

os.environ["HF_HUB_OFFLINE"]="1"
os.environ["TRANSFORMERS_OFFLINE"]="1"

def local_snapshot(path):
    root=Path(path).resolve(strict=True)
    if not root.is_dir() or not (root/"config.json").is_file() or not list(root.glob("*.safetensors")):
        raise ValueError("Authorized local safetensors snapshot required")
    return str(root)

def similarity(a,b):
    if not a or len(a)!=len(b) or not all(math.isfinite(x) for x in [*a,*b]):
        raise ValueError("Invalid embeddings")
    norm=math.hypot(*a)*math.hypot(*b)
    if norm<=0:
        raise ValueError("Zero embedding")
    return max(-1.,min(1.,sum(x*y for x,y in zip(a,b))/norm))

def run(args):
    from PIL import Image, ImageOps
    import torch
    from transformers import Sam3Model, Sam3Processor, AutoModel, AutoImageProcessor
    def load(path):
        p=Path(path)
        with Image.open(p) as im:
            return ImageOps.exif_transpose(im).convert("RGB")
    image=load(args.image)
    w,h=image.size
    result={"schema":"deltax-vision-v1","image_sha256":hashlib.sha256(Path(args.image).read_bytes()).hexdigest(),"width":w,"height":h,"segments":[],"matches":[]}
    device="cuda" if torch.cuda.is_available() else "cpu"
    if args.sam:
        root=local_snapshot(args.sam)
        processor=Sam3Processor.from_pretrained(root,local_files_only=True)
        model=Sam3Model.from_pretrained(root,local_files_only=True,use_safetensors=True).to(device).eval()
        for prompt in args.prompt:
            if not 1<=len(prompt)<=120: raise ValueError("Invalid prompt")
            inputs=processor(images=image,text=prompt,return_tensors="pt").to(device)
            with torch.inference_mode():
                output=model(**inputs)
            results=processor.post_process_instance_segmentation(output,threshold=.5,mask_threshold=.5,target_sizes=[(h,w)])[0]
            for box,score,mask in zip(results["boxes"],results["scores"],results["masks"]):
                coords=[max(0.,min(1.,float(v)/n)) for v,n in zip(box.detach().cpu().tolist(),[w,h,w,h])]
                if coords[0]>=coords[2] or coords[1]>=coords[3]: continue
                bits=torch.nn.functional.interpolate(mask.detach().cpu().float().reshape(1,1,h,w),size=(64,64),mode="nearest").reshape(-1).tolist()
                result["segments"].append({"prompt":prompt,"score":float(score),"box":coords,"mask":"".join("1" if x>.5 else "0" for x in bits)})
        del model,processor
        if device=="cuda": torch.cuda.empty_cache()
    if args.dino:
        root=local_snapshot(args.dino)
        processor=AutoImageProcessor.from_pretrained(root,local_files_only=True,trust_remote_code=False)
        model=AutoModel.from_pretrained(root,local_files_only=True,trust_remote_code=False,use_safetensors=True).to(device).eval()
        if model.config.model_type!="dinov3_vit": raise ValueError("DINOv3 ViT snapshot required")
        def embed(im):
            with torch.inference_mode():
                return model(**processor(images=im,return_tensors="pt").to(device)).pooler_output[0].detach().float().cpu().tolist()
        base=embed(image)
        for ref in args.reference:
            label,path=ref.split("=",1)
            if not 1<=len(label)<=120: raise ValueError("Invalid reference label")
            result["matches"].append({"label":label,"similarity":similarity(base,embed(load(path)))})
        result["matches"].sort(key=lambda v:-v["similarity"])
    with Path(args.output).open("x",encoding="utf-8") as f: json.dump(result,f,allow_nan=False)
if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--image",required=True)
    p.add_argument("--sam")
    p.add_argument("--dino")
    p.add_argument("--prompt",action="append",default=[])
    p.add_argument("--reference",action="append",default=[])
    p.add_argument("--output",required=True)
    args=p.parse_args()
    if not (args.sam and args.prompt or args.dino and args.reference): p.error("Choose local SAM3 prompts and/or DINOv3 references")
    run(args)
