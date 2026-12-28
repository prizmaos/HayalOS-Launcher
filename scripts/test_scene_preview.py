from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class ScenePreview(unittest.TestCase):
 def test_single_authoritative_plan_and_undo_conflict_guard(self):
  s=(P/"Model.kt").read_text()
  self.assertIn("ScenePresetPolicy.plan(id",s)
  self.assertIn("fun previewScenePreset",s)
  self.assertIn("fun applyScenePreview",s)
  self.assertIn("fun undoScenePreview",s)
  self.assertIn("ScenePresetPolicy.matches",s)
  self.assertIn("sceneSnapshot()",s)
 def test_settings_preview_before_change(self):
  s=(P/"Pages.kt").read_text()
  self.assertIn("scenePreview",s);self.assertIn("c.previewScenePreset",s)
  self.assertIn("c.applyScenePreview",s);self.assertIn("c.undoScenePreview",s)
  self.assertIn("Onayla ve uygula",s)
  self.assertIn("HayalProfile.MAIN",s)
if __name__=="__main__":unittest.main()
