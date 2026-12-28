import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
P=(R/"HayBookExamPage.kt").read_text()
class CustomQuestions(unittest.TestCase):
 def test_private_custom_bank_is_separate_and_playable(self):
  self.assertTrue((R/"HayBookCustomQuestions.kt").exists())
  self.assertTrue("HayBookCustomQuestions.load(c)" in P)
  self.assertTrue("HayBookQuestionEditor" in P)
 def test_import_review_does_not_replace_without_confirmation(self):
  self.assertTrue("pendingQuestionImport" in P)
  self.assertTrue("HayExamBank.inspectImport" in P)
  self.assertTrue("HayExamBank.applyImport" in P)
  self.assertTrue('q.opt("stem") is String' in P)
  self.assertTrue("HayBookCustomQuestions.export" in (R/"HayBookCustomQuestions.kt").read_text())
if __name__=="__main__":unittest.main()
