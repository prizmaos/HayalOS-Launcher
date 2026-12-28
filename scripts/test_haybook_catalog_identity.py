from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class CatalogIdentity(unittest.TestCase):
 def test_title_author_edit_uses_current_record(self):
  s=(R/"HayBookLibrary.kt").read_text()
  self.assertTrue("fun updateCatalogIdentity" in s)
  part=s.split("fun updateCatalogIdentity",1)[1].split("fun ",1)[0]
  for token in ("recordsForAudit","expected","File(expected.file).isFile","item.put","commit()","HayBookBibliographicStore.allowed"):
   self.assertIn(token,part)
  self.assertNotIn("writeRecordChange",part)
 def test_original_name_and_review_explicit(self):
  s=(R/"HayBookLibrary.kt").read_text()
  self.assertIn('origin=="Yerel dosya"',s)
  self.assertIn("HayBookCatalogIdentityPolicy.sourceName(name)",s)
  s=(R/"HayBookCatalogIdentityEditor.kt").read_text()
  for token in ("Dosya adından öneri","Tahmin","Kaydetmeyi onayla","HayBookLibrary.updateCatalogIdentity"):
   self.assertIn(token,s)
  self.assertIn("HayBookCatalogIdentityEditor", (R/"HayBookPage.kt").read_text())
if __name__=="__main__":unittest.main()
