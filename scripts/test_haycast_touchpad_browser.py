"""Real Chromium, local mock TV: tuned swipe requests and page-owned transfer navigation guard."""
from pathlib import Path
import base64,hashlib,json,os,threading
from http.server import ThreadingHTTPServer,SimpleHTTPRequestHandler
from playwright.sync_api import sync_playwright

root=Path("haycast-pwa").resolve()
requests=[]
started=threading.Event()
release=threading.Event()
# Mirror the real TV transfer API contract, including exact bytes and SHA-256.
transfer_id="7"*32
expected_data=b"abc"
expected_hash=hashlib.sha256(expected_data).hexdigest()
received_data=bytearray()
completed=threading.Event()
class Handler(SimpleHTTPRequestHandler):
    def __init__(self,*args,**kwargs):super().__init__(*args,directory=str(root),**kwargs)
    def log_message(self,*args):pass
    def reply(self,obj,code=200):
        data=json.dumps(obj).encode();self.send_response(code);self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(data)));self.end_headers();self.wfile.write(data)
    def do_GET(self):
        path=self.path.split("?")[0]
        if path=="/pairing-status":return self.reply({"approved":True,"connected":True,"scopes":["remote","apps","media"],"token":"mock-token"})
        if path=="/status":return self.reply({"title":"Test TV","playing":False,"page":"home","volumePercent":50,"controlsLocked":False})
        if path=="/installed-apps":return self.reply({"items":[]})
        if path=="/transfer/status":return self.reply({"ok":True,"active":[],"completed":[]})
        return super().do_GET()
    def do_POST(self):
        path=self.path.split("?")[0];body=json.loads(self.rfile.read(int(self.headers.get("Content-Length",0))) or b"{}");requests.append((path,body))
        if path=="/transfer/start":
            if (body.get("name")!="guard-test.txt" or body.get("size")!=len(expected_data)
                or body.get("sha256")!=expected_hash or body.get("resumeId") not in ("",transfer_id)):
                return self.reply({"ok":False,"error":"invalid mock start"},400)
            started.set()
            if not release.wait(5):return self.reply({"ok":False,"error":"mock release timeout"},504)
            return self.reply({"ok":True,"id":transfer_id,"offset":len(received_data),"integrity":True})
        if path=="/transfer/chunk":
            try:chunk=base64.b64decode(body.get("data",""),validate=True)
            except (ValueError,TypeError):return self.reply({"ok":False,"error":"invalid mock chunk"},400)
            if (body.get("id")!=transfer_id or body.get("offset")!=len(received_data)
                or not chunk or len(received_data)+len(chunk)>len(expected_data)):
                return self.reply({"ok":False,"error":"invalid mock chunk offset"},400)
            received_data.extend(chunk)
            return self.reply({"ok":True,"received":len(received_data),"total":len(expected_data)})
        if path=="/transfer/complete":
            if (body.get("id")!=transfer_id or bytes(received_data)!=expected_data
                or hashlib.sha256(received_data).hexdigest()!=expected_hash):
                return self.reply({"ok":False,"error":"mock content verification failed"},400)
            completed.set()
            return self.reply({"ok":True,"name":"guard-test.txt","bytes":len(received_data)})
        return self.reply({"ok":True})
