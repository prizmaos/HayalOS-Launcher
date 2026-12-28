from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class FrameLab(unittest.TestCase):
 def test_uses_real_window_metrics_and_cleanup(self):
  self.assertIn("HayalFrameLabPanel",(R/"Perf.kt").read_text())
  s=(R/"HayalFrameLabPanel.kt").read_text()
  for token in ("FrameMetrics.TOTAL_DURATION","FrameMetrics.FIRST_DRAW_FRAME","addOnFrameMetricsAvailableListener","removeOnFrameMetricsAvailableListener","quitSafely","Lifecycle.Event.ON_STOP","delay(10000","HayalFrameMetricPolicy.Collector"):
   self.assertIn(token,s)
if __name__=="__main__":unittest.main()
