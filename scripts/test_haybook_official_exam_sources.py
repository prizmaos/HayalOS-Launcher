"""Check only source identities; MEB copyrighted question content is not copied."""
import re
from datetime import datetime
from pathlib import Path
import unittest
from urllib.parse import urlsplit

ROOT=Path(__file__).resolve().parents[1]
SRC=ROOT/"app/src/main/java/com/hayalos/launcher/HayBookDrivingResources.kt"

class OfficialExamSources(unittest.TestCase):
    def setUp(self):
        self.source=SRC.read_text(encoding="utf-8")

    def test_ten_distinct_dated_historical_meb_entries_newest_first(self):
        archive=self.source.split("internal val hayDrivingArchive=listOf(",1)[1].split("internal val hayDrivingBooks=",1)[0]
        entries=re.findall(r'DrivingSource\("(\d{2}\.\d{2}\.\d{4})[^"]*","([^"]+)","Geçmiş sınav"\)',archive)
        expected=["04.08.2018","21.04.2018","10.02.2018","23.12.2017","07.10.2017","29.07.2017","20.05.2017","11.02.2017","17.12.2016","08.10.2016"]
        ids=["336","309","303","294","279","272","247","218","211","179"]
        self.assertEqual([date for date,_ in entries],expected)
        self.assertEqual([url.rsplit("/",1)[-1] for _,url in entries],ids)
        self.assertEqual(len(set(url for _,url in entries)),10)
        self.assertEqual(sorted(expected,key=lambda d:datetime.strptime(d,"%d.%m.%Y"),reverse=True),expected)
        for _,url in entries:
            address=urlsplit(url);self.assertEqual((address.scheme,address.hostname),("https","odsgm.meb.gov.tr"))

    def test_current_guide_and_official_examples_are_separate_from_local_results(self):
        for marker in ("2027 başvuru ve uygulama kılavuzu", "/icerik/1810", "2026 başvuru ve uygulama kılavuzu (arşiv)",
                       "/icerik/760", "/icerik/1085", "/icerik/1547", "https://esinav.meb.gov.tr/",
                       "Dış MEB ekranındaki sonuçlar buraya otomatik aktarılmaz",
                       "10 tarihli MEB yazılı sınav arşivi", "Resmî e-sınav örnekleri ve cevaplar"):
            self.assertIn(marker,self.source)
        self.assertNotIn("Son 10 yayımlanmış sınav",self.source)
        local=(ROOT/"app/src/main/java/com/hayalos/launcher/HayBookExamPage.kt").read_text(encoding="utf-8")
        self.assertIn("resmî sınav değildir",local)
        self.assertIn("Son 10 ehliyet deneme sonucum",local)

if __name__=="__main__":unittest.main()
