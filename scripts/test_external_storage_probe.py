import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ExternalStorageProbe(unittest.TestCase):
    def test_real_settings_and_storage_panel(self):
        page=(ROOT/"StorageOverview.kt").read_text()
        settings=(ROOT/"Pages.kt").read_text()
        self.assertIn("HayalExternalStoragePanel()",page)
        self.assertIn('ui.go("storage_overview")',settings[settings.index('SRow("Harici bellek ve USB depolama"'):][:500])
    def test_explicit_probe_and_cleanup(self):
        source=(ROOT/"HayalExternalStorage.kt")
        self.assertTrue(source.exists())
        text=source.read_text()
        for name in ["ActivityResultContracts.OpenDocumentTree","DocumentsContract.createDocument","DocumentsContract.deleteDocument","ExternalStorageProbe.run","StorageOverview.allowed","Onayla ve test et"]:
            self.assertIn(name,text)
        self.assertNotIn("takePersistableUriPermission",text)
if __name__=="__main__":unittest.main()
