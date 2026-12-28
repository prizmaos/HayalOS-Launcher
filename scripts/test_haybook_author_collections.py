import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class AuthorCollectionsContract(unittest.TestCase):
 def test_real_local_author_collections_and_navigation(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('HayBookCollectionIndex.authors(books)',s)
  self.assertIn('HayBookCollectionIndex.filterAuthors(groups,authorQuery)',s)
  self.assertIn('dialog="Yazar koleksiyonları"',s)
  self.assertIn('selectBook(record.id);dialog=""',s)
  self.assertIn('haybook-author-collections',s)
 def test_scoped_note_filter_and_paging(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  self.assertIn('HayBookCollectionIndex.filterNotes(noteSnapshot,querySnapshot)',s)
  self.assertIn('HayBookBookmarkTimeline.slice(filteredNotes,notePage)',s)
  self.assertIn('Notlarda ara',s)
  self.assertIn('contentId="note_open_$index"',s)
if __name__=='__main__':unittest.main()
