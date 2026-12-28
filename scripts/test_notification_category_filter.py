from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class NotificationCategory(unittest.TestCase):
 def test_real_category_mapping_and_card_only(self):
  s=(R/"service/HayalNotificationListener.kt").read_text()
  for token in ("NotificationCategoryPolicy.classify(notification.category)","NotificationCategoryStore.muted(context)","notice.category !in mutedCategories"):
   self.assertIn(token,s)
  self.assertIn("NotificationCategoryDialog",(R/"Pages.kt").read_text())
  self.assertNotIn("NotificationCategoryStore",(R/"HayCastCaptureIndicator.kt").read_text())
if __name__=="__main__":unittest.main()
