from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class StartupHistory(unittest.TestCase):
 def test_actual_first_draw_capture_and_opt_in(self):
  s=(R/"MainActivity.kt").read_text()
  for token in ("HayalStartupHistory.begin","startupDrawCapture?.attach","startupDrawCapture?.close"):
   self.assertIn(token,s)
  s=(R/"HayalStartupHistory.kt").read_text()
  for token in ("OnDrawListener","addOnDrawListener","removeOnDrawListener","SystemClock.elapsedRealtime()","enabled(c)","profile==HayalProfile.MAIN"):
   self.assertIn(token,s)
  self.assertIn("HayalStartupHistoryPanel",(R/"Perf.kt").read_text())
if __name__=="__main__":unittest.main()
