from contextlib import closing
import json,sqlite3,tempfile,unittest
from pathlib import Path
from export_layer import export_layer,digest
class TestBridge(unittest.TestCase):
    def test_native_cells_mask_provenance_and_readonly(self):
        with tempfile.TemporaryDirectory() as td:
            p=Path(td)/"panama.sqlite"
            with closing(sqlite3.connect(p)) as c, c:
                c.executescript("""CREATE TABLE territory(id,geometry);CREATE TABLE acquisition(source,asset,stamp,kind,collection);CREATE TABLE grid(id,crs,transform);CREATE TABLE variable(source,asset,band,grid,dtype);CREATE TABLE observation(territory,source,asset,band,grid,col,row,value,valid);CREATE TABLE progress(territory,source,asset,band,status,expected,valid,error);""")
                tid="PA-BIOMUSEO-01";q=(tid,"era5_land","a","temperature_2m")
                c.execute("INSERT INTO territory VALUES(?,?)",(tid,json.dumps({"type":"Polygon","coordinates":[[[-79.5,8.9],[-79.48,8.9],[-79.48,8.91],[-79.5,8.91],[-79.5,8.9]]]})))
                c.execute("INSERT INTO acquisition VALUES(?,?,?,?,?)",("era5_land","a","1793491200000","C","ECMWF/ERA5_LAND/HOURLY"))
                c.execute("INSERT INTO grid VALUES(?,?,?)",("g","EPSG:4326",json.dumps([.01,0,-79.5,0,.01,8.9])))
                c.execute("INSERT INTO variable VALUES(?,?,?,?,?)",("era5_land","a","temperature_2m","g","float32"))
                c.executemany("INSERT INTO observation VALUES(?,?,?,?,?,?,?,?,?)",[(*q,"g",0,0,290,1),(*q,"g",1,0,None,0)])
                c.execute("INSERT INTO progress VALUES(?,?,?,?,?,?,?,?)",(*q,"done",2,1,None))
            before=digest(p);out=export_layer(p,*q,Path(td)/"out.json")
            self.assertEqual(digest(p),before);self.assertEqual(len(out["features"]),2)
            self.assertEqual(out["features"][0]["properties"]["value"],290)
            self.assertIsNone(out["features"][1]["properties"]["value"])
            self.assertEqual(out["features"][1]["properties"]["coverage"],0)
            self.assertEqual(out["deltax"]["unit_definition"],"raw native value; no scale factor or unit conversion applied")
            win=export_layer(p,*q,Path(td)/"win.json",[0,0,0,0]);self.assertEqual(len(win["features"]),1)
            self.assertEqual(win["deltax"]["original_cell_count"],2)
            with self.assertRaises(ValueError):export_layer(p,tid,"era5_land","missing","temperature_2m",Path(td)/"bad.json")
            with closing(sqlite3.connect(p)) as c, c:c.execute("UPDATE progress SET status='error'")
            with self.assertRaises(ValueError):export_layer(p,*q,Path(td)/"bad2.json")
