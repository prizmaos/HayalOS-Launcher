import pathlib, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class MediaDetailShelfNavigation(unittest.TestCase):
 def test_navigation_uses_only_current_shelf_and_preserves_root_focus(self):
  dialog=(ROOT/'HayalMediaDetailDialog.kt').read_text()
  home=(ROOT/'TvHome.kt').read_text()
  self.assertIn('shelfEntries = filteredEntries',home)
  self.assertIn('MediaDetailShelfPolicy.neighbor',dialog)
  self.assertIn('mediaStack = listOf(target)',dialog)
  self.assertIn('HayalDialogFocusGuard(dialogId = rootDialogId',dialog)
  self.assertIn('detail_shelf_previous',dialog)
  self.assertIn('detail_shelf_next',dialog)
  self.assertIn('currentShelfEntries',dialog)
  self.assertIn('detailShelfEligible',dialog)
if __name__=='__main__':unittest.main()
