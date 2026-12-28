"""Real Chromium PWA profile UI with static local server, no TV or credentials."""
from pathlib import Path
import json, threading, os
from http.server import ThreadingHTTPServer, SimpleHTTPRequestHandler
from playwright.sync_api import sync_playwright

root=Path("haycast-pwa").resolve()
calls=[]
class Handler(SimpleHTTPRequestHandler):
    def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(root),**kwargs)
    def log_message(self,*args):pass
    def do_GET(self):
        if self.path.split("?")[0] in ("/","/index.html","/manifest.webmanifest","/icon.svg","/sw.js"):return super().do_GET()
        self.send_error(404)
    def do_POST(self):calls.append(self.path);self.send_error(403)

server=ThreadingHTTPServer(("127.0.0.1",0),Handler)
threading.Thread(target=server.serve_forever,daemon=True).start()
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(headless=True,args=["--no-sandbox"],executable_path=os.getenv("HAYCAST_CHROMIUM") or None)
        page=browser.new_page(viewport={"width":390,"height":844},accept_downloads=True,service_workers="block")
        errors=[]
        page.on("pageerror",lambda e:errors.append(str(e)))
        page.goto(f"http://127.0.0.1:{server.server_port}/index.html")
        if page.locator("#haycastInstallNotice").is_visible():page.locator("#haycastInstallLater").click()
        prefkey="haycast_pwa_preferences_v2"
        customkey="haycast_custom_remote_v1"
        page.evaluate("localStorage.setItem('haycast_token_test_only','do-not-export')")
        def open_profile():
            page.locator("#pwaEdge").click()
            page.locator("#pwaPortableProfile").click()
            assert page.locator("#confirmPortableProfile").is_disabled()
        open_profile()
        with page.expect_download() as event:page.locator("#exportPortableProfile").click()
        download=event.value
        doc=json.loads(download.path().read_text())
        assert doc["kind"]=="haycast-remote-profile" and doc["version"]==1
        assert "do-not-export" not in json.dumps(doc)
        assert len(doc["buttons"])<=12 and "deviceShortcutSets" not in doc["preferences"]
        doc["preferences"]["size"]=125
        doc["preferences"]["style"]="frost"
        doc["preferences"]["followTvStyle"]=False
        doc["buttons"]=[{"action":"home","group":"navigation","label":"Ailem test <ok>","icon":"home","color":"gold"}]
        def select(x):
            page.locator("#portableProfileFile").set_input_files({"name":"profile.json","mimeType":"application/json","buffer":json.dumps(x).encode()})
        select(doc)
        page.locator("#confirmPortableProfile").wait_for()
        page.wait_for_function("!document.getElementById('confirmPortableProfile').disabled")
        assert "Ailem test <ok>" in page.locator("#portableProfileDetails").inner_text()
        assert page.locator("#portableProfileDetails ok").count()==0
        assert page.evaluate(f"localStorage.getItem('{customkey}')") is None
        assert page.evaluate("document.documentElement.dataset.keyStyle")!="frost"
        page.locator("#confirmPortableProfile").click()
        assert "Profil kaydedildi" in page.locator("#portableProfilePreview").inner_text()
        assert page.evaluate("document.documentElement.dataset.keyStyle")=="frost"
        assert page.evaluate(f"JSON.parse(localStorage.getItem('{prefkey}')).size")==125
        assert page.evaluate(f"JSON.parse(localStorage.getItem('{customkey}'))[0].label")=="Ailem test <ok>"
        assert page.evaluate("localStorage.getItem('haycast_token_test_only')")=="do-not-export"
        page.locator("#cancelPortableProfile").click()
        open_profile()
        invalid={**doc,"buttons":[{**doc["buttons"][0],"action":"shell"}]}
        select(invalid)
        page.wait_for_function("document.getElementById('portableProfilePreview').textContent.includes('geçersiz')")
        assert page.locator("#confirmPortableProfile").is_disabled()
        doc["preferences"]["size"]=135;select(doc)
        page.wait_for_function("!document.getElementById('confirmPortableProfile').disabled")
        page.evaluate(f"localStorage.setItem('{customkey}','[]')")
        page.locator("#confirmPortableProfile").click()
        assert "değişti" in page.locator("#portableProfilePreview").inner_text()
        assert page.evaluate(f"JSON.parse(localStorage.getItem('{prefkey}')).size")==125
        assert page.evaluate(f"localStorage.getItem('{customkey}')")=="[]"
        assert page.evaluate("document.documentElement.scrollWidth<=innerWidth+2")
        assert not calls,calls
        assert not errors,errors
        print("Actual Chromium: local export, review-before-save, live style switch, strict rejection, stale update blocking, no outgoing POST or page errors.")
        browser.close()
finally:server.shutdown();server.server_close()
