import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class InvitationRenewal(unittest.TestCase):
    def test_real_renewal_does_not_restart_server(self):
        s=(ROOT/"HayTvPhoneRemote.kt").read_text()
        panel=(ROOT/"PhoneEditCenter.kt").read_text()
        self.assertIn("fun renewLocalInvitation",s)
        body=s.split("fun renewLocalInvitation",1)[1].split("fun ",1)[0]
        self.assertNotIn("stop()",body)
        self.assertNotIn("deviceSessions.clear()",body)
        self.assertIn("!it.isRelay&&!it.approved",body)
        self.assertIn("HayTvPhoneRemote.renewLocalInvitation(context)",panel)
        self.assertIn("currentPairingRemainingSeconds()",panel)
        self.assertIn("pairLocalDevice(session,token,qr",s)
if __name__=="__main__":unittest.main()
