from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class EpubMetadata(unittest.TestCase):
 def test_read_only_local_and_review(self):
  s=(R/"HayBookLibrary.kt").read_text()
  for v in ("fun inspectEpubBibliographic","HayBookEpubBibliographic.parse","zipRead(z,opf,2_000_000)","HayBookBibliographicStore.allowed(c)"):
   self.assertIn(v,s)
  s=(R/"HayBookBibliographicEditor.kt").read_text()
  for v in ("EPUB içindeki bilgileri incele","HayBookLibrary.inspectEpubBibliographic","Boş alanlara uygula","HayBookEpubBibliographic.fillEmpty"):
   self.assertIn(v,s)
if __name__=="__main__":unittest.main()
