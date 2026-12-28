import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class HayCastPhotoRoom(unittest.TestCase):
    def test_actual_transfer_panel_and_local_slideshow(self):
        panel=(ROOT/"PhoneEditCenter.kt").read_text()
        p=ROOT/"HayCastPhotoRoom.kt"
        self.assertTrue(p.exists())
        self.assertIn("HayCastPhotoRoomDialog",panel)
        s=p.read_text()
        for token in ["HayCastPhotoPolicy.toggle","HayCastPhotoPolicy.move","HayTvPhoneRemote.transferDetails","AsyncImage","delay(","HayalProfile.MAIN"]:
            self.assertIn(token,s)
        self.assertNotIn("ACTION_VIEW",s)
if __name__=="__main__":unittest.main()
