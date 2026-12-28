import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class CaptureIndicator(unittest.TestCase):
    def test_real_foreground_state_and_stop_control(self):
        m=(ROOT/"MainActivity.kt").read_text()
        s=(ROOT/"HayCastCaptureService.kt").read_text()
        panel=(ROOT/"PhoneEditCenter.kt").read_text()
        self.assertIn("HayCastCaptureIndicator(",m)
        self.assertIn("activeRecording=true",s)
        self.assertIn("activeRecording=false",s)
        self.assertIn("Boolean = activeRecording",s)
        self.assertIn("HayCastCaptureService.isRecording(context)",panel)
        p=(ROOT/"HayCastCaptureIndicator.kt").read_text()
        for x in ["HayCastCaptureService.isRecording","HayCastWebRtcCaptureService.isStreaming","HayCastCaptureService.stop","HayCastWebRtcCaptureService.stop"]:
            self.assertIn(x,p)
if __name__=="__main__":unittest.main()
