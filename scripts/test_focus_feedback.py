import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class FocusFeedback(unittest.TestCase):
    def test_real_focus_handler_and_settings(self):
        ui=(ROOT/"Ui.kt").read_text()
        page=(ROOT/"Pages.kt").read_text()
        self.assertIn("HayalFocusFeedback.onFocusGained",ui)
        self.assertIn("newFocus && !actualFocus",ui)
        self.assertIn('SRow("Odak sesi"',page)
        self.assertIn('SRow("Odak titreşimi"',page)
if __name__=="__main__":unittest.main()
