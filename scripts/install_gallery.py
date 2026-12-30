"""Install a complete, traceable screenshot set only after validating every image."""
import hashlib
import json
import os
import re
import shutil
import struct
from pathlib import Path
from gallery_catalog import required_screens
from xml.etree import ElementTree as ET
from release_ui import visible_card, witnessed_continue, locate
from gallery_fixture import FILMS, SERIES_TITLES, TV_TITLES, WATCHED, REQUIRED_POSTERS

TARGET = Path("app/src/main/assets/guide/captures")
WEB_TARGET = Path("docs/promotion/assets/captures")

def validate_populated_home(directory, row):
    evidence = row.get("home_evidence", {})
    if row.get("hero_populated") is not True or evidence.get("source") != "actual-app-import-local-owned-silent-media":
        raise ValueError("Dolu ana ekran kanıtı eksik")
    if (evidence.get("movie")!=list(FILMS) or evidence.get("series")!=list(SERIES_TITLES)
        or evidence.get("live")!=list(TV_TITLES) or evidence.get("watched")!=list(WATCHED)
        or set(evidence.get("poster_responses",[]))!=REQUIRED_POSTERS):
        raise ValueError("Ana ekran beş film/dizi/TV ve dört devam/poster kanıtı eksik")
    positions=evidence.get("playback_positions_seconds",{})
    if set(positions)!=set(WATCHED):
        raise ValueError("Dört gerçek film oynatma konumu kanıtı eksik")
    for values in positions.values():
        if (len(values)<2 or any(type(x)!=int or not 0<=x<=90 for x in values)
            or values[-1]-values[0]<2 or values[-1]<6):
            raise ValueError("Gerçek ilerleyen film konumu kanıtı eksik")
    manifest=evidence.get("proof",{})
    cards={f"{kind}-{i:02}":(kind,title)
           for kind,titles in (("movie",FILMS),("series",SERIES_TITLES),("live",TV_TITLES))
           for i,title in enumerate(titles,1)}
    history={f"continue-{i:02}":title for i,title in enumerate(WATCHED,1)}
    if set(manifest)!=set(cards)|set(history)|{"hero"}:
        raise ValueError("Ana ekran UI kanıt dosyaları eksik")
    trees={}
    for name,proof in manifest.items():
        for ext in ("xml","png"):
            expected=f"proof/{name}.{ext}"
            if proof.get(ext+"_file")!=expected:
                raise ValueError("Ana ekran kanıt dosyası adı geçersiz")
            data=(directory/expected).read_bytes()
            if hashlib.sha256(data).hexdigest()!=proof.get(ext+"_sha256"):
                raise ValueError("Ana ekran kanıt özeti uyuşmuyor")
            if ext=="xml":
                trees[name]=ET.fromstring(data)
            elif not data.startswith(b"\x89PNG\r\n\x1a\n"):
                raise ValueError("Ana ekran kanıt PNG'si geçersiz")
    for name,(kind,title) in cards.items():
        if not visible_card(trees[name],kind,title):
            raise ValueError("Gerçek ve dolu raf görünür değil: "+name)
    for name,title in history.items():
        if not witnessed_continue(trees[name],title):
            raise ValueError("Gerçek devam kartı eksik: "+title)
    if (not all(witnessed_continue(trees["hero"],title) for title in WATCHED)
        or not locate(trees["hero"],("ÖNE ÇIKAN",))
        or not locate(trees["hero"],("İzle","Şimdi İzle","Hemen İzle"))
        or locate(trees["hero"],("Film ve dizi kaynakları",))):
        raise ValueError("Ana ekranın dört gerçek devam kartı/afiş kanıtı eksik")


