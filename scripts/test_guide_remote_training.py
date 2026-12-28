import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class RemoteTraining(unittest.TestCase):
 def test_interactive_practice_without_real_actions(self):
  pages=(ROOT/'Pages.kt').read_text()
  training=(ROOT/'HayalRemoteTraining.kt').read_text() if (ROOT/'HayalRemoteTraining.kt').exists() else ''
  self.assertTrue('HayalRemoteTrainingCard()' in pages)
  for s in ['HayalRemoteTrainingPolicy.press','InfoActionButton','Kumanda alıştırması','Hedef','hayal-guide-training']:
   self.assertTrue(s in training,s)
  self.assertFalse('ui.go(' in training)
  self.assertFalse('startActivity(' in training)
if __name__=='__main__':unittest.main()
