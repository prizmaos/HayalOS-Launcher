#!/usr/bin/env python3
"""Keep APK versionName/versionCode monotonic across the official repository migration."""
import argparse
import os
from pathlib import Path

CANONICAL_REPO = "prizmaos/HayalOS-Launcher"
CANONICAL_BASE = 101_000
PREVIOUS_CANONICAL_BASE = 100_000  # pre-local-hotfix CI series
MAX_VERSION_CODE = 2_100_000_000


def release_sequence(run: str, repo: str) -> int:
    if not run.isascii() or not run.isdecimal() or not 1 <= len(run) <= 10:
        raise ValueError("Invalid CI run number")
    raw = int(run)
    base = CANONICAL_BASE if repo == CANONICAL_REPO else 0
    if not 1 <= raw <= MAX_VERSION_CODE - 9 - base:
        raise ValueError("CI versionCode exceeds Android limit")
    return raw + base


def artifact_sequence(run: str, repo: str, directory: Path) -> int:
    # Current artifacts use the new epoch. Historical workflow artifacts may
    # still use their original run number. Select exactly one universal APK.
    current = release_sequence(run, repo)
    possible = {current, int(run)}
    if repo == CANONICAL_REPO:
        possible.add(int(run) + PREVIOUS_CANONICAL_BASE)
    candidates = [n for n in possible
                  if (directory / f"HayalOS-4.4.0-ci.{n}.apk").is_file()]
    if len(candidates) != 1:
        raise ValueError("Verified universal APK identity absent or ambiguous")
    return candidates[0]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--run", default=os.environ.get("GITHUB_RUN_NUMBER", ""))
    parser.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", ""))
    parser.add_argument("--artifact-dir", type=Path)
    args = parser.parse_args()
    print(artifact_sequence(args.run, args.repo, args.artifact_dir)
          if args.artifact_dir is not None else release_sequence(args.run, args.repo))


if __name__ == "__main__":
    main()
