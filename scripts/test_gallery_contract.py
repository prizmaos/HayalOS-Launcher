"""Verify the real capture/installation contract without fabricating screenshots."""
from pathlib import Path
import unittest
class GalleryContractTest(unittest.TestCase):
    def test_readme_has_single_managed_gallery(self):
        source=Path("README.md").read_text()
        self.assertEqual(source.count("<!-- gallery-start -->"),1)
        self.assertEqual(source.count("<!-- gallery-end -->"),1)
    def test_capture_and_installer_share_section_manifest(self):
        import gallery_catalog as c
        for name in ("about","contact","updates","health","control","ambient","themes","wallpaper","hayplayer","haybook","haycast"):
            self.assertIn(name,c.required_screens("tv"))
            self.assertIn(name,c.required_screens("phone"))
        self.assertEqual(len(c.TV_THEME_NAMES),19)  # main layout is already captured as home
        for theme_id,_ in c.TV_THEME_NAMES:
            for section in ("hayplayer","haybook","haycast"):
                self.assertIn("theme-"+theme_id.removeprefix("skin-")+"-"+section,c.required_screens("tv"))
        for mode in ("player-atlas","player-prism","player-signature","player-context-film","player-context-series","player-context-tv","player-html-right","player-html-theater"):
            self.assertIn(mode,c.required_screens("tv"))
        self.assertIn("home-dock-edit",c.required_screens("tv"))
        self.assertNotIn("home-dock-edit",c.required_screens("phone"))
        for panel in ("live","home-card-edit","home-continue-edit","home-shelf-edit","home-category-edit","player-layout-settings","player-epg","player-record","player-source-library","player-source-ready","player-source-add","player-source-health"):
            self.assertIn(panel,c.required_screens("tv"))
            self.assertIn(panel,c.required_screens("phone"))
        for style in ("flat","glass","ivory-lounge"):
            self.assertIn("pwa-"+style,c.required_screens("phone"))
        self.assertNotIn("pwa",c.required_screens("tv"))
        self.assertEqual(len(c.required_screens("tv")),len(set(c.required_screens("tv"))))
        self.assertIn("from gallery_catalog import",Path("scripts/install_gallery.py").read_text())
        self.assertIn("from gallery_catalog import",Path("scripts/capture-app-screenshots.py").read_text())
    def test_capture_tool_update_does_not_relabel_stale_apk(self):
        import gallery_catalog as c
        self.assertTrue(c.capture_compatible(["docs/promotion/index.html","scripts/gallery_fixture.py","README.md"]))
        for path in ("app/src/main/AndroidManifest.xml","app/build.gradle.kts","gradle.properties","component-api/build.gradle.kts","scripts/release_sequence.py"):
            self.assertFalse(c.capture_compatible([path]))

    def test_release_selection_accepts_manual_published_main_and_checks_runtime(self):
        text=Path(".github/workflows/capture-app-screenshots.yml").read_text()
        self.assertNotIn("event=push&status=success",text)
        self.assertEqual(text.count('select(.event=="push" or .event=="workflow_dispatch")'),2)
        self.assertEqual(text.count("HayalOS Doğrulanmış Sürüm Yayını"),2)
        self.assertEqual(text.count("Android 13 Release APK Çalışma Zamanı Testi"),2)
        self.assertIn('"$latest_sha" != "$APK_SHA"',text)

    def test_install_verifies_before_update_and_keeps_source_provenance(self):
        s=Path("scripts/install_gallery.py").read_text()
        self.assertIn('validate_capture_set',s)
        self.assertIn('apk_sha256',s)
        self.assertIn('sha256',s)
        self.assertIn("gallery-start",s)

class GalleryValidationTest(unittest.TestCase):
    def test_incomplete_capture_does_not_validate(self):
        import tempfile,json
        from install_gallery import validate_capture_set
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            (root/"gallery-tv").mkdir()
            (root/"gallery-tv/screenshots.json").write_text("[]")
            with self.assertRaisesRegex(ValueError,"Eksik"):
                validate_capture_set(root,"a"*40)

if __name__=="__main__": unittest.main()
