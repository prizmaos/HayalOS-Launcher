from pathlib import Path
import unittest
P=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class SleepTimerContract(unittest.TestCase):
    def test_timer_uses_monotonic_book_identity_and_stops_on_scope_exit(self):
        page=(P/"HayBookPage.kt").read_text()
        self.assertIn("HayBookSleepTimerPolicy.start",page)
        self.assertIn("android.os.SystemClock.elapsedRealtime()",page)
        self.assertIn("sleepTimer==timer",page)
        self.assertIn("chosen==timer.bookId",page)
        self.assertIn("audioPauseEpoch++",page)
        self.assertIn("LaunchedEffect(pauseEpoch)",page)
        self.assertIn("player.playWhenReady=false;playing=false;if(current())updatePosition(player.currentPosition.coerceAtLeast(0))",page)
        self.assertIn("HayBookSleepTimerPolicy.belongs(timer,chosen,foreground,!showLibrary&&!examOpen)",page)
        self.assertIn("stopSpeech();audioPauseEpoch++;savePosition()",page)
        policy=(P/"HayBookSleepTimerPolicy.kt").read_text()
        self.assertIn("foreground&&inReader&&timer.bookId==bookId",policy)
        self.assertIn("now>=timer.deadline",policy)
    def test_real_controls_and_scope(self):
        page=(P/"HayBookPage.kt").read_text()
        self.assertIn('"Uyku zamanlayıcısı" ->',page)
        self.assertIn("HayBookSleepTimerPolicy.minutes",page)
        self.assertIn("sleepTimer=null",page)
        self.assertIn("showLibrary||examOpen",page)
if __name__=="__main__":unittest.main()
