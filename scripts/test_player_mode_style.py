import unittest
from pathlib import Path
ROOT=Path("app/src/main/java/com/hayalos/launcher")
class PlayerModeStyle(unittest.TestCase):
    def test_native_session_reads_mode_without_recreating_playback(self):
        s=(ROOT/"HayTvPlayer.kt").read_text()
        wrapper=s.split("internal fun HayTvPlayerPage(",1)[1].split("private fun HayTvPlayerSession.PlayerContent(",1)[0]
        self.assertIn("modePreferenceKey(themeId, session.mediaMode)", wrapper)
        self.assertIn("effectiveStyle(themeId",wrapper)
        self.assertIn("remember(context, historyProfile)",wrapper)
        self.assertIn("key(historyProfile)",wrapper)
        self.assertIn("key == modeStyleKey",wrapper)
    def test_current_type_edit_has_owner_guard_and_reset(self):
        s=(ROOT/"HayTvPlayer.kt").read_text()
        panel=s.split('if(adaptiveSettingsSection == "appearance"){',1)[1].split('if(adaptiveSettingsSection == "general"){',1)[0]
        self.assertIn("Bu türe özel",panel)
        self.assertIn("Ortak düzene dön",panel)
        self.assertIn("canManageHayTvSources(context)",panel)
        self.assertIn("modePreferenceKey",panel)
        self.assertIn(".remove(modeStyleKey)",panel)
if __name__=="__main__": unittest.main()
