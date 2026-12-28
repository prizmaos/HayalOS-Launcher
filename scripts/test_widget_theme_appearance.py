from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class WidgetThemeAppearance(unittest.TestCase):
 def test_clock_editors_and_renderers_use_same_explicit_theme(self):
  s=(R/"StudioHome.kt").read_text()
  w=(R/"Widgets.kt").read_text()
  h=(R/"TvHome.kt").read_text()
  self.assertIn("ClockAppearancePrefs.appearance(context, theme.id)",s)
  self.assertIn("ClockAppearancePrefs.appearance(context, themeId)",s)
  self.assertIn("ClockAppearancePrefs.set(context, theme.id,",s)
  self.assertIn("ClockAppearancePrefs.set(context, themeId,",s)
  self.assertIn("ClockAppearancePrefs.appearance(context, LocalTheme.current.id)",w)
  self.assertIn("ClockAppearancePrefs.appearance(LocalContext.current, LocalTheme.current.id)",w)
  self.assertIn("ClockAppearancePrefs.appearance(context, LocalTheme.current.id)",h)
  self.assertNotIn("ClockAppearancePrefs.style.intValue",s+w+h)
 def test_weather_explicit_theme_can_opt_in_while_reference_defaults_stay_off(self):
  h=(R/"TvHome.kt").read_text()
  self.assertIn("WeatherAppearancePrefs.appearance(LocalContext.current, theme)",h)
  self.assertIn("WeatherAppearancePrefs.set(context, theme,",h)
  self.assertIn("WeatherAtmosphereOverlay(currentWeather?.code",h)
  self.assertNotIn("if (!theme.isArtReferenceTheme() && !theme.isSignatureTheme()) WeatherAtmosphereOverlay",h)
  self.assertTrue((R/"WidgetThemeAppearancePrefs.kt").is_file())
  s=(R/"WidgetThemeAppearancePrefs.kt").read_text()
  self.assertIn("!theme.isArtReferenceTheme() && !theme.isSignatureTheme()",s)
  self.assertIn("legacyVisible",s)
 def test_pref_edits_are_scoped_and_reset_does_not_clear_other_themes(self):
  self.assertTrue((R/"WidgetThemeAppearancePrefs.kt").is_file())
  s=(R/"WidgetThemeAppearancePrefs.kt").read_text()
  self.assertIn("WidgetThemeAppearancePolicy.key(themeId",s)
  self.assertIn("ThemeAppearanceScope.currentId() == themeId",s)
  self.assertIn("AdvancedPrefs.get(context).profile == HayalProfile.MAIN",s)
  self.assertIn("registerOnSharedPreferenceChangeListener",s)
  self.assertIn("unregisterOnSharedPreferenceChangeListener",s)
  self.assertIn("fun resetTheme",s)
if __name__=="__main__":unittest.main()
