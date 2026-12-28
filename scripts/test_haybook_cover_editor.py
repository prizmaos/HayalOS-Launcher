from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class BookCoverContract(unittest.TestCase):
    def test_bounded_local_image_and_same_rendered_preview(self):
        s=(P/"HayBookCustomCover.kt").read_text()
        self.assertIn("MAX_SOURCE_BYTES",s);self.assertIn("MAX_SOURCE_PIXELS",s)
        self.assertIn("contentResolver.openInputStream",s)
        self.assertIn("BitmapFactory.Options",s)
        self.assertIn("render(",s)
        page=(P/"HayBookPage.kt").read_text()
        self.assertIn("HayBookCustomCover.render",page)
        self.assertIn("HayBookLibrary.saveCustomCover(ctx,entry,preview)",page)
        self.assertIn("ActivityResultContracts.OpenDocument()",page)
    def test_original_preserved_and_identity_checked(self):
        s=(P/"HayBookLibrary.kt").read_text()
        self.assertIn("fun saveCustomCover",s)
        self.assertIn("fun restoreOriginalCover",s)
        self.assertIn("original_cover_",s)
        self.assertIn("current==expected",s)
        self.assertIn("HayBookCustomCover.allowed(c)",s)
        self.assertIn(".commit()",s)
    def test_preview_does_not_save_without_button(self):
        page=(P/"HayBookPage.kt").read_text()
        picker=page.split("val coverPicker=rememberLauncherForActivityResult",1)[1].split("val picker=rememberLauncherForActivityResult",1)[0]
        self.assertNotIn("saveCustomCover",picker)
        self.assertIn("coverEpoch",picker)
        self.assertIn("HayBookCustomCover.allowed(ctx)",picker)
        self.assertIn("Kapağı kaydet",page)
        self.assertIn("Asıl kapağa dön",page)
if __name__=="__main__": unittest.main()
