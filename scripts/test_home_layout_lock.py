from pathlib import Path
import unittest
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class LayoutLock(unittest.TestCase):
 def test_layout_mutations_all_check_lock(self):
  s=(ROOT/"TvThemeCatalog.kt").read_text().split("internal class UnifiedHomeSections",1)[1].split("/** Shared flat visual",1)[0]
  for name in ('set','resize','setShelfOrder','moveShelf'):
   self.assertTrue("if (!canEditLayout()) return" in s.split("fun "+name+"(",1)[1].split("\n    }",1)[0],name)
  self.assertTrue("fun reset(explicitReset: Boolean = false)" in s)
 def test_editor_and_settings_show_real_lock(self):
  s=(ROOT/"UnifiedHomeEditor.kt").read_text()
  self.assertTrue("sections.layoutLocked()" in s)
  self.assertTrue("sections.setLayoutLocked(false)" in s)
  self.assertTrue("sections.setLayoutLocked(true)" in s)
  self.assertTrue("Bölüm yerleşim kilidi" in (ROOT/"Pages.kt").read_text())
  self.assertTrue("if (!sections.canEditLayout())" in (ROOT/"HayalSettingsCatalog.kt").read_text())
if __name__=="__main__":unittest.main()
