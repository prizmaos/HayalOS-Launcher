import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class EpgOffsetContract(unittest.TestCase):
 def test_raw_archive_stays_separate(self):
  iptv=(ROOT/'Iptv.kt').read_text();policy=(ROOT/'HayTvEpgOffsetPolicy.kt').read_text()
  self.assertIn('val providerStartMillis: Long = startMillis',iptv)
  self.assertIn('val providerEndMillis: Long = endMillis',iptv)
  self.assertIn('program.providerStartMillis / 1000',iptv)
  self.assertIn('program.providerEndMillis / 1000',iptv)
  self.assertIn('program.copy(startMillis = correctedStart, endMillis = correctedEnd)',policy)
 def test_actual_guide_and_owner_controls(self):
  player=(ROOT/'HayTvPlayer.kt').read_text()
  self.assertIn('HayTvEpgOffsetPolicy.adjust(it, offset)',player)
  self.assertIn('favoriteProfile == HayalProfile.MAIN',player)
  self.assertIn('hayplayer-epg-time-correction',player)
  self.assertIn('Arşiv adreslerinde sağlayıcının özgün zamanı korunur',player)
if __name__=='__main__':unittest.main()
