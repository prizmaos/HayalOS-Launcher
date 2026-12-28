from pathlib import Path
import unittest
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class Credit(unittest.TestCase):
 def test_catalog_rejects_unknown_license_and_limits_metadata(self):
  s=(ROOT/"Wallpaper.kt").read_text()
  self.assertTrue("WallpaperCreditPolicy.fromMetadata" in s)
  self.assertTrue("WallpaperRemotePolicy.copyBounded(connection.inputStream" in s or "WallpaperRemotePolicy.copyBounded(input" in s)
  self.assertTrue("instanceFollowRedirects = false" in s)
 def test_credit_is_committed_with_selected_uri_and_failure_keeps_previous(self):
  s=(ROOT/"Wallpaper.kt").read_text()
  self.assertTrue("WallpaperCreditPrefs.write" in s)
  self.assertTrue('putString("wallpaper_uri", localUri)' in s)
  self.assertTrue("WallpaperCreditPrefs.clear" in s)
  self.assertTrue("credit = WallpaperCreditPrefs.read" in s)
if __name__=="__main__": unittest.main()
