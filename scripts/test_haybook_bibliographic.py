from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class BibliographicContract(unittest.TestCase):
 def test_editor_and_actual_search(self):
  p=(R/"HayBookPage.kt").read_text()
  for v in ("HayBookBibliographicStore.read","HayBookBibliographicEditor"):
   self.assertIn(v,p)
  self.assertIn("HayBookBibliographicStore.save",(R/"HayBookBibliographicEditor.kt").read_text())
  self.assertIn("ISBN / yayınevi / seri",(R/"HayBookBibliographicEditor.kt").read_text())
  self.assertIn("entry.bibliographic.searchFields()", (R/"HayBookSmartCollections.kt").read_text())
 def test_local_owner_and_stale_guard(self):
  p=(R/"HayBookBibliographicStore.kt").read_text()
  for v in ("HayalProfile.MAIN","current!=expected","read(c,expected)!=before",".commit()"):
   self.assertIn(v,p)
if __name__=="__main__":unittest.main()
