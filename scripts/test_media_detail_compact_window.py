import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class CompactDetail(unittest.TestCase):
 def test_compact_mode_connected_to_dialog_and_profile(self):
  s=(ROOT/'HayalMediaDetailDialog.kt').read_text()
  for x in ['MediaDetailWindowPolicy.layout','MediaDetailWindowPolicy.key','detail_window_mode','fillMaxWidth(windowLayout.widthFraction)','fillMaxHeight(windowLayout.heightFraction)','openingProfile','windowLayout.compact']:
   self.assertTrue(x in s,x)
if __name__=='__main__':unittest.main()
