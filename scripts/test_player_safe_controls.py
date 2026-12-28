import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class PlayerSafeControls(unittest.TestCase):
    def test_safe_controls_only(self):
        m=(ROOT/"HayTvPlayer.kt").read_text()
        self.assertIn("DisplaySafeAreaPolicy.playerControlScale",m)
        self.assertIn("playerSafeControlScale<1f",m)
        self.assertIn("scaleX=playerSafeControlScale;scaleY=playerSafeControlScale",m)
        self.assertIn("Player kontrol güvenli alanı",m)
        block=m.split("// Apply only to the navigation/catalog/transport overlay",1)[1].split("} // control-only safe area",1)[0]
        self.assertNotRegex(block,r"\bmaxWidth\b|\bmaxHeight\b")
        d=(ROOT/"DisplaySafeArea.kt").read_text()
        self.assertIn('fun playerControlScale',d)
        self.assertIn('page !in setOf("haytv"',d)
if __name__=="__main__":unittest.main()
