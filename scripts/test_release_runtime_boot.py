import unittest
from unittest.mock import patch
from xml.etree import ElementTree as ET
import subprocess
import verify_release_runtime as runtime

def window(text, package="android"):
    root = ET.Element("hierarchy")
    ET.SubElement(root,"node",{"text":text,"package":package})
    return root

def adb_result(args, **kwargs):
    response = {
        ("shell","getprop","sys.boot_completed"): "1",
        ("shell","getprop","init.svc.bootanim"): "stopped",
        ("shell","pm","path","android"): "package:/system/framework/framework-res.apk",
        ("shell","service","check","activity"): "Service activity: found",
    }.get(tuple(args),"")
    return subprocess.CompletedProcess(args,0,response,"")

class BootReadiness(unittest.TestCase):
    def test_system_modal_is_not_ready(self):
        self.assertFalse(runtime.boot_ui_ready(window("Process system isn't responding")))
        self.assertFalse(runtime.boot_ui_ready(window("Pixel Launcher isn't responding")))
        self.assertFalse(runtime.boot_ui_ready(window("Sistem yanıt vermiyor")))
        self.assertFalse(runtime.boot_ui_ready(None))
        self.assertTrue(runtime.boot_ui_ready(window("Home","com.android.launcher3")))

    def test_wait_for_multiple_clean_samples_after_boot(self):
        clock=[0.0]
        observed=[]
        def tree():
            observed.append(clock[0])
            return window("Process system isn't responding") if len(observed)==1 else window("Home","com.android.launcher3")
        with patch.object(runtime,"adb",side_effect=adb_result),patch.object(runtime.ui,"tree",side_effect=tree),patch.object(runtime.time,"monotonic",side_effect=lambda:clock[0]),patch.object(runtime.time,"sleep",side_effect=lambda t:clock.__setitem__(0,clock[0]+t)):
            runtime.wait_for_boot(timeout_sec=30)
        self.assertGreaterEqual(len(observed),3)
        self.assertGreaterEqual(observed[-1]-observed[1],10)

    def test_persistent_system_modal_never_accepts(self):
        clock=[0.0]
        with patch.object(runtime,"adb",side_effect=adb_result),patch.object(runtime.ui,"tree",return_value=window("Process system isn't responding")),patch.object(runtime.time,"monotonic",side_effect=lambda:clock[0]),patch.object(runtime.time,"sleep",side_effect=lambda t:clock.__setitem__(0,clock[0]+t)):
            with self.assertRaises(RuntimeError):
                runtime.wait_for_boot(timeout_sec=20)

if __name__=="__main__":
    unittest.main()
