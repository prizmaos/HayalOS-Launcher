import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class AppLaunchRecovery(unittest.TestCase):
    def test_real_local_launch_path(self):
        m=(ROOT/"MainActivity.kt").read_text()
        for x in ["launchPkgResult(ctx,a.pkg)","AppLaunchRecoveryDialog(","open(failure.first)","advanced.canLaunch(a.pkg)","launchFailure != null"]:
            self.assertIn(x,m)
    def test_status_specific_not_exception_dump(self):
        m=(ROOT/"Model.kt").read_text()
        for x in ["fun launchPkgResult","AppLaunchOutcome.NO_ENTRY","AppLaunchOutcome.BLOCKED","AppLaunchOutcome.FAILED"]:
            self.assertIn(x,m)
if __name__=="__main__":unittest.main()
