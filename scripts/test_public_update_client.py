#!/usr/bin/env python3
"""Source boundaries for the Android client; behavioral URL cases run in JVM tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app/src/main/java/com/hayalos/launcher"


class PublicClientBoundary(unittest.TestCase):
    def test_public_repo_distinct_from_private(self):
        source = (APP / "HayalUpdateSource.kt").read_text()
        self.assertIn('PUBLIC("prizmaos/HayalOS-Updates")', source)
        self.assertIn("PRIVATE(GeminiRelease.SOURCE_ID)", source)
        self.assertIn('if (channel == "debug" || (preferPrivateCi && hasPrivateCredential)) PRIVATE else PUBLIC', source)
        self.assertIn("preferPrivateCi:Boolean=false", source)
        self.assertIn('if (this == PRIVATE) privateToken else ""', source)
        self.assertIn('assetUrl == "$web/download/$tag/$name"', source)

    def test_catalog_and_download_are_bound_to_selected_source(self):
        manager = (APP / "HayalUpdateManager.kt").read_text()
        self.assertIn("HayalUpdateSource.select(channel, privateToken.isNotBlank(),preferPrivateCi(context))", manager)
        self.assertIn('getBoolean("developer_private_ci",false)', manager)
        self.assertIn("cachedSource == source.id", manager)
        self.assertIn('putString("hayalos_release_catalog_source", source.id)', manager)
        self.assertIn("fetchReleaseJson(alias, token, source)", manager)
        self.assertIn("fetchReleaseJson(versionTag, token, source)", manager)
        self.assertIn("source.accepts(versionTag, expectedAsset", manager)
        self.assertIn("source.accepts(tag, asset.optString", manager)
        self.assertIn("sourceToken = source.credential(token)", manager)
        self.assertIn('if (sourceToken.isNotBlank()) setRequestProperty("Authorization", "Bearer $sourceToken")', manager)
        self.assertIn('if (release.source == HayalUpdateSource.PUBLIC) ""', manager)
        self.assertEqual(manager.count("require(release.source.accepts(release.tag, release.apkUrl, release.assetApiUrl, release.pageUrl))"), 2)
        self.assertIn("hop == 0 && GeminiRelease.isAssetApi(rawUrl)", manager)

    def test_existing_install_security_remains(self):
        manager = (APP / "HayalUpdateManager.kt").read_text()
        self.assertIn("candidateVersion > installedVersion", manager)
        self.assertIn("candidate.packageName == context.packageName", manager)
        self.assertIn("candidateSigners == installedSigners", manager)
        self.assertIn("actual.equals(release.sha256, ignoreCase = true)", manager)
        engine = (APP / "HayalUpdaterEngine.kt").read_text()
        self.assertIn("canRequestPackageInstalls()", engine)
        self.assertIn("HayalUpdateManager.verifyApk(context, apk)", engine)
        self.assertIn("InstallResult.Launched", engine)

if __name__ == "__main__":
    unittest.main()
