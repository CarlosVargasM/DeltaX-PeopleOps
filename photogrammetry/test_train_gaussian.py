import json
import tempfile
import unittest
from pathlib import Path
from train_gaussian import check_scene, command

class GaussianPlanTest(unittest.TestCase):
    def test_command(self):
        c=command("/local/gsplat","/scene","/output",7000,2)
        self.assertIn("--save-ply",c)
        self.assertIn("--no-normalize-world-space",c)
        self.assertEqual(c[c.index("--max-steps")+1],"7000")
        self.assertIn("--disable-viewer",c)
        self.assertNotIn("--execute",c)
    def test_extended_steps(self):
        for steps in (1,30001):
            c=command("a","b","c",steps,2)
            self.assertEqual(c[c.index("--max-steps")+1],str(steps))
    def test_bad_settings(self):
        for steps,factor in [(0,2),(7000,3),(True,2)]:
            with self.subTest(steps=steps,factor=factor),self.assertRaises(ValueError):
                command("a","b","c",steps,factor)
    def test_scene_contract(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d);(p/"sparse"/"0").mkdir(parents=True);(p/"images").mkdir()
            (p/"deltax-provenance.json").write_text(json.dumps(dict(schema="deltax-colmap-export-v1",gaussian_trained=False,source_image_sha256=["a"*64,"b"*64,"c"*64])))
            for f in ("cameras.txt","images.txt","points3D.txt"):
                (p/"sparse"/"0"/f).write_text("fixture")
            for i in range(1,4): (p/"images"/f"view_{i:03d}.png").write_bytes(b"fixture")
            self.assertEqual(check_scene(p)[0],p.resolve())
            (p/"sparse"/"0"/"cameras.bin").write_bytes(b"unexpected")
            with self.assertRaises(ValueError): check_scene(p)
            (p/"sparse"/"0"/"cameras.bin").unlink()
            (p/"images"/"view_003.png").unlink()
            with self.assertRaises(ValueError): check_scene(p)
if __name__=="__main__": unittest.main()
