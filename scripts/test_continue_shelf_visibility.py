import pathlib
import unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class ContinueShelfVisibilityContract(unittest.TestCase):
    def test_history_filter_applies_to_real_card_and_long_press_uses_contextual_menu(self):
        home=(ROOT/'TvHome.kt').read_text()
        self.assertTrue('visibleContinueItems.getOrNull(cellIndex)' in home)
        self.assertTrue('continueMenuEntry = item' in home)
        self.assertTrue('Devam et rafından gizle' in home)
        self.assertTrue('Gizlenenleri geri getir' in home)
        self.assertTrue('ContinueShelfVisibilityStore' in home)
if __name__=='__main__': unittest.main()
