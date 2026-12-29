"""Export the verified full editions once, outside APK assets. Never overwrite a published book."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/assets/haybook"
TAG = "haybook-editions-v1"
APK = "HayalOS-4.4.0-ci.25.apk"
SHA = "b685c7e53bf868b86e71c4d83813c1514665ef179345649c554ef1e618a16b70"


def export(apk, target):
    with apk.open("rb") as src:
        if hashlib.file_digest(src, "sha256").hexdigest() != SHA:
            raise ValueError("Kaynak APK özeti değişti")
    with zipfile.ZipFile(apk) as archive:
        for row in INDEX.values():
            name = row["file"]
            if not re.fullmatch(r"(pg[0-9]+\.txt|wiki[0-9]+\.epub)", name):
                raise ValueError(name)
            data = archive.read("assets/haybook/starter/" + name)
            if hashlib.sha256(data).hexdigest() != row["sha256"]:
                raise ValueError(name)
            (target / name).write_bytes(data)


def gh(*args):
    return subprocess.check_output(["gh", "release", *args], text=True)


def pinned_files():
    rows = {}
    for row in INDEX.values():
        name = row["file"]
        if not re.fullmatch(r"(pg[0-9]+\.txt|wiki[0-9]+\.epub)", name) or not re.fullmatch(r"[a-f0-9]{64}", row["sha256"]) or name in rows:
            raise ValueError("Geçersiz veya yinelenen basım")
        rows[name] = row["sha256"]
    return rows


def verified_remote_assets(assets):
    pins = pinned_files()
    present = set()
    for asset in assets:
        name = asset.get("name")
        if name not in pins:
            continue
        if name in present or asset.get("state") != "uploaded" or asset.get("digest") != "sha256:" + pins[name]:
            raise ValueError("Yayımlanmış basımın özeti doğrulanamadı: " + name)
        present.add(name)
    return present


def fetch_original(row):
    # Use the existing bounded Gutenberg/Wikisource retrieval and full-edition
    # checks. A newer revision or ZIP with different bytes is not the old edition.
    from prepare_haybook_starter import prepare, OUT
    result = prepare(row)
    if not result:
        return None
    return (OUT / result["file"]).read_bytes()


def recover_from_original_sources(target, plan, missing, fetch=fetch_original):
    ids = {str(row["id"]): row for row in plan}
    if len(ids) != len(plan) or set(ids) != set(INDEX):
        raise ValueError("Basım planı katalogla eşleşmiyor")
    pins = pinned_files()
    wanted = set(missing)
    if len(wanted) != len(missing) or not wanted <= pins.keys():
        raise ValueError("Geçersiz eksik basım seçimi")
    deadline = time.monotonic() + 8 * 60

    def recover(entry):
        key, index = entry
        name = index["file"]
        if time.monotonic() >= deadline:
            return None
        existing = target / name
        if existing.is_file():
            with existing.open("rb") as src:
                if hashlib.file_digest(src, "sha256").hexdigest() == pins[name]:
                    return name
        try:
            data = fetch(ids[key])
            if not isinstance(data, bytes) or len(data) > 40_000_000 or hashlib.sha256(data).hexdigest() != pins[name]:
                print("::warning::HayBook özgün özeti eşleşmedi veya dosya alınamadı:", name, flush=True)
                return None
            existing.write_bytes(data)
            return name
        except Exception:
            # Never include remote exception text or URLs in release output.
            print("::warning::HayBook basımı kurtarılamadı:", name, flush=True)
            return None

    entries = [(key, row) for key, row in INDEX.items() if row["file"] in wanted]
    # Same small concurrency as the existing starter downloader. New requests
    # stop early enough for the optional release job to upload verified files.
    with ThreadPoolExecutor(max_workers=3) as pool:
        return [name for name in pool.map(recover, entries) if name is not None]


def publish(target, plan=None):
    pins = pinned_files()
    tags = json.loads(gh("list", "--limit", "1000", "--json", "tagName"))
    exists = any(row["tagName"] == TAG for row in tags)
    assets = []
    if exists:
        repo = os.environ.get("GITHUB_REPOSITORY", "prizmaos/HayalOS-Launcher")
        if repo != "prizmaos/HayalOS-Launcher":
            raise ValueError("Resmî yayın deposu bekleniyor")
        result = subprocess.check_output(["gh", "api", "repos/" + repo + "/releases/tags/" + TAG], text=True)
        assets = json.loads(result)["assets"]
    present = verified_remote_assets(assets)
    missing = [name for name in pins if name not in present]
    if not missing:
        return
    if plan is None:
        plan = json.loads((ROOT / "starter_plan.json").read_text())
    try:
        gh("download", "v4.4.0-ci.25", "--pattern", APK, "--dir", str(target))
        export(target / APK, target)
        recovered = missing[:]
    except (OSError, subprocess.CalledProcessError, ValueError, zipfile.BadZipFile, KeyError):
        print("::warning::Eski APK arşivi yok veya özeti farklı; yalnız özgün kaynakla birebir SHA eşleşen basımlar kurtarılacak.", flush=True)
        recovered = recover_from_original_sources(target, plan, missing)
    # Recheck every file immediately before publishing. Never clobber.
    ready = []
    for name in recovered:
        if name not in missing:
            raise ValueError("Beklenmeyen basım")
        file = target / name
        with file.open("rb") as src:
            if hashlib.file_digest(src, "sha256").hexdigest() != pins[name]:
                raise ValueError("Kurtarılan basım özeti değişti: " + name)
        ready.append(name)
    if ready and not exists:
        gh("create", TAG, "--prerelease", "--latest=false", "--title", "HayBook • Tam kitaplar",
           "--notes", "Yalnız özgün doğrulanmış SHA-256 ile eşleşen HayBook basımları. Eksik basımlar yayımlanmış sayılmaz.")
    for i in range(0, len(ready), 6):
        gh("upload", TAG, *(str(target / name) for name in ready[i:i+6]))
    pending = set(missing) - set(ready)
    if pending:
        raise RuntimeError(f"{len(pending)} HayBook basımı eksik: yalnız birebir doğrulanan basımlar yayımlandı. Eksik: {', '.join(sorted(pending))}")


INDEX = json.loads((ROOT / "editions.json").read_text())
if __name__ == "__main__":
    plan = json.loads((ROOT / "starter_plan.json").read_text())
    assert set(INDEX) == {str(row["id"]) for row in plan}
    with tempfile.TemporaryDirectory() as directory:
        if sys.argv[1] == "--publish":
            publish(Path(directory), plan)
        else:
            export(Path(sys.argv[1]), Path(directory))
    print(len(INDEX), "HayBook basımı")
