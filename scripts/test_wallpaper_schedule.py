import unittest
from pathlib import Path
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/hayalos/launcher'
class WallpaperScheduleTest(unittest.TestCase):
 def test_layer_uses_local_scheduled_scene(self):
  s=(src/'Wallpaper.kt').read_text()
  self.assertTrue('rememberScheduledWallpaper(ctx, WallpaperState.uri)' in s)
 def test_editor_has_actual_schedule(self):
  s=(src/'Wallpaper.kt').read_text()
  self.assertTrue('WallpaperScheduleDialog' in s and 'Zamanlama' in s)
 def test_owner_scope_and_durable_preference(self):
  p=src/'WallpaperSchedulePrefs.kt'
  self.assertTrue(p.exists())
  s=p.read_text()
  self.assertTrue('AdvancedPrefs.get(context).profile == HayalProfile.MAIN' in s)
  self.assertTrue('if (current != expected)' in s)
if __name__=='__main__': unittest.main()
