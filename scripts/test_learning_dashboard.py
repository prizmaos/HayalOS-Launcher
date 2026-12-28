import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class LearningDashboard(unittest.TestCase):
 def test_real_exam_completion_persists_distinct_attempt(self):
  s=(R/"HayBookExamPage.kt").read_text()
  self.assertTrue("HayBookLearningStats.recordAttempt" in s)
  self.assertTrue("attemptId" in s)
  self.assertTrue("val correct=questions.indices.count" in s)
 def test_library_entry_and_real_metrics(self):
  self.assertTrue((R/"HayBookLearningStats.kt").exists())
  self.assertTrue("HayBookLearningDashboard" in (R/"HayBookPage.kt").read_text())
  s=(R/"HayBookLearningStats.kt").read_text()
  for n in ("HayBookLibrary.openedAt","HayBookLibrary.openCount","HayalProfile.MAIN","HayBookLibrary.marks","HayBookLibrary.notes"):
   self.assertTrue(n in s,n)
if __name__=="__main__":unittest.main()
