import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class NativeDiagnostic(unittest.TestCase):
 def test_exact_media_tag_and_user_review(self):
  player=(ROOT/'HayTvPlayer.kt').read_text()
  panel=(ROOT/'HayTvNativeDiagnosticExport.kt').read_text() if (ROOT/'HayTvNativeDiagnosticExport.kt').exists() else ''
  for x in ['frameTracker.owns','nativeDiagnosticSnapshot','HayTvNativeDiagnosticPolicy.report','scopedPlaybackError','HayTvNativeDiagnosticExportPanel','currentMediaItem?.mediaId==entryPlaybackKey']:
   self.assertTrue(x in player,x)
  for x in ['ActivityResultContracts.CreateDocument("application/json")','preview.json','ticket.json','writeHayTvDiagnosticFile','canManageHayTvSources']:
   self.assertTrue(x in panel,x)
  self.assertFalse('playbackStats' in panel)
if __name__=='__main__':unittest.main()
