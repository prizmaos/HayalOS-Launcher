import unittest
from pathlib import Path
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class Framing(unittest.TestCase):
 def test_actual_background_and_previews_share_renderer(self):
  s=(ROOT/"Wallpaper.kt").read_text()
  self.assertTrue("FramedWallpaper(" in s)
  self.assertTrue("WallpaperFrameDialog(" in s)
  p=ROOT/"WallpaperFrameDialog.kt"
  self.assertTrue(p.exists())
  self.assertTrue("FramedWallpaper(" in p.read_text())
  self.assertTrue("16:9" in p.read_text() and "4:3" in p.read_text())
 def test_saves_only_current_owner_confirmed_frame(self):
  p=ROOT/"WallpaperFramePrefs.kt"
  self.assertTrue(p.exists())
  s=p.read_text()
  self.assertTrue("HayalProfile.MAIN" in s)
  self.assertTrue("WallpaperState.uri != expectedUri" in s)
  self.assertTrue("load(context) != expected" in s)
if __name__=="__main__": unittest.main()
