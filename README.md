<p align="center"><img width="84" src="docs/promotion/assets/logos/hayalos.png" alt="HayalOS"></p>

![HayalOS Launcher](docs/promotion/assets/banners/kapak.png)

# HayalOS Launcher

HayalOS Launcher, Android TV’de uygulamaları, film ve dizi raflarını, TV ve radyoyu bir araya getiren bir ana ekran uygulamasıdır. Kumandayla rafları düzenleyebilir, HayCast ile telefonunuzu kullanabilir ve HayBook’ta kendi kitaplarınızı okuyabilirsiniz.


<p align="center">
  <a href="https://github.com/prizmaos/HayalOS-Updates/releases"><img alt="APK indir" src="https://img.shields.io/badge/APK-%C4%B0ndir-187a50?style=for-the-badge"></a>
  <a href="https://github.com/prizmaos/HayalOS-Launcher/tree/main/haycast-pwa"><img alt="PWA kumanda" src="https://img.shields.io/badge/HayCast-PWA-274b77?style=for-the-badge"></a>
  <a href="docs/HAYALOS-TAM-UYGULAMA-REHBERI.md"><img alt="Kullanım kılavuzu" src="https://img.shields.io/badge/Kullan%C4%B1m-K%C4%B1lavuzu-a77a31?style=for-the-badge"></a>
  <a href="https://github.com/prizmaos/HayalOS-Launcher/issues"><img alt="Destek ve hata bildir" src="https://img.shields.io/badge/Destek-Hata%20bildir-3b4252?style=for-the-badge"></a>
</p>

