"""Read-only native-cell export from DeltaX-EarthEngine pilots/panama_numeric.py.
No imagery, no resampling, no writes to input DB. Unit must be supplied from product documentation.
"""
from contextlib import closing
import argparse
import datetime as dt
import hashlib
import json
import math
import sqlite3
from pathlib import Path
from pyproj import Transformer
from shapely.geometry import Polygon, shape, mapping
from shapely.ops import transform

SITES = {"PA-BIOMUSEO-01", "PA-PNM-01", "PA-ANCON-01"}

def digest(path):
    h = hashlib.sha256()
    with Path(path).open("rb") as f:
        for block in iter(lambda: f.read(1024*1024), b""):
            h.update(block)
    return h.hexdigest()

def polygon_parts(g):
    if g.geom_type == "Polygon":
        return [g] if g.area > 0 else []
    if hasattr(g, "geoms"):
        return [p for child in g.geoms for p in polygon_parts(child)]
    return []

def export_layer(path, territory, source, asset, band, unit, window=None):
    path = Path(path).resolve(strict=True)
    if territory not in SITES or not all(isinstance(v,str) and 0<len(v)<=200 for v in (source,asset,band)) or not isinstance(unit,str) or not 0<len(unit)<=40:
        raise ValueError("Explicit territory/source/asset/band/unit required")
    if len(source)+len(band)>76:
        raise ValueError("Indicator identifier exceeds viewer limit")
    if any(Path(str(path)+ext).exists() for ext in ("-wal","-journal")):
        raise ValueError("Use a closed, checkpointed SQLite archive")
    if window is not None and (len(window)!=4 or any(type(v) is not int for v in window) or window[0]>window[2] or window[1]>window[3]):
        raise ValueError("Invalid native-cell window")
    before = digest(path)
    with closing(sqlite3.connect(path.as_uri()+"?mode=ro",uri=True)) as c, c:
        c.execute("PRAGMA query_only=ON")
        c.execute("BEGIN")
        row=c.execute("SELECT geometry FROM territory WHERE id=?",(territory,)).fetchone()
        acq=c.execute("SELECT stamp,kind,collection FROM acquisition WHERE source=? AND asset=?",(source,asset)).fetchone()
        grid=c.execute("SELECT g.id,g.crs,g.transform,v.dtype FROM variable v JOIN grid g ON v.grid=g.id WHERE v.source=? AND v.asset=? AND v.band=?",(source,asset,band)).fetchone()
        progress=c.execute("SELECT status,expected,valid FROM progress WHERE territory=? AND source=? AND asset=? AND band=?",(territory,source,asset,band)).fetchone()
        if not row or not acq or not grid or not progress or progress[0]!="done":
            raise ValueError("Acquisition or completed numeric extraction unavailable")
        if acq[0] is None:
            raise ValueError("Undated static acquisition cannot be assigned an observation date")
        stamp=dt.datetime.fromtimestamp(int(acq[0])/1000,dt.timezone.utc).isoformat(timespec="milliseconds").replace("+00:00","Z")
        gid,crs,raw,dtype=grid
        a=json.loads(raw)
        if not isinstance(a,list) or len(a)!=6 or not all(isinstance(v,(int,float)) and math.isfinite(v) for v in a) or abs(a[0]*a[4]-a[1]*a[3])<1e-20:
            raise ValueError("Invalid native affine")
        geom=shape(json.loads(row[0]))
        if geom.geom_type not in ("Polygon","MultiPolygon") or not geom.is_valid or geom.is_empty:
            raise ValueError("Invalid archived territory")
        to_native=Transformer.from_crs("EPSG:4326",crs,always_xy=True).transform
        to_wgs=Transformer.from_crs(crs,"EPSG:4326",always_xy=True).transform
        aoi=transform(to_native,geom)
        q="SELECT col,row,value,valid FROM observation WHERE territory=? AND source=? AND asset=? AND band=? AND grid=?"
        args=[territory,source,asset,band,gid]
        totals=c.execute("SELECT count(*),coalesce(sum(valid),0) FROM observation WHERE territory=? AND source=? AND asset=? AND band=? AND grid=?",args).fetchone()
        if totals!=(progress[1],progress[2]):
            raise ValueError("Progress and observation counts disagree")
        if window is not None:
            q+=" AND col BETWEEN ? AND ? AND row BETWEEN ? AND ?"
            args.extend([window[0],window[2],window[1],window[3]])
        rows=c.execute(q+" ORDER BY row,col",args).fetchall()
        if not rows:
            raise ValueError("Native-cell window contains no cells")
        features=[]
        def xy(x,y): return (a[0]*x+a[1]*y+a[2],a[3]*x+a[4]*y+a[5])
        for col,r,value,valid in rows:
            if type(col) is not int or type(r) is not int or valid not in (0,1) or (valid and (not isinstance(value,(int,float)) or not math.isfinite(value))) or (not valid and value is not None):
                raise ValueError("Invalid native observation")
            cell=Polygon([xy(col,r),xy(col+1,r),xy(col+1,r+1),xy(col,r+1)])
            parts=polygon_parts(cell.intersection(aoi))
            if not parts: continue
            from shapely.geometry import MultiPolygon
            g=transform(to_wgs,parts[0] if len(parts)==1 else MultiPolygon(parts))
            if not g.is_valid or any(not math.isfinite(v) for v in g.bounds):
                raise ValueError("Invalid transformed cell")
            rid=hashlib.sha256(json.dumps([territory,source,asset,band,gid,col,r],separators=(",",":")).encode()).hexdigest()
            features.append({"type":"Feature","id":rid,"geometry":mapping(g),"properties":{"value":value,"unit":unit,"observed_at":stamp,"quality":"accepted" if valid else "missing","coverage":float(valid),"source":"DeltaX-EarthEngine/"+source,"record_id":rid,"native_cell":[col,r],"native_grid":gid,"native_asset":asset,"native_band":band,"native_dtype":dtype,"coverage_basis":"native_valid_mask_not_fractional_area"}})
    if not features or digest(path)!=before or any(Path(str(path)+ext).exists() for ext in ("-wal","-journal")):
        raise ValueError("No polygon area or archive changed")
    return {"type":"FeatureCollection","deltax":{"schema":"deltax-environment-v1","source":"field-declared","indicator":source+":"+band,"territory_id":territory,"source_kind":"native-archived-observation","database_sha256":before,"collection":acq[2],"asset":asset,"band":band,"grid":gid,"crs":crs,"affine":a,"unit_basis":"caller-declared; native values unchanged","native_window":window,"selected_rows":len(rows),"exported_features":len(features),"source_expected":progress[1],"source_valid":progress[2],"certified":False},"features":features}

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    for k in ("database","territory","source","asset","band","unit","output"):
        p.add_argument(k)
    p.add_argument("--window",type=int,nargs=4,metavar=("MIN_COL","MIN_ROW","MAX_COL","MAX_ROW"))
    a=p.parse_args()
    result=export_layer(a.database,a.territory,a.source,a.asset,a.band,a.unit,a.window)
    with Path(a.output).open("x",encoding="utf8") as f:
        json.dump(result,f,allow_nan=False,separators=(",",":"))
    print(result["deltax"]["indicator"],len(result["features"]),"native cells")
