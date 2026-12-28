import unittest
from pathlib import Path
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/hayalos/launcher'
class ThemeAppearancePresetsTest(unittest.TestCase):
 def test_gallery_has_saved_style_entry(self):
  text=(src/'HayalSetup.kt').read_text()
  self.assertIn('ThemeAppearancePresetPanel(ui)',text)
 def test_owner_and_exact_preview_are_required(self):
  p=src/'ThemeAppearancePresetStore.kt'
  self.assertTrue(p.exists())
  text=p.read_text()
  self.assertIn('AdvancedPrefs.get(context).profile == HayalProfile.MAIN',text)
  self.assertIn('if (current != expected)',text)
 def test_preferences_use_allowlisted_properties_and_preserve_layout(self):
  text=(src/'ThemeElementAppearance.kt').read_text()
  self.assertIn('fun presetValues(',text)
  self.assertIn('fun applyPresetValues(',text)
  self.assertIn('ThemeAppearancePresetPolicy.validValue',text)
if __name__=='__main__': unittest.main()
