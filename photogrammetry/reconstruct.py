"""Calibrated two-view sparse photogrammetry, no remote services."""
import argparse
import hashlib
import json
from pathlib import Path
import cv2
import numpy as np


def reconstruct(a, b, K, baseline):
    a, b, K = map(lambda x: np.asarray(x, dtype=np.float64), (a, b, K))
    if a.shape != b.shape or a.ndim != 2 or a.shape[1] != 2 or not 16 <= len(a) <= 10000:
        raise ValueError('Require 16–10000 paired image pixels')
    if K.shape != (3, 3) or not all(np.isfinite(x).all() for x in (a,b,K)) or K[0,0] <= 0 or K[1,1] <= 0 or not np.allclose(K[2], [0,0,1]) or abs(K[0,1])+abs(K[1,0])>1e-9:
        raise ValueError('Invalid calibrated camera matrix')
    if not np.isfinite(baseline) or not 0.01 <= baseline <= 100:
        raise ValueError('Measured baseline in metres required')
    E, mask = cv2.findEssentialMat(a,b,K,method=cv2.RANSAC,prob=0.999,threshold=1.0)
    if E is None or E.shape != (3,3) or mask is None:
        raise ValueError('No unique essential matrix')
    n,R,t,mask = cv2.recoverPose(E,a,b,K,mask=mask)
    if n<16: raise ValueError('Insufficient pose inliers')
    idx=np.flatnonzero(mask.ravel()); a,b=a[idx],b[idx]
    t=t.reshape(3)*baseline
    P1=K@np.column_stack((np.eye(3),np.zeros(3))); P2=K@np.column_stack((R,t))
    X=cv2.triangulatePoints(P1,P2,a.T,b.T).T
    good=np.abs(X[:,3])>1e-10; X=X[good]; a=a[good]; b=b[good]; X=X[:,:3]/X[:,3,None]
    Y=X@R.T+t
    z=(X[:,2]>0)&(Y[:,2]>0)&np.isfinite(X).all(axis=1)
    X,Y,a,b=X[z],Y[z],a[z],b[z]
    q1=X@K.T; q2=Y@K.T
    err=np.maximum(np.linalg.norm(q1[:,:2]/q1[:,2,None]-a,axis=1),np.linalg.norm(q2[:,:2]/q2[:,2,None]-b,axis=1))
    C=-R.T@t; rays=X-C
    cos=np.sum(X*rays,axis=1)/(np.linalg.norm(X,axis=1)*np.linalg.norm(rays,axis=1))
    angle=np.degrees(np.arccos(np.clip(cos,-1,1)))
    keep=(err<=2)&(angle>=1)&(np.linalg.norm(X,axis=1)<=1000)
    if keep.sum()<16: raise ValueError('Insufficient reliable triangulation; increase overlap/parallax')
    return X[keep],a[keep],err[keep]


def load(path):
    p=Path(path)
    im=cv2.imread(str(p),cv2.IMREAD_GRAYSCALE|cv2.IMREAD_IGNORE_ORIENTATION)
    if im is None: raise ValueError('Invalid image')
    return im


def main():
    p=argparse.ArgumentParser(); p.add_argument('image1');p.add_argument('image2');p.add_argument('--calibration',required=True);p.add_argument('--baseline-m',required=True,type=float);p.add_argument('--output',required=True);a=p.parse_args()
    im1,im2=load(a.image1),load(a.image2)
    cal=json.loads(Path(a.calibration).read_text()); h,w=im1.shape
    if im2.shape!=im1.shape or cal.get('width')!=w or cal.get('height')!=h or cal.get('rectified') is not True: raise ValueError('Same-size, calibrated, distortion-corrected images required')
    K=np.array(cal['K'],dtype=float)
    orb=cv2.ORB_create(nfeatures=5000); k1,d1=orb.detectAndCompute(im1,None);k2,d2=orb.detectAndCompute(im2,None)
    if d1 is None or d2 is None: raise ValueError('Insufficient image texture')
    matcher=cv2.BFMatcher(cv2.NORM_HAMMING)
    def ratio(x,y): return {m.queryIdx:m.trainIdx for pair in matcher.knnMatch(x,y,k=2) if len(pair)==2 for m,n in [pair] if m.distance<.75*n.distance}
    forward,reverse=ratio(d1,d2),ratio(d2,d1); pairs=[(i,j) for i,j in forward.items() if reverse.get(j)==i]
    X,uv,err=reconstruct([k1[i].pt for i,j in pairs],[k2[j].pt for i,j in pairs],K,a.baseline_m)
    out=Path(a.output);out.mkdir(parents=True,exist_ok=False)
    result={'schema':'deltax-registered-points-v1','image_sha256':hashlib.sha256(Path(a.image1).read_bytes()).hexdigest(),'width':w,'height':h,'units':'m','source':'photogrammetry-projection','points':[dict(x=float(x),y=float(y),z=float(z),u=float(u/w),v=float(v/h)) for (x,y,z),(u,v) in zip(X,uv) if 0<=u<w and 0<=v<h]}
    (out/'registered.json').write_text(json.dumps(result,allow_nan=False))
    (out/'cloud.ply').write_text('ply\nformat ascii 1.0\ncomment calibrated two-view sparse reconstruction; scale from declared baseline\nelement vertex '+str(len(X))+'\nproperty float x\nproperty float y\nproperty float z\nend_header\n'+'\n'.join(' '.join(f'{v:.6f}' for v in xyz) for xyz in X)+'\n')
    (out/'report.json').write_text(json.dumps({'points':len(X),'median_reprojection_px':float(np.median(err)),'baseline_m_declared':a.baseline_m,'scale_verified':False},allow_nan=False))
if __name__=='__main__': main()
