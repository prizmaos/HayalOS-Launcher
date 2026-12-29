# Web tanıtım ve destek merkezi — kaynak kabul kapsamı

Bu belge web kaynak davranışını ve dış kabul gereksinimlerini ayırır. Genel APK deposu `prizmaos/HayalOS-Updates` ayrıdır; özel kaynak, debug paketi, imza anahtarı veya kullanıcı verisi yayımlanmaz.

| Madde | Kaynakta mevcut | Dış / cihaz doğrulaması |
|---|---|---|
| W01 | 20 temanın izinli referans seçimi, 12 eski emülatör/debug görünümünün karşılaştırılması, konsept ve 6 etkileşimli HTML bağlantısı, 16:9/9:16/4:3 çerçeve, yerel ekran seçimi ve kaynak etiketi | Yeni imzalı APK'nın tüm tema ekranları henüz alınmadı; gerçek fiziksel cihaz ve canlı web kontrolü gerekir |
| W02 | Yalnız sabit genel GitHub API'den açık kullanıcı kontrolü, alias ve değişmez sürüm kaydı, 5 tam mimari paketi ve tam URL/byte/SHA-256, tarihli yayın geçmişi, yerel APK özeti. Erişilemeyen/eksik/sınırlandırılan kanalda indirme kapalı. | İlk bağımsız genel imzalı yayın ve cihazda tek seferlik geçiş/kaldığı yerden sonraki güncelleme gerekir. Tarayıcı APK sertifikasını bağımsız doğrulamaz, Android imza denetimi zorunludur. |
| W03 | Güncel genel dağıtım ve yerinde kurulum, üretici/Android onayları, izinler, HayBook ve HayCast hızlı kullanım, destek rehberi | Yeni APK ekran görüntüleri ve gerçek cihaz deneyimi açık |
| W04 | Yerel geri bildirim ve manuel takip yanında Worker+D1 kaynakta gerçek, opt-in, anonim teknik sınıflandırma kaydı ve makbuzla gerçek durum/silme, yöneticinin gizli inceleme kuyruğu var. Kimlikli/serbest metinli iletişim ayrı yerel e-posta taslağıdır. | Merkezi servis canlıya kurulmadı; hesap sahibi onayı, gerçek D1/Worker, tam origin ve sırlar, gizlilik/retention, WAF/maliyet ve tarayıcı kabulü açık. İstemci varsayılan kapalıdır. |
| W05 | Yerleşik referans/yerel paket akışına ek olarak Worker+D1 veri-only 20 native tema allowlist, CC0/izin beyanı, pending/published/rejected/withdrawn durumları, yalnız yayımlanmış kataloğun sayfalanması, şema+SHA-256 doğrulamalı indirme ve makbuzla silme kaynakta. | Genel servis canlı değil; gerçek dağıtım, moderatör/lisans ve cihazda aynı tema uyumluluğu doğrulaması açık. Web ayarları uygulamaz. |

Genel dağıtım doğrulanınca canlı kontrol düğmesiyle güncel APK kayıtları otomatik olarak görünür; eski özel sürümün arşivi yeni yayın olarak sunulmaz. Canlı web servisi, APK derlemesi, üretim yayını veya dış servis burada çalıştırılmış değildir.

Merkezi servis teknik kurulum ve sınırlar: [cloudflare/hayalos-community/README.md](../../cloudflare/hayalos-community/README.md). Bu yeni servis için hiçbir hesap sırrı, D1 kaynağı veya yayın oluşturulmadı.
