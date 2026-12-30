#!/usr/bin/env python3
"""Capture a signed release on a fresh emulator. Never clear an existing installation."""
import hashlib
import io
import json
import os
import re
import subprocess
import tempfile
import time
import zipfile
from datetime import datetime, timezone
from pathlib import Path

from PIL import Image, ImageStat
import release_ui as ui
from gallery_quality import visually_duplicate
from gallery_catalog import required_screens, TV_THEME_NAMES, PREMIUM_IDS, PWA_STYLES
from gallery_fixture import local_source, FILM, SERIES, TV, EPG_NOW, FILMS, SERIES_TITLES, TV_TITLES, WATCHED

APK = Path(os.environ["APK_PATH"])
PROFILE = os.environ["PROFILE"]
OUT = Path("captures") / PROFILE
OUT.mkdir(parents=True, exist_ok=False)
records = []
metadata = {}


def record(name, note, raw, **evidence):
    image = Image.open(io.BytesIO(raw)).convert("RGB")
    if min(image.size) < 320 or max(ImageStat.Stat(image).stddev) < 5:
        raise RuntimeError(f"Boş veya küçük ekran: {name}")
    original_width, original_height = image.size
    if not raw.startswith(b"\x89PNG\r\n\x1a\n"):
        raise RuntimeError(f"Orijinal PNG değil: {name}")
    image.thumbnail((1440, 1440))
    path = OUT / (name + ".webp")
    image.save(path, quality=88, method=6)
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    duplicate = None
    with Image.open(path) as encoded:
        for previous in records:
            with Image.open(OUT / previous["file"]) as prior:
                different_verified_pwa_styles = (evidence.get("pwa_style") and previous.get("pwa_style")
                    and evidence["pwa_style"] != previous["pwa_style"])
                if previous["sha256"] == digest or (not different_verified_pwa_styles and visually_duplicate(prior, encoded)):
                    duplicate = previous["file"]
                    break
    if duplicate:
        path.unlink(missing_ok=True)
        raise RuntimeError(f"Yinelenen veya görünüşte aynı ekran: {name} / {duplicate}")
    original = OUT / "raw" / (name + ".png")
    original.parent.mkdir(exist_ok=True)
    original.write_bytes(raw)
    records.append(dict(metadata, **evidence, file=path.name, note=note, sha256=digest,
                        original_file="raw/"+original.name, original_sha256=hashlib.sha256(raw).hexdigest(),
                        original_width=original_width, original_height=original_height,
                        captured_at=datetime.now(timezone.utc).isoformat(),
                        width=image.width, height=image.height))
    (OUT / "screenshots.json").write_text(json.dumps(records, indent=2, ensure_ascii=False))
    print("Kaydedildi", name, flush=True)


def shot(name, note, **evidence):
    time.sleep(1)
    focus = ui.shell("dumpsys", "window")
    if not re.search(r"mCurrentFocus=.*?\scom\.hayalos\.launcher/", focus):
        raise RuntimeError(f"HayalOS ön planda değil: {name}")
    record(name, note, subprocess.check_output(["adb", "exec-out", "screencap", "-p"], timeout=30), **evidence)


def page(name, note, labels, expected):
    ui.home()
    ui.wait(*labels, tap=True)
    ui.wait(*expected)
    shot(name, note)


def open_guide():
    ui.home()
    ui.shell("input", "keyevent", "KEYCODE_MENU")
    ui.wait("Uygulama ara", "Tüm uygulamalar", "Tümü")
    point = ui.locate(ui.tree(), ["HayPlayer"], prefer_clickable=True)
    if not point:
        raise RuntimeError("Uygulama üst menüsü görünmüyor")
    ui.shell("input", "swipe", *point, *point, 900)
    ui.wait("Ayar ara", "Ayarlar Merkezi", "Görünüm ve kişiselleştirme")
    ui.scroll_to("Yardım", tap=True, attempts=15)
    ui.wait("HAYALOS • KULLANIM KILAVUZU")


