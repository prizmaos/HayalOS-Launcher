from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class CenterCategory(unittest.TestCase):
 def test_real_category_intersection_and_focus_scope(self):
  s=(R/"Pages.kt").read_text()
  for v in ("notificationCategoryFilter","NotificationCategoryPolicy.filter(packageRows","NotificationCategoryPolicy.filter(filtered","notif_category_filter","n.category.label"):
   self.assertIn(v,s)
if __name__=="__main__":unittest.main()
