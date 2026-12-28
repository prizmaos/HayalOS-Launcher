from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt'
class SourceProfileBoundary(unittest.TestCase):
 def test_owner_mutation_and_secret_dialog_boundary(self):
  s=P.read_text()
  for token in ['fun canManageHayTvSources(context:', 'if (sourceCenterVisible && sourceOwner)', 'if (sourceDialog && sourceOwner)', 'if (backupDialog && sourceOwner)', 'if (deleteSourceId.isNotBlank() && sourceOwner)', 'if (!isBuiltInSource && sourceOwner)', 'sourcePassword = ""; sourceUsername = ""; backupPassphrase = ""']:
   self.assertIn(token,s)
 def test_delayed_operations_recheck_current_owner(self):
  s=P.read_text()
  section=s.split('private fun HayTvPlayerSession.rememberPlayerFileActions()',1)[1].split('private data class PlayerEngine',1)[0]
  self.assertEqual(section.count('uri != null && canManageHayTvSources(context)'),3)
  f=s.split('fun importSourceFromCenter(',1)[1].split('fun ',1)[0]
  self.assertIn('if (!canManageHayTvSources(context)) return',f)
  self.assertIn('require(canManageHayTvSources(context))',f)
  center=(P.parent/'HayTvSourceCenter.kt').read_text()
  self.assertIn('if(!canManageHayTvSources(context)){pending=null;return@HayTvTextButton}',center)
  self.assertIn('if(!canManageHayTvSources(context)){customConsent=false;return@HayTvTextButton}',center)
if __name__=='__main__': unittest.main()
