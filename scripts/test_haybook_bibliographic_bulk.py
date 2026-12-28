from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class BibliographicBulk(unittest.TestCase):
 def test_explicit_review_and_current_selection(self):
  s=(R/"HayBookPage.kt").read_text()
  for v in ("HayBookBibliographicBulkEditor","selectedBooks","matching.filter"):
   self.assertIn(v,s)
  s=(R/"HayBookBibliographicBulkEditor.kt").read_text()
  for v in ("Önizle","Kaydetme işlemini onayla","HayBookBibliographicStore.applyBatch"):
   self.assertIn(v,s)
 def test_store_one_atomic_write(self):
  s=(R/"HayBookBibliographicStore.kt").read_text()
  for v in ("fun applyBatch","currentRecords","read(c,change.record)!=change.before","changes.forEach","edit.commit()"):
   self.assertIn(v,s)
if __name__=="__main__":unittest.main()
