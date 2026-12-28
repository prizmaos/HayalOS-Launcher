import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ChildReadingArea(unittest.TestCase):
    def test_child_route_and_parent_control(self):
        main=(ROOT/"MainActivity.kt").read_text()
        settings=(ROOT/"Pages.kt").read_text()
        self.assertIn("HayBookChildMode.restricted(ctx)",main)
        self.assertIn("HayBookChildReadingPage",main)
        self.assertIn("HayBookChildSettingsDialog",settings)
    def test_parent_approved_offline_only(self):
        p=ROOT/"HayBookChildReading.kt"
        self.assertTrue(p.exists())
        s=p.read_text()
        self.assertIn("HayBookChildPolicy.approved",s)
        self.assertIn("storyCatalog(ctx)",s)
        self.assertIn("HayalProfile.MAIN",s)
        self.assertIn("HayalProfile.CHILD",s)
        self.assertNotIn("ACTION_VIEW",s)
        self.assertNotIn("startActivity",s)
        self.assertNotIn("importBook",s)
if __name__=="__main__":unittest.main()
