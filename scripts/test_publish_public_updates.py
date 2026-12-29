#!/usr/bin/env python3
"""Offline behavioral checks; do not contact GitHub."""
import copy
import io
from pathlib import Path
from types import SimpleNamespace
import unittest

from publish_public_updates import REPO, ABI, publish, expected_files, checked_assets

RUN = "100019"
TAG = "v4.4.0-ci.100019"
TITLE = "HayalOS 4.4.0-ci.100019"
FILES = {
    f"HayalOS-4.4.0-ci.{RUN}{suffix}.apk":
    (Path(f"HayalOS-4.4.0-ci.{RUN}{suffix}.apk"), i+1, f"{i+1:064x}")
    for i, suffix in enumerate(ABI)
}


class FakeGitHub:
    def __init__(self):
        self.metadata = dict(full_name=REPO, private=False, visibility="public", default_branch="main")
        self.releases, self.calls = {}, []

    def repo(self):
        return self.metadata.copy()

    def release(self, tag):
        return copy.deepcopy(self.releases.get(tag))

    def create(self, tag, title, notes, branch):
        self.calls.append(("create", tag))
        self.releases[tag] = dict(tag_name=tag, draft=False, name=title, assets=[], body=notes)
        assert "private" not in notes.lower()
        assert branch == "main"

    def upload(self, tag, path):
        name = path.name
        self.calls.append(("upload", name))
        _, size, digest = FILES[name]
        self.releases[tag]["assets"].append(dict(
            name=name, size=size, digest=f"sha256:{digest}", state="uploaded",
            browser_download_url=f"https://github.com/{REPO}/releases/download/{tag}/{name}",
            url=f"https://api.github.com/repos/{REPO}/releases/assets/{size}"))

    def edit(self, tag, title, notes):
        self.calls.append(("edit", tag))
        self.releases[tag]["name"] = title


class MemoryFile:
    def __init__(self, data):
        self.data = data

    def is_file(self):
        return True

    def is_symlink(self):
        return False

    def stat(self):
        return SimpleNamespace(st_size=len(self.data))

    def open(self, mode):
        return io.BytesIO(self.data)


class MemoryDirectory:
    def __truediv__(self, name):
        return MemoryFile(name.encode())


class PublicPublicationTest(unittest.TestCase):
    def setUp(self):
        self.gh = FakeGitHub()

    def run_publish(self):
        return publish(self.gh, RUN, FILES, pause=lambda _: None)

    def test_signed_binary_set_then_alias(self):
        self.assertTrue(self.run_publish())
        self.assertEqual(self.gh.calls[0], ("create", TAG))
        self.assertEqual(self.gh.calls[-1], ("create", "latest"))
        self.assertEqual(set(checked_assets(self.gh.release(TAG), TAG, FILES)), set(FILES))
        self.assertEqual(self.gh.release("latest")["name"], TITLE)
        self.assertEqual(len(self.gh.release("latest")["assets"]), 0)
        body = self.gh.release(TAG)["body"]
        self.assertIn("HayalOS-Certificate-SHA256: 89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f", body)
        self.assertIn("HayalOS-Tested-Universal-SHA256: " + FILES[f"HayalOS-4.4.0-ci.{RUN}.apk"][2], body)

    def test_same_run_idempotent_without_clobber(self):
        self.run_publish()
        self.gh.calls.clear()
        self.assertTrue(self.run_publish())
        self.assertEqual(self.gh.calls, [])

    def test_reject_private_or_wrong_repo(self):
        for field, value in (("private", True), ("visibility", "private"), ("full_name", "prizmaos/HayalOS-Launcher")):
            self.gh = FakeGitHub()
            self.gh.metadata[field] = value
            with self.assertRaises(ValueError):
                self.run_publish()
            self.assertEqual(self.gh.calls, [])

    def test_mirror_never_regresses_alias(self):
        self.gh.create("latest", "HayalOS 4.4.0-ci.100020", "", "main")
        self.gh.calls.clear()
        self.assertFalse(self.run_publish())
        self.assertEqual(self.gh.calls, [])

    def test_existing_mismatch_does_not_replace_or_advance(self):
        self.run_publish()
        self.gh.releases[TAG]["assets"][0]["digest"] = "sha256:" + "0"*64
        self.gh.calls.clear()
        with self.assertRaises(ValueError):
            self.run_publish()
        self.assertEqual(self.gh.calls, [])

    def test_wrong_repository_asset_uri_rejected(self):
        self.run_publish()
        self.gh.releases[TAG]["assets"][0]["url"] = "https://api.github.com/repos/prizmaos/HayalOS-Launcher/releases/assets/1"
        self.gh.calls.clear()
        with self.assertRaises(ValueError):
            self.run_publish()
        self.assertEqual(self.gh.calls, [])

    def test_upload_failure_preserves_previous_alias(self):
        self.gh.create("latest", "HayalOS 4.4.0-ci.100018", "", "main")
        original_upload = self.gh.upload
        def upload(tag, path):
            if path.name.endswith("-x86.apk"):
                raise RuntimeError("network failure")
            return original_upload(tag, path)
        self.gh.upload = upload
        with self.assertRaises(RuntimeError):
            self.run_publish()
        self.assertEqual(self.gh.release("latest")["name"], "HayalOS 4.4.0-ci.100018")

    def test_exact_test_digest_required_before_publishing(self):
        import hashlib
        universal = f"HayalOS-4.4.0-ci.{RUN}.apk"
        expected = hashlib.sha256(universal.encode()).hexdigest()
        self.assertEqual(len(expected_files(MemoryDirectory(), RUN, expected)), 5)
        with self.assertRaises(ValueError):
            expected_files(MemoryDirectory(), RUN, "0"*64)
        with self.assertRaises(ValueError):
            expected_files(MemoryDirectory(), "0", expected)


if __name__ == "__main__":
    unittest.main()
