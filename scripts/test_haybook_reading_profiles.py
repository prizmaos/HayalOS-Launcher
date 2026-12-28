from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ReadingProfiles(unittest.TestCase):
    def test_book_scoped_owner_setting_and_bounded_store(self):
        s=(P/"HayBookReadingProfiles.kt").read_text()
        self.assertIn("MAX_RECORDS",s)
        self.assertIn("HayalProfile.MAIN",s)
        self.assertIn("record.id==bookId",s)
        self.assertIn(".commit()",s)
        self.assertIn("normalize",s)
    def test_real_reader_settings_are_applied_and_saved_explicitly(self):
        s=(P/"HayBookPage.kt").read_text()
        self.assertIn('"Okuma profilleri" ->',s)
        for text in ("font=style.font","spacing=style.spacing","theme=style.theme","texture=style.texture","brightness=style.brightness","serif=style.serif","doublePage=style.doublePage","tracking=style.tracking","HayBookReadingProfiles.save(ctx,chosen,readingStyle())"):
            self.assertIn(text,s)
        self.assertIn("HayBookReadingProfiles.read(ctx,chosen)",s)
if __name__=="__main__":unittest.main()
