import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class DetailAppearance(unittest.TestCase):
 def test_real_optional_actions_and_font_scale(self):
  s=(ROOT/'HayalMediaDetailDialog.kt').read_text()
  sub=(ROOT/'HayalMediaDetailSubDialogs.kt').read_text()
  for x in ['MediaDetailAppearancePolicy.key','detailAppearance.showFavorite','detailAppearance.showWatchlist','detailAppearance.showNavigation','detailAppearance.showSimilar','LocalDensity provides','detailAppearance.textScale','MediaDetailAppearanceDialog']:
   self.assertTrue(x in s,x)
  self.assertTrue('Görünüm ve eylemler' in sub)
  self.assertTrue('detail_close' in s)
if __name__=='__main__':unittest.main()