def guide_link(*labels):
    # Real user-facing quick shortcuts are horizontal on TV, and may wrap on phones.
    open_guide()
    ui.scroll_to("Hızlı bağlantılar",attempts=7)
    width,_ = map(int,re.findall(r"(\d+)x(\d+)",ui.shell("wm","size"))[-1])
    anchors = ("Kurulum sihirbazı","Ayarlar Merkezi","İzin merkezi","Kontrol merkezi",
               "Güncellemeler","Performans","Hakkımızda","Temalar","Tablo modu","İletişim","Modüller","Kumanda testi")
    for attempt in range(9):
        root = ui.tree()
        point = ui.locate(root,labels,prefer_clickable=True)
        if point:
            ui.shell("input","tap",*point)
            time.sleep(.6)
            return
        anchor = ui.locate(root,anchors,prefer_clickable=True)
        if not anchor:
            break
        ui.shell("input","swipe",int(width*.84),anchor[1],int(width*.19),anchor[1],440)
        time.sleep(.4)
    ui.scroll_to(*labels,tap=True,attempts=7)


def guide_page(name,note,labels,expected):
    guide_link(*labels)
    ui.wait(*expected)
    shot(name,note)


def theme_card(theme_id,title):
    guide_link("Temalar","Tema galerisi")
    ui.wait("Tema galerisi")
    width,_ = map(int,re.findall(r"(\d+)x(\d+)",ui.shell("wm","size"))[-1])
    tag = "hayal-theme-"+theme_id
    for attempt in range(12):
        root=ui.tree()
        if root is not None:
            cards=[n for n in root.iter("node") if (n.get("resource-id") or "").endswith(tag)]
            point=ui.locate(root,[title],prefer_clickable=True)
            if cards:
                x1,y1,x2,y2=map(int,re.findall(r"-?\d+",cards[0].get("bounds")))
                point=((x1+x2)//2,(y1+y2)//2)
            if point:
                ui.shell("input","tap",*point)
                time.sleep(.8)
                updated=ui.tree()
                if updated is not None:
                    # Theme InstallPage supplies selected semantics, but the
                    # test tag is not necessarily exposed as resource-id.
                    if ui.selected_theme(updated,title,tag):
                        ui.wait("Tamam",tap=True)
                        ui.home()
                        return
            anchor=ui.locate(root,("SEÇİLİ",*([t for _,t in TV_THEME_NAMES]),"HayalOS"))
            if anchor:
                ui.shell("input","swipe",int(width*.86),anchor[1],int(width*.17),anchor[1],470)
                time.sleep(.35)
                continue
        raise RuntimeError(f"Tema kartı seçilemedi: {title}")
    raise RuntimeError(f"Tema seçimi doğrulanamadı: {title}")


def extra_themes():
    if PROFILE != "tv": return
    for theme_id,title in TV_THEME_NAMES:
        theme_card(theme_id,title)
        name="theme-"+theme_id.removeprefix("skin-")
        shot(name,title+" • Ana ekran")
        if theme_id in PREMIUM_IDS:
            page(name+"-hayplayer",title+" • HayPlayer",["HayPlayer","Canlı TV"],["HAYPLAYER • KAYNAK MERKEZİ","Kaynaklar","Oynat / duraklat"])
            page(name+"-haybook",title+" • HayBook",["HayBook"],["Kütüphanem","Kitap veya yazar ara","Dijital Kütüphane"])
            page(name+"-haycast",title+" • HayCast",["HayCast"],["Video / müzik aç"])


def details(kind, title):
    fixture_title = {"movie":FILM,"series":SERIES,"live":TV}[kind]
    ui.open_named_detail(kind, fixture_title)
    time.sleep(2)
    shot(kind, title + " • Yerel örnek içerik ayrıntıları")


def player_controls():
    # Controls are hidden over full-screen playback; OK is the documented
    # player action, not a guessed coordinate.
    try:
        ui.wait("Kaynaklar", "HAYPLAYER • KAYNAK MERKEZİ", timeout=4)
    except RuntimeError:
        ui.shell("input", "keyevent", "KEYCODE_DPAD_CENTER")
        ui.wait("Kaynaklar", "HAYPLAYER • KAYNAK MERKEZİ")
    ui.wait("HayPlayer", "Kaynaklar", "HAYPLAYER • KAYNAK MERKEZİ")


def source_center():
    player_controls()
    if not ui.locate(ui.tree(),("HAYPLAYER • KAYNAK MERKEZİ",)):
        ui.wait("Kaynaklar",tap=True)
    ui.wait("HAYPLAYER • KAYNAK MERKEZİ")


def fill_url(label,value):
    # The application has its own TV keyboard gate; a real tap on a labelled
    # field releases readOnly. Reject any input that was not reflected in UI.
    ui.scroll_to(label,tap=True,attempts=10)
    ui.shell("input","text",value)
    ui.wait(value,timeout=10)
    # Back is safe only while the framework confirms the IME is showing.
    # Some TV AVDs use a physical keyboard and have no IME window.
    if "mInputShown=true" in ui.shell("dumpsys","input_method"):
        ui.shell("input","keyevent","KEYCODE_BACK")
    ui.wait("HAYPLAYER • KAYNAK MERKEZİ",timeout=10)


def import_local_source(fixture):
    ui.home()
    ui.wait("HayPlayer",tap=True)
    source_center()
    ui.wait("Kaynak ekle",tap=True)
    ui.wait("Kendi yayın adresini ekle")
    ui.scroll_to("Kaynak adı","Kişisel IPTV Kaynağım",tap=True,attempts=10)
    ui.shell("input","keyevent","KEYCODE_MOVE_END")
    ui.shell("input","keyevent",*(["KEYCODE_DEL"]*len("Kişisel IPTV Kaynağım")))
    ui.shell("input","text","HayalOS%sYerel%sOrnek")
    ui.wait("HayalOS Yerel Ornek",timeout=10)
    if "mInputShown=true" in ui.shell("dumpsys","input_method"):
        ui.shell("input","keyevent","KEYCODE_BACK")
    fill_url("M3U / JSON / HLS URL",fixture.base+"/gallery.m3u")
    fill_url("EPG / XMLTV adresi (isteğe bağlı)",fixture.base+"/guide.xml")
    ui.scroll_to("İçe aktar",tap=True,attempts=12)
    ui.wait("Kaynak eklemeden önce")
    # This follows the normal app UI. The fixture is our own unprotected
    # silent content, so no third-party rights are asserted.
    ui.wait("Onaylıyorum • Devam et",tap=True)
    deadline=time.monotonic()+70
    while time.monotonic()<deadline:
        root=ui.tree()
        if root is not None and not ui.locate(root,("HAYPLAYER • KAYNAK MERKEZİ",)):
            # importSourceFromCenter saves the source and home catalogue
            # before closing the modal. Do not force-stop during import.
            break
        time.sleep(.5)
    else:
        raise RuntimeError("Yerel kaynak gerçek içe aktarım işlemini tamamlamadı")
    ui.home()
    ui.find_card("live",TV,attempts=30)


def open_fixture_player(kind,title):
    ui.open_named_detail(kind,title)
    if kind=="live":
        ui.wait("Canlı izle",tap=True)
    elif kind=="series":
        ui.wait("Oynatıcıda bölüm seç","Devam et",tap=True)
    else:
        ui.wait("Oynat","Devam et",tap=True)
    player_controls()


def actual_history(fixture,title,number):
    open_fixture_player("movie",title)
    measurements=[]
    deadline=time.monotonic()+40
    while time.monotonic()<deadline:
        root=ui.tree()
        position=ui.measured_position(root)
        if position is None:
            player_controls()
        else:
            measurements.append(position)
            if len(measurements)>1 and measurements[-1]-measurements[0]>=2 and measurements[-1]>=6:
                break
        time.sleep(1)
    else:
        raise RuntimeError("Gerçek 90 saniyelik filmin ilerleyen konumu doğrulanamadı")
    with fixture.lock:
        if f"/film-{number:02}.mp4" not in fixture.successful_requests:
            raise RuntimeError("Gerçek yerel film sunucusundan oynatma isteği yok")
    ui.home()
    root=ui.wait_continue(title,timeout=60)
    return measurements,root


def home_proof(name,root):
    from xml.etree import ElementTree
    proof=OUT/"proof"
    proof.mkdir(exist_ok=True)
    xml=ElementTree.tostring(root,encoding="utf-8",xml_declaration=True)
    path=proof/(name+".xml");path.write_bytes(xml)
    # Evidence frames are original APK captures too. They are not promoted
    # as separate gallery pages when the same viewport already shows a rail.
    focus=ui.shell("dumpsys","window")
    if not re.search(r"mCurrentFocus=.*?\scom\.hayalos\.launcher/",focus):
        raise RuntimeError("Ana ekran kanıtı alınırken uygulama ön planda değil")
    raw=subprocess.check_output(["adb","exec-out","screencap","-p"],timeout=30)
    if not raw.startswith(b"\x89PNG\r\n\x1a\n"):
        raise RuntimeError("Ana ekran kanıt PNG'si okunamadı")
    (proof/(name+".png")).write_bytes(raw)
    return {"xml_file":"proof/"+path.name,"xml_sha256":hashlib.sha256(xml).hexdigest(),
            "png_file":"proof/"+name+".png","png_sha256":hashlib.sha256(raw).hexdigest()}


def populate_home(fixture):
    import_local_source(fixture)
    proof={}
    measurements={}
    for number,title in enumerate(WATCHED,1):
        positions,root=actual_history(fixture,title,number)
        measurements[title]=positions
        proof[f"continue-{number:02}"]=home_proof(f"continue-{number:02}",root)
    # Verify each distinct title actually appears in an on-screen source
    # card. Aggregate real visible cards across scrollable rail viewports.
    # No requirement that fifteen cards fit in a single phone viewport.
    for kind,titles in (("movie",FILMS),("series",SERIES_TITLES),("live",TV_TITLES)):
        for number,title in enumerate(titles,1):
            screen=f"{kind}-{number:02}"
            ui.home()
            root=ui.find_card(kind,title,attempts=24)
            proof[screen]=home_proof(screen,root)
    posters=fixture.require_posters(timeout=45)
    ui.home()
    for title in WATCHED: ui.wait_continue(title,timeout=60)
    ui.wait("ÖNE ÇIKAN")
    ui.wait("İzle","Şimdi İzle","Hemen İzle")
    root=ui.tree()
    if not all(ui.witnessed_continue(root,title) for title in WATCHED) or ui.locate(root,("Film ve dizi kaynakları",)):
        raise RuntimeError("Ana ekranın dört devam kartı veya öne çıkan afişi eksik")
    proof["hero"]=home_proof("hero",root)
    evidence={"hero_populated":True,
              "home_evidence":{"movie":list(FILMS),"series":list(SERIES_TITLES),"live":list(TV_TITLES),
                               "watched":list(WATCHED),"poster_responses":posters,
                               "playback_positions_seconds":measurements,
                               "proof":proof,
                               "source":"actual-app-import-local-owned-silent-media"}}
    shot("home","Ana ekran • beş gerçek yerel film/dizi/TV örneği ve dört gerçek devam kartı",**evidence)


def home_editing():
    ui.home()
    ui.find_card("movie",FILM,tap=True,long=True)
    ui.wait(FILM+" · Görünüm ayarları")
    shot("home-card-edit","Film kartı • gerçek uzun basma görünüm ayarları")
    ui.shell("input","keyevent","KEYCODE_BACK")
    ui.home()
    ui.scroll_to("İZLEMEYE DEVAM ET",tap=True)
    ui.wait("İZLEMEYE DEVAM ET — KART DÜZENİ")
    shot("home-continue-edit","İzlemeye devam et • kart düzeni")
    ui.shell("input","keyevent","KEYCODE_BACK")
    ui.home()
    ui.scroll_to("Film İzle")
    point=ui.locate(ui.tree(),("Film İzle",),prefer_clickable=True)
    if not point: raise RuntimeError("Film rafı başlığı görünmüyor")
    ui.shell("input","swipe",*point,*point,900)
    ui.wait("RAF VE KART GÖRÜNÜM STÜDYOSU")
    shot("home-shelf-edit","Film rafı • başlık, boyut ve görünüm stüdyosu")
    ui.shell("input","keyevent","KEYCODE_BACK")
    ui.home()
    root=ui.find_card("movie",FILM)
    _,height=map(int,re.findall(r"(\d+)x(\d+)",ui.shell("wm","size"))[-1])
    point=ui.category_above_card(root,"movie",FILM,"Tümü",height)
    if not point: raise RuntimeError("Film rafındaki gerçek kategori belirlenemedi")
    ui.shell("input","swipe",*point,*point,900)
    ui.wait("Tümü · Görünüm ayarları")
    ui.wait("CANLI ÖNİZLEME • DEĞİŞİKLİKLER ANINDA UYGULANIR")
    shot("home-category-edit","Film kategorisi • uzun basma görünüm ayarları")
    ui.shell("input","keyevent","KEYCODE_BACK")
    if PROFILE=="tv":
        ui.home()
        point=ui.dock_all_apps(ui.tree(),height)
        if not point:
            raise RuntimeError("TV dock Tümü düğmesinin yeri kesin doğrulanamadı")
        ui.shell("input","swipe",*point,*point,900)
        ui.wait("Dock görünüm ayarları")
        shot("home-dock-edit","Dock görünüm ayarları • uzun basma")
        ui.shell("input","keyevent","KEYCODE_BACK")


def player_pages(fixture):
    open_fixture_player("live",TV)
    ui.wait("Player ayarları","Ayarlar",tap=True)
    ui.wait("HayPlayer Ayarları")
    shot("player-settings","HayPlayer • oynatma ayarları")
    ui.wait("Görünüm",tap=True)
    ui.wait("HayPlayer arayüz tasarımı")
    shot("player-layout-settings","HayPlayer • görünüm ve türe özel düzenler")
    ui.shell("input","keyevent","KEYCODE_BACK")
    player_controls()
    ui.wait("EPG","Yayın akışı",tap=True)
    ui.wait("YAYIN AKIŞI")
    ui.wait(EPG_NOW,timeout=40)
    shot("player-epg","HayPlayer • gerçek yerel XMLTV rehberi")
    ui.shell("input","keyevent","KEYCODE_BACK")
    player_controls()
    try:
        ui.wait("Kaydet",tap=True,timeout=5)
    except RuntimeError:
        ui.wait("Araçlar",tap=True)
        ui.wait("Player araçları")
        ui.wait("Yayın",tap=True)
        ui.scroll_to("Yayını kaydet",tap=True,attempts=8)
    ui.wait("Kayıt merkezi • "+TV)
    shot("player-record","HayPlayer • kayıt merkezi (kayıt başlatılmadı)")
    ui.shell("input","keyevent","KEYCODE_BACK")
    source_center()
    for label,heading,name in (("Kaynaklar","Kaynak kitaplığın","player-source-library"),
                              ("Hazır kaynaklar","Yayın dizinleri ve kaynak adayları","player-source-ready"),
                              ("Kaynak ekle","Kendi yayın adresini ekle","player-source-add"),
                              ("Sağlık","Kaynak sağlık merkezi","player-source-health")):
        ui.wait(label,tap=True)
        ui.wait(heading)
        if label in ("Kaynaklar","Sağlık"):
            ui.wait("Kişisel",tap=True)
            ui.wait("HayalOS Yerel Ornek")
            ui.wait("TV 5 · Radyo 0 · Film 5 · Dizi 5 · EPG tanımlı")
        shot(name,"HayPlayer • "+label)
    ui.shell("input","keyevent","KEYCODE_BACK")


def select_player_layout(label):
    player_controls()
    ui.wait("Player ayarları","Ayarlar",tap=True)
    ui.wait("HayPlayer Ayarları")
    ui.wait("Görünüm",tap=True)
    ui.wait("HayPlayer arayüz tasarımı")
    ui.scroll_to(label,"✓ "+label,tap=True,attempts=12)
    ui.wait("✓ "+label)
    ui.shell("input","keyevent","KEYCODE_BACK")
    player_controls()


def player_layouts():
    if PROFILE!="tv":
        return
    open_fixture_player("live",TV)
    choices=(("Atlas","atlas"),("Prizma","prism"),("İmza","signature"),
             ("Sağ Kanal Listesi","html-right"),("Üç Sütunlu Sinema","html-theater"),
             ("İçeriğe Özel","context-tv"))
    for label,key in choices:
        select_player_layout(label)
        ui.wait(label,"HAYPLAYER  /  "+label.upper()+"  •  CANLI TV")
        ui.wait(TV)
        shot("player-"+key,"HayPlayer • "+label+" • gerçek yerel TV yayını")
    open_fixture_player("movie",FILM)
    ui.wait("HayalOS  ›  HayPlayer · Film")
    ui.wait(FILM)
    shot("player-context-film","HayPlayer • İçeriğe Özel • film")
    open_fixture_player("series",SERIES)
    ui.wait(SERIES+" S01E01",tap=True)
    player_controls()
    ui.wait("HayalOS  ›  HayPlayer · Dizi")
    ui.wait(SERIES+" S01E01")
    shot("player-context-series","HayPlayer • İçeriğe Özel • dizi ve gerçek bölümler")


def pwa():
    # The unpaired remote comes from the installed release's assets. No simulated TV.
    from functools import partial
    from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
    from threading import Thread
    from playwright.sync_api import sync_playwright
    with tempfile.TemporaryDirectory() as d, zipfile.ZipFile(APK) as archive, sync_playwright() as pw:
        for file in ("index.html", "sw.js", "manifest.webmanifest", "icon.svg"):
            (Path(d) / file).write_bytes(archive.read("assets/haycast/" + file))
        version = re.search(r'PREFIX \+ "(v\d+)"', (Path(d) / "sw.js").read_text())[1]
        with ThreadingHTTPServer(("127.0.0.1", 0), partial(SimpleHTTPRequestHandler, directory=d)) as http:
            Thread(target=http.serve_forever, daemon=True).start()
            browser = pw.chromium.launch()
            try:
                tab = browser.new_page(viewport={"width": 390, "height": 844})
                tab.goto(f"http://127.0.0.1:{http.server_port}/index.html")
                tab.locator("#numbers button").first.wait_for()
                tab.locator("[data-action=home]").first.wait_for()
                if tab.locator("#haycastInstallNotice").is_visible():
                    tab.locator("#haycastInstallLater").click()
                tab.wait_for_function("document.documentElement.dataset.keyStyle==='3d'")
                record("pwa", f"HayCast {version} • 3 boyutlu varsayılan • Chromium, eşleştirme öncesi", tab.screenshot(), pwa_style="3d")
                tab.locator("#inputToggle").click()
                tab.locator("#row1 button").first.wait_for()
                tab.locator("#inputFold").scroll_into_view_if_needed()
                record("pwa-keyboard", f"HayCast {version} • Klavye, Chromium", tab.screenshot())
                tab.locator("#inputToggle").click()
                tab.locator('[data-open="files"]').click()
                tab.locator("#fileInput").wait_for()
                record("pwa-files",f"HayCast {version} • Dosya gönder/al (eşleştirme öncesi)",tab.screenshot())
                tab.locator("#close").click()
                for style in PWA_STYLES:
                    tab.locator("#pwaEdge").click()
                    tab.locator("#pwaDrawer [data-open=settings]").click()
                    if tab.locator("#pref_followTvStyle").is_checked(): tab.locator("#pref_followTvStyle").uncheck()
                    tab.locator("#pref_style").select_option(style)
                    tab.locator("#savePwaPrefs").click()
                    tab.locator("#close").click()
                    tab.wait_for_function("(style)=>document.documentElement.dataset.keyStyle===style", arg=style)
                    tab.evaluate("window.scrollTo(0,0)")
                    record("pwa-"+style,f"HayCast {version} • {style} • Chromium, eşleştirme öncesi",tab.screenshot(),pwa_style=style)
            finally:
                browser.close()
                http.shutdown()


def capture_with_source(fixture):
    if "1" not in (ui.shell("getprop", "ro.kernel.qemu"), ui.shell("getprop", "ro.boot.qemu")) or ui.shell("pm", "path", ui.PACKAGE, check=False):
        raise RuntimeError("Boş bir emülatör gerekli")
    subprocess.run(["adb", "install", str(APK)], check=True, timeout=180)
    package = ui.shell("dumpsys", "package", ui.PACKAGE)
    version = re.search(r"versionName=(\S+)", package)[1]
    if version != os.environ["APK_VERSION"]:
        raise RuntimeError(f"Sürüm uyuşmazlığı: {version}")
    metadata.update(version=version, package=ui.PACKAGE, commit=os.environ["APK_SHA"],
                    apk_sha256=hashlib.sha256(APK.read_bytes()).hexdigest(),
                    device=PROFILE, android=ui.shell("getprop", "ro.build.version.release"))
    ui.launch()
    ui.setup(shot)
    populate_home(fixture)
    page("hayplayer", "HayPlayer", ["HayPlayer"], ["HAYPLAYER • KAYNAK MERKEZİ", "Kaynaklar", "Oynat / duraklat"])
    page("haybook", "HayBook", ["HayBook"], ["Kütüphanem", "Kitap veya yazar ara", "Dijital Kütüphane"])
    page("haycast", "HayCast", ["HayCast"], ["Video / müzik aç"])
    page("search", "Arama", ["Ara"], ["Uygulama adını yaz"])
    page("recent", "Açık uygulamalar", ["AÇIKLAR"], ["Açık pencereler ve uygulamalar", "Arka Plan ve Uygulama Yönetimi"])
    if PROFILE == "phone":
        pwa()
    ui.home()
    ui.shell("input", "keyevent", "KEYCODE_MENU")
    ui.wait("Uygulama ara", "Tüm uygulamalar", "Tümü")
    shot("apps", "Uygulama merkezi")
    # In the applications header a long press opens Settings.
    point = ui.locate(ui.tree(), ["HayPlayer"])
    if not point:
        raise RuntimeError("Uygulama üst menüsü görünmüyor")
    ui.shell("input", "swipe", *point, *point, 900)
    ui.wait("Ayar ara", "Tema galerisi")
    shot("settings", "Ayarlar")
    ui.scroll_to("Yardım", tap=True, attempts=15)
    ui.wait("HAYALOS • KULLANIM KILAVUZU")
    shot("guide", "Çevrimdışı kullanım kılavuzu")
    guide_link("İzin merkezi")
    ui.wait("İzin ve erişim merkezi")
    shot("permissions", "İzin ve erişim merkezi")
    details("movie", "FİLM")
    details("series", "DİZİ")
    details("live", "CANLI TV")
    home_editing()
    player_pages(fixture)
    player_layouts()
    guide_page("control","Kontrol merkezi",["Kontrol merkezi"],["Kontrol merkezi"])
    guide_page("updates","Güncelleme merkezi",["Güncellemeler"],["GÜNCELLEME MERKEZİ","Güncelleme merkezi"])
    guide_page("health","Sistem sağlık merkezi",["Performans","Sistem sağlık merkezi"],["Sistem sağlık merkezi","Cihaz hazırlık merkezi"])
    guide_page("about","Hakkımızda",["Hakkımızda"],["HAKKIMIZDA","HAYALOS LAUNCHER"])
    guide_page("contact","İletişim ve destek",["İletişim"],["İLETİŞİM VE DESTEK","İletişim ve destek","İletişim"])
    ui.scroll_to("Raporu incele",tap=True,attempts=15)
    ui.wait("Tanılama raporu önizlemesi")
    shot("diagnostics","Yerel, maskelenmiş tanılama önizlemesi")
    ui.wait("Vazgeç",tap=True)
    ui.home()
    ui.wait("HayCast",tap=True)
    ui.scroll_to("HAYCAST • DOSYA VE İÇERİK PAYLAŞIMI",attempts=20)
    shot("haycast-files","HayCast dosya ve bağlantı paylaşımı • eşleştirme öncesi")
    guide_page("themes","Tema galerisi",["Temalar"],["Tema galerisi"])
    guide_link("Temalar")
    ui.wait("Duvar kâğıdı",tap=True)
    ui.wait("Wallpaper Center","Duvar kâğıdı")
    shot("wallpaper","Duvar kâğıdı merkezi")
    guide_page("ambient","Hayal Galeri ve Uyku",["Tablo modu","Hayal Galeri"],["Hayal Galeri & Uyku"])
    ui.scroll_to("Galeriyi başlat",tap=True)
    deadline=time.monotonic()+20
    while time.monotonic()<deadline:
        if "AmbientGalleryActivity" in ui.shell("dumpsys","window"):
            break
        time.sleep(.5)
    else:
        raise RuntimeError("Gerçek galeri önizleme etkinliği açılmadı")
    shot("ambient-preview","Hayal Galeri • yerel özgün sanat önizlemesi")
    ui.shell("input","keyevent","KEYCODE_BACK")
    extra_themes()
    actual={r["file"].removesuffix(".webp") for r in records}
    expected=set(required_screens(PROFILE))
    if actual != expected:
        raise RuntimeError(f"Ekran seti eksik: {expected-actual}; fazla: {actual-expected}")


def main():
    if "1" not in (ui.shell("getprop", "ro.kernel.qemu"), ui.shell("getprop", "ro.boot.qemu")) or ui.shell("pm", "path", ui.PACKAGE, check=False):
        raise RuntimeError("Boş bir emülatör gerekli")
    with local_source() as fixture:
        capture_with_source(fixture)


if __name__ == "__main__":
    main()
