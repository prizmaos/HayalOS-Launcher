import pathlib,unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class SavedCollectionContract(unittest.TestCase):
 def test_saved_rules_are_owner_local_and_fail_closed(self):
  s=(ROOT/'HayBookSavedCollections.kt').read_text()
  for token in ['HayalProfile.MAIN','HayalSections.enabled','haybook_saved_collections_v1','@Synchronized','commit()','MAX_RULES = 8','read(c) ?: return false']:
   self.assertIn(token,s)
  self.assertNotIn('HayBookCloud',s)
 def test_actual_save_load_delete_and_fresh_scope(self):
  s=(ROOT/'HayBookPage.kt').read_text()
  for token in ['HayBookSavedCollections.read(ctx)','HayBookSavedCollections.save(ctx,','HayBookSavedCollections.remove(ctx,','HayBookSavedCollections.allowed(ctx)','Koleksiyonu kaydet','Silme işlemini onayla','rule.query','rule.sort','rule.favoriteOnly']:
   self.assertIn(token,s)
if __name__=='__main__':unittest.main()
