import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
P=(R/"HayTvPlayer.kt").read_text()
class Preview(unittest.TestCase):
 def test_layout_preview_is_live_not_direct_pref_write(self):
  self.assertTrue("layoutPreview" in P)
  self.assertTrue("fun cancelLayoutPreview" in P)
  self.assertTrue("fun confirmLayoutPreview" in P)
  self.assertTrue("15_000" in P)
  self.assertTrue("playerPanelOpen||layoutPreview!=null" in P)
if __name__=="__main__":unittest.main()
