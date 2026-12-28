import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
P=(R/"HayTvPlayer.kt").read_text()
class RefreshMatch(unittest.TestCase):
 def test_actual_display_request_and_rollback(self):
  self.assertTrue((R/"HayPlayerRefreshRate.kt").exists())
  s=(R/"HayPlayerRefreshRate.kt").read_text()
  for n in ("preferredDisplayModeId","supportedModes","12_000","restore","Lifecycle.Event.ON_STOP"):
   self.assertTrue(n in s,n)
 def test_actual_player_entry(self):
  self.assertTrue("rememberHayPlayerRefreshRate" in P)
  self.assertTrue("refreshMatch" in P)
if __name__=="__main__":unittest.main()
