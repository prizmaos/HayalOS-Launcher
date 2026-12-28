import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
P=(R/"Perf.kt").read_text()
class Lab(unittest.TestCase):
 def test_actual_passive_measurements(self):
  self.assertTrue((R/"HayalNetworkLab.kt").exists())
  s=(R/"HayalNetworkLab.kt").read_text()
  for n in ("TrafficStats.getUidRxBytes","TrafficStats.getUidTxBytes","NET_CAPABILITY_VALIDATED","NET_CAPABILITY_CAPTIVE_PORTAL","SystemClock.elapsedRealtime()","NetworkRatePolicy"):
   self.assertTrue(n in s,n)
  self.assertNotIn("HttpURLConnection",s)
 def test_health_panel_is_real_entry(self):
  self.assertTrue("HayalNetworkLabPanel(" in P)
 def test_metered_policy_routes_only_automatic_paths(self):
  self.assertTrue((R/"HayalMeteredPolicy.kt").exists())
  self.assertTrue("HayalMeteredPolicy.allows" in (R/"MainActivity.kt").read_text())
  for name in ("SilentMediaPreview.kt","SilentLiveCardPreview.kt"):
   self.assertTrue("rememberAutomaticPreviewNetworkAllowed()" in (R/name).read_text())
  self.assertTrue("HayalMeteredPolicy" in (R/"Pages.kt").read_text())
if __name__=="__main__":unittest.main()
