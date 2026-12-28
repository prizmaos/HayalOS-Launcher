import pathlib,unittest
R=pathlib.Path(__file__).resolve().parents[1]
class PlayerSearchContract(unittest.TestCase):
 def test_actual_player_search_uses_only_current_category_and_metadata(self):
  s=(R/'app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
  view=s.split('val shownChannels =',1)[1].split('val selectedChannelPosition =',1)[0]
  self.assertIn('filteredChannels.filter',view)
  self.assertIn('HayTvSearchQuery',view)
  for key in ('it.cast','it.director','it.releaseYear','it.seasonNumber','it.episodeNumber'):
   self.assertIn(key,view)
  for key in ('streamUrl','sourceCommand','alternateUrls','catchupTemplate'):
   self.assertNotIn(key,view)
  modes=s.split('fun setMediaMode(',1)[1].split('LaunchedEffect(mediaMode, selectedRadioSource',1)[0]
  self.assertIn('if (mediaMode != mode) searchText = ""',modes)
  dialog=s.split('if (searchDialog) HayTvAlertDialog(',1)[1].split('if (epgDialog',1)[0]
  self.assertIn('Temizle',dialog)
  self.assertIn('shownChannels.size',dialog)
  self.assertIn('searchText = "" // Series title search',s)
  self.assertIn('searchText = ""; selectedSeries = null; channels = allEntries',s)
 def test_guide_and_favorites_search(self):
  s=(R/'app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt').read_text()
  self.assertIn('HayTvSearchQuery(guideSearch)',s)
  self.assertIn('HayTvSearchQuery(fullGuideSearch)',s)
  self.assertIn('HayTvSearchQuery(pickerSearch)',s)
  s=(R/'app/src/main/java/com/hayalos/launcher/HayTvGuideDialogs.kt').read_text()
  self.assertIn('HayTvSearchQuery(query)',s)
if __name__=='__main__':unittest.main()
