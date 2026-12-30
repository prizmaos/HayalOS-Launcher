"""Owned, silent local media for exercising the *real* signed-APK import and playback flow.

No provider credentials, catalogue injection, third-party streams, or fabricated
screenshots. All content is explicitly labelled local example media; Android
emulator's documented host alias reaches the loopback-only server.
"""
from contextlib import contextmanager
from datetime import datetime, timedelta, timezone
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread, Lock
from xml.etree import ElementTree as ET
import subprocess
import tempfile
import time

FILMS = tuple(f"Yerel Ornek Film {i:02}" for i in range(1,6))
SERIES_TITLES = tuple(f"Yerel Ornek Dizi {i:02}" for i in range(1,6))
TV_TITLES = tuple(f"Yerel Ornek TV {i:02}" for i in range(1,6))
# Main theme uses four Continue cards by default; fill every one from
# actual playback instead of keeping an empty slot.
WATCHED = FILMS[:4]
FILM, SERIES, TV = FILMS[0], SERIES_TITLES[0], TV_TITLES[0]
EPG_NOW = "Yerel Ornek Program"
FIELD_URL = "M3U / JSON / HLS URL"
HOST_ALIAS = "10.0.2.2"

MEDIA = (
    tuple(("movie","Film",title,f"film-{i:02}.mp4",f"film-{i:02}.png","")
          for i,title in enumerate(FILMS,1))
    + tuple(("series","Diziler",title+f" S01E{episode:02}",
             f"series-{i:02}-{episode:02}.mp4",f"series-{i:02}-{episode:02}.png","")
            for i,title in enumerate(SERIES_TITLES,1) for episode in (1,2))
    + tuple(("live","Canli TV",title,f"live-{i:02}/index.m3u8",f"tv-{i:02}.png",f"hayal-fixture-{i:02}")
            for i,title in enumerate(TV_TITLES,1))
)
REQUIRED_POSTERS = frozenset(
    [f"/film-{i:02}.png" for i in range(1,6)]
    + [f"/series-{i:02}-01.png" for i in range(1,6)]
    + [f"/tv-{i:02}.png" for i in range(1,6)]
)

def m3u(base):
    result = ["#EXTM3U"]
    for kind, group, title, file, poster, channel in MEDIA:
        result += [f'#EXTINF:-1 tvg-type="{kind}" group-title="{group}" tvg-logo="{base}/{poster}" tvg-id="{channel}",{title}',
                   f"{base}/{file}"]
    return "\n".join(result)+"\n"

def xmltv(now):
    root=ET.Element("tv", {"generator-info-name":"HayalOS owned local example"})
    for i,title in enumerate(TV_TITLES,1):
        channel=f"hayal-fixture-{i:02}"
        c=ET.SubElement(root,"channel",id=channel)
        ET.SubElement(c,"display-name").text=title
        for start, stop, programme in ((now-timedelta(minutes=10),now+timedelta(minutes=30),EPG_NOW),
                                        (now+timedelta(minutes=30),now+timedelta(minutes=90),"Yerel Sonraki Program")):
            p=ET.SubElement(root,"programme",channel=channel,start=start.strftime("%Y%m%d%H%M%S +0000"),stop=stop.strftime("%Y%m%d%H%M%S +0000"))
            ET.SubElement(p,"title",lang="tr").text=programme
            ET.SubElement(p,"desc",lang="tr").text="Yalnız yerel, özgün sessiz deneme yayını."
    return ET.tostring(root,encoding="utf-8",xml_declaration=True)

class LocalFixture:
    def __init__(self,base):
        self.base=base
        self.lock=Lock()
        self.successful_requests=set()
    def mark(self,path,status):
        if status in (200,206):
            with self.lock:
                self.successful_requests.add(path.split("?",1)[0])
    def require_posters(self,timeout=30):
        # HTTP responses alone cannot prove decoded pixels on screen. Combined
        # with real on-screen card labels and actual PNG assets, this rejects
        # absent artwork traffic rather than claiming artwork from a title.
        needed=REQUIRED_POSTERS
        deadline=time.monotonic()+timeout
        while time.monotonic()<deadline:
            with self.lock:
                if needed<=self.successful_requests:
                    return sorted(needed)
            time.sleep(.4)
        raise RuntimeError("Yerel poster yanıtları eksik: "+str(needed-self.successful_requests))

