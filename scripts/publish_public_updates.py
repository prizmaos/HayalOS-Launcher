#!/usr/bin/env python3
"""Publish only the already verified signed HayalOS APKs to the public binary channel.
This runs after the private workflow's signer, ABI, exact runtime digest and TV test gates.
Never upload source, workflow artifacts, debug APKs, signing material, or private release notes.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import time

REPO = "prizmaos/HayalOS-Updates"
API = f"repos/{REPO}/releases"
ABI = ("", "-armeabi-v7a", "-arm64-v8a", "-x86", "-x86_64")
MAX_APK = 350 * 1024 * 1024
CERTIFICATE = "89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f"
HEX = re.compile(r"[a-f0-9]{64}")
RUN = re.compile(r"[1-9][0-9]{0,9}")
TITLE = re.compile(r"HayalOS 4\.4\.0-ci\.([1-9][0-9]{0,9})")


def expected_files(directory, run, tested_digest):
    if not RUN.fullmatch(run) or not HEX.fullmatch(tested_digest):
        raise ValueError("Invalid exact release sequence or tested digest")
    out = {}
    for suffix in ABI:
        name = f"HayalOS-4.4.0-ci.{run}{suffix}.apk"
        path = directory / name
        if not path.is_file() or path.is_symlink() or not 0 < path.stat().st_size <= MAX_APK:
            raise ValueError(f"Missing or invalid signed asset: {name}")
        with path.open("rb") as stream:
            digest = hashlib.file_digest(stream, "sha256").hexdigest()
        out[name] = (path, path.stat().st_size, digest)
    if out[f"HayalOS-4.4.0-ci.{run}.apk"][2] != tested_digest:
        raise ValueError("Universal APK does not match exact tested digest")
    return out


class GitHub:
    def invoke(self, *args, missing=False):
        # Output may contain authenticated metadata. Do not print it or credentials.
        process = subprocess.run(["gh", *args], capture_output=True, text=True, timeout=180)
        if process.returncode:
            if missing and re.search(r"HTTP 404\b", process.stderr):
                return None
            raise RuntimeError(f"GitHub public distribution command failed: {args[0]}")
        return process.stdout

    def repo(self):
        return json.loads(self.invoke("api", f"repos/{REPO}"))

    def release(self, tag):
        response = self.invoke("api", f"{API}/tags/{tag}", missing=True)
        return None if response is None else json.loads(response)

    def create(self, tag, title, notes, branch):
        self.invoke("release", "create", tag, "--repo", REPO, "--target", branch,
                    "--prerelease", "--title", title, "--notes", notes)

    def upload(self, tag, path):
        self.invoke("release", "upload", tag, str(path), "--repo", REPO)

    def edit(self, tag, title, notes):
        self.invoke("release", "edit", tag, "--repo", REPO, "--title", title, "--notes", notes)


def checked_assets(release, tag, expected):
    if not release or release.get("tag_name") != tag or release.get("draft") is not False:
        raise ValueError("Invalid or unavailable public release")
    actual = {}
    for asset in release.get("assets", []):
        name = asset.get("name")
        if name not in expected or name in actual:
            raise ValueError("Unexpected or duplicate asset on the binary-only release")
        _, size, digest = expected[name]
        api = asset.get("url", "")
        if (asset.get("state") != "uploaded" or asset.get("size") != size
                or asset.get("digest") != f"sha256:{digest}"
                or asset.get("browser_download_url") != f"https://github.com/{REPO}/releases/download/{tag}/{name}"
                or not re.fullmatch(rf"https://api\.github\.com/{API}/assets/[0-9]+", api)):
            raise ValueError(f"Stored release asset does not match verified APK: {name}")
        actual[name] = asset
    return actual


def publish(gh, run, expected, pause=time.sleep):
    repo = gh.repo()
    if repo.get("full_name") != REPO or repo.get("private") is not False or repo.get("visibility") != "public":
        raise ValueError("Dedicated binary-only repository must be public and match exact identity")
    branch = repo.get("default_branch")
    if not isinstance(branch, str) or not branch or branch.startswith("-"):
        raise ValueError("Dedicated public repository has no initialized branch")
    tag = f"v4.4.0-ci.{run}"
    title = f"HayalOS 4.4.0-ci.{run}"
    universal_name = f"HayalOS-4.4.0-ci.{run}.apk"
    notes = (f"HayalOS Android TV / Android • imzalı sürüm 4.4.0-ci.{run}.\n\n"
             "• Universal, ARM64, ARMv7, x86 ve x86_64 paketleri; cihazınıza uygun APK seçin.\n"
             "• Kurulu uygulamayı kaldırmadan önce aynı sertifikayı ve sürüm kodunu kontrol edin.\n"
             "• Bu genel kayıt imza, ABI ve çalışma zamanı doğrulaması tamamlanan APK grubuna aittir.\n"
             f"HayalOS-Certificate-SHA256: {CERTIFICATE}\n"
             f"HayalOS-Tested-Universal-SHA256: {expected[universal_name][2]}")
    alias = gh.release("latest")
    if alias is not None:
        if alias.get("tag_name") != "latest" or alias.get("draft") is not False:
            raise ValueError("Public latest release identity is invalid")
        match = TITLE.fullmatch(alias.get("name", ""))
        if not match:
            raise ValueError("Public latest release title does not follow version contract")
        if int(match[1]) > int(run):
            print("A newer verified public channel already exists; no downgrade")
            return False

    release = gh.release(tag)
    if release is None:
        gh.create(tag, title, notes, branch)
        release = gh.release(tag)
    actual = checked_assets(release, tag, expected)
    # Old releases are immutable; never replace a published differing asset.
    for name, (path, _, _) in expected.items():
        if name not in actual:
            gh.upload(tag, path)
    for attempt in range(3):
        try:
            actual = checked_assets(gh.release(tag), tag, expected)
            if set(actual) != set(expected):
                raise ValueError("Incomplete public APK set")
            break
        except ValueError:
            if attempt == 2:
                raise
            pause(5)

    # The moving alias is metadata only; it names an independently verified immutable version.
    # Link the immutable universal APK for browser users; the Android app selects its ABI.
    alias_notes = notes + f"\n\nAPK: https://github.com/{REPO}/releases/download/{tag}/HayalOS-4.4.0-ci.{run}.apk"
    current = gh.release("latest")
    if current is None:
        gh.create("latest", title, alias_notes, branch)
    else:
        match = TITLE.fullmatch(current.get("name", ""))
        if current.get("tag_name") != "latest" or current.get("draft") is not False or not match:
            raise ValueError("Public alias changed to an invalid identity")
        if int(match[1]) > int(run):
            return False
        if int(match[1]) < int(run):
            gh.edit("latest", title, alias_notes)
    final = gh.release("latest")
    if not final or final.get("tag_name") != "latest" or final.get("draft") is not False or final.get("name") != title:
        raise ValueError("Public alias update could not be verified")
    print(f"Verified public APK distribution: {tag}")
    return True


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--run", required=True)
    parser.add_argument("--directory", required=True, type=Path)
    parser.add_argument("--tested-digest", required=True)
    args = parser.parse_args()
    if not os.environ.get("GH_TOKEN"):
        print("::notice::Public binary channel not configured; private signed release remains available.")
        return
    publish(GitHub(), args.run, expected_files(args.directory, args.run, args.tested_digest))


if __name__ == "__main__":
    main()
