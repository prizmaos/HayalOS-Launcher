import pathlib, unittest
PKG=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class RadioQueue(unittest.TestCase):
 def test_queue_revalidates_current_and_selected(self):
  s=(PKG/"HayRadioMiniPlayer.kt").read_text()
  self.assertIn("fun allowedQueue()",s)
  self.assertIn("fun chooseStation(",s)
  self.assertIn("if(!activeAllowed()){close();return}",s.split("fun step(delta:Int)",1)[1].split("fun changeVolume",1)[0])
  self.assertIn("playlist = HayRadioMiniPolicy.moveQueue",s)
  self.assertIn("HayRadioMini::removeQueuedStation",s)
 def test_settings_exposes_real_controls(self):
  s=(PKG/"HayRadioMiniPlayer.kt").read_text()
  self.assertIn("HayRadioMini.allowedQueue()",s)
  self.assertIn("HayRadioMini.chooseStation",s)
  self.assertIn("HayRadioMini.moveQueuedStation",s)
  self.assertIn("HayRadioMiniPolicy.matchesStation",s)
  self.assertIn("HayRadioMiniPolicy.remainingSleepSeconds",s)
if __name__=="__main__":unittest.main()
