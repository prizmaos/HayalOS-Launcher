import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class ReaderCursor(unittest.TestCase):
 def test_mode_drives_visual_range_not_persisted_position(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  for x in ['HayBookCursorPolicy.range','HayBookCursorPolicy.key','cursorMode','readingCursor(page)','readingCursor(page+1)','HayBookCursorPolicy.validEngineRange','Takip:']:
   self.assertTrue(x in s,x)
if __name__=='__main__':unittest.main()
