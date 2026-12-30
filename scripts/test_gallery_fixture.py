import unittest
from datetime import datetime, timezone
from xml.etree import ElementTree as ET
from gallery_fixture import m3u, xmltv, FILM, SERIES, TV, EPG_NOW, LocalFixture, MEDIA, REQUIRED_POSTERS, FILMS, SERIES_TITLES, TV_TITLES, WATCHED
from release_ui import visible_card, witnessed_continue, selected_theme, measured_position, category_above_card, dock_all_apps

class LocalFixtureTest(unittest.TestCase):
    def test_playlist_has_actual_local_typed_entries_and_artwork(self):
        base="http://10.0.2.2:8123"
        playlist=m3u(base)
        self.assertEqual(playlist.count("#EXTINF:"),len(MEDIA))
        for kind,count in (("live",5),("movie",5),("series",10)):
            self.assertEqual(playlist.count(f'tvg-type="{kind}"'),count)
        self.assertEqual(len(set(FILMS+SERIES_TITLES+TV_TITLES)),15)
        self.assertEqual(len(set(WATCHED)),4)
        self.assertEqual(len({file for kind,_,_,file,_,_ in MEDIA if kind=="live"}),5)
        for _,_,title,file,poster,_ in MEDIA:
            self.assertIn(title,playlist)
            self.assertIn(base+"/"+file,playlist)
            self.assertIn(base+"/"+poster,playlist)
        self.assertNotIn("https://",playlist)
    def test_epg_references_local_channels_and_current_program(self):
        raw=xmltv(datetime(2026,12,30,12,tzinfo=timezone.utc))
        root=ET.fromstring(raw)
        p=root.findall("programme")
        self.assertEqual(len(p),10)
        self.assertTrue(any(x.findtext("title")==EPG_NOW for x in p))
        self.assertEqual({x.get("channel") for x in p},{x.get("id") for x in root.findall("channel")})
    def test_only_actual_source_response_status_counted(self):
        f=LocalFixture("http://10.0.2.2:8123")
        for name in REQUIRED_POSTERS:
            f.mark(name,200)
        f.mark("/missing.png",404)
        self.assertEqual(len(f.require_posters(timeout=1)),15)
        self.assertNotIn("/missing.png",f.successful_requests)

class PositiveUITest(unittest.TestCase):
    def test_heading_or_blank_card_cannot_pass(self):
        root=ET.fromstring('<hierarchy><node package="com.hayalos.launcher" text="Filmler" bounds="[0,0][200,100]"/><node package="com.hayalos.launcher" resource-id="hayal-card-movie" text="Henüz içerik yok" bounds="[0,0][200,100]"/></hierarchy>')
        self.assertIsNone(visible_card(root,"movie",FILM))
        self.assertFalse(witnessed_continue(root,FILM))
    def test_card_and_continue_require_exact_kind_and_real_action(self):
        root=ET.fromstring(f'<hierarchy><node package="com.hayalos.launcher" resource-id="hayal-card-movie" content-desc="{FILM}" bounds="[10,10][200,100]" clickable="true"><node text="Devam et"/></node></hierarchy>')
        self.assertIsNotNone(visible_card(root,"movie",FILM))
        self.assertIsNone(visible_card(root,"series",FILM))
        self.assertTrue(witnessed_continue(root,FILM))
        self.assertFalse(witnessed_continue(root,TV))

    def test_selected_theme_without_resource_id_still_requires_exact_selection(self):
        root=ET.fromstring('<hierarchy><node package="com.hayalos.launcher" selected="true" text="Doğa, SEÇİLİ"/></hierarchy>')
        self.assertTrue(selected_theme(root,"Doğa","hayal-theme-skin-nature"))
        self.assertFalse(selected_theme(root,"Uzay","hayal-theme-skin-space"))
    def test_real_seek_position_not_confused_with_status_clock(self):
        root=ET.fromstring('<hierarchy><node package="com.hayalos.launcher" text="00:12" bounds="[10,20][40,40]"/><node package="com.hayalos.launcher" text="00:08" bounds="[10,900][40,940]"/><node package="com.hayalos.launcher" text="01:30" bounds="[900,900][960,940]"/></hierarchy>')
        self.assertEqual(measured_position(root),8)
    def test_home_metadata_flag_alone_insufficient(self):
        from install_gallery import validate_populated_home
        from pathlib import Path
        with self.assertRaisesRegex(ValueError,"kanıtı eksik"):
            validate_populated_home(Path("."),{"hero_populated":True})

    def test_category_and_dock_only_match_observed_unambiguous_regions(self):
        root=ET.fromstring(f'<hierarchy><node package="com.hayalos.launcher" resource-id="hayal-card-movie" content-desc="{FILM}" bounds="[10,400][200,500]" clickable="true"/><node package="com.hayalos.launcher" enabled="true" clickable="true" text="Tümü" bounds="[10,350][100,385]"/><node package="com.hayalos.launcher" enabled="true" clickable="true" text="Tümü" bounds="[10,940][100,980]"/></hierarchy>')
        self.assertEqual(category_above_card(root,"movie",FILM,"Tümü",1000),(55,367))
        self.assertEqual(dock_all_apps(root,1000),(55,960))
        self.assertIsNone(category_above_card(root,"series",FILM,"Tümü",1000))

if __name__=="__main__": unittest.main()
