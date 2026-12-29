from pathlib import Path
import unittest
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class MenuTransition(unittest.TestCase):
 def test_real_single_page_layer(self):
  p=(R/"MainActivity.kt").read_text()
  self.assertIn("themeMenuTransitionModifier",p)
  self.assertIn("pageStateHolder.SaveableStateProvider(page)",p)
  p=(R/"ThemeMenuTransition.kt").read_text()
  for v in ("graphicsLayer","Animatable","shouldReduceSetupMotion","ThemeMenuTransitionPolicy.canAnimate","ThemeMenuTransitionPolicy.transform"):
   self.assertIn(v,p)
  self.assertIn("fun canAnimate(previous:String?,route:String)=allowedRoute(route)",(R/"ThemeMenuTransitionPolicy.kt").read_text())
  self.assertNotIn("AnimatedContent",p)
  self.assertIn("Menü geçişleri",(R/"Pages.kt").read_text())
if __name__=="__main__":unittest.main()
