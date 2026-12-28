import unittest
from pathlib import Path
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/hayalos/launcher'
class WallpaperRemoteSafetyTest(unittest.TestCase):
 def test_download_is_bounded_and_validated(self):
  p=src/'WallpaperRemoteImage.kt'
  self.assertTrue(p.exists())
  s=p.read_text()
  self.assertTrue('WallpaperRemotePolicy.copyBounded' in s and 'inJustDecodeBounds' in s)
 def test_old_selection_cannot_replace_current_wallpaper(self):
  s=(src/'Wallpaper.kt').read_text()
  self.assertTrue('requestGeneration' in s and 'if (requestGeneration.get() != request)' in s and 'pendingDownload?.cancel()' in s)
 def test_no_direct_unbounded_remote_bitmap_decode(self):
  s=(src/'Wallpaper.kt').read_text()
  self.assertTrue('WallpaperRemoteImage.preview' in s)
  self.assertFalse('input.copyTo(output)' in s)
if __name__=='__main__':unittest.main()
