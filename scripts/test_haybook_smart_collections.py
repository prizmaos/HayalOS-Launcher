import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class SmartCollectionsContract(unittest.TestCase):
 def test_real_local_smart_filter_and_navigation(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  for token in ['dialog="Akıllı koleksiyon"','HayBookSmartCollections.filter(', 'HayBookLibrary.openCount(ctx,record.id)', 'HayBookLibrary.position(ctx,record.id)', 'HayBookLibrary.tags(ctx,record)', 'selectBook(record.id);dialog=""','haybook-smart-collections']:
   self.assertIn(token,s)
 def test_policy_no_network_and_intersection(self):
  s=(ROOT/'HayBookSmartCollections.kt').read_text()
  for token in ['format == null ||','status == Status.ALL ||','genre == null ||','favoriteOnly','language == null ||','distinctBy']:
   self.assertIn(token,s)
  self.assertNotIn('http',s.lower())
 def test_metadata_age_search_sort_and_page_reset(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  for token in ['var age by remember','var smartQuery by remember','var sort by remember','HayBookSmartCollections.Sort','HayBookLibrary.tags(ctx,record)', 'resultPage by remember(format,status,genre,language,favoriteOnly,age,smartQuery,sort,label,studyProfile)', 'age=null;smartQuery="";label=null;sort=HayBookSmartCollections.Sort.TITLE;facet=""', 'HayBookSmartCollections.filter(entries,format,status,genre,language,favoriteOnly,age,smartQuery,sort,label.takeIf{ownerCollections})', 'HayBookBookmarkTimeline.slice(matching,resultPage)']:
   self.assertIn(token,s)
 def test_unchanged_reader_position_does_not_write_or_schedule(self):
  s=(ROOT/'HayBookLibrary.kt').read_text()
  fn=s.split('fun savePosition(',1)[1].split('fun noteOpened(',1)[0]
  self.assertIn('if(position(c,id)==p&&last(c)==id)return',fn)
  self.assertLess(fn.index('return'),fn.index('scheduleDebouncedSync'))
if __name__=='__main__':unittest.main()
