import pathlib, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class AnnotationExportContract(unittest.TestCase):
 def test_user_selected_document_and_immutable_in_book_snapshot(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('ActivityResultContracts.CreateDocument("application/json")',s)
  self.assertIn('ActivityResultContracts.CreateDocument("text/markdown")',s)
  self.assertIn('pendingAnnotationExport=null',s)
  self.assertIn('currentBookLocationReady()&&!busy',s)
  self.assertIn('HayBookAnnotationExportSnapshot(book.title,book.author,book.format,audio,total,marks.toList(),notes.toList())',s)
  self.assertIn('ctx.contentResolver.openOutputStream(uri,"w")',s)
 def test_sanitized_payload_and_explicit_review(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('Sadece bu kitabın kişisel notları ve yer işaretleri',s)
  self.assertIn('HayBookAnnotationExport.encode(snapshot,format)',s)
  self.assertIn('Notları JSON kaydet',s)
  self.assertIn('Notları Markdown kaydet',s)
if __name__=='__main__':unittest.main()
