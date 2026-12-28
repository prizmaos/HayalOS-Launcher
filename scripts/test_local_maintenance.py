import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class Maintenance(unittest.TestCase):
 def test_actual_periodic_work_and_local_report(self):
  self.assertTrue((R/"HayalLocalMaintenance.kt").exists())
  p=(R/"HayalLocalMaintenance.kt").read_text()
  for n in ("PeriodicWorkRequestBuilder","enqueueUniquePeriodicWork","cancelUniqueWork","StorageOverview.report","RemoteContentUpdates.lastCheck","HayalProfile.MAIN"):
   self.assertTrue(n in p,n)
  self.assertNotIn("deleteRecursively",p)
  self.assertNotIn("checkAndInstall",p)
  self.assertTrue("HayalMaintenancePanel" in (R/"StorageOverview.kt").read_text())
if __name__=="__main__":unittest.main()
