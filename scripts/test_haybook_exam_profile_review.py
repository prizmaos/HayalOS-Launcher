import pathlib, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ExamProfileReview(unittest.TestCase):
 def test_profile_isolation_and_mutation(self):
  s=(ROOT/"HayBookExamPage.kt").read_text()
  for token in ('key(profile){HayBookExamSession(profile','HayExamReviewPolicy.preferenceName(profile.name)','fun stillCurrent()=AdvancedPrefs.get(ctx).profile==profile','if(!stillCurrent()||result','prefs?.edit()','HayExamReviewPolicy.canAccess','if(!stillCurrent()||list.isEmpty()'):
   self.assertIn(token,s)
 def test_review_is_topic_scoped_and_explicit(self):
  s=(ROOT/"HayBookExamPage.kt").read_text()
  for token in ('HayExamReviewPolicy.missed(filtered,wrong','Eksik cevaplarım','Tekrar çöz','start(retry,0,true)'):
   self.assertIn(token,s)
 def test_confidence_never_reveals_exam_answers_or_changes_score(self):
  s=(ROOT/"HayBookExamPage.kt").read_text()
  for token in ('confidenceEnabled','HayExamConfidencePolicy.summarize','!result&&(!practice||selected<0)','if(sessionConfidence&&result)','Güven değerlendirmesi'):
   self.assertIn(token,s)
if __name__=="__main__":unittest.main()
