from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/"app/src/main/java/com/hayalos/launcher"

class HayBookLeitnerIntegration(unittest.TestCase):
    def test_uses_completed_practice_results_and_real_due_selection(self):
        exam=(SRC/"HayBookExamPage.kt").read_text()
        for contract in (
            "sessionLeitnerEnabled=learn&&leitnerEnabled&&HayBookLeitnerStore.enabled(ctx,profile.name)",
            "sessionLeitnerKey=if(sessionLeitnerEnabled)HayBookLeitnerStore.sessionKey(list)",
            "if(practice&&sessionLeitnerEnabled&&leitnerEnabled&&stillCurrent()",
            "HayBookLeitnerStore.record(ctx,profile.name,attemptId,questions,answerList,sessionLeitnerKey",
            'contentId="leitner_due"',
            "HayBookLeitnerStore.due(filtered,fresh,profile.name,System.currentTimeMillis(),reviewLimit.coerceAtMost(20))",
            "if(ready.isNotEmpty())start(ready,0,true)",
            "HayBookLeitnerStore.clear(ctx,profile.name)",
        ):
            self.assertIn(contract,exam)
        self.assertIn("if(answerList.none{it>=0})",exam)
        self.assertNotIn("HayBookLeitnerStore.recordResults", exam)
        self.assertNotIn("HayBookLeitnerStore.dueQuestions", exam)
        self.assertEqual(exam.count('contentId="leitner_due"'), 1)

    def test_scope_identity_and_bounded_local_metadata(self):
        store=(SRC/"HayBookLeitnerStore.kt").read_text()
        policy=(SRC/"HayBookLeitnerPolicy.kt").read_text()
        for contract in (
            'HayExamReviewPolicy.preferenceName(profile)!=null',
            'AdvancedPrefs.get(ctx).profile.name==profile',
            'getBoolean("enabled.$profile",false)',
            "sessionKey(questions)!=expectedSession",
            "if(answer==-1)null",
            "HayExamReviewPolicy.canAccess(profile,it.group)",
            'prefs(ctx).edit().putString(key(profile),raw).commit()',
            "read(ctx,profile)==outcome.snapshot",
            'prefs(ctx).edit().remove(key(profile)).commit()',
        ):
            self.assertIn(contract,store)
        for contract in (
            "MAX_RECORDS = 512",
            "MAX_ATTEMPTS = 128",
            "if(id in snapshot.attempts)return Outcome(snapshot,0,0,true)",
            "if(current==null&&byId.size>=MAX_RECORDS)",
            'MessageDigest.getInstance("SHA-256")',
        ):
            self.assertIn(contract,policy)
        self.assertNotIn("http",store.lower())

if __name__=="__main__":
    unittest.main()
