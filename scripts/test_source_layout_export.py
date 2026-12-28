import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class SourceLayoutExport(unittest.TestCase):
 def test_selected_source_and_mode_local_review(self):
  player=(ROOT/'HayTvPlayer.kt').read_text()
  panel=(ROOT/'HayTvSourceLayoutExport.kt').read_text() if (ROOT/'HayTvSourceLayoutExport.kt').exists() else ''
  self.assertTrue('HayTvSourceLayoutExportPanel(context,channels,sources,mediaMode' in player)
  for x in ['ActivityResultContracts.CreateDocument("application/json")','includeLabels','IptvVault.favoriteOrder','HayTvSourceGroupVisibilityPolicy','HayTvCategoryPinPolicy.isPinned','sourceStillCurrent','writeHayTvDiagnosticFile']:
   self.assertTrue(x in panel,x)
  self.assertFalse('streamUrl' in panel)
  self.assertFalse('loadHayTvEntries(' in panel)
if __name__=='__main__':unittest.main()
