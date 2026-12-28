import pathlib,unittest
R=pathlib.Path(__file__).resolve().parents[1]
class NewAppBadgeContract(unittest.TestCase):
 def test_badge_is_profile_scoped_and_click_is_explicit(self):
  s=(R/'app/src/main/java/com/hayalos/launcher/Pages.kt').read_text()
  view=s.split('fun AppsPage(',1)[1].split('fun RecentAppsPage(',1)[0]
  for x in ('NewAppBadgePolicy.visible','NewAppBadgePolicy.key','NewAppBadgePolicy.prune','newBadgeProfile','newBadgeGuest','newBadgeSeen','newBadgeNow','onClick = { markNewBadgeSeen(app); ui.open(app) }'):
   self.assertIn(x,view)
  self.assertIn('if(!newBadgeGuest)',view)
  self.assertIn('delay(60_000L)',view)
 def test_policy_and_test_exist(self):
  self.assertTrue((R/'app/src/main/java/com/hayalos/launcher/NewAppBadgePolicy.kt').is_file())
  self.assertTrue((R/'app/src/test/java/com/hayalos/launcher/NewAppBadgePolicyTest.kt').is_file())
if __name__=='__main__':unittest.main()
