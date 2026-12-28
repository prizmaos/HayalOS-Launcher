import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class HomeMediaStatus(unittest.TestCase):
 def test_real_profile_lists_and_progress_in_opt_in_shelf(self):
  home=(ROOT/'TvHome.kt').read_text()
  settings=(ROOT/'TopIconAppearance.kt').read_text()
  for x in ['shelfAppearance.showMediaStatus','MediaShelfStatusPolicy.label','HayTvWatchHistory.read(shelfContext','MediaDetailListPolicy.key','home_media_status_badge','locked_channels']:
   self.assertTrue(x in home,x)
  for x in ['val showMediaStatus: Boolean = false','_showMediaStatus','Kart izleme rozetleri','a.copy(showMediaStatus = !a.showMediaStatus)']:
   self.assertTrue(x in settings,x)
if __name__=='__main__':unittest.main()
