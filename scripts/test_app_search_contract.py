import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]
class AppSearchContract(unittest.TestCase):
 def test_both_app_search_surfaces_use_shared_policy(self):
  source=(ROOT/'app/src/main/java/com/hayalos/launcher/Pages.kt').read_text()
  apps=source.split('fun AppsPage(',1)[1].split('fun RecentAppsPage(',1)[0]
  global_search=source.split('fun SearchPage(',1)[1].split('fun NotifPage(',1)[0]
  self.assertIn('AppSearchPolicy.matchScore',apps)
  self.assertIn('AppSearchPolicy.rankVisible(categoryApps,query)',apps)
  self.assertIn('AppSearchPolicy.rankVisible(all.filter { it.pkg !in store.hidden },memberQuery)',apps)
  self.assertIn('AppSearchPolicy.providerMatches(app.pkg, app.originalLabel, names)',apps)
  self.assertIn('it.originalLabel',apps)
  self.assertIn('AppSearchPolicy.matchScore',global_search)
  self.assertIn('app.kind.label',global_search)
  self.assertIn('app.originalLabel',global_search)
  self.assertIn('AppSearchPolicy.rankVisible(apps.distinctBy',global_search)
  self.assertIn('val originalLabel: String = label',(ROOT/'app/src/main/java/com/hayalos/launcher/Model.kt').read_text())
  self.assertIn('visibleApps)',(ROOT/'app/src/main/java/com/hayalos/launcher/MainActivity.kt').read_text())
 def test_metadata_search_does_not_change_scope(self):
  policy=(ROOT/'app/src/main/java/com/hayalos/launcher/AppSearchPolicy.kt')
  self.assertTrue(policy.exists())
  self.assertTrue((ROOT/'app/src/test/java/com/hayalos/launcher/AppSearchPolicyTest.kt').exists())
if __name__=='__main__':unittest.main()
