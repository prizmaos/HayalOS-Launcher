"""Export the verified full editions once, outside APK assets. Never overwrite a published book."""
from concurrent.futures import ThreadPoolExecutor
import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.parse
import urllib.request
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


# Public-domain metadata can change; an old payload hash is an integrity
# constraint, not proof of permission to distribute newly recovered bytes.
WIKI_RIGHTS = {"Kategori:KM-Türkiye", "Kategori:KM-Türkiye-isimsiz",
               "Kategori:KM-eski", "Kategori:KM-serbest",
               "Kategori:Türkiye'de yayımlanan kamu malı eserler"}
WIKI_UNCERTAIN = {"Kategori:Lisans şablonu olmayan çeviriler",
                  "Kategori:Telif bilgisi bulunmayan maddeler",
                  "Kategori:Kaynaksız metinler"}
LIMIT = 40_000_000


def wiki_rights_allowed(requested, data):
    pages = data.get("query", {}).get("pages", [])
    if "continue" in data or len(pages) != 1:
        return False
    page = pages[0]
    categories = {item.get("title") for item in page.get("categories", [])}
    return (not page.get("missing", False) and page.get("ns") == 0
            and page.get("title") == requested.replace("_", " ").strip()
            and bool(categories & WIKI_RIGHTS)
            and not categories & WIKI_UNCERTAIN)


def public_metadata(url, host):
    request = urllib.request.Request(url, headers={"User-Agent": "HayalOS HayBook edition rights verification"})
    with urllib.request.urlopen(request, timeout=15) as response:
        endpoint = urllib.parse.urlsplit(response.geturl())
        if endpoint.scheme != "https" or endpoint.hostname != host:
            raise ValueError("Doğrulanmamış hak bilgisi adresi")
        data = response.read(512_001)
        if len(data) > 512_000:
            raise ValueError("Hak bilgisi boyutu aşıldı")
        return json.loads(data)


def require_original_rights(row):
    page = row.get("wikiPage")
    if page:
        if not isinstance(page, str) or len(page) > 240 or ":" in page or any(ord(ch) < 32 for ch in page):
            raise ValueError("Geçersiz Vikikaynak kimliği")
        url = "https://tr.wikisource.org/w/api.php?" + urllib.parse.urlencode(
            {"action": "query", "prop": "categories", "cllimit": 500,
             "format": "json", "formatversion": 2, "titles": page})
        if not wiki_rights_allowed(page, public_metadata(url, "tr.wikisource.org")):
            raise ValueError("Vikikaynak kamu malı beyanı doğrulanmadı")
    else:
        ident, language = row["id"], row["language"]
        if not isinstance(ident, int) or ident <= 0 or not re.fullmatch(r"[a-z]{2,3}", language):
            raise ValueError("Geçersiz Gutenberg kimliği")
        data = public_metadata(f"https://gutendex.com/books/{ident}", "gutendex.com")
        formats = data.get("formats", {})
        if not (data.get("id") == ident and data.get("copyright") is False
                and language in data.get("languages", [])
                and any(m == "text/plain" or m.startswith("text/plain;") for m in formats)):
            raise ValueError("Gutenberg kamu malı/metin kimliği doğrulanmadı")


def recover_from_verified_directory(target, missing, source):
    """Explicit owner backup only: never search other directories or change pins."""
    pins = pinned_files()
    if len(set(missing)) != len(missing) or not set(missing) <= pins.keys():
        raise ValueError("Geçersiz eksik basım seçimi")
    source = Path(source)
    if not source.is_dir() or source.resolve() == target.resolve():
        raise ValueError("Farklı bir mevcut kurtarma klasörü gerekli")
    ready = []
    for name in missing:
        candidate = source / name
        try:
            if candidate.is_symlink() or not candidate.is_file() or not 0 < candidate.stat().st_size <= LIMIT:
                continue
            with candidate.open("rb") as src:
                data = src.read(LIMIT + 1)
            if len(data) > LIMIT or hashlib.sha256(data).hexdigest() != pins[name]:
                print("::warning::Yedek basım özeti eşleşmedi:", name, flush=True)
                continue
            (target / name).write_bytes(data)
            ready.append(name)
        except OSError:
            print("::warning::Yedek basım okunamadı:", name, flush=True)
    return ready


def fetch_original(row):
    require_original_rights(row)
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


def publish(target, plan=None, verified_directory=None, original_apk=None):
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
    recovered = []
    if verified_directory is not None:
        recovered.extend(recover_from_verified_directory(target, missing, verified_directory))
    remaining = [name for name in missing if name not in recovered]
    if remaining:
        try:
            archive = Path(original_apk) if original_apk is not None else target / APK
            if original_apk is None:
                gh("download", "v4.4.0-ci.25", "--pattern", APK, "--dir", str(target))
            export(archive, target)
            recovered.extend(remaining)
        except (OSError, subprocess.CalledProcessError, ValueError, zipfile.BadZipFile, KeyError):
            print("::warning::Eski APK arşivi yok veya özeti farklı; yalnız özgün kaynakla birebir SHA eşleşen basımlar kurtarılacak.", flush=True)
            recovered.extend(recover_from_original_sources(target, plan, remaining))
    # Recheck every file immediately before publishing. Never clobber.
    # Hash identity alone does not establish rights, including owner backups.
    ids = {str(row["id"]): row for row in plan}
    if len(ids) != len(plan) or set(ids) != set(INDEX):
        raise ValueError("Basım planı katalogla eşleşmiyor")
    rows = {row["file"]: ids[key] for key, row in INDEX.items()}
    ready = []
    for name in recovered:
        if name not in missing or name in ready:
            raise ValueError("Beklenmeyen basım")
        file = target / name
        with file.open("rb") as src:
            if hashlib.file_digest(src, "sha256").hexdigest() != pins[name]:
                raise ValueError("Kurtarılan basım özeti değişti: " + name)
        try:
            require_original_rights(rows[name])
        except Exception:
            print("::warning::Hak bilgisi doğrulanamadı; basım yayımlanmadı:", name, flush=True)
            continue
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
    parser = argparse.ArgumentParser(description="Sabitlemesi doğrulanmış HayBook basımlarını kurtar")
    parser.add_argument("apk", nargs="?", type=Path)
    parser.add_argument("--publish", action="store_true")
    parser.add_argument("--verified-directory", type=Path, help="Sahip tarafından sağlanan birebir doğrulanabilir eski basım yedeği")
    parser.add_argument("--original-apk", type=Path, help="İsteğe bağlı özgün, SHA-256 sabitli eski APK yedeği")
    parser.add_argument("--audit-recovery-dir", type=Path, help="Yalnız yerel yedeği kontrol et; yayın ve ağ isteği yapma")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as directory:
        if args.audit_recovery_dir:
            ready = recover_from_verified_directory(Path(directory), list(pinned_files()), args.audit_recovery_dir)
            print(len(ready), "/", len(INDEX), "birebir SHA-256 eşleşen basım; yayın yapılmadı")
            print("Eşleşmeyen:", ", ".join(sorted(set(pinned_files()) - set(ready))))
            sys.exit(0 if len(ready) == len(INDEX) else 1)
        if args.publish:
            publish(Path(directory), plan, args.verified_directory, args.original_apk)
        elif args.apk:
            export(args.apk, Path(directory))
        else:
            parser.error("APK, --publish veya --audit-recovery-dir gerekli")
    print(len(INDEX), "HayBook basımı")
