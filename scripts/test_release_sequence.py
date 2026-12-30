#!/usr/bin/env python3
"""Tests for publishing after a CI repository migration."""
from pathlib import Path
from unittest import TestCase, main
from unittest.mock import patch
from release_sequence import artifact_sequence, release_sequence, CANONICAL_REPO, MAX_VERSION_CODE

ROOT = Path(__file__).resolve().parents[1]


class ReleaseSequence(TestCase):
    def test_new_series_greater_than_known_historical_series(self):
        self.assertGreater(release_sequence("1", CANONICAL_REPO) + 9, 10000 + 9)
        self.assertGreater(release_sequence("1", CANONICAL_REPO) + 9, 3433 + 9)
        # Local signed emergency APK 4.4.0-local.100035 was actually distributed.
        self.assertGreater(release_sequence("1", CANONICAL_REPO) + 9, 100035)
        self.assertGreater(release_sequence("24", CANONICAL_REPO) + 9, 100035)
        self.assertEqual(release_sequence("1", CANONICAL_REPO), 101001)
        self.assertEqual(release_sequence("2", CANONICAL_REPO), 101002)
        self.assertEqual(release_sequence("123", ""), 123)
        self.assertEqual(release_sequence("10012", ""), 10012)
        self.assertEqual(release_sequence("7", CANONICAL_REPO), release_sequence("7", CANONICAL_REPO))

    def test_invalid_run_and_limit_are_rejected(self):
        for run in ("", "0", "-1", "7.0", " 7", "x", "１", str(MAX_VERSION_CODE)):
            with self.assertRaises(ValueError):
                release_sequence(run, CANONICAL_REPO)
        last = MAX_VERSION_CODE - 9 - 101000
        self.assertEqual(release_sequence(str(last), CANONICAL_REPO) + 9, MAX_VERSION_CODE)
        with self.assertRaises(ValueError):
            release_sequence(str(last + 1), CANONICAL_REPO)

    def test_artifact_name_exact_current_or_historical(self):
        for expected in (7, 100007, 101007):
            with patch.object(Path, "is_file", lambda p: p.name == f"HayalOS-4.4.0-ci.{expected}.apk"):
                self.assertEqual(artifact_sequence("7", CANONICAL_REPO, Path("artifact")), expected)
        for exists in (True, False):
            with patch.object(Path, "is_file", return_value=exists):
                with self.assertRaises(ValueError):
                    artifact_sequence("7", CANONICAL_REPO, Path("artifact"))

    def test_workflow_and_gradle_share_version_identity(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text()
        workflow = (ROOT / ".github/workflows/android.yml").read_text()
        self.assertIn('System.getenv("GITHUB_REPOSITORY") == "prizmaos/HayalOS-Launcher") 101_000 else 0', gradle)
        self.assertIn("versionCode = localReleaseCode ?: (9 + (ciReleaseSequence ?: 0))", gradle)
        self.assertIn('versionNameSuffix = "-debug.${ciReleaseSequence ?: "local"}"', gradle)
        self.assertIn('ciReleaseSequence?.let { "-ci.$it" }', gradle)
        self.assertEqual(workflow.count("sequence=$(python3 scripts/release_sequence.py)"), 3)
        self.assertIn("versionCode='$((9 + HAYALOS_RELEASE_RUN))'", workflow)
        self.assertIn("versionName='4.4.0-ci.$HAYALOS_RELEASE_RUN'", workflow)
        self.assertIn("versionName='4.4.0-debug.$HAYALOS_RELEASE_RUN'", workflow)
        self.assertNotIn("4.4.0-ci.${GITHUB_RUN_NUMBER}", workflow)
        self.assertNotIn("4.4.0-debug.${GITHUB_RUN_NUMBER}", workflow)

    def test_repository_scope_and_failed_check_cannot_be_up_to_date(self):
        release = (ROOT / "app/src/main/java/com/hayalos/launcher/GeminiRelease.kt").read_text()
        manager = (ROOT / "app/src/main/java/com/hayalos/launcher/HayalUpdateManager.kt").read_text()
        self.assertIn('const val OWNER = "prizmaos"', release)
        self.assertIn('preferences.getString("access_repo", null) == GeminiRelease.SOURCE_ID', release)
        self.assertIn('fun optionalToken(): String = if (configured())', release)
        source = (ROOT / "app/src/main/java/com/hayalos/launcher/HayalUpdateSource.kt").read_text()
        self.assertIn('PUBLIC("prizmaos/HayalOS-Updates")', source)
        self.assertIn('PRIVATE(GeminiRelease.SOURCE_ID)', source)
        self.assertIn('cachedSource == source.id && cachedChannel == channel', manager)
        self.assertIn('.putString("hayalos_release_catalog_source", source.id)', manager)
        self.assertIn('sourceToken = source.credential(token)', manager)
        self.assertIn('if (this == PRIVATE) privateToken else ""', source)
        self.assertIn("if (code == 404)", manager)
        self.assertIn("throw SecurityException(when {", manager)
        self.assertIn("source == HayalUpdateSource.PUBLIC ->", manager)
        self.assertIn("sourceToken.isBlank() ->", manager)
        self.assertIn("failed = newest == null", manager)
        self.assertIn("HayalUpdateCheck(null, display, failed = true)", manager)
        self.assertIn("if (error is SecurityException) throw error", manager)
        self.assertIn("require(candidateVersion > installedVersion)", manager)
        self.assertIn("candidateSigners == installedSigners", manager)
        self.assertIn("if (hop == 0 && GeminiRelease.isAssetApi(rawUrl))", manager)


if __name__ == "__main__":
    main()
