import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class GuideWizard(unittest.TestCase):
 def test_actual_read_only_wizard_in_guide(self):
  files={f:(ROOT/f).read_text() for f in ['Pages.kt','HayalTroubleshoot.kt'] if (ROOT/f).exists()}
  for f,x in [('Pages.kt','HayalTroubleshootCard(ui)'),('HayalTroubleshoot.kt','NET_CAPABILITY_VALIDATED'),('HayalTroubleshoot.kt','StatFs'),('HayalTroubleshoot.kt','IptvVault.load'),('HayalTroubleshoot.kt','pairedDevices().size'),('HayalTroubleshoot.kt','InputDevice.getDeviceIds'),('HayalTroubleshoot.kt','HayalSections.pageEnabled'),('HayalTroubleshoot.kt','HayalTroubleshootPolicy.rows')]:
   self.assertTrue(x in files.get(f,''),f'{f}: {x}')
if __name__=='__main__':unittest.main()
