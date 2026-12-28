import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class SourceDiagnosticExport(unittest.TestCase):
 def test_owner_preview_then_exact_saf_output(self):
  s=(ROOT/'HayTvSourceCenter.kt').read_text()
  p=(ROOT/'HayTvSourceDiagnosticExport.kt').read_text() if (ROOT/'HayTvSourceDiagnosticExport.kt').exists() else ''
  self.assertTrue('HayTvSourceDiagnosticExportPanel' in s)
  for x in ['ActivityResultContracts.CreateDocument("application/json")','canManageHayTvSources','sourceStillCurrent','reviewed.json','openOutputStream','openInputStream','HayTvSourceDiagnosticPolicy.report','readback']:
   self.assertTrue(x in p,x)
  self.assertFalse('probeHayTvSource(' in p)
  self.assertFalse('loadHayTvEntries(' in p)
if __name__=='__main__':unittest.main()
