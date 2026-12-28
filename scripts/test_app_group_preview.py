from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class AppGroupPreview(unittest.TestCase):
 def test_actual_visible_members_and_animation_policy(self):
  s=(R/"Pages.kt").read_text()
  for token in ("AppGroupPreviewPolicy.members","AppGroupPreviewCard","cfg.anim.value&&!cfg.lite.value","openGroupEditor(choice)","scaleOnFocus=false"):
   self.assertIn(token,s)
  s=(R/"AppGroupPreviewCard.kt").read_text()
  for token in ("animateFloatAsState","members.take(4)","member.icon","members.size","shouldReduceSetupMotion"):
   self.assertIn(token,s)
if __name__=="__main__":unittest.main()
