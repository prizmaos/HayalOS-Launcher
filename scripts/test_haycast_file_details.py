import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class HayCastFileDetails(unittest.TestCase):
    def test_real_review_and_current_file_resolution(self):
        p=(ROOT/"PhoneEditCenter.kt").read_text()
        store=(ROOT/"HayCastFileTransferStore.kt").read_text()
        self.assertIn("HayTvPhoneRemote.transferDetails",p)
        self.assertIn("Aktarımda SHA-256 doğrulandı",p)
        self.assertIn("HayPlayer içinde aç",p)
        self.assertIn("onOpenMedia(uri.toString())",p)
        self.assertIn("current.file.length()==details.bytes",p)
        self.assertIn('setProperty("verifiedSha256"',store)
        self.assertIn("fun details(fileName:String)",store)
if __name__=="__main__":unittest.main()
