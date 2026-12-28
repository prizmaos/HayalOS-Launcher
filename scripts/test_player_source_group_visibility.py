import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class SourceGroupVisibility(unittest.TestCase):
 def test_browsing_not_current_playback_state(self):
  player=(ROOT/'HayTvPlayer.kt').read_text()
  panel=(ROOT/'HayTvSourceGroupVisibility.kt').read_text() if (ROOT/'HayTvSourceGroupVisibility.kt').exists() else ''
  for x in ['HayTvSourceGroupVisibilityPanel','browseChannels','if(mediaMode!="radio"||(radioCountryFilter==null&&radioGenreFilter==null))browseChannels','groupVisible(it,mode,false)','hiddenSourceGroups','counts["Tümü"] = radioFacetChannels.size','val filtered = radioFacetChannels.filter']:
   self.assertTrue(x in player,x)
  for x in ['HayTvSourceProbeHistory.key','canManageHayTvSources','expectedHidden','MAX_RULES','stillPresent']:
   self.assertTrue(x in panel,x)
  self.assertFalse('player.stop(' in panel)
if __name__=='__main__':unittest.main()
