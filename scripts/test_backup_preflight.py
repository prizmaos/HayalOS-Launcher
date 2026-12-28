import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
B=(ROOT/"Backup.kt").read_text()
P=(ROOT/"Pages.kt").read_text()
class BackupPreflight(unittest.TestCase):
    def test_read_only_inspection(self):
        self.assertIn("fun inspect(source:String)", B)
        section=B.split("fun inspect(source:String)",1)[1].split("fun restoreLegacy",1)[0]
        for needle in ("MessageDigest","getJSONObject","isSensitiveKey"):
            self.assertIn(needle,section)
        self.assertNotIn("getSharedPreferences",section)
    def test_restore_guard_and_legacy_no_clear(self):
        self.assertIn("HayalProfile.MAIN",B)
        self.assertIn("HayalBackup.restoreLegacy",P)
        body=P.split("fun restoreBackupJson",1)[1].split("private fun restoreBackupWithSafety",1)[0]
        self.assertNotIn(".edit().clear()",body)
    def test_verify_only_ui(self):
        for needle in ("backupVerifyOnly","HayalBackup.inspect(backupJsonText)","Yedek dosyasını doğrula","!backupVerifyOnly"):
            self.assertIn(needle,P)
    def test_optional_restore_scope(self):
        self.assertIn("fun selectOptionalSections(",B)
        self.assertIn("selectedOptionalSections",P)
        self.assertIn("HayalBackup.selectOptionalSections",P)
if __name__=="__main__": unittest.main()
