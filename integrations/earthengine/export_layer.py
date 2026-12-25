"""Read archived Panama numeric SQLite, not Earth Engine API or imagery."""
from contextlib import closing
import argparse, datetime, hashlib, json, math, sqlite3
from pathlib import Path
from pyproj import Transformer
from shapely.geometry import Polygon, shape, mapping
from shapely.ops import transform

SITES = {"PA-BIOMUSEO-01", "PA-PNM-01", "PA-ANCON-01"}
def digest(path):
    h=hashlib.sha256()
    with path.open("rb") as f:
        for b in iter(lambda:f.read(1048576),b""):h.update(b)
    return h.hexdigest()
def export_layer(path, territory, source, asset, band, output, window=None):
    path=Path(path).resolve()
    if territory not in SITES or not path.is_file() or Path(str(path)+"-wal").exists():
        raise ValueError("Use a closed archived SQLite for an authorized Panama site")
    if not all(isinstance(v,str) and 0<len(v)<=250 for v in (source,asset,band)) or len(band)>80:
        raise ValueError("Invalid selector")
    if window is not None and (len(window)!=4 or window[0]>window[2] or window[1]>window[3]):
        raise ValueError("Invalid native grid window")
    db_hash=digest(path)
    with closing(sqlite3.connect(path.as_uri()+"?mode=ro&immutable=1",uri=True)) as db, db:
        db.execute("PRAGMA query_only=ON")
        q=(territory,source,asset,band)
        progress=db.execute("SELECT status,expected,valid FROM progress WHERE territory=? AND source=? AND asset=? AND band=?",q).fetchone()
        if not progress or progress[0]!="done" or not isinstance(progress[1],int) or progress[1]<1:
            raise ValueError("No complete numeric extraction for selection")
        actual=db.execute("SELECT count(*),sum(valid),sum(CASE WHEN valid NOT IN (0,1) OR (valid=0 AND value IS NOT NULL) OR (valid=1 AND value IS NULL) THEN 1 ELSE 0 END) FROM observation WHERE territory=? AND source=? AND asset=? AND band=?",q).fetchone()
        if actual!=(progress[1],progress[2],0):raise ValueError("Observation counts or masks inconsistent")
        ac=db.execute("SELECT stamp,collection,kind FROM acquisition WHERE source=? AND asset=?",(source,asset)).fetchone()
        if not ac or ac[0] is None:raise ValueError("Undated asset: no invented observation date")
        stamp=datetime.datetime.fromtimestamp(int(ac[0])/1000,datetime.timezone.utc).isoformat(timespec="milliseconds").replace("+00:00","Z")
        grid=db.execute("SELECT v.grid,g.crs,g.transform,v.dtype FROM variable v JOIN grid g ON v.grid=g.id WHERE v.source=? AND v.asset=? AND v.band=?",(source,asset,band)).fetchone()
        if not grid:raise ValueError("Native grid missing")
        gid,crs,raw,dtype=grid
        a,b,c,d,e,f=json.loads(raw)
        if not all(math.isfinite(v) for v in (a,b,c,d,e,f)) or abs(a*e-b*d)==0:raise ValueError("Invalid affine")
        geo=db.execute("SELECT geometry FROM territory WHERE id=?",(territory,)).fetchone()
        if not geo:raise ValueError("Missing territory")
        boundary=shape(json.loads(geo[0]))
        if not boundary.is_valid or boundary.is_empty or boundary.geom_type not in ("Polygon","MultiPolygon"):raise ValueError("Invalid territory geometry")
        to_native=Transformer.from_crs("EPSG:4326",crs,always_xy=True).transform
        to_geo=Transformer.from_crs(crs,"EPSG:4326",always_xy=True).transform
        native_boundary=transform(to_native,boundary)
        sql="SELECT grid,col,row,value,valid FROM observation WHERE territory=? AND source=? AND asset=? AND band=?"
        params=list(q)
        if window is not None:
            sql+=" AND col BETWEEN ? AND ? AND row BETWEEN ? AND ?";params.extend([window[0],window[2],window[1],window[3]])
        rows=db.execute(sql+" ORDER BY row,col",params).fetchall()
        if not rows:raise ValueError("Native grid window contains no cells")
        features=[]
        def xy(col,row):return (a*col+b*row+c,d*col+e*row+f)
        for g,col,row,value,valid in rows:
            if g!=gid or not isinstance(col,int) or not isinstance(row,int) or valid not in (0,1) or (valid and (not isinstance(value,(int,float)) or not math.isfinite(value))):raise ValueError("Invalid native observation")
            cell=Polygon([xy(col,row),xy(col+1,row),xy(col+1,row+1),xy(col,row+1)])
            clipped=cell.intersection(native_boundary)
            if clipped.geom_type=="GeometryCollection":
                from shapely.ops import unary_union
                clipped=unary_union([v for v in clipped.geoms if v.geom_type in ("Polygon","MultiPolygon")])
            if clipped.is_empty or clipped.area<=0:continue
            geom=transform(to_geo,clipped)
            if not geom.is_valid or geom.geom_type not in ("Polygon","MultiPolygon"):raise ValueError("Unsupported transformed cell")
            record=hashlib.sha256(json.dumps([territory,source,asset,band,gid,col,row],separators=(",",":")).encode()).hexdigest()
            features.append(dict(type="Feature",id=record,geometry=mapping(geom),properties=dict(value=value if valid else None,unit="native-unscaled",observed_at=stamp,coverage=float(valid),quality="accepted" if valid else "native-mask-invalid",source="DeltaX-EarthEngine/"+source,record_id=record,native_grid=gid,native_col=col,native_row=row,native_dtype=dtype,native_asset=asset,native_collection=ac[1],territory_id=territory)))
        if not features:raise ValueError("No positive-area cells in territory")
    result=dict(type="FeatureCollection",deltax=dict(schema="deltax-environment-v1",source="field-declared",indicator=band,territory_id=territory,adapter="deltax-gee-sql-v1",database_sha256=db_hash,source_id=source,asset=asset,collection=ac[1],grid=gid,crs=crs,affine=[a,b,c,d,e,f],native_dtype=dtype,window=window,original_cell_count=progress[1],original_valid_count=progress[2],selected_cell_count=len(rows),exported_cell_count=len(features),coverage_definition="binary native validity mask; not fraction of area",unit_definition="raw native value; no scale factor or unit conversion applied",support="native cell clipped to archived territorial polygon; not legal boundary or point measurement"),features=features)
    # Verify original database was not changed.
    if digest(path)!=db_hash:raise ValueError("Archive changed during read")
    with Path(output).open("x",encoding="utf8") as f:json.dump(result,f,allow_nan=False,separators=(",",":"))
    return result
if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("database");p.add_argument("output")
    for k in ("territory","source","asset","band"):p.add_argument("--"+k,required=True)
    p.add_argument("--window",nargs=4,type=int,metavar=("COL_MIN","ROW_MIN","COL_MAX","ROW_MAX"))
    a=p.parse_args();r=export_layer(a.database,a.territory,a.source,a.asset,a.band,a.output,a.window);print(json.dumps(r["deltax"],indent=2))
