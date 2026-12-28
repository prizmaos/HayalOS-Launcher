from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class EdlImport(unittest.TestCase):
 def test_native_dialog_uses_reviewed_local_document_and_fresh_scope(self):
  s=(R/"HayTvSceneBookmarkDialog.kt").read_text()
  self.assertIn("HayTvSceneEdlImport",s)
  s=(R/"HayTvSceneEdlImport.kt").read_text()
  for v in ("ActivityResultContracts.OpenDocument","contentResolver.openInputStream","MAX_BYTES","rememberUpdatedState","HayTvSceneEdlPolicy.review","HayTvSceneBookmarkStore.addBatch","İçe aktarmayı onayla"):
   self.assertIn(v,s)
  for v in ("seekTo(","HttpURLConnection","https://"):
   self.assertNotIn(v,s)
 def test_batch_preserves_other_marks_and_rechecks_expected(self):
  s=(R/"HayTvSceneBookmarks.kt").read_text()
  self.assertIn("fun addBatch",s)
  part=s.split("fun addBatch",1)[1].split("fun remove",1)[0]
  for v in ("expected","canJump","canAdd","write(c,next)","read(c)==next"):
   self.assertIn(v,part)
if __name__=="__main__":unittest.main()
