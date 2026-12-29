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
  policy=(src/'ThemeAppearancePresetPolicy.kt').read_text()
  change=(src/'ThemeAppearanceChangePolicy.kt').read_text()
  self.assertIn('ThemeAppearancePresetPolicy.extract(',text)
  self.assertIn('if (!validValue(relative, raw)) continue',policy)
  self.assertIn('return property in colors || ranges[property]?.let { value in 0..it } == true',policy)
  self.assertIn('ThemeAppearanceChangePolicy.review(themeId,context.getSharedPreferences(FILE,Context.MODE_PRIVATE).all,values)',text)
  self.assertIn('!ThemeAppearancePresetPolicy.validValues(values)',change)
  self.assertIn('ThemeAppearancePresetPolicy.validValue(field.key,field.target)',change)
  self.assertIn('ThemeAppearanceChangePolicy.selected(review,prefs.all,components)?:return false',text)
  self.assertIn('val prefix="$themeId::"',text)
  self.assertIn('editor.putInt(prefix+field.key,field.target)',text)
  self.assertIn('editor.putBoolean(prefix+field.key+"_explicit",true)',text)
  apply=text.split('internal fun applyReviewedPreset(',1)[1].split('internal fun presetUndo(',1)[0]
  self.assertNotIn('UnifiedHomeSections',apply)
  self.assertNotIn('layout_v2',apply)
if __name__=='__main__': unittest.main()
