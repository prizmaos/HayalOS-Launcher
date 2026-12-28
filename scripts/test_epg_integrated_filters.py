from pathlib import Path
import unittest
base=Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
s=(base/'HayTvPlayer.kt').read_text(); policy=(base/'HayTvGuidePolicy.kt').read_text()
class EpgIntegratedContract(unittest.TestCase):
 def test_genre_facets_and_real_filter(self):
  self.assertIn('var guideGenre by mutableStateOf("")',s)
  self.assertIn('HayTvGuideGenreBar(guideGenre, guide.singleGenres',s)
  self.assertIn('HayTvGuideGenreBar(guideGenre, guide.fullGenres',s)
  self.assertEqual(s.count('HayTvGuidePolicy.matchesGenre(it.category, guideGenre)'),2)
  self.assertIn('distinctBy { Triple(it.channelId, it.startMillis, it.endMillis) }',s)
  self.assertIn('fun genres(',policy)
 def test_profile_and_day_reset(self):
  self.assertIn('guideSearch = ""; fullGuideSearch = ""; guideGenre = ""',s)
  self.assertIn('guideDayOffset, todayKey',s)
  self.assertIn('HayTvGuidePolicy.dayKey(',s)
  self.assertIn('lockedChannelKeys, guideGenre',s)
  self.assertIn('!hayIsRadioEntry(it) && (it.sourceId + "|" + it.id) !in lockedChannelKeys',s)
 def test_full_guide_has_real_retry_and_boundaries(self):
  body=s.split('if (fullGuideDialog) HayTvAlertDialog(',1)[1].split('if (playbackStatsDialog)',1)[0]
  self.assertTrue('enabled = guideDayOffset > -7' in body)
  self.assertTrue('enabled = guideDayOffset < 7' in body)
  self.assertTrue('if (epgLoading)' in body)
  self.assertTrue('epgError' in body)
  self.assertTrue('epgRefreshSignal += 1' in body)
if __name__=='__main__': unittest.main()
