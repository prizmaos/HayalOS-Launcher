from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class StorageOverview(unittest.TestCase):
    def test_actual_scoped_bounded_metadata_scan(self):
        s=(P/"StorageOverview.kt").read_text()
        for term in ("StatFs","Files.isSymbolicLink","canonicalFile","MAX_ENTRIES","MAX_DEPTH","HayalProfile.MAIN","ensureActive","Dispatchers.IO"):
            self.assertIn(term,s)
        self.assertNotIn("readBytes(",s)
        self.assertNotIn("deleteRecursively(",s)
    def test_native_route_and_explicit_image_cache_clear(self):
        s=(P/"StorageOverview.kt").read_text()
        self.assertIn("HayalImageCache.clearAll(context)",s)
        self.assertIn('Text("Onayla ve temizle")',s)
        self.assertIn('"storage_overview" ->',(P/"MainActivity.kt").read_text())
        self.assertIn('ui.go("storage_overview")',(P/"Pages.kt").read_text())
if __name__=="__main__":unittest.main()
