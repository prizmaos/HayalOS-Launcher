"""One authoritative checklist for signed APK screenshot capture and publishing."""
BASE_SCREENS = (
    "home","home-card-edit","home-continue-edit","home-shelf-edit","home-category-edit","movie","series","live","hayplayer","haybook","haycast","settings","apps","search","recent",
    "player-settings","player-layout-settings","player-epg","player-record","player-source-library","player-source-ready","player-source-add","player-source-health",
    "guide","permissions","control","updates","health","about","contact","diagnostics","themes","wallpaper","ambient","ambient-preview","haycast-files",
)
PLAYER_STYLE_SCREENS = ("home-dock-edit","player-atlas","player-prism","player-signature","player-html-right","player-html-theater","player-context-tv","player-context-film","player-context-series")
SETUP_SCREENS = tuple(f"kurulum-{i:02}" for i in range(1,11))
TV_THEME_NAMES = (
    ("skin-nature","Doğa"),("skin-islamic","İslami"),("skin-space","Uzay"),
    ("skin-aurora-glass","Kuzey Işığı Camı"),("skin-obsidian-cinema","Obsidyen Sinema"),
    ("skin-solar-luxe","Güneş Işıltısı"),("skin-nova-command","Yıldız Komuta"),
    ("skin-mosaic-pro","Mozaik"),("skin-ivory-lounge","Fildişi Salonu"),
    ("skin-aurora-tv","Kuzey Işığı TV"),("skin-gold-vista","Altın Manzara"),
    ("skin-web-aurora-experience","Kuzey Işığı Deneyimi"),("skin-web-signature-studio","İmza Stüdyosu"),
    ("skin-eclipse-orbit","Tutulma Yörüngesi"),
    ("skin-terra-atelier","Toprak Atölyesi"),
    ("skin-gold-aurora","Altın Şafak"),
    ("skin-sky-cloud","Bulut Gökyüzü"),
    ("skin-neon-circuit","Neon Devre"),
    ("skin-grand-theater","Büyük Perde"),
)
PREMIUM_IDS = tuple(id for id, _ in TV_THEME_NAMES)
PWA_STYLES = ("flat","glass","orbit","mosaic","frost","nova-command","mosaic-pro","ivory-lounge")
def required_screens(device):
    if device not in ("tv","phone"): raise ValueError(f"Unknown capture target: {device}")
    common = BASE_SCREENS + SETUP_SCREENS
    if device == "tv":
        return common + PLAYER_STYLE_SCREENS + tuple("theme-"+id.removeprefix("skin-") for id,_ in TV_THEME_NAMES) + tuple(
            "theme-"+id.removeprefix("skin-")+"-"+section for id in PREMIUM_IDS for section in ("hayplayer","haybook","haycast"))
    return common + ("pwa","pwa-keyboard","pwa-files") + tuple("pwa-"+style for style in PWA_STYLES)


CAPTURE_ONLY = frozenset({
    "README.md",
    ".github/workflows/capture-app-screenshots.yml",
    "scripts/capture-app-screenshots.py", "scripts/gallery_catalog.py",
    "scripts/gallery_fixture.py", "scripts/install_gallery.py",
    "scripts/release_ui.py", "scripts/test_gallery_contract.py",
    "scripts/test_gallery_fixture.py",
})


def capture_compatible(paths):
    """A previously signed APK remains current only across documentation or
    precisely these capture-only tool edits, never a product/build change."""
    return all(path in CAPTURE_ONLY or path.startswith("docs/") for path in paths)


def verify_apk_source(commit):
    import re
    import subprocess
    if not re.fullmatch(r"[a-f0-9]{40}",commit):
        raise ValueError("Geçersiz APK kaynak commit'i")
    files=subprocess.check_output(["git","diff","--name-only","-z",commit,"HEAD"]).decode("utf-8").split("\0")
    paths=[path for path in files if path]
    if not capture_compatible(paths):
        raise RuntimeError("Güncel uygulama kaynağı imzalı APK'dan farklı: "+str([p for p in paths if not capture_compatible([p])]))
    print("APK source identity: only capture/documentation changes",len(paths))


if __name__=="__main__":
    import sys
    if len(sys.argv)!=2:
        raise SystemExit("Usage: gallery_catalog.py <verified APK commit>")
    verify_apk_source(sys.argv[1])
