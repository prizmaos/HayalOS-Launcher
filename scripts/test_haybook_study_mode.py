import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class StudyMode(unittest.TestCase):
    def test_real_reader_and_presentation_scope(self):
        reader=(ROOT/"HayBookPage.kt").read_text()
        main=(ROOT/"MainActivity.kt").read_text()
        for label in ["HayBookStudyPolicy.start","HayBookStudyPolicy.advance","Çalışma oturumu","HayBookStudyQuiet.update","HayBookStudyQuiet.clear"]:
            self.assertIn(label,reader)
        self.assertIn('page == "haybook" && HayBookStudyQuiet.active',main)
if __name__=="__main__":unittest.main()