server=ThreadingHTTPServer(("127.0.0.1",0),Handler);threading.Thread(target=server.serve_forever,daemon=True).start()
try:
    with sync_playwright() as p:
        browser=p.chromium.launch(headless=True,args=["--no-sandbox"],executable_path=os.getenv("HAYCAST_CHROMIUM") or None)
        page=browser.new_page(viewport={"width":390,"height":844},service_workers="block")
        errors=[];page.on("pageerror",lambda e:errors.append(str(e)))
        page.goto(f"http://127.0.0.1:{server.server_port}/index.html?token=mock-token")
        if page.locator("#haycastInstallNotice").is_visible():page.locator("#haycastInstallLater").click()
        page.wait_for_function("document.getElementById('remoteFeedback').textContent.includes('Test TV') || document.getElementById('remoteFeedback').textContent.includes('TV bağlı')")
        page.locator("#pwaEdge").click();page.locator('[data-open="settings"]').first.click();page.get_by_role("button",name="Klavye / Fare",exact=True).click()
        page.locator("#pref_swipeScale").fill("150")
        page.locator("#pref_swipeBoost").fill("50")
        page.locator("#pref_swipeDuration").fill("480")
        page.locator("#pref_swipeReverse").check()
        page.locator("#pref_twoFingerContext").uncheck()
        page.locator("#savePwaPrefs").click()
        page.wait_for_function("JSON.parse(localStorage.getItem('haycast_pwa_preferences_v2')).swipeDuration===480")
        page.locator("#close").click()
        if page.locator("#inputFold").is_hidden():page.locator("#inputToggle").click()
        pad=page.locator("#touchpad")
        pad.scroll_into_view_if_needed();b=pad.bounding_box();assert b
        x=b["x"]+b["width"]*.5;y1=b["y"]+b["height"]*.4;y2=b["y"]+b["height"]*.6
        with page.expect_response(lambda r:"/swipe" in r.url and r.request.method=="POST") as event:
            page.mouse.move(x,y1);page.mouse.down();page.mouse.move(x,y2,steps=5);page.mouse.up()
        assert event.value.ok
        swipe=[body for path,body in requests if path=="/swipe"][-1]
        assert swipe["duration"]==480 and swipe["y2"]<swipe["y1"]-.2,swipe
        taps_before=sum(path=="/tap" for path,_ in requests)
        for id_,kind in [(71,"pointerdown"),(72,"pointerdown"),(72,"pointerup"),(71,"pointerup")]:
            pad.dispatch_event(kind,{"pointerId":id_,"pointerType":"touch","clientX":x,"clientY":y1,"bubbles":True,"cancelable":True})
        page.wait_for_timeout(500)
        assert sum(path=="/tap" for path,_ in requests)==taps_before
        # Mock the browser clipboard, never inspect the host's actual clipboard.
        page.evaluate("Object.defineProperty(navigator,'clipboard',{configurable:true,value:{readText:()=>Promise.resolve('local test text')}})")
        texts_before=sum(path=="/text" for path,_ in requests)
        page.locator("#pasteClipboard").click()
        page.wait_for_function("document.getElementById('text').value==='local test text'")
        assert sum(path=="/text" for path,_ in requests)==texts_before
        with page.expect_response(lambda r:"/text" in r.url and r.request.method=="POST"):
            page.locator("#sendtext").click()
        page.wait_for_function("document.getElementById('text').value===''")
        assert [body for path,body in requests if path=="/text"][-1]["text"]=="local test text"
        page.evaluate("Object.defineProperty(navigator,'clipboard',{configurable:true,value:{readText:()=>new Promise(resolve=>window.testClipboardResolve=resolve)}})")
        page.locator("#pasteClipboard").click()
        page.locator("#text").fill("new draft")
        page.evaluate("window.testClipboardResolve('old clipboard text')")
        page.wait_for_timeout(200)
        assert page.locator("#text").input_value()=="new draft"
        assert sum(path=="/text" for path,_ in requests)==texts_before+1
        # Navigation guard is tested by dispatching a cancelable event in the real DOM,
        # not by claiming an actual browser-controlled exit prompt was shown.
        probe="(()=>{const e=new Event('beforeunload',{cancelable:true});window.dispatchEvent(e);return e.defaultPrevented})()"
        assert page.evaluate(probe) is False
        page.locator('[data-open="files"]').first.click()
        page.locator("#fileInput").set_input_files({"name":"guard-test.txt","mimeType":"text/plain","buffer":b"abc"})
        page.wait_for_function("!document.getElementById('sendFileBtn').disabled")
        page.locator("#sendFileBtn").click()
        assert started.wait(4),"mock upload was not started"
        assert page.evaluate(probe) is True
        release.set()
        page.wait_for_function("document.getElementById('fileProgress').value===100")
        page.wait_for_function("!(()=>{const e=new Event('beforeunload',{cancelable:true});window.dispatchEvent(e);return e.defaultPrevented})()")
        assert completed.is_set() and bytes(received_data)==expected_data
        assert [path for path,_ in requests if path.startswith("/transfer/")]==["/transfer/start","/transfer/chunk","/transfer/complete"]
        assert "bütünlük doğrulandı" in page.locator("#dialogStatus").inner_text()
        assert not errors,errors
        print("Actual Chromium mock TV: saved touchpad settings control real swipe JSON; disabled two-finger tap sends nothing; clipboard requires manual send and protects changed draft; active upload guards navigation and completed upload releases it.")
        browser.close()
finally:release.set();server.shutdown();server.server_close()
