import pathlib, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]
class AppDetailFactsSource(unittest.TestCase):
 def test_recent_dialog_uses_real_package_and_usage_data(self):
  text=(ROOT/'app/src/main/java/com/hayalos/launcher/Pages.kt').read_text()
  view=text.split('toolsTarget?.takeIf { managementAllowed }?.let{app->',1)[1].split('restartTarget?.takeIf',1)[0]
  for token in ('PackageManager.GET_PERMISSIONS','firstInstallTime','lastUpdateTime','requestedPermissions','AppDetailFacts.permissionCounts','if(access)','usageDuration[app.pkg]','Google Play’de ara','market://details?id='):
   self.assertIn(token,view)
  self.assertIn('APK boyutu',view)
  self.assertIn('Uygulama bilgileri ekranından',view)
 def test_permission_policy_and_unit_test(self):
  helper=(ROOT/'app/src/main/java/com/hayalos/launcher/AppDetailFacts.kt').read_text()
  self.assertIn('flags.size != names.size',helper)
  self.assertIn('distinctBy',helper)
  self.assertTrue((ROOT/'app/src/test/java/com/hayalos/launcher/AppDetailFactsTest.kt').exists())
if __name__=='__main__':unittest.main()
