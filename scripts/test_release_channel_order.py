#!/usr/bin/env python3
"""Guard production APK publication ordering; real GitHub auth is tested in Actions."""
from pathlib import Path
import unittest

WORKFLOW = Path(__file__).resolve().parents[1] / ".github/workflows/android.yml"
W = WORKFLOW.read_text()
PUBLISH = W.split("\n  publish:\n", 1)[1].split("\n  publish-extras:\n", 1)[0]
EXTRAS = W.split("\n  publish-extras:\n", 1)[1]


class ReleaseChannelOrder(unittest.TestCase):
    def test_signed_channel_does_not_depend_on_debug_publication(self):
        names = [
            "Block publication unless build, signing, and Android 13 runtime tests pass",
            "Yayın APK’sını çalışma zamanı testiyle eşleştir",
            "Aynı commit için Android TV testlerinin geçtiğini doğrula",
            "Publish signed build for optional in-app update",
            "Update permanent latest signed APK link",
            "Publish verified signed APKs to public update channel",
            "Publish signed debug build for in-app debug updates",
            "Update permanent latest debug APK link",
        ]
        positions = [PUBLISH.index("- name: " + name) for name in names]
        self.assertEqual(sorted(positions), positions)
        self.assertNotIn("continue-on-error:", PUBLISH)

    def test_public_binary_channel_uses_exact_verified_digest_and_own_token(self):
        public = PUBLISH.split("- name: Publish verified signed APKs to public update channel", 1)[1].split("- name: Publish signed debug build", 1)[0]
        self.assertIn("secrets.HAYALOS_PUBLIC_RELEASE_TOKEN", public)
        self.assertNotIn("github.token", public)
        self.assertIn("needs.release-runtime-test.outputs.tested_sha256", public)
        self.assertIn("scripts/publish_public_updates.py", public)
        self.assertIn("--tested-digest", public)

    def test_missing_optional_archives_cannot_block_the_signed_update_channel(self):
        self.assertNotIn("Publish verified on-demand HayBook editions", PUBLISH)
        self.assertNotIn("Publish optional component ABI v1", PUBLISH)
        self.assertIn("needs: [build, publish]", EXTRAS)
        self.assertIn("needs.publish.result == 'success'", EXTRAS)
        self.assertIn("Publish verified on-demand HayBook editions", EXTRAS)
        self.assertIn("scripts/haybook_editions.py --publish", EXTRAS)
        self.assertNotIn("continue-on-error:", EXTRAS)

    def test_digest_signing_and_runtime_gates_remain_strict(self):
        self.assertIn("needs: [build, release-runtime-test]", PUBLISH)
        self.assertIn('needs.build.outputs.signing_available', PUBLISH)
        self.assertIn('needs.release-runtime-test.result', PUBLISH)
        self.assertIn("sha256sum --check", PUBLISH)
        self.assertIn("gh run list", PUBLISH)
        self.assertIn('--commit "$GITHUB_SHA"', PUBLISH)
        self.assertIn('success) exit 0', PUBLISH)
        self.assertIn('github.actor == github.repository_owner', PUBLISH)
        self.assertIn("GH_TOKEN: ${{ secrets.HAYALOS_RELEASE_TOKEN || github.token }}", PUBLISH)


if __name__ == '__main__':
    unittest.main()
