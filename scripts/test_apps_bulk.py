from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class AppsBulk(unittest.TestCase):
    def test_explicit_preview_and_real_existing_app_operations(self):
        s=(P/"AppBulkDialog.kt").read_text()
        self.assertIn("AppBulkPolicy.plan",s);self.assertIn("store.applyBulkAppChanges",s)
        self.assertIn("HayalProfile.MAIN",s);self.assertIn("İncele",s)
        self.assertIn("Uygulamaları kaldırmaz",s)
        self.assertIn("AppSearchPolicy.rankVisible",s)
        self.assertIn("AppBulkDialog(ui, all)",(P/"Pages.kt").read_text())
    def test_store_uses_fresh_snapshot_and_atomic_preferences(self):
        s=(P/"Model.kt").read_text().split("fun applyBulkAppChanges",1)[1].split("fun toggleFav",1)[0]
        self.assertIn("AppBulkPolicy.canApply",s);self.assertIn("getApplicationInfo",s)
        self.assertIn("editor.commit()",s);self.assertIn("persistRoom()",s)
        self.assertIn("HayalProfile.MAIN",s)
if __name__=="__main__":unittest.main()
