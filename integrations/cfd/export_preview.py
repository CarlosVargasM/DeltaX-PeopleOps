"""Read-only bridge for the shared DeltaX CFD runtime; no simulation or downloads."""
import argparse
import hashlib
import json
from pathlib import Path
import numpy as np

def export_run(root, output):
    root = Path(root).resolve()
    m = json.loads((root / "manifest.json").read_text())
    if m.get("schema") != "deltax.cfd.run.v1" or m.get("scenario_kind") not in ("controlled", "territorial_input"):
        raise ValueError("Unsupported CFD manifest")
    if m.get("diagnostics", {}).get("numerical_acceptance") is not True:
        raise ValueError("Numerical acceptance required")
    assets = [a for a in m["assets"] if a["relative_path"].startswith("frame_")]
    if len(assets) < 2:
        raise ValueError("Frame count")
    frames = []
    grid = None
    for i, a in enumerate(sorted(assets, key=lambda v: int(Path(v["relative_path"]).stem.split("_")[1]))):
        name = f"frame_{i:03d}.npz"
        p = root / name
        if a["relative_path"] != name or p.is_symlink() or p.stat().st_size != a["bytes"]:
            raise ValueError("Invalid frame asset")
        if hashlib.sha256(p.read_bytes()).hexdigest() != a["sha256"]:
            raise ValueError("Frame SHA-256 mismatch")
        with np.load(p, allow_pickle=False) as f:
            mask = f["air_mask"]
            wind = f["wind_velocity_m_s"]
            temp = f["temperature_K"]
            bed = f["bed_m"]
            depth = f["water_depth_m"]
            water = f["water_velocity_m_s"]
            dx, dz, time = (float(f[k]) for k in ("dx_m", "dz_m", "time_s"))
            if mask.ndim != 3 or mask.dtype != np.bool_:
                raise ValueError("Invalid grid")
            nz, ny, nx = mask.shape
            if wind.shape != (3,nz,ny,nx) or temp.shape != mask.shape or bed.shape != (ny,nx) or depth.shape != bed.shape or water.shape != (2,ny,nx):
                raise ValueError("Invalid field shape")
            if not all(np.isfinite(v).all() for v in (wind,temp,bed,depth,water,dx,dz,time)) or min(dx,dz)<=0 or time<0 or np.any(depth < -1e-12):
                raise ValueError("Invalid field values")
            if frames and time <= frames[-1]["time_s"]:
                raise ValueError("Nonmonotonic time")
            g = [nx,ny,nz,dx,dz]
            if grid is not None and grid != g:
                raise ValueError("Grid changes between frames")
            grid = g
            air_idx = np.argwhere(mask)
            wet = np.argwhere(depth > 1e-5)
            air = [[float((x+.5)*dx),float((y+.5)*dx),float((z+.5)*dz),*[float(v) for v in wind[:,z,y,x]],float(temp[z,y,x])] for z,y,x in air_idx]
            water_rows = [[float((x+.5)*dx),float((y+.5)*dx),float(bed[y,x]+depth[y,x]),*[float(v) for v in water[:,y,x]],float(depth[y,x])] for y,x in wet]
            frames.append(dict(time_s=time,air=air,water=water_rows,frame_sha256=a["sha256"],air_total=int(mask.sum()),water_total=int((depth>1e-5).sum())))
    result=dict(schema="deltax-cfd-preview-v1",run_id=m["run_id"],scenario_id=m["scenario_id"],scenario_kind=m["scenario_kind"],source_revision=m["source_revision"],frame="local-cartesian-unregistered",grid=grid,numerical_acceptance=True,physical_validation=False,manifest_sha256=hashlib.sha256((root/"manifest.json").read_bytes()).hexdigest(),frames=frames)
    with Path(output).open("x",encoding="utf8") as f:
        json.dump(result,f,allow_nan=False,separators=(",",":"))
    return result

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("run_directory");p.add_argument("output")
    a=p.parse_args();r=export_run(a.run_directory,a.output)
    print(len(r["frames"]), "frames exported; local grid only, not a forecast")