def generate_owned_media(root):
    from PIL import Image, ImageDraw
    colors=((25,74,100),(59,30,105),(111,58,31),(23,72,64),(43,72,87),(103,61,27))
    for n,(_,_,title,file,poster,_) in enumerate(MEDIA):
        image=Image.new("RGB",(640,360),colors[n%len(colors)]); draw=ImageDraw.Draw(image)
        # Abstract and explicitly labelled original artwork, not a screenshot.
        for k in range(7):
            x=25+k*105
            draw.rounded_rectangle((x,68+k*9,x+138,286-k*8),radius=20,
                                   outline=(184,210,218),width=3)
        draw.rectangle((0,268,640,360),fill=(12,24,34))
        draw.text((23,286),"HAYALOS  /  YEREL ORNEK",fill="white")
        draw.text((23,313),title,fill="white")
        image.save(root/poster)
        # Separate actual media paths and title-labelled frames. The
        # 320x180, 10fps encode is intentionally light for the CI emulator.
        # Live feeds get their own input clip so their channel identity
        # matches their actual independently running HLS source.
        clip=file if file.endswith(".mp4") else file.split("/")[0]+".mp4"
        subprocess.run(["ffmpeg","-hide_banner","-loglevel","error","-y",
            "-loop","1","-framerate","10","-i",str(root/poster),"-t","90",
            "-vf","scale=320:180,format=yuv420p","-c:v","libx264","-preset","ultrafast",
            "-threads","2","-g","20","-an","-movflags","+faststart",str(root/clip)],
            check=True,timeout=60)

@contextmanager
def local_source():
    with tempfile.TemporaryDirectory(prefix="hayal-gallery-media-") as d:
        root=Path(d)
        generate_owned_media(root)
        live=[]
        try:
            for i in range(1,6):
                dirname=f"live-{i:02}"
                (root/dirname).mkdir()
                live.append(subprocess.Popen(["ffmpeg","-hide_banner","-loglevel","error","-y",
                    "-re","-stream_loop","-1","-i",str(root/(dirname+".mp4")),
                    "-c:v","copy","-an","-f","hls","-hls_time","2","-hls_list_size","6",
                    "-hls_flags","delete_segments+omit_endlist",
                    str(root/dirname/"index.m3u8")],stdout=subprocess.DEVNULL,stderr=subprocess.PIPE))
            deadline=time.monotonic()+25
            while not all((root/f"live-{i:02}"/"index.m3u8").is_file() for i in range(1,6)):
                if any(proc.poll() is not None for proc in live) or time.monotonic()>=deadline:
                    raise RuntimeError("Beş özgün yerel HLS yayını başlatılamadı")
                time.sleep(.2)
            class Handler(SimpleHTTPRequestHandler):
                def send_response(self,code,message=None):
                    self.response_status=code
                    return super().send_response(code,message)
                def do_GET(self):
                    super().do_GET()
                    fixture.mark(self.path,getattr(self,"response_status",0))
                def log_message(self,*args):
                    pass
            with ThreadingHTTPServer(("127.0.0.1",0),partial(Handler,directory=d)) as server:
                fixture=LocalFixture(f"http://{HOST_ALIAS}:{server.server_port}")
                (root/"gallery.m3u").write_text(m3u(fixture.base),encoding="utf-8")
                (root/"guide.xml").write_bytes(xmltv(datetime.now(timezone.utc)))
                thread=Thread(target=server.serve_forever,daemon=True);thread.start()
                try:
                    yield fixture
                finally:
                    server.shutdown();thread.join(5)
        finally:
            for proc in live:
                if proc.poll() is None: proc.terminate()
            for proc in live:
                try: proc.wait(timeout=5)
                except subprocess.TimeoutExpired: proc.kill();proc.wait()
                if proc.stderr: proc.stderr.close()
