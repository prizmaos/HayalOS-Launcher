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
  studio=(ROOT/'HayBookNoteStudio.kt').read_text()
  policy=(ROOT/'HayBookNoteStudioPolicy.kt').read_text()
  self.assertIn('bookId=notesRecord.id,profile=studyProfile.name,notes=notes',s)
  self.assertIn('chosen==notesRecord.id&&AdvancedPrefs.get(ctx).profile==studyProfile&&notes.getOrNull(index)==n',s)
  self.assertIn('||notes!=snapshot)false',s)
  self.assertIn('HayBookCollectionIndex.filterNotes(notes,query,checkCancelled)',policy)
  self.assertIn('page==null||(page in 0 until total&&entry.value.page==page)',policy)
  self.assertIn('remember(bookId,profile,query,order,selectedPage)',studio)
  self.assertIn('HayBookNoteStudioPolicy.project(snapshot,query,order,selectedPage,total){job.ensureActive()}',studio)
  self.assertIn('HayBookBookmarkTimeline.slice(matching,resultPage)',studio)
  self.assertIn('Notlarda ara',studio)
  self.assertIn('if(valid)BookKey("Sayfaya git"',studio)
  self.assertIn('contentId="note_open_$index"',studio)
if __name__=='__main__':unittest.main()
