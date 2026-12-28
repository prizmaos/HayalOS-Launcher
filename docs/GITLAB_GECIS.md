# HayalOS • GitLab sürüm ve geliştirme merkezi

[Kaynak depo](https://gitlab.com/paketlemesistemleri/hayalos-launcher) · [CI/CD](https://gitlab.com/paketlemesistemleri/hayalos-launcher/-/pipelines) · [Sürümler](https://gitlab.com/paketlemesistemleri/hayalos-launcher/-/releases) · [Sorun bildir](https://gitlab.com/paketlemesistemleri/hayalos-launcher/-/issues) · [HayalOS.tech](https://hayalos.tech) · [İletişim](mailto:info@hayalos.tech)

## Taşınan kaynak

- 27 Aralık 2026: 662 dosya için Git nesne özeti ve dosya modu birebir doğrulandı. Kaynak tabanı, önceki #47 ile aynı ağaçtır; #48 bildirim özeti, #49 yayın sırası iyileştirmesi ve HayBook metin arama yamaları da aktarıldı.
- Eski yerel yedek ayrı saklanır; yeni GitLab deposunda temiz, doğrulanmış kaynak geçmişi başlatıldı. GitHub'daki tüm eski sunucu geçmişinin taşındığı iddia edilmez.
- 20 tema, HayPlayer, HayCast/PWA, HayBook, uygulamalar, ayarlar, onaylı konseptler ve önceki test ekranları korunur.
- [316 maddelik yol haritası](https://chatgpt.com/space/page_7fe30a5a5bcc819195a937c5bc39716f) ve rakip karşılaştırmalarının 453 referansı geliştirme kayıtlarında bulunur. Henüz tamamlanmış özellik sayısı değildir.

## Derleme güvenliği
- GitLab kaynak kontrolü MR veya açıkça tetiklenen pipeline ile çalışır.
- Android JVM, lint, debug APK ve instrumentation APK derleme kontrolü için `HAYALOS_RUN_ANDROID=1` seçilir; ağır işler her commit'te ücretsiz kotayı harcamaz.
- Son imzalı aday için korumalı ana dalda `HAYALOS_RUN_SIGNED_RELEASE=1`, orijinal imza anahtarıyla ilgili dört korumalı CI değişkeni gerekir. Değerler Git deposuna konmaz. Eski imza sertifikasının SHA-256 parmak izi korunur.
- Sürüm numaraları yeni GitLab pipeline sıra numarasına 10000 eklenerek eski sürüm ailesinden ayrılır. Yeni APK yayınlanmadan önce mevcut kurulu cihazın sürüm kodu, imzası ve güncelleme davranışı denetlenir.
- İmzalı adaylar yayın değildir. Aynı commit için Android TV instrumentation ve Android 13 gerçek çalışma zamanı doğrulaması yapılmadan release veya otomatik güncelleme kanalı açılmaz. Eski GitHub otomasyonu tarihsel referans olarak korunur, GitLab için çalıştırılmaz.
- Uygulama içi güncelleme, bileşenler ve PWA yayımlama adresleri ayrı geçiş ve imzalı doğrulama gerektirir. GitLab sürümü henüz yayımlanmadı.

## Görseller ve destek

[Tam görsel tanıtım](promotion/index.html) · [Tasarım koleksiyonu](promotion/README_TR.md) · [Uygulama rehberi](HAYALOS-TAM-UYGULAMA-REHBERI.md) · [Ayar kayıtları](../SETTINGS_REGISTRY.md).

Onaylı tasarım konseptleri ve geçmiş emülatör ekranları yeni gerçek APK ekranı diye sunulmaz.
