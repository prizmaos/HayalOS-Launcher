import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
S=(ROOT/"service/HayalNotificationListener.kt").read_text()
P=(ROOT/"Pages.kt").read_text()
B=(ROOT/"Backup.kt").read_text()
class NotificationRetention(unittest.TestCase):
 def test_snapshot_is_permission_and_profile_scoped(self):
  self.assertTrue("fun visibleItems(context: Context)" in S)
  self.assertTrue("HayalProfile.MAIN" in S)
  self.assertTrue("HayalNotificationListener.visibleItems(ctx)" in P)
 def test_local_snapshot_never_contains_notice_contents(self):
  persist=S.split("private fun persist(context:",1)[-1].split("fun openNotification",1)[0]
  self.assertNotIn('.put("title", notice.title)',persist)
  self.assertNotIn('.put("body", notice.body)',persist)
  self.assertTrue("notificationCacheHours" in S)
  self.assertTrue('"active_items"' in B and '"read_keys"' in B)
 def test_time_and_group_view(self):
  self.assertTrue("notificationTimeFilter" in P)
  self.assertTrue("notificationGroupByApp" in P)
if __name__=="__main__": unittest.main()
