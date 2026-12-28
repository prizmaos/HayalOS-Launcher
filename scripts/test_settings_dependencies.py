import unittest
from pathlib import Path
R=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
P=(R/'Pages.kt').read_text()
class Dependencies(unittest.TestCase):
 def test_real_settings_row_gates(self):
  self.assertTrue("SettingsDependencyPolicy.blockReason" in P)
  self.assertTrue("fun dependencyFacts()" in P)
  self.assertTrue("rawRowsForTab" in P)
  self.assertTrue("Ayar bağımlılık merkezi" in P)
if __name__=="__main__":unittest.main()
