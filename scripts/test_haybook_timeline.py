import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class BookmarkTimelineContract(unittest.TestCase):
 def test_book_scoped_mutations_and_navigation(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('fun currentBookLocationReady()=book!=null&&loadedId==chosen',s)
  self.assertIn('fun openSavedLocation(',s)
  self.assertIn('if(showLibrary)selectBook(chosen)',s)
  self.assertIn('if(!currentBookLocationReady())return',s)
  self.assertIn('rememberSaveable(chosen){mutableStateOf("")}',s)
 def test_real_bookmark_cards_and_paging(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('HayBookBookmarkTimeline.ordered(marks,audio,total)',s)
  self.assertIn('HayBookBookmarkTimeline.slice(ordered,bookmarkPage)',s)
  self.assertIn('HayBookBookmarkTimeline.preview(',s)
  self.assertIn('haybook-bookmark-timeline',s)
  self.assertIn('Yer işareti bu baskıda geçersiz',s)
  self.assertIn('openSavedLocation(m)',s)
 def test_note_does_not_write_when_wrong_book_or_audio(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('currentBookLocationReady()&&!audio&&draft.isNotBlank()',s)
  self.assertIn('Sesli kitap için zaman konumunu Yer İşaretleri ile sakla',s)
  self.assertIn('openSavedLocation(HayBookPosition(n.page,n.offset))',s)
if __name__=='__main__':unittest.main()
