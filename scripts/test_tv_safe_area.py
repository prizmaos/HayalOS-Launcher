from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class TvSafeArea(unittest.TestCase):
    def test_native_preview_and_explicit_persistence(self):
        s=(P/"DisplaySafeArea.kt").read_text()
        for name in ("Canvas","drawRect","DisplaySafeAreaPolicy","maxOf","HayalProfile.MAIN","commit()","Onayla ve kaydet"):
            self.assertIn(name,s)
        self.assertIn("Taslağı sıfırla",s)
    def test_actual_page_padding_and_fullscreen_exempt(self):
        s=(P/"MainActivity.kt").read_text()
        self.assertIn('DisplaySafeAreaPrefs.read(ctx,displayScale.scaleClass)',s)
        self.assertIn("DisplaySafeAreaPolicy.appliesTo(page",s)
        self.assertIn("maxWidth*safeArea.horizontal/100f",s)
        self.assertIn('"safe_area" ->',s)
        self.assertIn('ui.go("safe_area")',(P/"Pages.kt").read_text())
if __name__=="__main__":unittest.main()
