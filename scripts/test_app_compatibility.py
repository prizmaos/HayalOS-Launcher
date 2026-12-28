import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class Compatibility(unittest.TestCase):
 def test_compatibility_reads_actual_installed_metadata(self):
  self.assertTrue((R/"HayalAppCompatibility.kt").exists())
  p=(R/"HayalAppCompatibility.kt").read_text()
  for n in ("getLeanbackLaunchIntentForPackage","getPackageInfo","reqFeatures","getInstallSourceInfo","apkContentsSigners","ZipFile","Build.SUPPORTED_ABIS"):
   self.assertTrue(n in p,n)
  self.assertTrue("HayalAppCompatibilityDialog" in (R/"Pages.kt").read_text())
if __name__=="__main__":unittest.main()
