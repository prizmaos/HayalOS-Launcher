import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ThemeContrastLab(unittest.TestCase):
    def test_actual_element_editor_contrast(self):
        page=(ROOT/"ThemeElementAppearance.kt").read_text()
        self.assertIn("ThemeContrastPolicy.evaluate",page)
        self.assertIn("Kontrast örneği",page)
        self.assertIn("update(appearance.copy(foreground = contrast.recommendedForeground))",page)
        self.assertIn("fotoğraf",page)
if __name__=="__main__":unittest.main()
