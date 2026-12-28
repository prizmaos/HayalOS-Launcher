import pathlib, unittest
PKG=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class SavedRadioQueue(unittest.TestCase):
 def test_explicit_save_and_restore_only_currently_permitted_catalog(self):
  s=(PKG/"HayRadioMiniPlayer.kt").read_text()
  self.assertTrue("fun saveQueue(" in s, "explicit saving is missing")
  self.assertIn("HayRadioMiniPolicy.restoreQueue(",s)
  self.assertIn("if(!activeAllowed())",s.split("fun restoreSavedQueue(",1)[1].split("fun ",1)[0])
  self.assertIn("permitted(context,it,sources[it.sourceId],saved)",s.split("fun restoreSavedQueue(",1)[1].split("fun ",1)[0])
 def test_real_save_restore_and_delete_controls(self):
  s=(PKG/"HayRadioMiniPlayer.kt").read_text()
  for method in ("saveQueue", "restoreSavedQueue", "deleteSavedQueue"):
   self.assertTrue("HayRadioMini."+method+"(" in s, method+" action missing")
 def test_no_raw_entry_or_stream_url_in_storage(self):
  s=(PKG/"HayRadioMiniPlayer.kt").read_text()
  self.assertTrue("fun saveQueue(" in s, "explicit saving is missing")
  part=s.split("fun saveQueue(",1)[1].split("fun ",1)[0]
  self.assertIn("HayRadioMiniPolicy.savedStationKey",part)
  self.assertNotIn("streamUrl",part)
  self.assertNotIn("sourceCommand",part)
 def test_removed_station_can_be_individually_added_from_permitted_catalog(self):
  s=(PKG/"HayRadioMiniPlayer.kt").read_text()
  self.assertTrue("fun addQueuedStation(" in s,"individual add action missing")
  body=s.split("fun addQueuedStation(",1)[1].split("fun ",1)[0]
  self.assertIn("if(!activeAllowed())",body)
  self.assertIn("availableToAdd()",body)
  self.assertTrue("HayRadioMini.addQueuedStation(" in s,"individual add not wired")
if __name__=="__main__":unittest.main()