def validate_capture_set(root: Path, commit: str):
    if not re.fullmatch(r"[a-f0-9]{40}", commit):
        raise ValueError("Geçersiz APK commit kimliği")
    manifest, sources, apk_hashes, versions = [], {}, set(), set()
    for device in ("tv", "phone"):
        directory = root / ("gallery-" + device)
        rows = json.loads((directory / "screenshots.json").read_text())
        files = {name + ".webp" for name in required_screens(device)}
        if len(rows) != len(files) or {r["file"] for r in rows} != files:
            raise ValueError(f"Eksik veya yinelenen ekran ({device})")
        seen = set()
        for item in rows:
            row = dict(item)
            if row["device"] != device or row["commit"] != commit:
                raise ValueError("Kaynak veya cihaz uyuşmuyor")
            if not re.fullmatch(r"[a-f0-9]{64}", row["apk_sha256"]):
                raise ValueError("Geçersiz APK özeti")
            if not re.fullmatch(r"[a-f0-9]{64}", row["sha256"]):
                raise ValueError("Geçersiz ekran özeti")
            if row["sha256"] in seen:
                raise ValueError("Aynı ekran iki kez kaydedilmiş")
            seen.add(row["sha256"])
            if not row["version"] or not row["note"] or min(row["width"], row["height"]) < 320:
                raise ValueError("Çekim bilgileri eksik")
            apk_hashes.add(row["apk_sha256"])
            versions.add(row["version"])
            path = directory / row["file"]
            if hashlib.sha256(path.read_bytes()).hexdigest() != row["sha256"]:
                raise ValueError("Görüntü özeti uyuşmuyor")
            if row["file"] == "home.webp":
                validate_populated_home(directory,row)
            raw_name = "raw/" + path.stem + ".png"
            if row.get("original_file") != raw_name:
                raise ValueError("Orijinal ekran yolu eksik")
            raw = (directory/raw_name).read_bytes()
            if (not raw.startswith(b"\x89PNG\r\n\x1a\n") or len(raw)<33
                or hashlib.sha256(raw).hexdigest()!=row.get("original_sha256")
                or struct.unpack(">II",raw[16:24])!=(row.get("original_width"),row.get("original_height"))):
                raise ValueError("Orijinal PNG bütünlüğü uyuşmuyor")
            row["file"] = device + "-" + path.name
            sources[row["file"]] = path
            manifest.append(row)
    if len(apk_hashes) != 1 or len(versions) != 1:
        raise ValueError("Farklı APK'lardan galeri oluşturulamaz")
    return manifest, sources

def render_gallery(manifest, target):
    lines = [f'**{manifest[0]["version"]}** · APK commit `{manifest[0]["commit"][:8]}` · [Çekim ve bütünlük bilgileri]({target}/index.json)', ""]
    for device, label, width in (("tv","Android TV","520"),("phone","Telefon ve PWA","215")):
        rows = [row for row in manifest if row["device"] == device]
        lines += [f"### {label}", ""]
        # Show a preview of each primary interface, and retain all real screen links.
        featured = ("home","hayplayer","haybook","haycast","settings","health","ambient-preview") if device=="tv" else ("home","pwa","pwa-keyboard","pwa-files","pwa-nova-command","pwa-mosaic-pro","pwa-ivory-lounge")
        for name in featured:
            row = next(r for r in rows if r["file"] == f"{device}-{name}.webp")
            lines += [f'<a href="{target}/{row["file"]}"><img src="{target}/{row["file"]}" width="{width}" alt="{row["note"]}"></a>']
        lines += ["", "<details>", f"<summary>Tüm {len(rows)} ekranı göster</summary>", ""]
        for row in rows:
            lines += [f'[{row["note"]}]({target}/{row["file"]}) · {row["captured_at"][:10]} UTC  ']
        lines += ["", "</details>", ""]
    return "\n".join(lines)

def install_capture_files(target, manifest, sources):
    target.mkdir(parents=True, exist_ok=True)
    prior_index = target / "index.json"
    prior_names = set()
    if prior_index.is_file():
        prior_names = {r["file"] for r in json.loads(prior_index.read_text())
            if re.fullmatch(r"(tv|phone)-[a-z0-9-]+\.webp",r.get("file",""))}
    for name,path in sources.items():
        shutil.copyfile(path,target/name)
    for obsolete in prior_names - sources.keys():
        (target/obsolete).unlink(missing_ok=True)
    prior_index.write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+"\n")


def main():
    manifest, sources = validate_capture_set(Path("gallery"), os.environ["APK_SHA"])
    readme = Path("README.md")
    updated, count = re.subn(r"(?s)(?<=<!-- gallery-start -->).*?(?=<!-- gallery-end -->)",
        lambda _: "\n"+render_gallery(manifest,TARGET)+"\n", readme.read_text())
    if count != 1: raise ValueError("README galeri alanı eksik")
    # No published file changes until the full manifest + README replacement are validated.
    install_capture_files(TARGET, manifest, sources)
    install_capture_files(WEB_TARGET, manifest, sources)
    readme.write_text(updated)

if __name__ == "__main__": main()
