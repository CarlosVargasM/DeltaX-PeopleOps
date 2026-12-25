from contextlib import closing
import json, sqlite3, tempfile, unittest
from pathlib import Path
from export_native import export_layer,digest
class TestNative(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.db=Path(self.tmp.name)/"archive.sqlite"
        with closing(sqlite3.connect(self.db)) as c, c:
            c.executescript("""CREATE TABLE territory(id,geometry);
CREATE TABLE acquisition(source,asset,stamp,kind,collection);
CREATE TABLE grid(id,crs,transform);
CREATE TABLE variable(source,asset,band,grid,dtype);
CREATE TABLE observation(territory,source,asset,band,grid,col,row,value,valid);
CREATE TABLE progress(territory,source,asset,band,status,expected,valid);""")
            c.execute("INSERT INTO territory VALUES(?,?)",("PA-BIOMUSEO-01",json.dumps({"type":"Polygon","coordinates":[[[0,0],[1.5,0],[1.5,1],[0,1],[0,0]]]})))
            c.execute("INSERT INTO acquisition VALUES('era5_land','a','1764547200000','C','test')")
            c.execute("INSERT INTO grid VALUES('g','EPSG:4326','[1,0,0,0,1,0]')")
            c.execute("INSERT INTO variable VALUES('era5_land','a','b','g','float32')")
            c.executemany("INSERT INTO observation VALUES('PA-BIOMUSEO-01','era5_land','a','b','g',?,0,?,?)",[(0,280,1),(1,None,0)])
            c.execute("INSERT INTO progress VALUES('PA-BIOMUSEO-01','era5_land','a','b','done',2,1)")
    def tearDown(self): self.tmp.cleanup()
    def run_export(self,**kwargs): return export_layer(self.db,"PA-BIOMUSEO-01","era5_land","a","b","K",**kwargs)
    def test_native_value_mask_and_clip(self):
        h=digest(self.db); r=self.run_export(); self.assertEqual(digest(self.db),h)
        self.assertEqual(r["deltax"]["database_sha256"],h)
        self.assertEqual(r["features"][0]["properties"]["value"],280)
        self.assertEqual(r["features"][1]["properties"]["coverage"],0)
        self.assertIsNone(r["features"][1]["properties"]["value"])
        self.assertAlmostEqual(max(p[0] for p in r["features"][1]["geometry"]["coordinates"][0]),1.5)
    def test_window(self): self.assertEqual(len(self.run_export(window=[0,0,0,0])["features"]),1)
    def test_more_than_1000_native_cells(self):
        with closing(sqlite3.connect(self.db)) as c, c:
            c.execute("UPDATE territory SET geometry=?",(json.dumps({"type":"Polygon","coordinates":[[[0,-40],[40,-40],[40,40],[0,40],[0,-40]]]}),))
            c.execute("DELETE FROM observation")
            c.executemany("INSERT INTO observation VALUES('PA-BIOMUSEO-01','era5_land','a','b','g',?,?,280,1)",[(x,y) for y in range(40) for x in range(40)])
            c.execute("UPDATE progress SET expected=1600,valid=1600")
        self.assertEqual(len(self.run_export()["features"]),1600)
    def test_incomplete(self):
        with closing(sqlite3.connect(self.db)) as c, c: c.execute("UPDATE progress SET status='error'")
        with self.assertRaises(ValueError): self.run_export()
    def test_count_mismatch(self):
        with closing(sqlite3.connect(self.db)) as c, c: c.execute("UPDATE progress SET expected=9")
        with self.assertRaises(ValueError): self.run_export()
    def test_missing_timestamp(self):
        with closing(sqlite3.connect(self.db)) as c, c: c.execute("UPDATE acquisition SET stamp=NULL")
        with self.assertRaises(ValueError): self.run_export()
    def test_unsupported_site(self):
        with self.assertRaises(ValueError): export_layer(self.db,"CL-01","era5_land","a","b","K")
