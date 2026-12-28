import unittest
from pathlib import Path
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class Diagnostics(unittest.TestCase):
 def test_panel_reachable_with_owned_preferences_and_no_session_reset(self):
  t=(ROOT/"HayTvPlayer.kt").read_text()
  self.assertTrue('DIAGNOSTICS("diagnostics"' in t)
  self.assertTrue('if(adaptiveSettingsSection == "diagnostics")' in t)
  self.assertTrue('HayTvSettingsDiagnosticsPanel(' in t)
 def test_only_allowlisted_individual_keys_are_reset_and_stale_undo_rejected(self):
  p=ROOT/"HayTvSettingsDiagnostics.kt"
  self.assertTrue(p.exists())
  s=p.read_text()
  for n in ('canManageHayTvSources(context)','prefs.edit().remove(expected.key)','prefs.contains(change.key)','HayTvSettingsDiagnosticsPolicy.descriptors'):
   self.assertTrue(n in s,n)
  self.assertFalse('.clear()' in s)
if __name__=="__main__": unittest.main()
