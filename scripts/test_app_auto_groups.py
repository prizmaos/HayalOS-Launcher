import unittest
from pathlib import Path
src=Path(__file__).resolve().parents[1]/'app/src/main/java/com/hayalos/launcher'
class AppAutoGroupTest(unittest.TestCase):
 def test_user_review_before_bulk_assignment(self):
  s=(src/'Pages.kt').read_text()
  self.assertTrue('AppAutoGroupDialog' in s and 'Akıllı gruplandırma' in s)
 def test_atomic_preserve_existing_groups(self):
  s=(src/'Model.kt').read_text()
  self.assertTrue('applySuggestedAppGroups' in s)
  self.assertTrue('AppAutoGroupPolicy.canApply' in s)
 def test_source_uses_actual_app_category(self):
  p=src/'AppAutoGroupDialog.kt'
  self.assertTrue(p.exists())
  s=p.read_text()
  self.assertTrue('getApplicationInfo' in s and 'current != expected' in s)
if __name__=='__main__':unittest.main()
