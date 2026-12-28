from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class WatchStatistics(unittest.TestCase):
    def test_actual_monotonic_primary_playback_only(self):
        s=(P/"HayTvPlayer.kt").read_text()
        b=s.split("LaunchedEffect(entryPlaybackKey,isPlaying,historyProfile,mayPlaySelectedEntry,archiveSelection)",1)[1].split("// Menü modu",1)[0]
        self.assertIn("android.os.SystemClock.elapsedRealtime()",b)
        self.assertIn("player.isPlaying",b)
        self.assertIn("player.currentMediaItem?.mediaId==entryPlaybackKey",b)
        self.assertIn("HayTvWatchStats.sample",b)
        self.assertIn("Lifecycle.State.STARTED",b)
    def test_scoped_summary_clear_and_completion_event(self):
        s=(P/"HayTvPlayer.kt").read_text()
        self.assertIn("HayTvWatchStats.completed",s)
        self.assertIn("HayTvWatchStats.summary(context,historyProfile",s)
        self.assertIn("HayTvWatchStats.clear(context,historyProfile)",s)
        store=(P/"HayTvWatchStats.kt").read_text()
        self.assertIn("profile!=AdvancedPrefs.get(context).profile.name",store)
        self.assertIn("MessageDigest",store)
        self.assertIn("HayTvHistoryScope.statsKey(profile)",store)
        self.assertNotIn("streamUrl",store)
if __name__=="__main__": unittest.main()
