"""Experimental anchor-based multiview reconstruction with calibrated images."""
import argparse
import hashlib
import json
from pathlib import Path
import cv2
import numpy as np
from reconstruct import reconstruct, load


def multiview(tracks, K, baseline):
    """tracks[view, feature, xy], NaN pair means no observation."""
    tracks=np.asarray(tracks,dtype=float); K=np.asarray(K,dtype=float)
    if tracks.ndim!=3 or tracks.shape[2]!=2 or not 3<=tracks.shape[0] or not 16<=tracks.shape[1]:
        raise ValueError("Require 3–20 views and 16–5000 anchor tracks")
    present=np.isfinite(tracks).all(axis=2)
    if not present[0].all() or np.isinf(tracks).any() or np.any(np.isfinite(tracks).any(axis=2)!=present):
        raise ValueError("Invalid anchor track observations")
    common=np.flatnonzero(present[1])
    seed,uv,_=reconstruct(tracks[0,common],tracks[1,common],K,baseline)
    lookup={tuple(tracks[0,i]):i for i in common}
    if len(lookup)!=len(common): raise ValueError("Duplicate anchor pixels")
    ids=np.array([lookup[tuple(p)] for p in uv])
    poses=[(np.eye(3),np.zeros(3))]
    def pose_for(view):
        visible=present[view,ids]
        X=seed[visible]; obs=tracks[view,ids[visible]]
        if len(X)<16: raise ValueError("Insufficient overlap with anchor reconstruction")
        ok,r,t,inliers=cv2.solvePnPRansac(X,obs,K,None,iterationsCount=300,reprojectionError=2.,confidence=.999,flags=cv2.SOLVEPNP_EPNP)
        if not ok or inliers is None or len(inliers)<16: raise ValueError("Camera pose rejected")
        i=inliers.ravel()
        r,t=cv2.solvePnPRefineLM(X[i],obs[i],K,None,r,t)
        R=cv2.Rodrigues(r)[0]; t=t.reshape(3)
        if not np.isfinite(R).all() or not np.isfinite(t).all(): raise ValueError("Invalid camera pose")
        return R,t
    for view in range(1,len(tracks)): poses.append(pose_for(view))
    projections=[K@np.column_stack((R,t)) for R,t in poses]
    centers=[-R.T@t for R,t in poses]
    out=[]
    for idx in range(tracks.shape[1]):
        views=np.flatnonzero(present[:,idx])
        if len(views)<2: continue
        A=[]
        for v in views:
            u,w=tracks[v,idx]; P=projections[v]
            A.extend([u*P[2]-P[0],w*P[2]-P[1]])
        _,_,V=np.linalg.svd(np.asarray(A))
        if abs(V[-1,3])<1e-10: continue
        X=V[-1,:3]/V[-1,3]
        if not np.isfinite(X).all() or np.linalg.norm(X)>1000: continue
        errors=[]; rays=[]
        for v in views:
            R,t=poses[v]; Y=R@X+t
            if Y[2]<=0: break
            q=K@Y
            errors.append(float(np.linalg.norm(q[:2]/q[2]-tracks[v,idx])))
            ray=X-centers[v]; norm=np.linalg.norm(ray)
            if norm<=1e-9: break
            rays.append(ray/norm)
        if len(errors)!=len(views) or len(rays)!=len(views) or max(errors)>2: continue
        angle=max(np.degrees(np.arccos(np.clip(a@b,-1,1))) for j,a in enumerate(rays) for b in rays[j+1:])
        if angle<1: continue
        out.append(dict(index=idx,xyz=X.tolist(),views=views.tolist(),error_px=max(errors)))
    if len(out)<16: raise ValueError("Insufficient reliable multiview geometry")
    return out,poses


def anchor_tracks(images):
    orb=cv2.ORB_create(nfeatures=5000)
    feats=[orb.detectAndCompute(im,None) for im in images]
    if any(d is None for _,d in feats): raise ValueError("Insufficient image texture")
    k,d=feats[0]
    tracks=np.full((len(images),len(k),2),np.nan)
    tracks[0]=[p.pt for p in k]
    matcher=cv2.BFMatcher(cv2.NORM_HAMMING)
    def ratio(a,b):
        return {m.queryIdx:m.trainIdx for pair in matcher.knnMatch(a,b,k=2) if len(pair)==2 for m,n in [pair] if m.distance<.75*n.distance}
    for i,(keys,desc) in enumerate(feats[1:],1):
        forward,reverse=ratio(d,desc),ratio(desc,d)
        for a,b in forward.items():
            if reverse.get(b)==a: tracks[i,a]=keys[b].pt
    return tracks


def main():
    p=argparse.ArgumentParser()
    p.add_argument("images",nargs="+");p.add_argument("--calibration",required=True)
    p.add_argument("--baseline-m",type=float,required=True);p.add_argument("--output",required=True)
    a=p.parse_args()
    if not 3<=len(a.images): p.error("Require at least 3 photographs")
    imgs=[load(f) for f in a.images];h,w=imgs[0].shape
    cal=json.loads(Path(a.calibration).read_text())
    if any(im.shape!=(h,w) for im in imgs) or cal.get("width")!=w or cal.get("height")!=h or cal.get("rectified") is not True:
        raise ValueError("Same-size, calibrated, distortion-corrected images required")
    K=np.asarray(cal["K"],dtype=float); tracks=anchor_tracks(imgs)
    points,poses=multiview(tracks,K,a.baseline_m)
    dst=Path(a.output);dst.mkdir(parents=True,exist_ok=False)
    registered=[]
    for p in points:
        u,v=tracks[0,p["index"]];x,y,z=p["xyz"]
        if 0<=u<w and 0<=v<h: registered.append(dict(x=x,y=y,z=z,u=float(u/w),v=float(v/h)))
    hashes=[hashlib.sha256(Path(f).read_bytes()).hexdigest() for f in a.images]
    (dst/"registered.json").write_text(json.dumps(dict(schema="deltax-registered-points-v1",image_sha256=hashes[0],width=w,height=h,units="m",source="photogrammetry-projection",points=registered),allow_nan=False))
    (dst/"cloud.ply").write_text("ply\nformat ascii 1.0\ncomment anchor-based multiview; baseline declared\nelement vertex "+str(len(points))+"\nproperty float x\nproperty float y\nproperty float z\nend_header\n"+"\n".join(" ".join(f"{v:.6f}" for v in p["xyz"]) for p in points)+"\n")
    report=dict(schema="deltax-multiview-v1",width=w,height=h,K=K.tolist(),baseline_m_declared=a.baseline_m,scale_verified=False,views=[dict(image_sha256=sha,R=R.tolist(),t=t.tolist()) for sha,(R,t) in zip(hashes,poses)],points=len(points),median_max_reprojection_px=float(np.median([p["error_px"] for p in points])),tracks=[dict(xyz=p["xyz"],observations=[dict(view=v,uv=tracks[v,p["index"]].tolist()) for v in p["views"]]) for p in points])
    (dst/"cameras.json").write_text(json.dumps(report,allow_nan=False))
if __name__=="__main__": main()
