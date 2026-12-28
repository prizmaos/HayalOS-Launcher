import pathlib, unittest
R = pathlib.Path(__file__).resolve().parents[1]
class ExamTopicMapContract(unittest.TestCase):
    def test_result_only_and_original_indices(self):
        s = (R/'app/src/main/java/com/hayalos/launcher/HayBookExamPage.kt').read_text()
        self.assertIn('if(result) HayExamTopicMap.summarize', s)
        self.assertIn('questions.map{HayExamTopicItem(it.group,it.section,it.correct)}',s)
        self.assertIn('topic.nextMissed(index)',s)
        self.assertIn('Konu haritası',s)
        self.assertIn('q.note.ifBlank{"Kaynak açıklama vermiyor."}',s)
    def test_behavioral_tests_present(self):
        self.assertTrue((R/'app/src/test/java/com/hayalos/launcher/HayExamTopicMapTest.kt').is_file())
        self.assertTrue((R/'app/src/main/java/com/hayalos/launcher/HayExamTopicMap.kt').is_file())
if __name__=='__main__':unittest.main()