**[hayalos.tech](https://hayalos.tech)** · [Tanıtım](docs/promotion/README_TR.md) · [İletişim: info@hayalos.tech](mailto:info@hayalos.tech) · [Herkese açık APK ve yayın notları](https://github.com/prizmaos/HayalOS-Updates/releases)

> **Genel APK kanalı:** [HayalOS-Updates](https://github.com/prizmaos/HayalOS-Updates/releases) yalnız imzalı APK ve sürüm notları içindir; özel kaynak deposu ayrıdır. Yayımlanmamış veya eksik paket güncel olarak gösterilmez. [İndirme merkezi](docs/promotion/index.html#dogrulanmis-yayin), cihaz mimarisini seçme, canlı genel yayın doğrulaması ve yerel SHA-256 denetimi sunar. Eski özel adresi kullanan cihazda ilk kez aynı imzalı genel APK'yı mevcut uygulama üzerine kurmak gerekebilir. Uygulamayı silmeyin.

> **28 Aralık 2026 — tarihli özel arşiv:** 4.4.0-ci.100012, orijinal imza, 111/111 Android TV emülatör testi ve Android 13 çalışma testi başarılı. [Tarihsel SHA-256 kaydı](docs/promotion/APK_SHA256.txt). Bu kayıt yeni genel yayını veya fiziksel cihaz kabulünü kanıtlamaz.

[Android TV doğrulama sonuçları](https://github.com/prizmaos/HayalOS-Launcher/actions/runs/52362266426) · [İmzalı APK yayın kontrolü](https://github.com/prizmaos/HayalOS-Launcher/actions/runs/52362266420)

## Tasarım koleksiyonu

[![20 tema • tanıtım](https://img.shields.io/badge/20_Tema-Tan%C4%B1t%C4%B1m-0D7278?style=for-the-badge)](docs/promotion/README_TR.md) [![Player tasarımları](https://img.shields.io/badge/HayPlayer-Yerle%C5%9Fimler-7550B7?style=for-the-badge)](docs/HAYPLAYER_ADAPTIVE_LAYOUTS.md) [![Radyo barı](https://img.shields.io/badge/HayRadio-Mini_Player-A87A30?style=for-the-badge)](docs/HAYRADIO_MINI.md)

| Kuzey Işığı TV | Altın Manzara |
| :---: | :---: |
| ![Kuzey Işığı TV tasarım konsepti](docs/promotion/assets/designs/aurora-tv.webp) | ![Altın Manzara tasarım konsepti](docs/promotion/assets/designs/gold-vista.webp) |

*Onaylı tasarım konseptleri; gerçek APK ekran görüntüsü değildir. [20 temanın tasarım tanıtımı](docs/promotion/README_TR.md), [HTML tanıtım dosyası](docs/promotion/index.html) ve [doğrulanmış APK ekranları](#gerçek-ekran-görüntüleri) ayrı sunulur.*

| Kuzey Işığı Deneyimi (web konsepti) | İmza Stüdyosu (web konsepti) |
| :---: | :---: |
| ![Kuzey Işığı Deneyimi](docs/promotion/assets/designs/web-aurora-experience.webp) | ![İmza Stüdyosu](docs/promotion/assets/designs/web-signature-studio.webp) |

[**Ayrıntılı tanıtım: Launcher, 20 tema, Player, PWA, gerçek test görüntüleri ve iletişim**](docs/promotion/index.html)

## Güncel özellikler

[29 Aralık kaynak durumu ve kalan kapsam](docs/roadmap/SOURCE_STATUS_2026-12-29.md) · [Önceki kalan işler listesi](docs/roadmap/REMAINING_WORK_2026-12-28.md) · [Görev takibi](docs/MASTER_TASK_CHECKLIST.md) · [Kumanda ekranları (v71 çekimleri)](docs/screenshots/pwa-v71/) · [Tasarım referansları](docs/design-references/)

Kaynak kodundaki yenilikler ile yayımlanan APK sürümü farklı olabilir. [Resmî genel yayın geçmişi](https://github.com/prizmaos/HayalOS-Updates/releases) esas alınır. [Görsel doğrulama ve destek merkezi](docs/promotion/index.html) gerçek emülatör arşivlerini, yerel karşılaştırmayı ve tarihli APK SHA-256 kayıtlarını içerir.

| 20 tema | 9 kumanda görünümü | 7 ortak + temaya özel Player görünümü | Ayar kayıtları |
| --- | --- | --- | --- |
| Yıldız Komuta, Mozaik, Fildişi Salonu | Klasik ve premium PWA seçenekleri | Atlas / Prism / Signature / İçeriğe Özel ve önceki düzenler | Denetim kapsamı |

### 20 tema ve kişiselleştirme

20 seçilebilir tema: HayalOS, Doğa, İslami, Uzay, Kuzey Işığı Camı, Obsidyen Sinema, Güneş Işıltısı, Yıldız Komuta, Mozaik, Fildişi Salonu, Kuzey Işığı TV, Altın Manzara, Kuzey Işığı Deneyimi, İmza Stüdyosu, Tutulma Yörüngesi, Toprak Atölyesi, Altın Şafak, Bulut Gökyüzü, Neon Devre ve Büyük Perde. On altı referans odaklı tema ayırt edici ana ekran düzenleri ve tema uyumlu HayPlayer, HayBook, HayCast yüzeyleri sunar. Kaldırılan tema seçimi ana temaya güvenli biçimde taşınır; kişisel veriler silinmez. Üst menü, widget, kart, ikon, dock ve yüzeyler özelleştirilebilir; yedi rafın sırası ve görünürlüğü değiştirilebilir.

### HayPlayer

Ayarlar Merkezi’nde Klasik, Cinema Glass, Canlı Merkez, Atlas, Prism, Signature ve İçeriğe Özel seçilebilir; önceki tema düzenleri de korunur. İçeriğe Özel, canlı TV için EPG ve kanal listesi, film için zaman çizgisi ve içerik kartları, dizi için gerçek sezon/bölüm seçimini otomatik düzenler. Canlı Merkez geniş ekranlarda kanal şeridini altta, yayın akışını sağda gösterir. TV, film, dizi ve radyo, kaynak yönetimi, EPG, favoriler, kalite, ses dili, altyazı, hız, PIP, kontrol kilidi ve izinli yayınlarda kayıt seçenekleri bu dalın kaynak kodundadır. Kaynak desteği gereklidir. Yeni dört sekmeli Kaynak Merkezi, arama, katalog istatistikleri, erişim testi, yedekleme ve son silmeyi geri alma; profil bazlı favori mozaiği ve EPG hatırlatıcıları içerir. [İçeriğe özel Player düzenleri](docs/HAYPLAYER_ADAPTIVE_LAYOUTS.md) · [HayRadio Mini](docs/HAYRADIO_MINI.md).

HayRadio Mini üst/alt şerit ve sol/sağ panel olarak çalışır. Gece modu, uyku zamanlayıcısı, yetkili HayCast komutları, desteklenen Türkçe ses kontrolü ve isteğe bağlı ölçüm vardır. Günlük alarm kullanıcıya bildirim verir; HayalOS dışındayken gizli oynatma başlatmaz.

### HayBook

Kişisel kitaplar, indirilenler, çocuk kitaplığı, sınav merkezi, okuma konumu, sesli okuma, kitap vitrini ve seçili kitap detayları. Son kaynak grubunda tam ekran okuyucu, dokuz düzenlenebilir raf, PDF içindekiler (imzalı PDF v3 bileşeni), gerçek sesli kitap bölümleri, aile listesi ve şifreli seçmeli ilerleme aktarımı eklendi. PDF/OCR ve çeviri için uygun bileşen gerekebilir; yeni kaynak grubunun derleme ve fiziksel cihaz doğrulaması yayın öncesinde tamamlanmalıdır.

### HayCast ve PWA (kaynak)

QR ile eşleştirme, cihaz izinleri, ekran yansıtma, medya paylaşımı, klavye, dokunmatik alan ve fiziksel kumanda komutları. Dokuz seçilebilir kumanda görünümü: önceki altı seçenek ve Yıldız Komuta, Mozaik, Fildişi Salonu. Yeni temalarda eşleştirme QR kodu uygun görünümü önerir. Otomatik JPEG ekran karelerinde %35–85 kalite ve 1–8 sn yenileme; WebRTC ayrı çalışır.

### Ayarlar ve kumanda

Ayar kayıtları sürüme göre değişir; kayıt sayısı bağımsız özellik veya fiziksel cihazda doğrulanmış işlev sayısı değildir. Kategoriler bileşene göre ayrılır; arama, kapsamlı uzun basma düzenleyicileri, geri alma, sıfırlama onayı, ayar kalıcılığı ve kumanda odak geçişleri desteklenir.

### Kurulum, sistem araçları ve Galeri

Gelişmiş 10 adımlı kurulum; tema uyumlu maskot, gerçek izin ve bileşen durumları. Sistem sağlık merkezi, son kullanım ile süreç kanıtlarını ayıran uygulama yönetimi, izinli telefondan TV'ye ve TV'den telefona dosya/ekran paylaşımı. Hayal Galeri, özgün yerel sanat, fotoğraf slaytları, çerçeve, parlaklık ve Android ekran koruyucu seçenekleri sunar. Uygulama kapatma, ekran paylaşımı ve sistem kurulumunda Android onayı ve donanım desteği gerekir.

### Modüler altyapı

PDF, OCR, çeviri ve ses tanıma gibi ihtiyaç duyulan imzalı bileşenler ayrı kurulur; HayCast/WebRTC temel APK'da korunur. Kullanıcı kaynakları ve kişisel verileri otomatik olarak silinmez.

[Detaylı özellikler](docs/promotion/FEATURES.md) · [Arşivlenmiş eski birleştirme kaydı](https://github.com/yataypak/HayalOS-Launcher/pull/8)

## Gerçek ekran görüntüleri

Aşağıdaki galeri yalnızca imzalı APK'dan alınan, sürüm ve SHA-256 bilgisi doğrulanmış Android TV/telefon emülatör çekimleri ile APK'nın içindeki gerçek PWA Chromium çekimleriyle otomatik güncellenir. Fiziksel TV ekranı veya canlı bağlantı testi yapıldığı anlamına gelmez.

<!-- gallery-start -->
Yeni imzalı sürümün tüm ekran çekimleri doğrulanıyor. Tamamlanan set, sürüm ve çekim bilgileriyle burada yayımlanacaktır.
<!-- gallery-end -->

[Önceki emülatör referansları ve onaylı tema seçkisi](docs/promotion/assets/themes/README.md) · [Eski PWA görüntüleri](docs/screenshots/pwa-v71/)
Önceki sürümlerdeki tarihsel görseller yeni APK'nın ekranı olarak gösterilmez.

## Android 8 ve üzeri için APK

[Genel APK ve sürüm kayıtları](https://github.com/prizmaos/HayalOS-Updates/releases) — Universal, ARM64, ARMv7, x86 ve x86_64 seçeneklerini yayımlanan sürümün kendi dosya listesinden seçin. İndirme merkezi yalnız tam dosya listesi, tam adres, boyut ve SHA-256 metaverisi eşleştiğinde bağlantıyı açar. Android paket ve imza doğrulamasını ayrıca yapar.

Android TV, Google TV, Mi Box, Mi Stick, Fire TV Stick, telefon ve tablet hedeflenir. Fiziksel cihaz ve üretici desteği değişir.

## Ana ekran ve temalar

Rafların varsayılan sırası Film → Dizi → TV → Radyo. Uygulamaları klasörlere ayırın, simgeleri ve widget’ları düzenleyin. Saat, hava durumu ve namaz vakitlerini ihtiyacınıza göre seçin.

[Tema galerisi ve renk paletleri](docs/promotion/assets/themes/README.md)

## HayPlayer

Kendi kaynaklarınızı, favorilerinizi ve desteklenen yayınlarda EPG ile kayıtları yönetin. Kanal kalitesi, yayın ve kayıt hakları kaynağa bağlıdır. Abonelik dahil değildir.

## HayCast ve PWA

TV’de QR kodunu açın ve telefonunuzu onaylayın. Ekran paylaşımı için ayrı izin gerekir. Görüntüler Chromium’da yerel test sunucusuyla alınmıştır.

<img src="docs/promotion/assets/pwa/kumanda.png" width="215" alt="HayCast kumanda"> <img src="docs/promotion/assets/pwa/klavye.png" width="215" alt="Klavye ve dokunmatik alan">

## HayBook

Kitap dosyalarınızı içe aktarın, okuma konumunu saklayın ve çalışma sorularını çözün. Sesli okuma ve metin çıkarma desteklenen bileşenlere bağlıdır.

## Ayarlar Merkezi

Geniş ekranlarda kategori menüsünü, dikey telefonda kategori sayfasını kullanın. Uzun ayar listelerinde arama ve favorilerle gezin.

## Kurulum ve kullanım

1. Ayarlarınızın ve kişisel dosyalarınızın yedeğini alın. Android 8 veya üstünü kullandığınızı doğrulayın.
2. [Genel GitHub sürümlerinden](https://github.com/prizmaos/HayalOS-Updates/releases) cihazınızın Android mimarisine uyan imzalı paketi indirin. Emin değilseniz Universal seçin. Ön sürüm etiketine dikkat edin.
3. APK dosya özetini ilgili kayıttaki SHA-256 ile karşılaştırın. Mevcut kurulumla imza uyuşmuyorsa işlemi durdurun. Uygulamayı silmek verilerinizi kaybettirebilir.
4. Sistem kurulum ekranından onay verin. Sadece kullandığınız dosya yöneticisine geçici yükleme izni tanıyın. İşlem bitince izni kapatın.
5. İlk açılışta temayı ve gerekli izinleri seçin. Varsayılan ana ekran seçimi üreticiye bağlıdır. Seçim yoksa uygulamayı normal yoldan başlatın.
6. Yön tuşları ile gezinin, OK ile açın ve Geri ile bir önceki ekrana dönün. HayCast için TV’de görünen QR kodunu okutun ve tanıdığınız cihazı onaylayın.

[Hızlı başlangıç](docs/KULLANIM-KILAVUZU.md) · [El kitabı](docs/HAYALOS-TAM-UYGULAMA-REHBERI.md) · [Sık sorulan sorular](docs/promotion/FAQ.md)

## Bilinen sorunlar ve yol haritası

- Android 13 temel çalışma zamanı ve aynı commit'in Android testleri yayın için zorunludur. Bağımsız fragman testinin sonuçları ayrıca raporlanır.
- Bazı TV modelleri Home, Menü ve Geri tuşlarını işletim sisteminde yakalar. Fiziksel Mi Box, Mi Stick, Fire TV ve telefon doğrulamaları eksik.
- Kanal ve radyo listelerinin ulaşılabilirliği, kalitesi ve yeniden sunum izinleri sağlayıcıya bağlıdır. Bağlantı kontrolü bir izin belgesi değildir.
- Mobil tarayıcılarda ekran aktarımı, mikrofon ve kurulum desteği değişir. HayCast v114 bu dalın PWA, Android asset ve Worker kaynak sürümüdür. Önceki belgelenmiş canlı dağıtım v72 (24 Aralık 2026); [röle sağlık adresi](https://haycast-relay.hayalos-relay.workers.dev/health) hizmetin erişilebilirliğini gösterir; oda eşleştirmesini veya sürüm eşitliğini tek başına doğrulamaz. v114 canlı dağıtımı ve gerçek TV/telefon bağlantı testi bekliyor.
- Google Drive için Android OAuth istemcisi ve ilgili imza kaydı gerekir. PDF, OCR ve çeviri bileşenleri uygun sürüm ve mimari gerektirir.

[Yol haritası](docs/ROADMAP_MASTER.md) · [Görev kaydı](docs/MASTER_GELISTIRME_TAKIBI.md) · [Proje durumu](PROJECT_STATUS.md) · [Sürüm notları](docs/promotion/RELEASE_NOTES.md)

## Modüler mimari

Temel APK küçük tutulur; ağır yerel kütüphaneler yalnızca kullanıcı onayıyla ayrı imzalı APK bileşenleri olarak (`hayalos-components-v1` sürüm etiketinden) indirilir. Kısmi indirmeler HTTP `Content-Range` ve `.part.sha256` yan dosyasıyla doğrulanır; `416` veya uyuşmayan yanıtlarda temiz yeniden indirme başlatılır. Kurulumdan önce paket adı, sürüm, ABI, SHA-256 ve sertifika imzası denetlenir:

| Modül | Paket | Açıklama |
| --- | --- | --- |
| Temel Launcher (`:app`) | `com.hayalos.launcher` | Ana ekran, HayPlayer, HayBook, HayCast, Ayarlar ve İzin Merkezi |
| Ses tanıma (`:speechcomponent`) | `com.hayalos.launcher.component.speech` | İsteğe bağlı çevrimdışı Vosk motoru |
| Çeviri (`:translationcomponent`) | `com.hayalos.launcher.component.translation` | İsteğe bağlı çevrimdışı ML Kit çeviri motoru |
| Metin tanıma (`:ocrcomponent`) | `com.hayalos.launcher.component.ocr` | İsteğe bağlı PDF/görsel OCR motoru |
| PDF (`:pdfcomponent`) | `com.hayalos.launcher.component.pdf` | İsteğe bağlı PDF metin çıkarma bileşeni |
| Güncelleyici (`:updater`) | — | İmzalı sürüm denetimi ve doğrulama yardımcısı |

---

## Derleme ve testler

Gereksinimler: **JDK 17**, **Android SDK (API 36)**, **Gradle 8.11.1**.

```bash
# Kaynak regresyon kontrolleri
python3 scripts/check_launcher_regressions.py

# Debug APK ve JVM birim testleri
./gradlew :app:assembleDebug :app:testDebugUnitTest --console=plain
```

---

## Lisans ve iletişim

[GNU GPL v3](LICENSE) · [Üçüncü taraf bildirimleri](THIRD_PARTY_NOTICES.md) · [Gizlilik ve kullanım](docs/promotion/WEBSITE_CONTENT_TR.md)

[info@hayalos.tech](mailto:info@hayalos.tech) · [Hata bildirin](https://github.com/prizmaos/HayalOS-Launcher/issues/new)


### Altı yeni Android TV teması: özgün HTML referansları

- [Tutulma Yörüngesi](docs/promotion/approved-html/HayalOS-Eclipse-Orbit-3D.html)
- [Toprak Atölyesi](docs/promotion/approved-html/HayalOS-Terra-Atelier-3D.html)
- [Altın Şafak](docs/promotion/approved-html/HayalOS-Gold-Aurora-Reference.html)
- [Bulut Gökyüzü](docs/promotion/approved-html/HayalOS-Sky-Cloud-AndroidTV.html)
- [Neon Devre](docs/promotion/approved-html/HayalOS-Neon-Circuit-AndroidTV.html)
- [Büyük Perde](docs/promotion/approved-html/HayalOS-Grand-Theater-AndroidTV.html)

Bu bağlantılar onaylı etkileşimli tasarım dosyalarını açar, APK ekran görüntüsü değildir. Gerçek APK galerisi doğrulama sonrası ayrı yayımlanır.
