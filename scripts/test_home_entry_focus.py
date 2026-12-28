import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class HomeEntryFocus(unittest.TestCase):
    def test_real_entry_focus_integration(self):
        m=(ROOT/"MainActivity.kt").read_text()
        p=(ROOT/"Pages.kt").read_text()
        u=(ROOT/"Ui.kt").read_text()
        self.assertIn('HayalHomeEntryFocus.restore(ctx,entryEpoch)',m)
        self.assertIn('HayalFocusHub.userNavigationEpoch()==entryEpoch',m)
        self.assertIn('SRow("Ana ekran başlangıç odağı"',p)
        self.assertIn("HayalHomeEntryFocus.rememberHomeFocus",u)
if __name__=="__main__":unittest.main()
