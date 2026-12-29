# Web tanıtım ve destek merkezi — kaynak kabul kapsamı

Bu belge web kaynak davranışını ve dış kabul gereksinimlerini ayırır. Genel APK deposu `prizmaos/HayalOS-Updates` ayrıdır; özel kaynak, debug paketi, imza anahtarı veya kullanıcı verisi yayımlanmaz.

| Madde | Kaynakta mevcut | Dış / cihaz doğrulaması |
|---|---|---|
| W01 | 20 temanın izinli referans seçimi, 12 eski emülatör/debug görünümünün karşılaştırılması, konsept ve 6 etkileşimli HTML bağlantısı, 16:9/9:16/4:3 çerçeve, yerel ekran seçimi ve kaynak etiketi | Yeni imzalı APK'nın tüm tema ekranları henüz alınmadı; gerçek fiziksel cihaz ve canlı web kontrolü gerekir |
| W02 | Yalnız sabit genel GitHub API'den açık kullanıcı kontrolü, alias ve değişmez sürüm kaydı, 5 tam mimari paketi ve tam URL/byte/SHA-256, tarihli yayın geçmişi, yerel APK özeti. Erişilemeyen/eksik/sınırlandırılan kanalda indirme kapalı. | İlk bağımsız genel imzalı yayın ve cihazda tek seferlik geçiş/kaldığı yerden sonraki güncelleme gerekir. Tarayıcı APK sertifikasını bağımsız doğrulamaz, Android imza denetimi zorunludur. |
| W03 | Güncel genel dağıtım ve yerinde kurulum, üretici/Android onayları, izinler, HayBook ve HayCast hızlı kullanım, destek rehberi | Yeni APK ekran görüntüleri ve gerçek cihaz deneyimi açık |
| W04 | Yerel geri bildirim taslağı, açık kullanıcı e-posta eylemi, hassas metin uyarısı, açıklama/iletişim içermeyen yerel manuel takip kartı (sürüm, bölüm, tarih, referans, durum) | Merkezi anonim/kimlikli gönderim ve sunucudan doğrulanmış takip servisi yok. Otomatik gönderim veya izleme yapılmaz. |
| W05 | Yerleşik kaynak allowlist'li 20 tema tasarım kartı; gerçek .hayaltheme şema önizlemesi ve güvenli doğrulanmış yerel kopya; kaynağın türü/uyumluluk ve lisans uyarısı | Genel topluluk yükleme/katalog, kaynak lisans incelemesi ve Android cihazda paket kabul testi açık. Web ayarları uygulamaz. |

Genel dağıtım doğrulanınca canlı kontrol düğmesiyle güncel APK kayıtları otomatik olarak görünür; eski özel sürümün arşivi yeni yayın olarak sunulmaz. Canlı web servisi, APK derlemesi, üretim yayını veya dış servis burada çalıştırılmış değildir.
