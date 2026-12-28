import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class Palette(unittest.TestCase):
 def test_live_palette_routing(self):
  self.assertTrue((R/"HayalQuickPalette.kt").exists())
  p=(R/"HayalQuickPalette.kt").read_text()
  for n in ("AppSearchPolicy.matchScore","ui.store.hidden","advanced.canLaunch","HayalSections.pageEnabled","IptvHomeContentRepository.requestOpen"):
   self.assertTrue(n in p,n)
  self.assertTrue("HayalQuickActionPalette" in (R/"QuickSettings.kt").read_text())
 def test_settings_search_handoff_is_consumed(self):
  self.assertTrue("QuickPaletteSettingsQuery.consume" in (R/"Pages.kt").read_text())
if __name__=="__main__":unittest.main()
