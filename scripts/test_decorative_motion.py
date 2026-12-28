import unittest
from pathlib import Path
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class DecorativeMotion(unittest.TestCase):
    def test_shared_switch_reaches_decorative_components(self):
        self.assertIn("LocalDecorativeMotionEnabled provides", (ROOT/"MainActivity.kt").read_text())
        self.assertIn("!LocalDecorativeMotionEnabled.current", (ROOT/"ThemeElementAppearance.kt").read_text())
        self.assertIn("if (!animate)", (ROOT/"Themes.kt").read_text().split("fun ThemeBackground(",1)[1].split("private fun ThemeBackgroundCanvas",1)[0])
        self.assertIn("!LocalDecorativeMotionEnabled.current", (ROOT/"Ui.kt").read_text())
    def test_alarm_and_weather_keep_static_values_without_infinite_pulse(self):
        home=(ROOT/"TvHome.kt").read_text()
        widgets=(ROOT/"Widgets.kt").read_text()
        prayers=(ROOT/"PrayerQuran.kt").read_text()
        self.assertIn("decorativeFloat(\"weather-atmosphere\"",home)
        self.assertIn("decorativeFloat(\"top-adhan-pulse\"",home)
        self.assertIn("decorativeFloat(\"profile-ring\"",home)
        self.assertIn("decorativeFloat(\"weather-motion\"",widgets)
        self.assertIn("active = warningMinute > 0",prayers)
        self.assertIn("active = minute > 0",prayers)
if __name__=="__main__": unittest.main()
