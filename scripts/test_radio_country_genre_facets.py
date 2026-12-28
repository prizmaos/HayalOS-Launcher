import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class RadioFacets(unittest.TestCase):
 def test_actual_current_catalog_radio_filters(self):
  s=(ROOT/'HayTvPlayer.kt').read_text();p=(ROOT/'HayTvRadioFacetPanel.kt').read_text() if (ROOT/'HayTvRadioFacetPanel.kt').exists() else ''
  for x in ['HayTvRadioFacetPanel','radioFacetChannels','HayTvRadioFacetPolicy.matches','radioCountryFilter','radioGenreFilter','val filtered = radioFacetChannels.filter']:
   self.assertTrue(x in s,x)
  for x in ['Ülke','Tür / etiket','LazyRow','Bilinmiyor']:
   self.assertTrue(x in p,x)
  self.assertFalse('loadHayTvEntries(' in p)
if __name__=='__main__':unittest.main()
