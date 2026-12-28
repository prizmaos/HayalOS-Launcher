import pathlib, unittest
R=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class EpgStatusContract(unittest.TestCase):
 def test_both_guides_use_real_status_selection(self):
  s=(R/'HayTvPlayer.kt').read_text()
  self.assertIn('var guideStatusFilter by mutableStateOf(HayTvGuideStatus.ALL)',s)
  self.assertIn('HayTvGuideStatusBar(guideStatusFilter, "full")',s)
  self.assertIn('HayTvGuideStatusBar(guideStatusFilter, "single")',s)
  self.assertIn('guideStatusFilter = HayTvGuideStatus.ALL',s)
  body=s.split('private fun HayTvPlayerSession.rememberPlayerGuide',1)[1].split('private fun HayTvRadioStationStage',1)[0]
  self.assertEqual(body.count('HayTvGuidePolicy.matchesStatus('),2)
  self.assertEqual(body.count('guideStatusFilter, guideFilterNow'),2)
  self.assertIn('guideStatusFilter != HayTvGuideStatus.ALL',body)
  self.assertIn('guideFilterNow',body)
 def test_policy_is_actual_half_open_interval(self):
  s=(R/'HayTvGuidePolicy.kt').read_text()
  self.assertIn('end <= start',s)
  self.assertIn('start <= now && now < end',s)
  self.assertIn('start > now',s)
  self.assertIn('end <= now',s)
if __name__=='__main__':unittest.main()
