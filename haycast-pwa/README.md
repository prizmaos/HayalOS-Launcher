# HayCast PWA — v114 kaynak paketi

Bu klasör HayCast telefon, tablet ve masaüstü web istemcisidir. PWA HTML ve service worker sürümü v114; Android içindeki dört asset ve röle Worker içine gömülü kopyalar byte eşitliği ile denetlenir. Bu kaynak sürümü canlı dağıtım veya fiziksel cihaz kabulü değildir.

## Şu an çalışan istemci akışları

- Mevcut HayTvPhoneRemote HTTP API'sine kumanda komutları: `/command`
- Dokunma ve kaydırma: `/tap`, `/swipe`
- TV metin alanına metin gönderme: `/text`
- Ekran görüntüsü isteme: `/screen`
- Oynatıcı durumu: `/status`
- Yetki/eşleştirme durumunu okuma: `/pairing-status`
- İstemci önizlemesinden düşük kare hızlı WebM kaydı (gerçek TV kaydı değildir).

## Önemli entegrasyon sınırları

Bu statik istemci tek başına yeni bir bağlantı protokolü oluşturmaz. Mevcut TV sunucusunun aynı origin'i üzerinden sunulması ve ilk tarayıcı oturumunun TV'nin eşleştirme akışından kurulması gerekir. Başka bir alan adından doğrudan LAN HTTP API çağrısı CORS, karma içerik ve oturum-cookie sınırlarına takılabilir.

PWA service worker ve kurulum deneyimi güvenli bağlam (HTTPS veya localhost) gerektirir. TV'nin mevcut HTTP sunucusu bu koşulu sağlamaz. Üretim dağıtımında TLS sonlandıran güvenli bir sunucu/ters proxy veya kimliği doğrulanmış relay gerekir. Yerel TV portunu internete doğrudan açmayın.

## Android/TV tarafındaki kaynak desteği ve doğrulama sınırları

- Android BLE GATT köprüsü kaynakta mevcut; TV donanımı ve güvenli bağlamda Web Bluetooth desteği gerekir. Bluetooth Classic HID desteği garanti edilmez.
- HTTPS relay kaynakta mevcut; kısa ömürlü eşleştirme, ayrı cihaz izinleri, iptal ve TLS. Canlı v114 dağıtımı doğrulanmadı.
- MediaProjection ekran kaydı/aktarım akışı, foreground service ve kayıt durumu kaynakta mevcut; Android oturum onayı, DRM/secure window ve cihaz politikası geçerlidir.
- Mikrofon ve Android 10+ desteklenen dahili ses yakalama, ilgili Android izinlerine ve uygulama politikasına bağlıdır.
- Uygulama kataloğu ve başlatma ile ilgili izinli TV API'leri mevcut; Android sisteminin diğer uygulamaları durdurma kısıtları devam eder.
- Paketli Android asset/LAN HTTP ve HTTPS relay farklı çalışma ortamlarıdır; fiziksel TV ve telefonla bağlantı/kurulum kabulü bekliyor.

## Yerel geliştirme

Bu klasörü HTTPS statik barındırmada yayınlayabilirsiniz. Ancak mevcut TV HTTP API'siyle tam eşleştirme için istemcinin TV sunucusundan aynı origin'de sunulması gerekir. Sadece statik dosyaları farklı bir HTTPS alan adına koymak tek başına bağlantıyı tamamlamaz.


## GitHub üzerinden ayrı PWA indirme

[**HayCast PWA ZIP dosyasını indir**](https://github.com/prizmaos/HayalOS-Launcher/releases/download/latest-pwa/HayCast-PWA-latest.zip)

Bu kaynak deposunun yayın bağlantısı için depo yetkisi gerekebilir; PWA paketi üretildiğinde erişilebilir olur. ZIP paketi PWA'nın HTML, manifest, service worker, simge ve kurulum notlarını içerir. Bu paket Android APK değildir. PWA olarak kurulabilmesi için HTTPS üzerinden yayınlanması gerekir; ayrıca TV API'siyle eşleştirme için HayCast'in güvenli aynı-origin/relay yapılandırması gerekir. Kaynak kodunu doğrudan GitHub'dan incelemek için [haycast-pwa klasörünü aç](https://github.com/prizmaos/HayalOS-Launcher/tree/main/haycast-pwa).

### TV bildirim özeti (v82’den beri)
TV’deki cihaz izinlerinden **Bildirim özeti · yalnızca sayı** seçilirse, PWA yan menüsündeki **TV bildirim özeti** ekranı açıkken okunmamış ve toplam sayı güncellenir. Android bildirim erişimi verilmiş ve servis bağlı olmalıdır. İçerik, uygulama adı, mesaj veya kodlar aktarılmaz; arka plan push bildirimi yoktur. Kapatma, cihaz izni iptali veya bağlantı kesilmesi özeti temizler.
