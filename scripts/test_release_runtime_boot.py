import unittest
from unittest.mock import patch
from xml.etree import ElementTree as ET
import subprocess
import tempfile
from pathlib import Path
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

class RuntimeFailureEvidence(unittest.TestCase):
    def test_original_stage_failure_survives_adb_timeout(self):
        def fake_adb(args, **kwargs):
            if args[:1] == ["logcat"] and "-d" in args:
                raise subprocess.TimeoutExpired(["adb", *args], 60, output=b"partial Android log")
            if args == ["shell","getprop","ro.build.version.sdk"]:
                return subprocess.CompletedProcess(args,0,"33","")
            if args == ["shell","getprop","ro.product.cpu.abi"]:
                return subprocess.CompletedProcess(args,0,"x86_64","")
            return subprocess.CompletedProcess(args,0,"","")
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            apk=root/"app.apk"
            apk.write_bytes(b"fixture")
            out=root/"out"
            with patch.object(runtime,"wait_for_boot"), patch.object(runtime,"adb",side_effect=fake_adb), patch.object(runtime.ui,"shell",side_effect=lambda *args,**kw: "1" if args[0]=="getprop" else ""), patch.object(runtime.ui,"launch"), patch.object(runtime.ui,"setup"), patch.object(runtime,"save_screenshot"), patch.object(runtime,"generate_test_media",return_value={"video":root/"video.mp4"}), patch.object(runtime.ui,"wait",side_effect=RuntimeError("HayBook opening failed")):
                result=runtime.main(["--suite","core","--apk",str(apk),"--output-dir",str(out)])
            self.assertEqual(result,1)
            self.assertIn("HayBook opening failed",(out/"failed-stages.txt").read_text())
            self.assertIn("Home + Setup",(out/"failed-stages.txt").read_text())
            self.assertIn("partial Android log",(out/"release-runtime-logcat.txt").read_text())
            self.assertFalse((out/"tested.sha256").exists())

    def test_missing_logcat_blocks_release_even_after_all_trailer_steps(self):
        def fake_adb(args, **kwargs):
            if args[:1] == ["logcat"] and "-d" in args:
                return subprocess.CompletedProcess(args,1,"","device offline")
            if args == ["shell","getprop","ro.build.version.sdk"]:
                return subprocess.CompletedProcess(args,0,"33","")
            if args == ["shell","getprop","ro.product.cpu.abi"]:
                return subprocess.CompletedProcess(args,0,"x86_64","")
            return subprocess.CompletedProcess(args,0,"","")
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            apk=root/"app.apk"
            apk.write_bytes(b"fixture")
            out=root/"out"
            with patch.object(runtime,"wait_for_boot"), patch.object(runtime,"adb",side_effect=fake_adb), patch.object(runtime.ui,"shell",side_effect=lambda *args,**kw: "1" if args[0]=="getprop" else ""), patch.object(runtime.ui,"launch"), patch.object(runtime.ui,"setup"), patch.object(runtime,"save_screenshot"), patch.object(runtime,"verify_trailer"):
                result=runtime.main(["--suite","trailers","--apk",str(apk),"--output-dir",str(out)])
            self.assertEqual(result,1)
            self.assertIn("device offline",(out/"failed-stages.txt").read_text())
            self.assertFalse((out/"tested.sha256").exists())

if __name__=="__main__":
    unittest.main()

