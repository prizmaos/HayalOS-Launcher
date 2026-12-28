from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class Editions(unittest.TestCase):
 def test_book_details_expose_owner_review(self):
  s=(R/"HayBookPage.kt").read_text()
  self.assertIn("HayBookEditionEditor",s)
  self.assertIn('dialog="";selectBook(version.id)',s)
  s=(R/"HayBookEditionEditor.kt").read_text()
  for token in ("HayBookEditionStore.allowed", "Sürümleri ilişkilendir", "İlişkiyi kaldır", "Onayla", "HayBookEditionStore.update", "HayBookEditionStore.unlink", "HayBookEditionStore.openable", "Dosyalar ve okuma konumları"):
   self.assertIn(token,s)
 def test_transaction_revalidates_and_never_rewrites_books(self):
  s=(R/"HayBookEditionStore.kt").read_text()
  for token in ("recordsForAudit", "HayBookEditionPolicy.replace", "edit().putString", "commit()", "read(c)==next", "allowed(c)", "File(", "expected"):
   self.assertIn(token,s)
  for token in ("writeRecordChange","delete(","HayBookLibrary.position","HayBookLibrary.notes"):
   self.assertNotIn(token,s)
 def test_policy_has_bounds_and_distinct_formats(self):
  s=(R/"HayBookEditionPolicy.kt").read_text()
  for token in ("MAX_GROUPS=64","MAX_MEMBERS=8","distinct()","format","groupId","replace","unlink"):
   self.assertIn(token,s)
if __name__=="__main__":unittest.main()
