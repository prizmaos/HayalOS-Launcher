import pathlib, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class NightAudioContract(unittest.TestCase):
    def test_real_player_output_and_handoff(self):
        player=(ROOT/"HayTvPlayer.kt").read_text()
        self.assertIn("HayTvNightVolumePolicy.output(volume, audioFocusGain, muted, nightVolumeEnabled, nightVolumeLimit)", player)
        self.assertIn("player.volume = effective",player)
        self.assertIn("yt.setVolume((effective * 100f)",player)
        self.assertIn("HayTvNightVolumePolicy.requestedLevel(volume, nightVolumeEnabled, nightVolumeLimit)",player)
    def test_settings_live_and_persisted(self):
        player=(ROOT/"HayTvPlayer.kt").read_text()
        self.assertIn('prefs.getBoolean("night_volume_enabled", false)',player)
        self.assertIn('putBoolean("night_volume_enabled", enabled)',player)
        self.assertIn('putInt("night_volume_limit", limit)',player)
        self.assertIn("LaunchedEffect(player, nightVolumeEnabled, nightVolumeLimit)",player)
        self.assertIn("Gece ses sınırı",player)
        self.assertIn("Dinamik aralık sıkıştırması değildir",player)
if __name__=="__main__":unittest.main()
