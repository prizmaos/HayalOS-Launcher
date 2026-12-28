from pathlib import Path
import unittest

R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"

class NotificationThemeSizeContract(unittest.TestCase):
    def test_real_overlay_reads_theme_width_and_settings_share_key(self):
        ui=(R/"NotificationUi.kt").read_text()
        settings=(R/"Pages.kt").read_text()
        self.assertIn("NotificationThemeSizePolicy.key(theme.id)",ui)
        self.assertIn(".widthIn(max = cardWidth.dp)",ui)
        self.assertIn("NotificationThemeSizePolicy.key(activeTheme.id)",settings)
        self.assertIn('SRow("Bildirim kartı boyutu"',settings)
        self.assertIn("NotificationThemeSizePolicy.next(notificationCardWidth)",settings)
        self.assertIn('if(AdvancedPrefs.get(ctx).profile==HayalProfile.MAIN)',settings)
    def test_setting_depends_on_heads_up_master(self):
        self.assertIn('"Bildirim kartı boyutu"',(R/"SettingsDependencyPolicy.kt").read_text())
    def test_system_capture_and_listener_not_modified(self):
        self.assertNotIn("NotificationThemeSizePolicy",(R/"HayCastCaptureIndicator.kt").read_text())
        self.assertNotIn("NotificationThemeSizePolicy",(R/"service/HayalNotificationListener.kt").read_text())

if __name__=="__main__":
    unittest.main()
