from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class QuietHours(unittest.TestCase):
 def test_real_overlay_schedule_and_settings(self):
  s=(R/"NotificationUi.kt").read_text()
  for v in ("NotificationQuietHoursStore.read","NotificationQuietHoursPolicy.active","!quietHoursActive","latestEventId()"):
   self.assertIn(v,s)
  p=(R/"Pages.kt").read_text()
  for v in ("Bildirim sessiz saatleri","NotificationQuietHoursDialog"):
   self.assertIn(v,p)
 def test_independent_capture_indicator(self):
  s=(R/"HayCastCaptureIndicator.kt").read_text()
  self.assertNotIn("NotificationQuietHours",s)
if __name__=="__main__":unittest.main()
