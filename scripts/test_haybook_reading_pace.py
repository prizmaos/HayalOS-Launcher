from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/com/hayalos/launcher"

class HayBookReadingPaceIntegration(unittest.TestCase):
    def test_real_reader_uses_scope_and_monotonic_visible_time(self):
        reader = (SRC/"HayBookPage.kt").read_text()
        for contract in (
            "HayBookReadingPaceStore.enabled(ctx,studyProfile.name)",
            "HayBookReadingPacePolicy.start(it,page,android.os.SystemClock.elapsedRealtime(),paceEligible)",
            "!showLibrary&&!examOpen&&dialog.isBlank()&&!audio&&!doublePage&&!busy&&!turning",
            "!speaking&&!previewing&&loadedId==chosen&&textPages.getOrNull(page)?.isNotBlank()==true",
            "paceEligible&&!spread&&delta==1",
            "sampledEpoch==paceEpoch&&sampledBook==chosen&&loadedId==sampledBook",
            "sampledContent===loaded&&AdvancedPrefs.get(ctx).profile==sampledProfile",
            "HayBookReadingPaceStore.append(ctx,sampledProfile.name,sampledBook,paceSeconds)",
            'modifier=Modifier.testTag("haybook-reading-pace")',
            'contentId="book_reading_pace"',
            "HayBookReadingPaceStore.clear(ctx,studyProfile.name,chosen)",
        ):
            self.assertIn(contract, reader)
        jump = reader.split("fun jump(next:Int,nextOffset:Int=0)", 1)[1].split("fun ",1)[0]
        self.assertLess(jump.index("paceVisit=null"), jump.index("speakPage=next"))
        self.assertIn("paceResumed&&!showLibrary",reader)
        self.assertIn("if(!paceResumed)paceEpoch++",reader)
        self.assertIn("lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)",reader)

    def test_detail_eta_reuses_opt_in_profile_samples(self):
        reader = (SRC/"HayBookPage.kt").read_text()
        self.assertEqual(reader.count('testTag("haybook-detail-reading-pace")'), 1)
        self.assertIn("knownPages>0&&paceEnabled&&HayBookReadingPaceStore.enabled(ctx,studyProfile.name)", reader)
        self.assertIn("HayBookReadingPaceStore.read(ctx,studyProfile.name,entry.id)", reader)
        self.assertNotIn("HayBookReadingPaceStore.record(ctx,chosen", reader)
        self.assertNotIn("HayBookReadingPaceStore.etaLabel", reader)

    def test_local_store_has_opt_in_bounded_opaque_data_policy(self):
        store = (SRC/"HayBookReadingPaceStore.kt").read_text()
        policy = (SRC/"HayBookReadingPacePolicy.kt").read_text()
        for contract in ('getBoolean("enabled.$profile", false)', 'LIMIT_PER_PROFILE = 64',
                         'AdvancedPrefs.get(ctx).profile.name == profile',
                         'enabled(ctx, profile) && p.edit().putString(key, next.joinToString(",")).commit()',
                         'read(ctx, profile, bookId) == next', 'prefs(ctx).edit().remove(key).remove(key.replace("pace.","shelf.")).commit()',
                         '!prefs(ctx).contains(key) && !prefs(ctx).contains(key.replace("pace.","shelf."))'):
            self.assertIn(contract, store)
        for contract in ('MAX_SAMPLES = 12', 'MessageDigest.getInstance("SHA-256")',
                         'to.toLong() != from.toLong() + 1L', 'takeLast(MAX_SAMPLES)'):
            self.assertIn(contract, policy)
        self.assertNotIn("http", store.lower())
        self.assertNotIn("book.title", store)

if __name__ == "__main__":
    unittest.main()
