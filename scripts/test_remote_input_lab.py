from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class RemoteLab(unittest.TestCase):
    def test_real_down_up_repeat_and_device_event_age(self):
        s=(P/"Pages.kt").read_text().split("fun KeyTestPage",1)[1].split("private fun isHayalOsDefaultHome",1)[0]
        for term in ("KeyInputLabPolicy","n.downTime","n.eventTime","n.repeatCount","android.os.SystemClock.uptimeMillis()","KeyEventType.KeyUp","readConnectedInputDevices()","keyDiagnosticsJoystickHandler"):
            self.assertIn(term,s)
        self.assertIn("false",s)
    def test_axis_probe_scoped_to_active_page(self):
        s=(P/"MainActivity.kt").read_text()
        self.assertIn("keyDiagnosticsJoystickHandler",s)
        d=s.split("override fun dispatchGenericMotionEvent",1)[1].split("private val homeSignal",1)[0]
        self.assertIn("if(keyDiagnosticsActive)",d)
        self.assertIn("super.dispatchGenericMotionEvent(event)",d)
        page=(P/"Pages.kt").read_text()
        self.assertIn("AXIS_HAT_X",page);self.assertIn("AXIS_LTRIGGER",page)
        self.assertIn("keyDiagnosticsJoystickHandler=null",page)
if __name__=="__main__": unittest.main()
