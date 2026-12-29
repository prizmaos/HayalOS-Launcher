# HayalOS kaynak tamamlama çalışma kaydı — 30 Aralık 2026

Bu bir kaynak kodu çalışma kaydıdır; APK veya cihaz kabul raporu değildir. Referans: `docs/roadmap/REMAINING_WORK_2026-12-28.md` ve `SOURCE_STATUS_2026-12-29.md`.

## Kaynak paketi
- Önceki ana dal: `6801e8d5201bea253bd1893e96f1066c32bc6e72`.
- Birinci birleşik ilerleme: `b296b89f0f77ec1375b2175f391e176c454773a5` (ağaç `40bb49c9740798798ef2d8d6b87573c007862301`).
- 104 dosya / +2446 −176 satır, önceki PX37 kaynak aşamasıyla karşılaştırmalı; ana dala göre 140 dosya / +4027 −344 satır.
- Tüm küçük gruplardan sonra HayBook kaynak geliştirmesi birleştirildi. 42 kalan başlık ele alındı veya mevcut bileşeninin olduğu belirlendi; kapsamı kısmi olanlar bitmiş sayılmaz.
- Yerel/uzak bağlantı ve dosya aktarımı, ses motoru, tema katmanları, kaynak/lisans, renk/derinlik, ekran/dock/raf ve HayBook kapsamındaki kaynaklar birleştirildi.
- Test kodları yazıldı fakat bu aşamada çalıştırılmadı; Android derleme ve CI bilinçli olarak başlatılmadı.

## Kaynak kodunda açık kabul ölçütleri
- HayCast: kullanıcı tarafından verilmiş yerel klasörlerin kontrollü taranması ve bağlantı rotası düşüşünde onaylı alternatif. Fiziksel telefon ve TV ile veri/odak/rota doğrulaması.
- Temalar: bağımsız zaman/profil sahnesi, durum bileşeni sırası, widget güncellemesinin gerçek kaynak kapsamı; yeni/hatalı içerik işareti sadece gözlenen kanıta göre.
- Görünüm: katmanların tüm modüllerde gerçek sıra/kompozisyon denetimi, dinamik perspektif ve gerçek tipografi uygulaması.
- HayBook: izin/kimlik beyanı doğrulanmayan baskıya indirme izni verilmemesi; onaylı yerel çocuk metni; gerçek seri üyeliği yalnız kaynak verisiyle.
- EPG: sağlayıcı veri eşleşmesi ve gerçek ağ yanıtı; bulut: kullanıcı yetkilendirmesi ve sağlayıcıya özgü test.

## Son kabul
Kodlama kapısından sonra Android JVM, TV enstrümantasyon, gerçek TV kumandası ve Mi Box, mobil PWA, EPG ve bulut hesapları, imzalı APK ve güncelleme kanalı kontrolü. İmza değiştirilmez; ücretli işlem başlatılmaz. Kaynak tamamlanmadan yeni derleme veya yayın yok.

## Doğrudan sunucu yedekleme
- Ayarlar > Yedekleme içinde gerçek HTTPS WebDAV klasörüne elle şifreli dosya yazma ve tam dosya adresinden geri yükleme önizlemesi eklendi. Standart TLS, yönlendirme yok, ayrı geçici sunucu ve yedek parolaları, yeni benzersiz dosya ve yazma sonrası kesin geri okuma, 8 MiB sınırı; şifreli dosya dışında veri gönderilmez. Geri yükleme mevcut seçmeli inceleme ve açık onay aşamasına bağlandı. Ana kullanıcıyla sınırlı. Otomatik WebDAV eşitlemesi bu elle işlem kapsamında değildir; gerçek sunucu ile doğrulama bekliyor. JVM ve ayar ekranı testleri yazıldı; çalıştırılmadı.

## Modül görünüm katmanları
- Tema stüdyosunda altı bağımsız gerçek yüzey seçimi: HayPlayer bilgi/kontrol, HayCast bağlantı/işlem, HayBook panel/kontrol. Mevcut çizim sırası korunurken isteğe bağlı arka ışık veya hafif ön ışık doğrudan gerçek yüzeylerde çizilir; odaklanan düğmeler, dekorasyon kapalı ve çocuk/misafir durumunda varsayılan yüzey korunur. QR kodu, video pikseli, metin/kontrol ölçüleri ve referans geometri değişmez. Varsayılan hiçbir katman eklemez; ayar tema başına saklanır ve sıfırlanır, görünüm yedeği/sıfırlaması kapsamına alındı. Dört JVM politika testi yazıldı, çalıştırılmadı. Gerçek ekranların tüm referanslarla piksel karşılaştırması, farklı cihaz, Player/Book/Cast odak kabulü ve sağlayıcı işlevleri ayrı doğrulama gerektirir.

## Ücretsiz yerel kaynak doğrulama (30 Aralık 01:35 TRT)
- Kesin `beace8e` kaynak arşivi GitHub ZIP commit yorumu ile doğrulanarak yerel çalışma ortamına alındı. Actions ücretsiz compute kotası hesap sayfasında 100% dolu olarak görüldü; ücretli Actions çalıştırılmadı.
- PWA v114 Android ve web kopyaları aynı olsa da röle iki eski gömülü dosya sunuyordu. `index.html` ve `sw.js` röle sabitlerine gerçek kaynakla eşitlendi. Canlı dağıtım yapılmadı. Player ses odak regresyonu artık medya değişiminde rota sıfırlamasını da zorunlu tutuyor. HayCast testleri gerçek V114 güvenlik doğrulamalarına (geçerli dosya ID, profil/guest durumu, yeni gesture seansı, iptal ve modal temizliği) uyumlu hale getirildi; izin kontrolleri gevşetilmedi.
- Yerelde 143 Python test betiği, 22 Node test betiği, 46 ana kaynak regresyonu, 5 referans yerleşim testi ve PWA/relay kaynak doğrulaması geçti. Üç ayrı tarayıcı test dosyası ve Android testleri ayrıca. Android SDK resmi arşivleri doğrulanarak yerel derleme ortamı hazırlanıyor; imzalı APK ve gerçek cihaz kabulü henüz yok.
