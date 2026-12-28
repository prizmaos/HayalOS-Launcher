# HayalOS Launcher — ana liste ve gerçek kalan geliştirme kapsamı

**28 Aralık 2026 · Kaynak başlangıcı fce74baf4adc · 26 başlık yeniden kaynakta denetlendi**

Bu çalışma 316 ana istek ile 137 rakip araştırması referansını ayrıştırır. 453 sayısı, bağımsız kalan iş veya yeni özellik sayısı değildir. Mevcut özellikleri yeniden yazma; kısmi başlıkların yalnız eksik kısmını geliştir. Hazır kod ve cihazda çalışan sürüm aynı şey değildir.

## 1. Ana liste (316 başlık)

| Bölüm | Mevcut / doğrula | Kodlandı / doğrula | Kısmi | İnceleme | Toplam |
|---|---:|---:|---:|---:|---:|
| HayPlayer / medya | 7 | 12 | 39 | 2 | 60 |
| Ana ekran / tema / duvar kâğıdı / kart | 9 | 4 | 59 | 12 | 84 |
| HayCast / PWA / bildirim / sesli asistan | 17 | 10 | 42 | 6 | 75 |
| HayBook / eğitim | 6 | 9 | 14 | 4 | 33 |
| Uygulamalar / ayarlar / sistem | 15 | 13 | 30 | 1 | 59 |
| Web / dağıtım / destek | 0 | 0 | 1 | 4 | 5 |
| **Toplam** | **54** | **48** | **185** | **29** | **316** |

**102 başlıkta kod mevcut veya eklenmiş. 185 başlıkta altyapı mevcut fakat talebin tamamı karşılanmıyor. 29 ana başlıkta henüz yeterli kapsam kanıtı yok.** 137 rakip notu ayrı bir inceleme kuyruğudur; 5 kesin mükerrer, 132 kapsam ilişkisi ya da ayrı geliştirme notu. 132 rakip referansında ana plan ID bağlantısı bulunur; bu bağlantı yeni özelliklerin tamamlandığını veya her farkın bağımsız olduğunu kanıtlamaz.

### Bu çalışmanın kod değişikliği
Yeni tema başına bildirim kart genişliği: Kompakt (330dp), Standart (430dp), Geniş (540dp). Mevcut 430dp varsayılanı korunur; ekranın gerçek ölçüsüne sığar, sadece ana profil değiştirebilir, ekran üstü bildirim kapalıyken ayar pasif olur. Android sistem bildirimine ve ekran paylaşımı güvenlik göstergesine dokunulmaz. Kod ve üç kaynak sözleşmesi testi eklendi. 270 Python kaynak/senaryo testi (gerçek tarayıcı hariç) ve 46 Launcher kaynak regresyonu başarılı; yeni Kotlin testleri ve Android derlemesi henüz çalıştırılmadı. Önceki kaydedilmiş sürümün 509 birim testi yeni değişikliğin sonucu değildir. Python testlerinde simüle edilen APK/emülatör senaryoları gerçek cihaz testi değildir.

## 2. Öncelikli çalışma paketleri (özellikleri bölüp tekrar yazmamak için)

1. **Ana ekran ve tema (referans fidelitesi)** (TX01–25, LA01–10, HM01–12, L01–10): 52 referans ve 20 tema gerçek ekran boyutlarında kontrol; tema başına gerçek yerleşim, menü, widget, dock ve kart farklılıkları. Mevcut renk, ikon, sahne ve ayar işlevlerini koru.
2. **Duvar kâğıdı ve ortam** (DW01–12): Mevcut duvar kâğıdı/galeri/planlayıcıyı tamamla: yalnız izinli video, parallax, dinamik palet ve hafif performans seçenekleri.
3. **Afiş ve bilgi penceresi** (KI01–15, PX26): Mevcut detay/metadata/favorileri koru, gerçek yaş/izin bilgisi ve kaydırmalı düzen, odağı doğrula.
4. **HayPlayer oynatma ve türlere göre kontrol** (P01–20, PX01–10, PX21–35, PX36, PX39–40): Gerçek farklı Player yerleşimleri, TV kategorileri/kanallar/EPG, film/dizi kontrol ve liste geri getirme, cihaz uyumuna göre ses altyazı ve codec.
5. **Kaynak, EPG, kayıt ve radyo** (PX11–20, PX27–32, PX37–38): Mevcut kaynak, arama, EPG ve kayıt mantığını koru. Dışa aktarma, yedek, lisanslı kaynak, kayıt alanı ve desteklenen sürücüler.
6. **HayCast bağlantı, dosya ve ekran** (C01–10, CX01–25): Aynı eşleşme altyapısı; yetki, QR, iki cihazlı aktarım, kesilme ve yeniden bağlantı, görüntü/ses izinleri.
7. **PWA kumanda, bildirim ve ses** (PW01–16, NB01–12, SA01–12): Mevcut 9 PWA düzenini yeniden üretme. Fiziksel kumanda tuşları, klavye, touchpad, telefon bildirimi, başlık/süre/tema, konuşma ve sistem medya oturumu.
8. **HayBook kitaplık, okuma ve eğitim** (B01–08, BX01–25): Mevcut koleksiyon, sınav ve okuma özelliklerini koru. Format/EPUB, kaynak, çocuk profili ve cihazlar arası okuma eksiklerini tamamla.
9. **Uygulama ve ayarlar** (A01–08, AP01–14, S01–12, SX01–25): Hazır ayarlar ve uygulama seçimlerini koru; bağımlılık, gerçek izin, otomasyon, güvenli yedek/geri yükleme, kurtarma ve erişilebilirliği tamamla.
10. **Nihai derleme, güncelleme, web** (W01–05, tüm cihaz kabulü): Önce tamamlanan kaynakları tek sürümde birleştir; mevcut imza, imzalı APK, Mi Box/Android TV/telefon testleri, gerçek ekran görüntüleri, indirme bağlantıları ve tanıtım.

## 3. Ana 316 başlığın tamamı — mevcutlar ayrı, eksikler ayrı

### HayPlayer / medya

#### Mevcut — yeniden kodlanmayacak, cihaz kabulü açık (7)

- **P02 — Canlı yayın zaman tüneli**: İzinli ve desteklenen yayınlarda duraklatma, geri sarma ve canlıya dönme; disk kotası.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvLocalTimeshift.kt exists; validate supported playback/device and disk limits.
- **P18 — Kayıt asistanı**: Zaman çakışması, depolama kontrolü, izinli kayıtların program ve bölüm bazında sınıflanması.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvScheduledRecording.kt + HayTvRecordingStorage.kt + HayTvDriveRecording.kt exist; audit conflict and OAuth.
- **PX09 — Tek kumanda el hareketleri**: D-pad, sayı tuşu, medya tuşu ve uzun basış için düzenlenebilir Player'a özel komutlar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer changeRemoteProfile, key mappings and settings D-pad/numeric/media commands; physical remote test needed.
- **PX11 — Kaynak kontrol laboratuvarı**: Yüklemeden önce şema, kimlik, yayın türü ve örnek oynatma testi; sonuç anlaşılır.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvSourceCenter.kt includes real explicit TCP probe and import consent; schema and playable checks separately.
- **PX14 — Kaynak bazlı erişim profili**: Kendi sağlayıcısının kullanıcı bilgilerini şifreli sakla; başlık ve ağ ayarlarını kaynak bazında koru.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Iptv.kt encrypted source/catalog vault and source credential form, profile access guard; real authorized source/permission test pending.
- **PX27 — Kanal hatırlatma takvimi**: İzlemek istenen programı kişisel listeye al, EPG değişirse hatırlatmayı güncelle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvProgramReminders and HayTvGuideDialogs actual reminder list/edit/delivery; automatic EPG rescheduling still needs implementation/verification.
- **PX32 — Tampon yönetim profilleri**: Düşük gecikme, dengeli ve zayıf ağ seçenekleri; etkiyi açıklayan hazır değerler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer settings bufferProfile and actual IptvPreferences.setBufferProfile; restart and low-network behavior need real testing.

#### Kaynakta yeni kodlandı — kabul doğrulaması açık (12)

- **P04 — Akıllı yayın rehberi**: EPG'de şimdi/sonra, başlama hatırlatıcısı, program türüne göre kişisel filtre.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E15 + integrated guide batch: actual status/date/text/genre intersection, source-derived facets, profile/reset/lock isolation, reminder controls; no persistent genre recommendation. 2 red-green source contracts + authored JVM tests. Android compile/device pending.
- **P10 — Kişisel izleme profilleri**: Aile üyelerine ayrı favori, geçmiş ve çocuk profili; PIN.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E12 isolates recent/last/resume/watched metadata by active Main/Child profile, Guest session-only, owner-only shared OS media history; real Home/Player/detail consumers updated, legacy Main retained. Three JVM policy tests; Android real preferences fixture added, build/runtime pending. Retention/PIN/privacy features not wholly verified.
- **P13 — Yayın sağlık haritası**: Kaynaklar için son başarılı açılış, ilk görüntü süresi ve bağlantı geçmişi; manuel test.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PR #43 TCP history independently passed all three CI workflows; merged 66db13fa. A3 tags the exact Media3 preparation and measures the actual rendered first frame; optional latest frame duration per source; new Android test pending. This remains bounded diagnostics, not comprehensive stream uptime or audio-only first-frame telemetry.
- **P19 — Altyazı laboratuvarı**: Gecikme ayarı, font, konum, çift satır ve kullanıcı dosyaları; cihazda desteklenen altyazı biçimleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E11 extends existing Media3 SubtitleView size/color and imported subtitles with normalized black opacity, edge, default-position bottom padding, font, shared native preview and reset. Three JVM tests; real settings instrumentation added. Delay, dual captions and bitmap format compatibility remain separate; combined Android build/runtime pending.
- **PX04 — Tek satır hızlı kategori**: Kaydırılabilir simgeler, son kategoriye dönme, favori kategoriyi sabitleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E8: actual visibleCategoryItems uses per-mode bounded category pins via Player Favorites settings, all layouts. Red-green JVM policy tests; physical UI pending. Last-category restore remains unimplemented. E9 adds reachable localized category/season search dialog within existing content search, actual list selection and no hidden category exposure. Standalone JVM tests; device runtime pending. E10 implements opt-in owner/session catalog return, four independent modes, current visibility/existence checks, excludes explicit source open and episodes; clear and toggle. Actual JVM policy tests. Combined Android build/runtime pending.
- **PX15 — Kaynak güncelleme farkları**: Yeni, silinen ve değişen içerik sayısı; başarısız güncellemede son sağlıklı kataloğu tut.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PR #44 exact ID and display metadata additions/removals/changes, transactional rollback, scoped partial refresh verified in standalone Android CI; merged 30e3cb55. Combined main 256 pending. Does not compare private playback URL changes.
- **PX16 — Kategori eşleştirme editörü**: Kaynakların farklı tür isimlerini tek standart kategoriye bağlama; toplu yeniden adlandırma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Owner-only actual Player category alias editor from favorites settings, current source/kind/group-specific hashed key, bounded 256 rules, standard and custom Turkish names, exact label counts and filtering synchronized, explicit save/restore original, source URL/entry/episode season and favorite/genre handling preserved. Native Kotlin/device tests pending.
- **PX21 — İçerik türüne göre akıllı arama**: Kanal, program, film, oyuncu, sezon/bölüm ve radyo araması; kaynak metadata kapsamıyla sınırlı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: A5: HayTvSearchQuery actual Player, EPG, favorites, multiview; 3 standalone JVM tests and source contracts pass, Android UI/runtime pending. E9 adds reachable localized category/season search dialog within existing content search, actual list selection and no hidden category exposure. Standalone JVM tests; device runtime pending.
- **PX22 — Kişisel izleme koleksiyonları**: İzlenecekler, hafta sonu, aile filmi gibi kullanıcı tanımlı listeler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvWatchCollectionPolicy/WatchCollections/Dialog and actual Player Library entry: owner-local named lists (8 x128), add/search current catalog film/series/episode, paged viewing/open, remove entry, confirmed list deletion. Opaque source+catalog identity, fresh profile/source/consent/lock checks; device tests and optional rename/sync remain.
- **PX25 — Film anlık sahne işaretleri**: Kendi izlediğin yerleri zaman damgasıyla kaydet; kullanıcı notu ve işarete dön.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Native film/episode scene time marks: actual Player tools/info, optional local note, explicit save/delete/seek; owner-only hashed media identity, prepared token and duration checks, bounded local storage. Not supported for live, web YouTube, ephemeral shared files or recordings. Android runtime and remote focus tests pending.
- **PX30 — Kişisel kütüphane istatistikleri**: Kaç film, bölüm ve saat izlendi; profil bazında silinebilir ve cihazda saklanabilir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner/child profile-scoped 7/30-day aggregate primary player elapsed intervals sampled with monotonic clock/current player identity and lifecycle; skips stale/long gaps, does not treat position or duration as watched time. Real completion events daily distinct SHA256 per movie/episode, bounded 64 per kind/day, no titles or raw source identifiers; visible history report, explicit separate clear. Kotlin/JVM new policy tests and real device verification pending.
- **PX35 — Yenileme hızı eşleştirme**: Destekleyen ekranlarda film FPS'sine uygun mod; güvenli zaman aşımıyla geri alma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual supported same-resolution Android display mode matching native VOD FPS, explicit 12s user preview and rollback on timeout, source/lifecycle invalidation, optional automatic reuse only confirmed mode IDs in same session with 4s actual-active check. No forced format changes, no live/YouTube/multiview/radio, device HDMI and TV validation pending. Three JVM policy tests authored, two source guards pass.

#### Temeli mevcut — yalnız eksik kapsam geliştirilecek (39)

- **P03 — Spor merkezi**: Birden fazla desteklenen yayını aynı ekranda izleme, aktif ses seçimi; düşük donanımda otomatik iki/tek ekran.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer.kt multiViewDialog and HayTvMultiViewDialog entry, pause/resume; simultaneous hardware decoder budget and adaptive audio remain.
- **P05 — Sinema modu**: Sahne renklerinden hafif ambiyans, uygun ekran oranı ve sade kontrol yüzeyi; animasyon kapatma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvApprovedPlayerPolicy and adaptive cinema/HTML theater native panels; aspect control and reduced decorative motion. Content-derived ambient color not proven.
- **P06 — Dizi maratonu**: Sezon/bölüm seçimi, sonraki bölüm sayacı ve metadata sağlanıyorsa jenerik atlama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer.kt autoNextEpisode and ended seriesId; next countdown and intro-skip backend metadata open.
- **P07 — HayCast ikinci ekran**: Telefonda TV'deki aktif yayının kanal listesi, EPG, altyazı, ses ve oynatım kontrolü.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing paired Player status and controls extended with actual corrected current/next guide intervals and server-time remaining minutes, validated bounded metadata only under explicit player scope and active HayPlayer screen. PWA native/web assets synchronized, cache revision v87, Node policy tested. Full second-screen channel/EPG navigation and physical phone/browser session tests pending.
- **P08 — Akıllı yayın kurtarma**: Donma veya kopmada sınırlı yeniden deneme; izinli eşdeğer alternatif varsa kaynağa geçme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer latestRecoveryEnabled + recovery job limited three reconnect attempts with alternate stream, reset after stable 30s. Same provider alternative URLs only; cross-provider matching/backoff/physical network recovery pending.
- **P09 — Gece izleme modu**: Desteklenen ses yolunda dinamik aralık azaltma, diyalog iyileştirme ve parlaklık sınırı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvNightVolumePolicy and HayTvPlayer applyPlayerVolume; volume cap works, true DRC/dialogue and screen brightness limits remain.
- **P11 — Profesyonel teknik panel**: Çözünürlük, FPS, codec, bitrate, tampon, düşen kare ve ağ durumu, yalnız ölçülebilen değerler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing actual native stats extended with preparation-tag/mediaId gating, previous-channel stale error eliminated in report; allowlisted typed anonymous export of codec, dimensions, frame rate, bitrate, buffer, first rendered frame, dropped frames and numeric error. Embedded/image metrics remain limited and no invented values; real device test pending.
- **P12 — Radyo stüdyosu**: Ses dalgaları, yayın metadata sağlarsa albüm ve şarkı; düşük güçte ekran kapalı dinleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer onMetadata real IcyInfo, radioScreenOff and HayRadioMiniPlayer queue controls/persistence. Spectrum visualizer and compatible album metadata pending.
- **P14 — Akıllı kalite seçimi**: Ağ geçmişine göre başlangıç kalitesi, uyarlanabilir bitrate sağlayan yayınlarda otomatik kalite.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer trackDialog VIDEO formats, automatic/highest and supported track override; network-history adaptive initial selection remains.
- **P15 — Hızlı zap paneli**: Son izlenen ve favori kanalları ince, kaydırmalı katman; OK ile anında aç.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer historyDialog and favoriteMosaicDialog actual selectable recent/favorite entries, source guard on favorite mosaic. Unified narrow zap layer and device focus verification pending.
- **P16 — Kişisel oynatma ön ayarları**: Spor, film, çocuk, radyo gibi profillere ayrı hız, ses, görüntü ve kontrol ayarları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Per-theme and media-mode visual layout now separate; existing global aspect/speed/night cap; named full playback calibration per mode open.
- **P20 — Akıllı içerik kartları**: İzlenen türü anlayan EPG, film detayları veya sezon/bölüm kartı; sadece gerçek metadata.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvAdaptivePolicy.kind and actual media-specific controls/contextual cards; live EPG now/next, series metadata and radio metadata. Full visual parity and device test pending.
- **PX01 — Modüler kontrol paneli**: TV, film, dizi ve radyo için ayrı düzen; kullanıcı butonları taşır, sıralar, gizler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Theme-specific adaptive Player layout and ReferencePlayerTvFooter; fully editable independent controls not verified.
- **PX02 — Üç seviyeli kontrol katmanı**: İlk OK minimal oynatma, ikinci OK ayrıntılı araçlar; uzun basışta içerik menüsü.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer controlsVisible, adaptiveTray modes/categories/channels, toolsDrawer/modal; separate control recovery and locking. Exact three-stage focus/wide/narrow visual verification pending.
- **PX03 — Yan panel stüdyosu**: Kanal/kategori listesinin sağ, sol, alt konumu; genişlik ve şeffaflık ayarı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvApprovedPlayerPolicy + HayTvAdaptiveLayout actual left/right/bottom rails and responsive panel bounds; arbitrary user width/side studio open.
- **PX05 — Kanal kartı tasarım setleri**: Logo odaklı, metinli, posterli, kompakt ve büyük yazılı kart biçimleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer channel logos and adaptive layout-specific poster/rail styles; independent per-source card design presets pending.
- **PX06 — Akıllı bilgi barı**: İzlenen içeriğe göre EPG ya da film özeti/sezon; konum, süre ve boyut kişiselleştirilir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PlayerInfoCard and guide current/next, infoPanelScale+Position, current catalog film/episode metadata. Complete per-kind layout and runtime fidelity pending.
- **PX07 — Program zaman çizelgesi**: EPG'nin saatlik yatay görünümü, gün değiştirici ve program detayına tek tuş.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Guide E15 filters, date navigation and corrected schedules; LiveGuideTimeline, programme reminders. Scrub/seek archive and long-duration device test pending.
- **PX08 — Oynatma ekranı önizleme editörü**: Arayüz yerleşimini video durdurmadan, ayar kaydetmeden önce deneme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual Player information card position and scale draft, live preview in current playback with explicit save, 15s timeout, back/source/profile conflict rollback, preserves underlying reference theme geometry and existing style picker. Wider all-component preview remains planned. Two JVM policy tests authored; native/TV focus pending.
- **PX10 — Kenar güvenli alan düzeni**: Overscan, farklı TV çözünürlükleri, mobil yatay ve altyazı güvenli alanı ölçüme göre ayarlanır.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Real opt-in TV display-class calibration applied uniformly to primary Player navigation/catalog/transport overlay only, recording/loading offsets respect inset, toggle in native Player appearance and existing calibration screen. Full-screen video and default layout unchanged, subtitle, special trays and all reference-layout physical overscan/dpad tests pending.
- **PX12 — Akıllı kaynak birleştirme**: Aynı kanal veya film kopyalarını doğrulanan kimliklerle eşleştir; kullanıcı seçimi korunur.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer distinct catalog entries by source/item, alternative sources and detail source picker; reliable cross-provider identity merge not yet.
- **PX13 — Yedek kaynak zinciri**: Bir içerik için kullanıcının izinli alternatiflerini öncelik sırasına koy.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer playbackUrls/latestAlternate/reconnect budget. Already-supplied alternatives only; configurable equivalent provider chain and consent still needed.
- **PX17 — Logo ve EPG eşleştirme**: Gerçek kanal kimliğine göre kaynak eşleştirme, önizleme, manuel düzeltme; hakları uygun logolar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Iptv hayEpgChannelMatches stable EPG id/channel name, Iptv logo fallback when missing. Manual per-source logo/EPG mapping editor not verified.
- **PX18 — Kaynak dışa aktarma seçici**: Yalnız seçilen kaynak, favori ve kategori düzenini dışa aktar; şifre ve özel bağlantıları varsayılan hariç tut.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing encrypted full backup unchanged. Actual owner selected-source/current-kind redacted layout reference exports real raw group order/count/visibility/pin state and exact scoped favorite order; optional labels off by default with link/opaque-label rejection and exact user preview, no URL/account/source identity, explicit SAF readback/current source and layout revalidation. Bounds 128 groups/favorites with truncation indicator; not a connection backup or layout import. Physical tests pending.
- **PX19 — Yerel medya tarayıcısı**: İzinli USB/SD/ağ klasörlerinde film, dizi, ses ve altyazı indeksleme; erişim kullanıcı seçimine bağlı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Player library HayCast received files filter video/audio/image and local media open, file actions. General SAF folder browser and safe indexed media search pending.
- **PX20 — Katalog için artımlı yükleme**: Çok büyük listelerde önce kategoriler ve son kullanılanlar; ardından küçük gruplar halinde katalog.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Player library 100-item pagination, catalog index/delta preservation. Provider incremental network load/virtualization and low-RAM measurements open.
- **PX23 — Seri gruplama düzenleyicisi**: Çok kaynaklı sezon ve bölümde sıra, özel ad, eksik bölüm ve yinelenen numara denetimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Player series ID grouping, fresh episode load, season/episode sorting. User-defined group overrides not implemented.
- **PX24 — İçerik keşif kartları**: Tür/yıl/çözünürlük/izleme süresi bilgisini filtrele; yalnız kaynağın sağladığı gerçek değerler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalMediaDetailDialog metadata, detail action/source choices and home discovery shelves. Rule-based discovery user editor and provider validation open.
- **PX26 — Aile önizleme kartı**: Yaş sınıflandırması sağlanmış içeriklerde belirgin yaş etiketi ve profil kuralı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt:1704 — Ebeveyn PIN/kilit denetimi mevcut. Kaynağın güvenilir yaş sınıflandırması, görünür yaş rozeti ve eksik yaş verisi politikası açık.
- **PX28 — Çalma sırası düzenleyicisi**: Film/radyo/yerel ses öğelerini anlık kuyruğa ekle; sırala, çıkar, kaydet.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayRadioMini actual session controls and owner-only bounded named saved queues, opaque station references, currently authorized catalog resolution with active playback preserved; film/local audio remain. Source guards passed, JVM and Android runtime pending.
- **PX29 — Radyo tür ve ülke gezgini**: İzinli istasyonlarda dil, tür ve ülke; yayın kalitesi ve son erişilebilirlik göstergesi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual radio current-catalog country and tag facets, country only from trusted Radio Browser metadata and unknown explicit, case/diacritic normalized tags, counts and intersection with categories/search/zap; source group visibility respected, active playback unchanged, reset and source-change clearing. No new catalog fetch; comprehensive international sources and real TV focus remain.
- **PX31 — Cihaz codec profili**: Gerçek donanım/yazılım decoder desteği, uyumlu alternatif ve sorunlu decoder'ı devre dışı bırakma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual local MediaCodecList decoder capability matrix includes known video MIME, 720p30/1080p60/2160p30/60 claims, hardware acceleration API29+, reported audio input channels and current Display HDR labels; unknown vs unsupported distinguished, no codec allocation or playback claim. Real HDR/decoder throughput and device verification pending.
- **PX33 — Ses gecikmesi ve kanal seçimi**: Kaynağa ve cihaz sürücüsüne bağlı A/V senkron ayarı; stereo/çok kanal durumu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/HayTvPlayer.kt:85 — Gerçek ses parçası seçimi var. Kaynak başına A/V gecikme kalibrasyonu ve kanal/çıkış durumunu ayrı doğrulamak gerekiyor.
- **PX34 — Ses çıkışı ve ses odağı merkezi**: HDMI, Bluetooth, dahili ses desteğini göster; başka uygulama ses aldığında duraklatma kuralı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalAudioFocusCoordinator request/pause/duck/release actual full Player/mini/multiview; SystemDiagnosticsHelper audio outputs. Device route picker and per-source output preference pending.
- **PX36 — Görüntü mimarisi seçenekleri**: Letterbox, crop, zoom, özel oran, güvenli HDR uyumluluğu; desteklenmeyen HDR dönüşümü iddiası yok.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPlayer aspect selection fit/zoom/fill linked to pref; advanced HDR and display-specific acceptance remain.
- **PX37 — Kayıt kalite ve alan politikası**: İzinli kayıtta süre, alan, ağ ve saklama sınırı; dolmadan uyarı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner configurable local reserve 64–2048 MiB and recording size cap 512/1024/2048 MiB, default preserves old limits; immediate and scheduled startup preflight, direct known-length preflight, synchronized real free-space check before segment/chunk write. HLS temporary segment committed only after complete write; completed recording folders never overwritten at new start. No automatic deletion of finished recordings; existing partial HLS finalization preserved. USB/Drive still local staging; device full-disk and concurrent worker tests pending.
- **PX38 — Bağlantı zaman aşımı kuralları**: Kaynak türü başına başlangıç bekleme, yeniden deneme aralığı ve vazgeçme eşiği.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing playback/source timeout kept. Added independent owner recording connection/read timeout mode: original HLS 8s and direct 10/15s defaults unchanged, opt-in exact source timeout 5–60s or fixed10/20/30/60s, both real HTTP recording adapters, snapshots at new recording start. Normal playback/timeshift unchanged; other per-operation policies and device/network tests pending.
- **PX39 — Arka plan oynatma politikası**: Ana ekrana çıkınca devam et/duraklat/radyo mini bar; ekran kapanınca ses tercihi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayRadioMiniPlayer and HayTvPlayer pause/resume / mini playback paths; background lifecycle/every media policy requires actual device.
- **PX40 — Oynatıcı ayar tanılama ve geri al**: Hangi ayarın varsayılan dışı olduğunu, değiştirme geçmişini ve tek ayarı sıfırlamayı göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual Player settings diagnostics tab exposes 12 allowlisted settings, readable defaults, changed-only/all, per-key reset, session-only last reset undo with fresh owner and expected-value check. No source/PIN/credentials/other settings enumerated or reset. Full persistent history and all settings, native device verification pending.

#### İnceleme açık — henüz kod yok demek değil (2)

- **P01 — Akıllı kanal geçişi**: Sonraki veya önceki kanalı cihazın bellek ve ağ bütçesine göre hazırlama.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **P17 — Senkronize izleme listesi**: Telefon ile TV arasında açıkça eşleştirilen yerel medyayı kaldığın yerden sürdürme.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.

### Ana ekran / tema / duvar kâğıdı / kart

#### Mevcut — yeniden kodlanmayacak, cihaz kabulü açık (9)

- **L07 — Hayal Galeri modu**: Kullanıcı fotoğrafları ve lisanslı sanat eserlerinden çerçeveli tablo görünümü; OLED yanma koruması.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AmbientGallerySettings.kt and AmbientGallery.kt: user photo selection, art, frame, palette, DreamService/ambient; device acceptance open.
- **DW10 — TV tablo ve ortam modu**: Lisanslı ve kişisel sanat/fotoğraf koleksiyonunda çerçeve, paspartu, ışık, sıra ve uyku süreleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AmbientGalleryPolicy.kt options frame, palette, blackout, slide; AmbientGallery.kt actual View rendering and wake exit.
- **DW11 — OLED piksel kaydırma ve sabit görüntü koruması**: Uygun cihazlarda hareketsiz öğeleri hafifçe kaydır, zamanlanmış kararma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AmbientGalleryPolicy.kt shift and blackout, AmbientGallerySettings.kt switches; OLED/device acceptance and no hardware protection guarantee.
- **HM09 — Kullanıcı tercihine göre kontrol efekti**: Odak halkası, yumuşak parıltı, gölge, renk yoğunluğu ve büyüme yüzdesi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Pages focus settings actual FocusAppearanceState tint/intensity/scale/thickness/speed, Ui.FocusBox and ThemeElementAppearance settings. Device and critical focus coverage pending.
- **KI04 — Kart afişi önizleme editörü**: Poster oranı, köşe, kenarlık, metin alanı, rozet ve arka plan ayarlarını canlı göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearanceDialog artworkPositionX/Y, zoom, fit, title alignment and rendered preview, TvHome actual media card layout uses same properties. On-device editor/output comparison pending.
- **KI10 — Kısa açıklamayı aç/kapat**: Uzun açıklamalarda kaydırma ve genişletme; kumanda odağı kaybolmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: DetailSynopsisDialog actual expanded description, HayalMediaDetailDialog opening. D-pad scroll and re-entry focus tests pending.
- **TX05 — Tema bazlı özel menü yapısı**: Yatay, yan, alt ve açılır menü seçenekleri; her temaya özgü gerçek yerleşim.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Themes.kt distinct approved layout IDs and PremiumHomeLayout.forWindow topology; actual reference fidelity/device verification open.
- **TX15 — Köşe ve çerçeve editörü**: Kart bazında yuvarlaklık, border kalınlığı, opaklık ve odak halkası.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearanceDialog radius, borderWidth/borderStyle, colors and reset; actual element consumption and focus device acceptance.
- **TX19 — TV ve mobil tema varyantları**: Aynı tema kimliği, farklı ekran ölçüleri ve dokunma/kumanda düzenleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PremiumHomeLayout.forWindow and HayTvReferenceGeometry width/height adaptation; TV/phone paired runtime screenshots open.

#### Kaynakta yeni kodlandı — kabul doğrulaması açık (4)

- **L08 — Hızlı işlem paleti**: Kumandadan tek menüyle herhangi bir uygulama, ayar veya içerik türüne hızlı erişim.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual Quick Settings palette, local Turkish fuzzy search from visible permitted apps and allowlisted modules/content modes, live/film/series/radio navigation, same-page Player one-shot request, exact owner and module checks and hidden-app exclusion. Settings query passes once in memory to existing full searchable Settings catalog only, no command execution. Three JVM tests authored; TV focus/device pending.
- **DW06 — Duvar kâğıdı kompozisyonu**: Odak noktası, ölçek, yakınlaştırma, konum, kırpma ve 16:9/4:3 önizleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: WallpaperFramePolicy validated crop/fit, 100–175% zoom and 3x3 focus point; actual WallpaperLayer and 16:9/4:3 editor share FramedWallpaper pixel geometry; owner-confirmed save, expected URI/frame checks, static defaults preserve existing center crop. Real TV/mobile preview and extreme aspect tests pending.
- **KI12 — Kart uzun basış menüsü**: Rafa sabitle, sırala, düzenle, sakla, favorile, kaynağa git gibi güvenli bağlama özel işlemler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial: PR #45 contextual Continue-card menu adds hide / appearance / restore, standalone CI passed, merged 0d70cb14. Other card types and additional actions still require audit.
- **TX20 — Tema bazlı Player seçimi**: Her tema için ayrı TV, dizi, film, radyo görünüm eşleştirmesi; bağımsız tercihler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvApprovedPlayerPolicy.modePreferenceKey/effectiveStyle; actual Player appearance panel has separate owner-local per-theme TV/movie/series/radio override and return to inherited shared selection. Existing session identity untouched. Runtime/TV visual verification pending.

#### Temeli mevcut — yalnız eksik kapsam geliştirilecek (59)

- **L01 — Akıllı ana ekran düzeni**: İzleme saatine veya profil tercihlerine göre rafların konumu; tüm otomasyonlar isteğe bağlı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Pages.kt:2900 — Hazır sahneler önizleme ve geri alma ile var; saat/profil bazlı otomatik raf yerleşimi ayrı eksik.
- **L02 — Odalar ve sahneler**: Sinema, spor, çocuk, müzik, misafir gibi bağımsız ana ekran çalışma alanları; tek tuşla değişim.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Model.Cfg.applyPreset actual scene presets cinema/night/minimal/saver/work/family/music/travel/focus/reading/presentation; Pages scene actions. Separate saved workspaces and nondestructive switching pending.
- **L03 — Gelişmiş canlı widget stüdyosu**: Kullanıcı kendi bilgi kartını oluşturur; konum, boyut, içerik ve güncelleme sıklığını belirler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: UnifiedHomeEditor.kt: real component target catalog, widget/placement options and undo. Fully user-authored information cards and refresh policies remain.
- **L04 — Kumandayla görsel düzenleme**: Izgara üstünde hizalama, sürükle/taşı, geri al, varsayılan düzene dön, temaya özel kayıt.
  - Kaynakta kayıtlı kanıt / kalan kapsam: UnifiedHomeEditor.kt: row/order/visibility and appearance edits with undo; full grid snap and measured TV focus acceptance open.
- **L05 — Canlı tema önizleme**: Değişiklik yapılmadan önce tüm ana sayfa, Player, HayBook ve HayCast görünümü; tema karşılaştırması.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalSetup theme gallery references and live preview, HayPlayerVisualStylePicker actual Compose placement preview. Real cross-module captures and side-by-side device comparison pending.
- **L06 — Dinamik arka plan sahneleri**: Gün doğumu, gece, mevsim ve duvar kağıdı geçişleri; düşük güçte statik seçenek.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Themes.ThemeBackgroundCanvas theme glow drift and WallpaperSchedule day/night local scene. Seasonal user schedules and transitions still partial.
- **L09 — Erişilebilir tema seçenekleri**: Yüksek kontrast, büyük yazı, güçlü odak halkası, azaltılmış animasyon, renk körlüğü paletleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: MainActivity density.fontScale * cfg.bigText and Pages focus color/intensity/thickness/scale, reduction via actual motion policy. System-wide color-vision palettes/accessibility testing open.
- **L10 — Bileşen paketleri**: Raf, ikon, dock ve widget görünümünü tek tek veya tema ile dışa/içe aktarma; sürüm uyumluluğu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/ThemeAppearancePresetStore.kt:59 — Tema görünümü yerel ön ayarları var; izinli bileşen bazlı taşınabilir içe/dışa aktarım açık.
- **DW03 — Duvar kâğıdı zamanlayıcısı**: Saat, gün, hafta ve mevsime göre ayrı sahne; yerel saat ve kullanıcı tercihi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Opt-in local day/night art schedules by current local hour and weekday, existing wallpaper retained; personal media slots and seasonal schedule pending.
- **DW04 — Bağımsız ekran arka planları**: Ana sayfa, uygulamalar, Player, HayBook, HayCast ve ayarlar için ayrı duvar kâğıdı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Owner opt-in independent offline art, palette and opacity per theme/section, actual drawing inside home/apps/settings/HayCast/HayBook library/framed Player surfaces; default unchanged. Personal file per section and additional phone/TV verification pending.
- **DW05 — Akıllı arka plan bulanıklığı**: İçeriğin okunaklılığı için menü açıldığında bulanıklık ve otomatik kenar karartma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Wallpaper.kt:74 — Arka plan opaklığı mevcut; içerik/menü durumuna göre otomatik bulanıklaştırma ve kenar karartma doğrulanmadı.
- **DW07 — Fotoğraf slayt gösterisi**: Seçilen kişisel klasörleri karıştır, geçiş süresi ve efekti; silinen görsele geri dönüş.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AmbientGalleryPolicy.kt photoIndex and slideSeconds, AmbientGallerySettings.kt add/remove photos; watched folder and shuffle/transition variety open.
- **DW08 — Canlı görsel temalar**: Kullanıcı seçimiyle hafif yağmur, kar, yıldız, gün batımı, dalga ve parçacık; güç sınırı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual opt-in offline procedural rain/snow/stars/waves/sunset behind the home content only; 18 animated or 8 static particles maximum, lifecycle/motion/lite/safe-mode respects existing policy, separate theme setting and preview. Device GPU/frame measurements pending.
- **DW09 — Otomatik karanlık sahne**: Yerel saat veya kullanıcı planına göre yumuşak karanlık parlaklık geçişi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual opt-in local-time background-only darkening on supported section surfaces, configurable hours and intensity, cross-midnight interval, first/last 30-minute fade, foreground minute refresh, light-theme cap. No device brightness or video/reading overlay; device visual test pending.
- **DW12 — Ekran kaynakları ve lisans merkezi**: Görselin kaynağı, boyutu, formatı, lisansı ve saklama konumu; telifli görseller otomatik çekilmez.
  - Kaynakta kayıtlı kanıt / kalan kapsam: WallpaperCreditPolicy recognized Commons license metadata; requires author for CC BY/BY-SA, permits documented public-domain/CC0 labels, bounded metadata fetch and no redirect. Actual selected wallpaper stores tied source title/artist/license/canonical page atomically, UI displays source action and decoded preview dimensions, local selections clear old credit. Provider metadata is not independently verified legal rights; live device network and full file provenance/version center open.
- **HM01 — Menü geçiş profilleri**: Kaydırma, solma, fırlatma, cam geçiş, katlanma ve derinlik seçimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual per-theme owner navigation entry motion: off/fade/slide/depth, four slide directions, 150/250/350 ms; current single page layer only, no prior page composition or media/permission/setup route changes, reduced-motion and lightweight/safe mode honored. Fold/glass/exit and focus motion timeline and physical D-pad verification remain open.
- **HM03 — Hareketli poster afişleri**: Yalnız izinli önizleme medyası veya yerleşik hareket efektleri; otomatik video isteğe bağlı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/TvHome.kt:1389 — Sessiz izinli fragman/önizleme akışı ve düşük veri kontrolü var; poster düzeyinde ayrı hareket efekti/düzen doğrulanmadı.
- **HM04 — Kart mikro animasyonları**: Odak, basma, favori ve kayıt durumunda farklı kısa animasyon.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Ui.FocusBox and ThemeElementAppearance.themeElementMotion actual focus/visual style, Widgets app focus lift/scale. Separate favorite/recording reactions open.
- **HM06 — Menü geçiş yönü**: Tema başına sol/sağ/yukarı/aşağı, yön tuşuna göre doğal hareket.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual per-theme owner navigation entry motion: off/fade/slide/depth, four slide directions, 150/250/350 ms; current single page layer only, no prior page composition or media/permission/setup route changes, reduced-motion and lightweight/safe mode honored. Fold/glass/exit and focus motion timeline and physical D-pad verification remain open.
- **HM07 — Fizik tabanlı kart hareketi**: Yaylanma, sönümleme, ölçek ve dönüş; hızlı kumanda gezintisinde animasyonu kes.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Widgets AppTile focusScale/focusLift tween and ReferenceDockTile scale; TV focus scroll avoids repeated animation; physical spring damping settings pending.
- **HM10 — Menü ve kart performans bütçesi**: Düşük RAM veya FPS'de pahalı efektleri otomatik azalt; kullanıcı sabitleyebilir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: MainActivity HayalPerformancePolicy.resolveProfile and lite/safe/anim gates; real RAM/FPS adaptive feedback and calibration pending.
- **HM11 — Hareket süresi ve gecikme merkezi**: Her menü ve kart için ayrı süre, gecikme ve tekrar; gerçek önizleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Pages motionSpeed/focusSpeed, UnifiedHomeEditor animation tab and actual theme background focus durations. Independent per-component time/delay preview pending.
- **HM12 — Hareket azaltma profili**: Görsel hassasiyeti olan kullanıcı için tüm efektleri sadeleştirme ve statik önizleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: DecorativeMotionPolicy and LocalDecorativeMotionEnabled wire actual existing animation switch, lite and safe mode to theme/canvas, focus, app/dock, weather, profile, adhan and remote decorations; no invisible infinite adhan clocks, static indicators preserved. Other independently implemented animation paths and device verification open.
- **KI01 — Tam ekran sinematik detay**: Arka plan afişi, poster, başlık, gerçek açıklama ve uygun eylemler; ekran oranına göre.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalMediaDetailDialog actual MediaDetailPresentation.layout, poster/backdrop, metadata and available actions. Real screenshots and fullscreen 16:9/device navigation checks pending.
- **KI02 — Kompakt açılır kart**: Kumanda ile OK sonrası ekranı kaplamayan küçük bilgi penceresi; genişletme seçeneği.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Optional compact detail inset (80% width/82% height) on adequately sized screens; default original full layout; separate theme/profile choice, expanded toggle, guest session only. Device visual/remote validation pending.
- **KI03 — İçerik türüne özel pencere**: TV için yayın akışı, film için süre/tür, dizi için sezon/bölüm, radyo için frekans/metadata.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalMediaDetailDialog live/series/movie branches, guide, DetailEpisodesDialog and source metadata; separate radio detail frequency/metadata experience pending.
- **KI05 — Bilgi penceresi şablonları**: Sol poster/sağ bilgi, üst geniş afiş, bölünmüş panel, alt bilgi şeridi seçenekleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: MediaDetailPresentation.layout(theme.id,width,height) controls poster fraction, landscape artwork, guide order/spacing/radius. User-defined independent templates not implemented.
- **KI06 — İzleme durumu rozeti**: İzlendi, devam et, yeni, favori, kayıt var ve kaynak hatası gibi gerçek duruma dayanan etiket.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Detail flags and exact-item progress plus optional real home movie/series status badges per theme/shelf, owner setting with current-profile data, guest hidden, source/lock filtering; no invented watched status. New/recording/error badges and device verification remain.
- **KI07 — Gerçek film ve dizi meta bilgi bölümü**: Yıl, tür, süre, yaş etiketi, dil, altyazı ve kaynak bilgisi mevcutsa göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalMediaDetailDialog actual metadata/synopsis/year/source/tracks probe and DetailInfoDialog. Availability and age/language/source-specific coverage need device validation.
- **KI08 — Kanal akışı bilgi kartı**: Şu an/sonraki program, progress ve desteklenen program hatırlatıcıları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalMediaDetailDialog matched programme guide current/next and program dialog; user reminder lifecycle not proven for all sources.
- **KI09 — İçerik için çoklu kaynak seçim penceresi**: Aynı içeriğin izinli alternatifleri, kalite/language farkı ve kaynak adı; tek kaynağa zorlamaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalMediaDetailDialog builds distinct approved/accessible sources and DetailSourcePickerDialog. Actual provider quality/language availability differs, source verification pending.
- **KI11 — Kart eylem düğmesi yönetimi**: İzle, devam et, favori, ayrıntı, kaynak, uygunsa kayıt/fragman; kullanıcı olmayan eylemi gizleyebilir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual profile/theme detail appearance editor hides optional favorite/watchlist/shelf navigation/similar content controls, defaults keep all, mandatory play/source/info/close never removed. Settings entry always available in info. Action-specific visual and focus tests remain.
- **KI13 — Poster görsel hatası geri dönüşü**: Afiş yoksa yerel temiz görsel ve başlık; yanlış poster veya sahte puan gösterilmez.
  - Kaynakta kayıtlı kanıt / kalan kapsam: TvHome heroArtworkFailed and posterFailed state with fallback, multiple actual renderers. Uniform fallback across all targets not proven.
- **KI14 — Kart detaylarında gezinme**: Detay penceresi açıkken sonraki/önceki kart, geriyle aynı odak konumuna dön.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Real previous/next navigation in currently filtered shelf, no wrap, exact unambiguous identity, same kind, fresh profile/source approval/lock check, stop preview before move; stable root dialog restoration retains initial opener. Physical D-pad focus validation pending.
- **KI15 — Kart detay paneli erişilebilirliği**: Yazı büyütme, yüksek kontrast, ekran okuyucu, odak sırası ve dokunmatik kullanım.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual opt-in 100/110/120% main detail font scaling through Compose density, respects existing system font scale; 120% uses full window rather than compact, optional controls and fallback header focus, profile/theme persistence with guest transient. High-contrast, sub-dialog typography, screen reader and physical TV tests remain.
- **LA01 — Ana ekran düzen profilleri**: Profil ve saat aralığına göre ayrı kaydedilen raf, dock ve widget dizilişi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Pages.kt:2906 — Çalışma ve diğer manuel sahneler var; profil/saat bazında bağımsız raf/dock/widget kayıtları ayrı açık.
- **LA02 — Raf düzenleme konsolu**: Raf başlığı, satır/sütun, kart aralığı, kaynak, otomatik görünürlük ve sabitleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: UnifiedHomeEditor.kt shelf order/visibility/appearance, ShelfTitleAppearancePrefs and detail rows; custom-source rules and device acceptance open.
- **LA03 — Dock akıllı organizasyonu**: Kullanıcı uygulamaları kategorilere ayırır, ikinci sıra ve açılır klasörler; düzen ayrı kaydedilir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Pages.kt:2854 — Tema başına 1–3 dock satırı mevcut; kategoriye göre otomatik gruplama ve dock içi klasör açıklığı kaldı.
- **LA04 — Üst menü bileşen sıralama**: Saat, hava, bağlantı, ses, bildirim gibi modüllerin görünürlük, boyut ve konum yönetimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: UnifiedHomeEditor.kt top frame, TopMenuFramePrefs and top component appearance; independent ordering/position across all layouts open.
- **LA06 — Ana ekran odak önceliği**: Başlangıç odağı, son odak, menü dönüşü ve raf sınır davranışını seç.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual TV home no-focus entry policy per profile: existing default, top navigation, dock, continue shelf, last recognized home section; only currently registered visible enabled target, navigation epoch rechecked before restore and fallback; ephemeral last position, no guest persistence. Existing focus preserved, no new directional interception, physical TV validation and configurable cross-rail boundary pending.
- **LA07 — Görsel düzen kilidi**: Yanlışlıkla taşımayı engelle; düzenleme moduna özel uzun basış.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Per-theme persistent owner-only section geometry lock in UnifiedHomeSections actual visibility, resize, shelf order/move/reset guards; Settings Ana ekran and UnifiedHomeEditor lock/unlock; ordinary settings actions detect locked and avoid fake undo; explicit global reset can proceed. Not full widget/dock/icon style lock or PIN security; device focus and all editor paths remain to verify.
- **LA08 — Varsayılan yerleşim paketleri**: Duvar kâğıdı hariç veya dahil, yalnız görünüm veya tüm düzeni sıfırla.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Pages.kt:2905 — Varsayılan sahne var; duvar kâğıdı dahil/hariç bileşen seçmeli düzen sıfırlaması ayrı doğrulanacak.
- **LA10 — Ana ekran görünüm hata kontrolü**: Kesilen metin, taşan kart, çakışan panel ve erişilemeyen buton için test raporu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/PremiumHomeLayout.kt:51 — Referans ölçüleri ve kaynak geometri kontrolleri var; gerçek ekranda otomatik taşma/çakışma ve kumanda kabul raporu eksik.
- **TX01 — Tema yerleşim haritası**: Görsel olarak her modülün konumunu, ölçüsünü ve taşma sınırını ayarla; 16:9 referans.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/PremiumHomeLayout.kt:51 — Tema bazlı gerçek geometri yardımcıları mevcut; kullanıcıya görsel yerleşim haritası, ölçü kontrolü ve taşma testi gerekiyor.
- **TX02 — Tema katmanları**: Arka plan, kart, üst menü, widget, dock, ikon, Player paneli ayrı düzenlenebilir katman.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearancePrefs stores independently by theme and element; UnifiedHomeEditor targeted top/dock/widget/rows; full cross-module layer studio open.
- **TX03 — Bileşen şablon kitaplığı**: Hazır kart, poster, menü, raf, rozet, bilgi barı, pencere ve mini player şablonları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/ThemeElementAppearance.kt:567 — Görünüm ön ayarı ve özellik editörü var; bütün bileşen türleri için ayrı şablon kitaplığı henüz doğrulanmadı.
- **TX06 — Derinlik stüdyosu**: Z ekseni, perspektif, gölge, kart yükselmesi ve odak animasyonu; cihaz bütçesi ile.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearanceDialog depth/motion controls and themeElementMotion graphs; full per-layer perspective timeline open.
- **TX07 — Animasyon zaman çizelgesi**: Giriş/çıkış/odak animasyonu, hız ve geçiş eğrisi; animasyonu tümden kapatma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual per-theme owner navigation entry motion: off/fade/slide/depth, four slide directions, 150/250/350 ms; current single page layer only, no prior page composition or media/permission/setup route changes, reduced-motion and lightweight/safe mode honored. Fold/glass/exit and focus motion timeline and physical D-pad verification remain open.
- **TX09 — Etkileşim durumları**: Normal, seçili, odaklı, basılı, pasif ve hata görünümü için ayrı stil.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/ThemeElementAppearance.kt:580 — Odaklı ve seçili görünüm işleniyor; her etkileşim durumu için kullanıcı tanımlı ayrı stil açık.
- **TX11 — Renk şeması laboratuvarı**: Ana vurgu, ikincil, metin, hata, kenarlık ve yüzey renkleri; otomatik kontrast denetimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Real per-element color editor calculates sRGB solid-swatch alpha-composited contrast ratio on theme reference base; highlights low ratio and explicitly applies recommended black/white text with existing theme-element undo. Photo/gradient actual screen not measured; whole-theme editable palette and device visual validation pending.
- **TX13 — Yazı stili kütüphanesi**: Lisansı uygun fontlar, metin boyutu, satır yüksekliği, kalınlık, büyük harf seçenekleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearanceDialog fonts preview and explicit textSize/title/subtitle preferences; font library/license and line-height controls remain.
- **TX14 — İkon paketi yöneticisi**: Yerleşik ve kullanıcı paketinde eksik ikonlara güvenli geri dönüş; sürüm ve lisans bilgisi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearanceDialog built-in icon packs plus IconStudio.kt; import package manifest/compatibility.
- **TX16 — Temaya göre bildirim stili**: Bildirim konumu, kart boyutu, öncelik rengi, görünme süresi; kritik uyarılar korunur.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/NotificationUi.kt:120 — Tema renkleri, konum, süre, saydamlık önceden vardı; tema başına kompakt/standart/geniş kart genişliği bu tur eklendi. Tema başına diğer tercihler ve gerçek cihaz kabulü açık.
- **TX17 — Saat/hava/namaz widget tasarım grupları**: Mevcut gerçek veriye bağlı stiller, okunaklılık, göster/gizle ve konum.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Widgets.kt:478 — Saat görünümünde 50 stil ve gerçek saat çizimi var; hava/namaz bileşenlerinin ayrı tasarım ve konum kapsamı denetlenecek.
- **TX18 — Kısa/uzun basış ayar menüsü**: Temanın istediği bileşene uygun ayarları aç; kumandayla erişilemeyen alanlara düzenleme kısayolu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: TvHome long press top icon, shelf, category, home edit and continue card; UnifiedHomeEditor explicit component targets. Complete long-press reachability matrix pending.
- **TX21 — Tema sürüm ve değişiklik geçmişi**: Önceki sürüme dön, tek bileşeni geri al, kullanıcı tema yedeğini koru.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/ThemeAppearancePresetStore.kt:70 — Yerel görünüm ön ayarları uygulanıp silinebiliyor; sürümlü değişiklik geçmişi ve bağımsız bileşen geri alma açık.
- **TX22 — Tema paketi içeriği önizleme**: Aktarım öncesi görsel, font, ikon ve değişecek ayarları göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/ThemeAppearancePresetPanel.kt:87 — Yerel ön ayar seçim/uygulama ekranı var; dosya içe aktarmadan önce font/ikon/ayar farkı önizlemesi açık.
- **TX23 — Kullanıcı teması çoğaltma**: Hazır temayı silmeden kendi kopyasını oluştur ve adlandır.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Named same-base local explicit component appearance snapshots; full layout/widget copy and physical device verification remain open.
- **TX25 — Referans görsel doğrulama**: Gerçek ekran ve HTML ölçü karşılaştırması, taşma ve odak kontrolü; görsel fark raporu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: docs/THEME_REFERENCE_FIDELITY.md and promotion/reference-manifest.json actual gallery gate, source comparison; current APK captures and visual comparison remain open.

#### İnceleme açık — henüz kod yok demek değil (12)

- **DW01 — Çok katmanlı paralaks arka plan**: Ön/orta/arka plan görsellerinin kumanda odağına göre hafif hareketi; hareket azaltma modu.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **DW02 — Video duvar kâğıdı editörü**: Kullanıcı videosu kırpma, başlangıç/bitiş, döngü, ses ve kalite seçimi; varsayılan sessiz.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **HM02 — Raf dalga animasyonu**: Odak hareketine göre komşu kartlarda kontrollü gecikmeli geçiş; göz yormayan süre.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **HM05 — Hareketli üst/alt menü**: Kumanda ile açılan ince panel, menü gizlenme eşiği ve sabitleme ayarı.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **HM08 — Hareketli kategori seçici**: Seçili kategori için takip eden vurgu, kaydırma hızı ve kategori çubuğu konumu.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **LA05 — Kişisel widget veri izinleri**: Her widget için veri kaynağı ve eriştiği izinler, yenileme periyodu ve pil etkisi.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **LA09 — Uzaktan önizleme ve düzenleme**: Telefon/PWA üzerinden taslak yerleşim, TV onayıyla uygula.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **TX04 — Akıllı grid ve mıknatıslı hizalama**: Kumanda ile adım adım konum; kenara, merkeze, rehber çizgisine otomatik hizalama.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **TX08 — Gelişmiş doku ve ışık**: Cam, mat, metal, ahşap, kumaş, renk geçişleri; yüksek kontrast sınırı.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **TX10 — Video arka plan yönetimi**: Kullanıcı tarafından sağlanan veya lisanslı hafif döngüler; ses kapalı, performansa göre statik alternatif.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **TX12 — Akıllı duvar kağıdı paleti**: Görselden renk çıkar, önizle ve seç; mevcut tema düzeni değişmez.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **TX24 — Tema eklenti kataloğu**: Sadece veri ve onaylı bileşen şeması, rastgele çalıştırılabilir kod yok; izin/lisans denetimi.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.

### HayCast / PWA / bildirim / sesli asistan

#### Mevcut — yeniden kodlanmayacak, cihaz kabulü açık (17)

- **C04 — İki yönlü dosya kasası**: Kaldığı yerden devam eden aktarım, bütünlük kontrolü, aktarım geçmişi; yalnız onaylı eşleştirme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastFileTransferStore.kt exists; audit verified bytes/resume/privacy.
- **C06 — Ekran paylaşımı merkezi**: Telefon→TV ve TV→telefon yerel/izinli ekran paylaşımı; DRM korumalı içerik atlatılmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastCaptureService.kt and HayCastWebRtcCaptureService.kt exist; verify both directions on supported devices.
- **C09 — Bağlantı tanı aracı**: Yerel ağ ve relay ayrımı, gecikme, erişilebilirlik, eşleşme durumu, anlaşılır çözüm önerileri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA show/cancelConnectionDiagnostic and C01-connection-diagnostics.md; real network and relay tests pending.
- **C10 — PWA çevrimdışı kumanda kabuğu**: Arayüz zayıf ağda açılır, bağlantı yeniden kurulduğunda eşleşme güvenli şekilde devam eder; çevrimdışı komut gönderilmiş sayılmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: haycast-pwa/sw.js offline shell, PWA lifecycle queue invalidation in v84/v85; offline phone browser and install test.
- **CX03 — Klavye akıllı gönderim**: Telefonda yaz, TV'deki uygun alana gönder; yerel pano otomatik paylaşılmasın.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA text/keyboard panel, explicit confirmed session and command scopes; physical TV input/IME test. Actual v91 clipboard read is user-initiated only in an active authorized remote/input panel; bounded text with no silent truncation, stale read/changed draft protection, clear unchanged preview on session invalidation, explicit send, single in-flight send and stale acknowledgement guard. Real Chromium mock clipboard and text endpoint verified; native permission and TV IME acceptance open.
- **CX06 — Gamepad tuş test ekranı**: Tuş ve eksen tepkilerini canlı doğrula; TV kumanda eylemlerine eşleştir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA showGamepad and navigator.getGamepads, gamepad status and test; physical controllers/TV mapping pending.
- **CX17 — Eşleşme sihirbazı**: QR yanında kısa kod ve yerel cihaz seçici; aynı anda doğrulanmış tek oturum.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastDiscovery NSD and relay approvePairing/rejectPairing; QR/PIN and actual two-device approval pending.
- **CX18 — Oturum izin matrisi**: Yalnız kumanda, dosya, medya veya ekran paylaşımı; telefon başına ayrı yetki.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA grantedScopes/applyGrantedScopes and HayCastRelayClient approvePairing scopes; device/relay end-to-end permission test.
- **PW01 — QR ile anında PWA'ya erişim**: TV QR kodu güvenli HTTPS eşleşme sayfasını açar; doğru cihaz ve oturum doğrulanır.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA existing QR; verify deployed HTTPS and actual device pairing.
- **PW02 — PWA yükleme butonu**: Desteklenen tarayıcıda kurulum istemi; diğerlerinde platforma uygun ana ekrana ekleme rehberi. Sessiz kurulum yok.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA existing installer path; test browser-dependent installation.
- **PW04 — PWA sürüm ve güncelleme merkezi**: Service Worker yeni sürüm bildirimi, yeni önbellek doğrulaması, kullanıcı eylemiyle yenileme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA showUpdateCenter, service worker controllerchange and sw.js cache; actual hosted v85 deploy/update pending.
- **PW05 — Sanal Android TV kumandası**: Yön/OK, geri, ana ekran, menü, ses/kanal ve medya; çalışan komutlar cihaz desteğine göre.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA remote UI and applyGrantedScopes, actual command transport; consumer devices/remote correctness need test.
- **PW06 — Kumanda görünüm galerisi**: D-pad klasik, minimal, dokunmatik, medya ve erişilebilir büyük tuş düzeni.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast approved visual layouts and PWA reference mode switches; runtime browser and TV visual fidelity validation.
- **PW11 — Klavye, sayı ve medya hızlı panelleri**: Tek dokunuşla açılan paneller; metin alanına gönderim yalnız doğrulanmış TV.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA v8input, v8numbers, v8media and scope guards; actual phone/TV control test.
- **PW12 — Kumanda bölüm kısayolları**: HayPlayer, HayBook, HayCast, uygulamalar ve ayarlar için gerçek desteklenen kısayollar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA command action scopes and compatibility gates for HayPlayer/HayBook/routes; physical navigation verification.
- **NB02 — Bildirim kaynağı filtreleri**: Uygulama, Player, kayıt, HayCast, güncelleme ve sistem bildirimi ayrı kategori.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing actual application source chips, selected-package and read-state filters, mute/unmute with immediate heads-up suppression in NotifPage. Physical TV focus remains pending.
- **NB12 — Uyarı test merkezi**: TV'den test bildirimi, telefona teslim teyidi, izin ve bağlantı kontrolü; sahte başarı yok.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing actual local synthetic test notice and listener reconnect in central NotifPage. No claim of system push test; physical device still needed.

#### Kaynakta yeni kodlandı — kabul doğrulaması açık (10)

- **CX08 — Solak/sağlak ve tek elle kumanda**: Tuş açıklıkları, el yönü ve ekran kenarına göre üç ayrı ergonomik görünüm.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 actual handset preference center/left/right; bounded portrait width, bottom reachable side button and drawer side, center default keeps existing reference. Persisted normalized preference, no action nodes duplicated. Device/browser geometry still needs runtime validation.
- **CX12 — Akıllı dosya hedef klasörleri**: Fotoğraf/video/kitap/apk farklı klasöre; çakışan dosyada yeniden adlandırma veya kullanıcı kararı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual completed HayCast files stored in fixed category subdirectories under private received root; flat legacy files visible/readable unchanged, owner metadata stable at root, duplicate IDs fail closed, same names no arbitrary delete, safe canonical one-level folder validation and restore quota includes nested files. TV category filters and PWA stable category order/labels, v88 assets synchronized; no auto install. Physical provider/device/PWA test pending.
- **CX25 — Telefon tarayıcı/PWA cihaz uyumluluğu**: PWA özellikleri, kurulum, sürüm ve desteklenmeyen komutları doğru algılayan ekran.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual PWA v86 compatibility screen from About and settings; 14 feature API checks and secure/installed/missing distinctions, no active permission probe, no fake device support; actual browser/Android/iOS device validation pending.
- **NB01 — Tema uyumlu bildirim perdesi**: Kumandayla açılan panelde yeni, okunmuş ve sabitlenmiş gruplar; ikon ve renkler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial E16: actual native Tümü/Okunmadı/Okundu and existing package facet, scoped mark read and individual read/unread, counts; pin/group and device D-pad verification remain.
- **NB03 — TV bildirimini telefona iletme**: TV'de Notification Access izni ve telefonda açık opt-in olan eşleşmiş cihazlara sadece seçilen kategoriler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial C1: per-device default-off counts-only opt-in, scoped local/relay GET, active PWA dialog; no raw title/body/keys/images or background push. Android and relay deployment still pending.
- **NB04 — Telefon bildirim bağlantısı**: PWA push desteği ve kullanıcı izni varsa arka planda bildirim; destek yoksa aktif oturum içi bildirim.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial C1: per-device default-off counts-only opt-in, scoped local/relay GET, active PWA dialog; no raw title/body/keys/images or background push. Android and relay deployment still pending.
- **NB05 — Kişiye/cihaza özel bildirim izinleri**: Hangi telefonun hangi kategorileri alacağı ve tek tuşla yetki iptali.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial C1: per-device default-off counts-only opt-in, scoped local/relay GET, active PWA dialog; no raw title/body/keys/images or background push. Android and relay deployment still pending.
- **NB06 — Bildirim içerik gizleme**: Hassas metin, özel mesaj, OTP ve kimlik bilgilerinin aktarımı varsayılan kapalı; sadece özet.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial C1: per-device default-off counts-only opt-in, scoped local/relay GET, active PWA dialog; no raw title/body/keys/images or background push. Android and relay deployment still pending.
- **NB08 — Akıllı okunabilir bildirim gruplama**: Art arda gelen aynı tür uyarıları grup ve sayaç halinde göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: NotifPage now groups actual authorized current notices by source with counts/headers, intersects existing source and read filters, time window and distinct focus scopes. Source guard passed, native tests pending.
- **NB09 — İzleme kesintisini önleyen bildirim modu**: Film sırasında önemsiz bildirimi ertele; kritik güvenlik/cihaz uyarılarını kullanıcı tercihinde tut.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial E16: opt-in Player route quiet heads-up, no stale backlog/replay after hidden/disabled; notification remains in local center. Critical exceptions and physical tests remain.

#### Temeli mevcut — yalnız eksik kapsam geliştirilecek (42)

- **C01 — Akıllı kumanda bağlamı**: TV'de hangi bölüm açıksa telefonda o bölüme uygun kumanda ortaya çıkar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual PWA v86 follows all 20 native HayCast theme IDs into nine corresponding control families and titles/palettes; manual choice not overwritten by QR hint, real TV state priority. Existing area/permission-aware player/book/app actions. Full context-specific dynamic remote/physical browser parity open.
- **C02 — Özel kumanda oluşturucu**: Tuş yerlerini düzenle, grup oluştur, kendi kısayolunu ve makronu tanımla.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual PWA custom remote panel and settings editor: up to 12 local user-defined buttons, three groups, 19 existing allowlisted actions, eight icons, four visual colors, group reorder/add/delete and explicit save/reset draft. Separate from preserved stock remote; current exact setting, TV session, generation and scope checked; duplicate click blocked until acknowledgement. Macros and full primary remote layout editor/actual TV test remain open. PWA v91 now exports/imports a bounded versioned JSON profile of appearance, gesture tuning and up to 12 allowlisted custom buttons. Strict review, stale raw/in-memory preferences checks, explicit local two-key write/readback and best-effort rollback; connection/permission/account/device settings excluded. Real Chromium local export/preview/apply/rejection tests pass. Primary remote arbitrary layout and macros remain.
- **C03 — Cihaz çalışma alanları**: Salon TV, yatak odası, telefon gibi eşleştirilmiş cihazlar için ayrı favori ve kontrol setleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast v86 opt-in per paired TV application key sets (8 device IDs,6 keys each), global existing config preserved, no raw endpoint/token in saved set. Session/permission/epoch revalidation for editor and shortcut dispatch, bounded strict data; clear per-device/default or confirmed all local sets. Full independent remote appearance/workspaces/multiple concurrent control sessions remain, real device/browser test pending.
- **C05 — İçerik gönderme panosu**: Link, fotoğraf, video, belge ve APK için dosya türüne uygun güvenli açma seçenekleri; APK otomatik kurulmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing HayCast transfer panel enhanced actual file-review metadata (exact stable ID/name, size, MIME, category, direction, timestamp and historical verified SHA256 only when provided and verified), explicit owner-only direct Player for audio/video/image and HayBook for PDF through existing local content URI callback, revalidate current file and size before open/re-share, APK existing explicit Android installer permission unchanged. Physical app routing and provider tests pending.
- **C08 — Paylaşım kuyruğu**: Telefondan ailece video/fotoğraf sıraya ekleme; TV'deki kullanıcı isterse sırasını düzenler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual TV-owned local photo presentation queue from received HayCast files up to 30, unique stable transfer IDs, manual order/remove and bounded progression. Multiple phone contributions via existing transfer store but not remote shared queue, video queue or direct live phone queue controls; physical validation pending.
- **CX02 — Kumanda hareket paleti**: Kaydırma, çift dokunma, uzun basma ve tek elle mod için kullanıcı tanımlı eylem.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA touchpad and hold timer lifecycle, pointer and stale-command guards; full custom gesture mapping open.
- **CX04 — Dokunmatik fare hassasiyeti**: İzinli kontrol yolunda hız, ivme, sağ/sol tıklama, iki parmak kaydırma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA touchpad cursor and sensitivity settings; actual mouse support, acceleration and right-click test open. PWA v91 real touchpad swipe distance 60–160%, distance-based boost 0–50%, vertical inversion, duration 100–700ms and tap slop 15–45‰, optional two-finger context tap. Defaults preserve existing behavior, validated bounded normalized coordinates, completed pointer cleared before asynchronous result; browser settings and actual swipe payload tested. Independent OS mouse pointer and two-finger scroll remain open.
- **CX05 — Sesli komut kısayolları**: Kullanıcı başlatınca sesli komut; TV'nin desteklemediği eylemi açıkça belirt.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 user initiated Turkish recognition, exact allowlisted command, explicit reviewed apply, no fallback transmission; module/scope and current session checks. Actual native TV voice paths and browser microphone testing remain.
- **CX07 — Kumanda titreşim geri bildirimi**: Telefon destekliyorsa OK, geri, bağlantı kopması ve başarısız işlemlerde ayrı titreşim.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA haptics preference and navigator.vibrate click path; distinct per-event haptic patterns and phone test open.
- **CX09 — Fotoğraf sunum odası**: Telefondan seçilen albümü TV'de sırayla oynat; geçiş, süre ve QR bağlantı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner HayCast photo room selecting up to 30 completed local transferred images, reorder/remove, 3/5/10/15 second slideshow, optional loop/crossfade respecting decorative motion, manual previous/next/pause, current-file resolution and abort on removed image, pauses on lifecycle stop. Uses existing pairing/file transfer; no separate phone album QR flow or physical-device test.
- **CX10 — Belge sunum kumandası**: PDF sayfası, yakınlaştırma ve lazer işaretçisi; gerçek sayfa numarası telefonda.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing HayBook remote navigation expanded real current PDF page/total from loaded active main-profile reader, no title/URI/text/notes, clear on library/exam/background/dispose, paired remote scope only and active HayBook plus owner check; PWA status indicator synced across three assets v89. PDF pinch/zoom, laser pointer and real phone/TV test remain.
- **CX11 — Medya aktarım önizlemesi**: Göndermeden önce dosya boyutu, format, hedef depolama ve oynatılabilirlik bilgisi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA v86 actual selected File metadata, byte count, MIME, target paired TV and private received storage; no free space or playback claim without device verification. Explicit one-shot send, file/TV/token/generation/scope/visibility/dialog checks, busy retry. TV still validates capacity; actual TV compatibility report pending.
- **CX13 — Dosya paylaşım geçmişi**: Başarılı, bekleyen ve kesilen aktarımı göster; kesilen transfer kaldığı yerden devam eder.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastFileTransferStore activeTransfers/resume and restoreInterruptedTransfers; PWA transfer lifecycle controls, durable end-to-end history and actual resume test pending. PWA v91 dynamically attaches browser beforeunload only during actual page-owned active upload/download, releases on completion/error. Actual Chromium mock upload synthetic cancelable event guard verified, native browser exit prompt depends on browser capability; durable history and physical resume tests remain.
- **CX14 — Paylaşım alıcısı**: Telefonun paylaş menüsünden kullanıcı tarafından seçilen dosyayı/URL'yi HayCast'e gönderme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/MainActivity.kt:372 — Android paylaşım girdisi, kaynak ve kitap/medya MIME kayıtları var; telefondan açık eşleşmeye her dosya/URL ile özel HayCast paylaşım yolu doğrulanmadı.
- **CX16 — Dosya güvenlik kontrolü**: Boyut, hash, uzantı ve MIME uyumsuzluğu uyarısı; APK kurulum onayı ayrı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastFileTransferStore begin, normalizeHash, isSupportedMedia, owner, offset; real file MIME/integrity and APK handling device tests. Existing scoped chunk and integrity checks; new file review shows type/size and APK not auto-installed. Current session exact file and permissions checked before transfer; server validates supported media and free space. Actual file MIME/content mismatch and physical device verification open.
- **CX19 — Canlı bağlantı kalite grafiği**: Gecikme, yeniden bağlanma ve aktarım hızı; gerçekten ölçülen değerler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual PWA v86 bounded 24 in-memory successful HTTP timing samples from existing pairing and status requests, separate last-12 graphs and real median, monotonic timings and current session checks, clears on disconnect/reconnect. No extra polling, no video delay or throughput claim. Transfer rate and physical device measurements open.
- **CX20 — Ev ağı ve dış ağ ayrımı**: Yerel yolları önce kullan, relay ancak yetkili ve gerektiğinde; bağlı olunca açıkça göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastDiscovery local NSD and HayCastRelayClient connection; route selection and real network fallback acceptance open.
- **CX21 — Ekran paylaşımı kalite seçimi**: Çözünürlük/FPS ve ses seçimi, gecikme ve veri kullanım tahmini; izinli kaynaklar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastPhoneShareActivity quality auto/low/medium/high and WebRTC capture; real video FPS/audio/latency acceptance.
- **CX22 — Görünür ekran paylaşım bildirimi**: Her oturumda cihaz onayı, görünür gösterge ve derhal sonlandırma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual launcher/Player screen recording and WebRTC session indicator with separate immediate local stop buttons; independent of quiet notifications. Recording state now reflects live recorder rather than persisted stale flag; UI waits for actual service state after Android consent and does not claim optimistic start/stop. Existing foreground notification, Android projection consent preserved; external app/system indicators and real hardware validation pending.
- **CX23 — Kumanda oturumu kilidi**: Eşleşmiş cihaz izinlerini tek tek geri çekme, süreli misafir anahtarı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCastRelayClient revokeDevice and local PWA invalidation; user-facing guest limits and physical revocation test.
- **CX24 — TV ve telefon durum senkronu**: Ses, oynatma, seçili kanal ve bağlı cihazlar için tek güncel durum; çakışma halinde gerçek TV durumu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayTvPhoneRemote and PWA refreshStatus real approved scope runtime snapshot, volume and current player state; v86 all 20 native theme mappings and transient hints prevent stale manual style overwrite. Device latency/connection storms and cross-platform real UI verification remain.
- **PW03 — Kurulu PWA algılama**: PWA önceden kuruluysa tekrar yükleme yerine açma/eşleşme; tespit desteklenmiyorsa yönlendirme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: haycast-pwa appinstalled/manifest and beforeinstallprompt; browser standalone detection/install platform coverage remains.
- **PW07 — Gelişmiş kumanda tuş editörü**: Tuş ekleme/çıkarma, konum, ikon, renk, boyut ve izinli eylem bağlama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing PWA shortcut editor label and actual installed package chooser; v86 per-device application key sets, normalized local config and stale session rejection. Arbitrary button move/icon/color/new action editor not complete. Actual PWA custom remote panel and settings editor: up to 12 local user-defined buttons, three groups, 19 existing allowlisted actions, eight icons, four visual colors, group reorder/add/delete and explicit save/reset draft. Separate from preserved stock remote; current exact setting, TV session, generation and scope checked; duplicate click blocked until acknowledgement. Macros and full primary remote layout editor/actual TV test remain open. PWA v91 portable profile imports/exports appearance and up to 12 custom panel buttons with exact schema, user review and explicit apply. Separate from primary layout and per-device app sets; no token/host/permission data. Real Chromium local test passes; full primary layout editor and macros remain open.
- **PW08 — Akıllı kısa ve uzun basış**: Aynı tuş için kısa/uzun komut profili; çift basış çakışmasını önleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA v84 hold/input lifecycle, gesture cancellation; short-long-double custom profile mapping and device test.
- **PW09 — Yatay kumanda ve oyun kumandası düzeni**: Yatay tutuş, gerçek desteklenen tuşlar, dokunma hassasiyeti ve testi; yeni oyun modülü yok.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA showGamepad, dual analog/full layout and native command contract; real gamepad test.
- **PW10 — Dokunmatik pad ayarları**: Hassasiyet, ivme, kaydırma yönü, çoklu dokunma ve tıklama seçimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA advanced settings touchpad height/keyboard input and pointer gesture logic; acceleration activation and phone acceptance. PWA v91 actual persisted touchpad geometry/timing options, swipe scaling/boost, inversion, tap tolerance, optional two-finger context click; included in portable profile. Actual Chromium mock-TV swipe request and disabled context tap verified. Two-finger scrolling and physical TV/phone still open.
- **PW13 — Kumanda için canlı cihaz durumu**: TV'den teyit edilen ses, bağlantı, aktif sayfa, batarya bilgisi varsa; gecikme göstergesi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual PWA session header paired TV and real status volume/page, v86 live paired/status HTTP response graphs with measured median. Battery information and physical test pending.
- **PW14 — QR eşleşme kullanım süresi ve yenileme**: Süreli tek oturum, kullanıcı onayı, iptal, tekrar üretim; uzun ömürlü gizli token QR'da saklanmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual TV local QR countdown uses both wall and monotonic expiry; expired code/QR hidden, explicit owner renewal separates LAN invitation from stable server generation and keeps approved local/relay sessions; removes only old unapproved LAN sessions, locks accept+create, new PIN, legacy cookie-bound bootstrap hash retained. Local/relay setup still separate, new physical multi-phone renewal and single-use invitation policy pending.
- **PW15 — PWA bildirim ayarı**: Telefon kullanıcı izin verirse TV bildirim özetleri, aktarım durumu, eşleşme uyarısı; isteğe bağlı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual phone PWA opt-in foreground count-only notification alert on same authorized TV session, first baseline suppressed, increase/cooldown, visible tab and explicit notifications scope + generation checks, abort/revoke/hidden invalidation. Optional system notification permission from explicit click and generic lock-screen body, secure SW only. No background push, message content or file data, actual browser/phone permission test pending. PWA v90 all distributions.
- **PW16 — Kumanda hata kaydı ve yardım**: Bağlanamadı veya komut desteklenmiyor gibi gerçek hata durumları ve güvenli yeniden bağlanma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA setDisconnected/diagnostics and reconnect guards; durable privacy-filtered error history/help coverage remains.
- **NB10 — Bildirim zaman çizelgesi ve saklama**: Yerel, süre sınırlı geçmiş; kategori/cihaz bazında temizleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: NotifPage time range (all/1h/24h/7d), local session-default or 24h/7d read-state metadata; no persisted title/body/images, cache and raw Android read keys excluded from backups, current permission and owner visibility, no dismissed-message archive. Native/runtime pending.
- **NB11 — Kişisel bildirim görünümü**: Ses, titreşim, konum, süre, öncelik ve boyut; cihazın gerçek desteğiyle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/NotificationUi.kt:120 — Bildirim kartı konumu/süresi/önizlemesi/saydamlığı mevcut; tema başına kart genişliği eklendi. Ses/titreşim/öncelik ve profil bazlı tüm davranışlar açık.
- **SA01 — HayalOS Türkçe sesli komut merkezi**: Kullanıcı başlatınca TV veya telefonda komut al, gerçek desteklenen eylem listesi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 exact Turkish voice command and staged confirm; supported actions/failure states and browser recognition availability shown. Global native voice center remains.
- **SA02 — Bölüm bağlamlı ses komutları**: Player'da kanal/film, HayBook'ta kitap/sayfa, HayCast'te bağlantı, ayarlarda arama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/HayBookPage.kt:729 — Kitap ve sınavda gerçek sesli tanıma kodu, radyoda ayrı komutlar var; Player kanal/film, HayCast ve Ayarlar bağlamları tamamlanacak.
- **SA03 — MediaSession entegrasyonu**: Destekli Android sesli kontrol ve donanım medya tuşlarıyla oynat/duraklat/ileri/geri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/HayRadioMiniPlayer.kt:378 — Radyo MediaSession ve donanım komutları mevcut; tüm Player modları için sistem medya oturumu yaşam döngüsü ve cihaz kabulü açık.
- **SA06 — Sesli not ve arama metni**: Kullanıcı onayıyla konuşmayı arama veya not alanına dönüştür; kişisel kayıt varsayılan saklanmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 unsupported or recognized speech text can be copied to the existing local keyboard field by explicit action, never sent automatically; actual native voice note workflow pending.
- **SA07 — Sesli asistan görsel paneli**: Dinliyor, işliyor, anlaşılan komut, sonuç ve hata durumlarını tema stiliyle göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 real listening/review/not supported/timeout/error/acknowledgement and retry panel. Native theme-specific assistant and physical microphone tests pending.
- **SA08 — Komut takma adları**: Kullanıcı kendi kısa Türkçe ifadesini izinli uygulama/işlem kısayoluna eşler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PWA settings real local create/delete up to 12 Hayal-prefixed exact phrases, eleven allowlisted actions, no arbitrary commands or permission change. Recognition shows actual action label, explicit confirmation, revalidates alias, session, permissions. Native Android aliases and real microphone/browser tests pending.
- **SA09 — Mikrofon ve motor seçimi**: TV/telefon girişleri, kurulu ses tanıma motoru ve çevrimdışı destek durumunu göster.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/HayBookVoice.kt:48 — İzinli mikrofon ve ses tanıma var; aygıt/motor seçimi ve gerçek çevrimdışı destek durumları açık.
- **SA10 — Gürültü ve yanlış algılama kontrolü**: Ses eşiği, dinleme süresi ve komut güven skoru, yanlış komutta işlem yapmama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 exact Turkish phrase and low positive confidence rejection, 15-second session timeout, explicit confirm, cancel on close/blur/hidden/reconnect/revocation. Noise model and real OS motor validation open.
- **SA11 — Hassas ses komutları için onay**: Silme, hesap, satın alma ve erişim yönetimi gibi işlemlerde ayrı gerçek kullanıcı onayı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 only non-destructive allowlisted commands, user confirmation before send, no sensitive actions or unknown-command fallback. Native sensitive voice policy and device tests pending.
- **SA12 — Sesli erişilebilirlik ve komut rehberi**: Kullanılabilir Türkçe komut örnekleri, metin alternatifi, sesli okuma ve dinlemeyi durdurma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayCast PWA v86 Turkish sample phrases, status text, timeout and cancellation, unsupported speech can be edited in keyboard. Full platform-specific accessibility and voice command guide pending.

#### İnceleme açık — henüz kod yok demek değil (6)

- **C07 — Çok cihazlı kontrol oturumu**: Ev sahibi yetkisi, misafir kumandası, süreli erişim ve tek tuşla oturumu kapatma.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **CX01 — Görsel TV odak aynası**: Telefonda yalnız uygulamanın yayımladığı odak ve aktif menü bilgisi; gizli ekran verisi yok.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **CX15 — İzinli yerel medya kitaplığı**: Kendi ağındaki paylaşılan medya klasörleri için erişim testi ve elle eklenen bağlantı.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **NB07 — Eşzamanlı bildirim okundu durumu**: TV/telefon görüntülendiğini işaretleme; gerçek sistem bildirimi kapatma yalnız ilgili izin varsa.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **SA04 — Sesli ayar arama**: Örneğin 'ekran boyutunu ayarla' ile ilgili gerçek ayar ekranını aç; değeri değiştirmeden önce göster.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **SA05 — Sesli kanal ve kategori bulma**: Türkçe farklı yazılışları eşleştir, birden çok sonuç varsa kullanıcıya seçtir.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.

### HayBook / eğitim

#### Mevcut — yeniden kodlanmayacak, cihaz kabulü açık (6)

- **B06 — Sınav çalışma asistanı**: İzinli soru setlerinden yanlış yapılan konular, tekrar planı, süreli deneme ve ayrıntılı ilerleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookExamPage wrong/marked/history/topicMap and practice flow plus timer; real question rights and device acceptance.
- **BX06 — Küçük ve büyük kütüphane görünümleri**: Kompakt liste, poster duvarı, geniş raf ve çocuk modu; profil tercihiyle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookThemeLayout and actual HayBookPage MosaicReferenceBookGrid/cover shelves; TV/phone visual profile tests.
- **BX09 — Çift sayfa ve tek sayfa stüdyosu**: TV genişliğinde iki sayfa, mobilde tek; okuma yönü ve kenar boşluğu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookPage doublePage, landscape, spreadStart, persisted reader preference; real device and reading-direction acceptance.
- **BX12 — Yer imlerini görsel zaman çizelgesi**: Bölüm ve sayfa bazında renkli işaret, not ve kaldığın yer.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookBookmarkTimeline and HayBookAnnotationExport native paths; actual book-format and device acceptance.
- **BX18 — Soru çözüm çalışma masası**: Tam ekran soru, seçenek, süre, işaretle ve sonra dön; gerçek soru kümesi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookExamPage actual question/selection/marked/practice/result flows and tests; device acceptance.
- **BX19 — Sınav sonucu konu haritası**: Yanlışları konuya göre grupla, yalnız açıklaması bulunan soruda doğru yanıtı gerekçelendir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookExamPage topicMap/topicPages and wrong, blank, correct progress and review; actual content/device acceptance.

#### Kaynakta yeni kodlandı — kabul doğrulaması açık (9)

- **B05 — Kişisel kelime defteri**: Seçilen sözcüğü kaydetme, sözlük verisi varsa anlam gösterme, tekrar kartları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial: real native owner-only vocabulary notebook opened from library or reader; select one word from current text page or type it, optional authored meaning, add/edit/confirmed delete/search. No dictionary provider or OS text-selection integration.
- **BX02 — Kitap kapak editörü**: Kendi dosyasından kapak, arka plan ve yazı; kitap kimliğini değiştirmeden düzeltme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner-only HayBook cover editor: local bounded JPEG/PNG/WebP, 6 backgrounds, fit/crop, title/author overlay, rendered before/after preview, explicitly saves exact bitmap, original cover preserved and restorable. Fresh record/profile check, book identity and contents preserved. Kotlin/Android preview and real device tests pending.
- **BX04 — Kitap detay penceresi**: Açılır kartta yazar, tür, sayfa, okuma ilerleme ve erişilebilir işlemler; gerçek bilgi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual local installed book cards in standard and reference layouts open independent theme-compatible details: cover, title, author, format, real tags/location/marks/notes, existing file size, page progress only when count known, read/favorite/edit actions with current identity checks. Tag editing targets exact record independently and does not count open/read. Hero/sidebar direct reading preserved. Source guards and Launcher/reference checks passed; Kotlin/TV/device build pending.
- **BX07 — Kitaplık içeriği denetimi**: Yinelenen dosya, eksik kapak, hatalı metadata, taşınmış dosya; bulur, silmez.
  - Kaynakta kayıtlı kanıt / kalan kapsam: PR #46 local read-only bounded actual file/metadata/cover/duplicate audit, raw missing-file record preservation tested in standalone Android CI; merged a90d6f1b; combined main 256 pending. Limits and unverified files explicitly indicated.
- **BX10 — Kumandalı metin seçimi**: D-pad ile paragraf veya kelimeyi seç, not al, anlamını ara; mümkün metin biçiminde.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Partial: D-pad focusable current loaded text page words (max120 in paged lists), one word fills explicit local card form; no paragraph/range selection or dictionary lookup.
- **BX14 — Arama sonuçları sayfa önizlemesi**: Belgede eşleşen kelimenin yakın metni ve gerçek sayfa numarası.
  - Kaynakta kayıtlı kanıt / kalan kapsam: D1 actual local loaded text search, bounded case-insensitive matches, real reader page/offset, context preview and highlight/scroll via PaperLeaf. No image/OCR/raw PDF search, no printed page mapping; no CFI claim. JVM tests and CI source guard; Android build and device validation pending.
- **BX20 — Kendi testini oluştur**: Kullanıcının izinli not/dosyalarından seçtiği soruları sınav haline getirme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner-only local custom question editor creates, edits with fresh immutable IDs, confirms delete, 2–6 distinct choices, category/test name, correct answer and explanation, local atomic 500-question bank integrated with existing practice/timed tests. Separate file preserves imported and bundled banks; import structural preview and stale-bank hash gate before replacement. Owner-initiated JSON file export and strict import field types; unchanged edits retain ID. Full native/device verification pending.
- **BX21 — Flashcard öğrenme**: Kullanıcı kartları, tekrar aralığı, hatırlama zorluğu ve ilerleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Native local card review with reveal and self-rated Again/Hard/Known due schedule, real progress/stage/count, bounded persistent local storage and stale mutation guard. No FSRS/automatic background reminders; device tests pending.
- **BX23 — Kitap ve sınav başarı panosu**: Okuma hedefleri, deneme gelişimi ve günlük seri; gerçek yerel veriler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Owner-only HayBook learning dashboard; installed book count, actual opens, last seven days of unique latest-opened books and notes/bookmarks counts, no claimed reading time or completions. New actual exam finish records with UUID dedup, 90 days/max100, practice flag and validated score counts. Both library menu and exam hub visible; prior history preserved. Three unit tests authored, runtime pending.

#### Temeli mevcut — yalnız eksik kapsam geliştirilecek (14)

- **B01 — Akıllı kitap rafları**: Okuma süresi, tema, yaş ve dil tercihleriyle kişisel raflar, kullanıcı denetiminde.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookPage actual shelves, HayBookSmartCollections and SavedCollections filters, age/language; learned preferences/read-duration ranking open.
- **B02 — Sesli okuma stüdyosu**: Ses, tempo, vurgu, zamanlayıcı ve cümle vurgulama; cihazda gerçekten kurulu TTS sesleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookPage speech.speak language/voice/pitch/speed and offline voice policy; precise sentence highlight/sleep physical verification. Book-scoped sleep timer now integrated with real TTS/audio pause and visible countdown; owner-local named reading styles separate; device tests pending.
- **B04 — Okuma odası atmosferi**: Gece, kağıt, sepya, büyük yazı, satır odaklama, erişilebilir sayfa geçişleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookPage persisted font/spacing/theme/texture/brightness/serif/doublePage settings; actual accessibility/screen testing. Six actual one-tap reading appearance profiles (paper, theme, font, spacing, brightness, layout, tracking), owner-only bounded saved per-book snapshot with explicit restore/remove; user may keep or manually apply. Existing page/backdrop options preserved; physical layout/accessibility test pending.
- **B07 — Akıllı PDF okuma**: Desteklenen belgelerde metin çıkarma, OCR, bölüm başlıkları, satır vurgulama; kullanıcı dosyası erişimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookTextExtraction and HayBookPage supported text/PDF, OCR and reader actions; complex scanned files/heading extraction actual test.
- **BX03 — Kütüphane görsel yerleşim editörü**: Raf isimleri, kategori satırları, kart boyutları, sol/sağ detay paneli ve sıralama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookThemeLayout, HayBookReferenceShelves and theme-specific shelf rendering; freely editable all shelf positions/sizes open.
- **BX05 — Akıllı koleksiyon oluşturucu**: Kullanıcı okuma durumuna, dosya türüne, etikete göre otomatik koleksiyon oluşturur.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E13 actual local dialog intersecting format, saved genre/language, opened state and favorites, paged results and real book navigation. Session-only filters; source contracts pass, JVM authored not run, native pending.
- **BX08 — İzinli kaynak kataloğu**: Kamu malı, açık lisans ve resmi yayınevi bağlantıları; dil/yaş/format/lisans bilgisi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookDiscovery bundled catalogs, HayBookHeritage and Families source/language data; rights and every remote item download verification.
- **BX11 — Akıllı okuma imleci**: TTS ile eşleşen cümle veya satır vurgusu; duraklatınca aynı satırda kal.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual selectable engine-range, rendered-line and localized sentence highlights; underlying resume offset remains exact, paused marker retained, search hit retains exact range, malformed/stale TTS callbacks rejected, profile-local choice with transient guest. Actual TTS engine/device validation pending; no simulated word timing.
- **BX13 — PDF kenar kırpma ve yeniden akış**: Desteklenen PDF'de yazı odaklı görünüm; taranmış sayfada OCR sonucu ayrı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Real non-destructive rendered PDF page viewport crop, independent horizontal/vertical 0–15% edges, same image without rewriting/duplicating file, per-book/profile setting with explicit apply/reset, preserves page/offset. True text reflow and rendered device validation pending; existing OCR remains separate.
- **BX15 — Kitap içi çift dilli görünüm**: Kullanıcının seçtiği metin ve kurulu/izinli çeviri motoru; sonuç açıkça çeviri olarak işaretli.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookTranslation and HayBookPage selected text translate/local language package; actual side-by-side bilingual reading open.
- **BX16 — Sesli okuma zaman çizelgesi**: Bölüm seç, ileri-geri atla, uyku zamanlayıcısı, seçili ses ve hız ön ayarları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual book-scoped monotonic 10/20/30/45/60/90-minute session timer, visible countdown, cancels on leave, directly pauses TTS and audio player without seek/reset; maintains current reading location. Existing narration/offset controls; long chapter/time navigation and device tests pending.
- **BX22 — Çocuk okuma alanı**: Yaşa uygun filtre, büyük butonlar, okuma süresi; ebeveyn kontrolü.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner opt-in child-exclusive HayBook route with parental preview + SHA256 exact bundled story approval, maximum age band, 5/10/20/30 minute monotonic session, larger reader controls, no external links/import/URI bypass when enabled. Only existing locally readable text, no approved local custom books yet; session not daily/device parental lock; actual device/profile verification pending.
- **BX24 — Dikkat dağıtmayan çalışma modu**: Bildirim panelini gizle, büyük sayaç, mola planı; sistem DND yalnız izinle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual reader-only study focus/break elapsed-time session, 10/25/45 focus and 5/10/15 break, visible large countdown, explicit optional in-app heads-up suppression only during focus; no OS DND, no notice removal or persistence. Cancels on leaving reader, changing book/profile or background. Physical focus/notification lifecycle validation pending.
- **BX25 — Yazar ve seri koleksiyonları**: Bir yazarın kullanıcının kütüphanesindeki kitapları, seri sırası ve ilgili açık kaynak bağlantıları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayBookCollectionIndex and smart collections author search, author/sort; full series/related licensed sources open.

#### İnceleme açık — henüz kod yok demek değil (4)

- **B03 — Kaldığın yerden cihazlar arası okuma**: Yerel eşleşmeyle kitap konumu, yer imi ve notların çatışma güvenli aktarımı.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **B08 — Aile kitap kulübü**: Ev içi ortak liste, okuma hedefi, çocuklara ayrı içerik tercihleri; lisanslı/kişisel dosyalar.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **BX01 — Üç boyutlu kitaplık düzeni**: Ahşap, cam, modern ve minimal raf; hareket azaltma ve TV odak uyumu.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **BX17 — Yüksek sesle okuma deneme modu**: Mikrofon kullanıcı onayıyla açıkken kısa paragrafı takip et; kayıt saklama tercihi.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.

### Uygulamalar / ayarlar / sistem

#### Mevcut — yeniden kodlanmayacak, cihaz kabulü açık (15)

- **A03 — Son kullanılan uygulama merkezi**: Uygulama geçmişi, sabitleme ve Android'in izin verdiği ölçüde kapatma/yönetim; gerçek arka plan verisi yoksa gösterme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Pages.kt RecentAppsPage and recent app policies, permission-based history and stop actions; OEM real behavior.
- **A07 — Uygulama kilidi ve misafir alanı**: Erişilebilir kapsamda bölümsel PIN; sistem güvenliği/OS yönetimi gibi gösterilmez.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Advanced.kt profile restrictions and PIN/guest, MainActivity guarded routes; Android platform limitations and device verification.
- **AP01 — Uygulama duvarı yerleşimleri**: Izgara, alfabetik liste, poster duvarı, odaklı karusel ve kompakt kutular.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AppsPage layout preferences and theme-specific reference layouts; all grid/list/carousel combinations need real display review.
- **AP07 — Kişisel uygulama sabitleme**: İlk sıra, favori, özel klasör ve hızlı başlat; farklı temalarda saklanan düzen.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Pages.kt app sheet folders/favorites and Widgets.kt ui.dock; profile/theme independence and actual remote verification.
- **AP11 — Uygulama hızlı eylem paneli**: Aç, bilgi, ayarlar, son kullanım, mağaza ve paylaşılabilir bağlantı; yetki sınırları içinde.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Pages.kt app sheet actions, groups/folders and app facts; actual OS action permissions/links test.
- **AP12 — Gizli uygulamalar kasası**: Gizlenenleri ayrı görüntüleme, arama ve geri getirme; OS sistem güvenliği gibi sunulmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Source already has AppsPage Gizli tab showing hidden apps, category-scoped AppSearchPolicy search and app sheet/Settings unhide; new AP10 supports bulk unhide. Not an OS security vault. Physical/guest profile verification pending.
- **S01 — Akıllı ayar arama**: Doğal Türkçe sorguları gerçek ayar başlıklarıyla eşleştir; bulunamayan ayarı uydurma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: SettingsCenterHelpers/SettingsSearchRankingTest, Settings Center source search; real TV input experience.
- **S07 — Güncelleme güvenlik merkezi**: İmzalı sürüm, bütünlük özeti, cihaz uyumluluğu, Türkçe değişiklik notları ve kurulum öncesi yapılandırma yedeği.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalUpdateManager.kt preserves signature/hash; ci.248 published after runtime + digest.
- **S08 — Başlangıç kurtarma modu**: Hatalı tema/ayar sonrası güvenli varsayılan görünüm; kullanıcı verisi silinmez.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalDiagnostics safe-mode activation/exit/clean start and MainActivity performance fallback; real firmware/crash test.
- **S10 — İzin ve gizlilik merkezi**: Hangi özelliğin hangi izne ihtiyaç duyduğunu, kapatınca ne olacağını açıkça gösterme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: SystemAccessHelper.kt and HayalSetup.kt exist; permission audit before extension.
- **S12 — Görsel ve işlevsel kalite kapıları**: HTML referanslarına karşı gerçek ekran ölçümü, kumanda/touch testleri, cihaz sınırları ve imzalı APK doğrulaması.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Approved HTML geometry and emulator screenshots checked; exact cross-module fidelity still not established.
- **SX01 — Basit ve uzman ayar modları**: Yeni kullanıcıya temel ayarlar; uzmana ayrıntılı kategoriler, arama ve gerçek etkiler.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing SettingsCenterStore viewMode basic/advanced persists and filteredRows hides advanced-only rows in simple view; indexed global search reveals advanced result without persisting changed mode. Existing source checked; device navigation verification pending.
- **SX09 — Kumanda odak denetçisi**: Seçili odak hedefi, sonraki yön ve kaydırma; kullanıcıya anlaşılır onarım seçenekleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual Performance Lab focus transition history and debug overlay via HayalFocusHub already exist. Physical focus and accessibility validation remains.
- **SX11 — Bağlı aygıt merkezi**: Gerçek Bluetooth, HDMI, kumanda, klavye ve ses çıkışı durumu; sistem izinlerinin sınırında.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Already shows real InputDevice categories, OS Bluetooth/accessories and controller mapping. Physical device discovery and control remain unverified.
- **SX13 — Uygulama izinleri rehberi**: Her izin için neden, durumu ve resmi Android ayar ekranına kısayol; otomatik izin verme yok.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalSetup SetupStatus permission directions/state and openSettings, SystemAccessHelper; real device/OEM acceptance.

#### Kaynakta yeni kodlandı — kabul doğrulaması açık (13)

- **A01 — Uygulama otomatik gruplama**: Medya, eğitim, araçlar gibi gruplar; kullanıcı kendi klasörünü oluşturabilir.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual reviewed local auto-group suggestions using Android package category and existing known Kind, owner-only atomic apply, no overwriting manual groups/folders/hidden/system; no classification of unknown apps or background auto-change. Device acceptance pending.
- **AP03 — Akıllı uygulama araması**: Tür, ad, paket adı ve kullanıcı takma adı; boş sonuçta açık mesaj.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E3 and E7-original-app-name-search.md: shared local Turkish original/custom name, package/category terms; stable relevance; provider categories use original installed identity; 6 JVM policy tests, source contract; Android UI test authored, physical confirmation pending.
- **AP09 — Yeni kurulan uygulama rozeti**: Gerçek kurulum tarihi ve kullanıcı görme durumu; otomatik kaybolma süresi.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **AP10 — Uygulama seçim modu**: Birden fazla uygulamayı seçip klasöre taşı, favorile veya gizle; kaldırma ayrı onay.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner-only bulk app dialog from group management, searchable installed apps including hidden, up to 100 selections, explicit preview and confirm favorite/unfavorite, hide/show and existing-folder move. Live installed apps and fresh state/current owner checks, one preference commit; no app removal or OS security claim. Source guards passed; native compile/TV focus test pending.
- **AP14 — Uygulama tanı ve uyumluluk etiketleri**: TV uyumu, mobil uygulama, kurulu/erişilebilir durum; mağaza ve cihaz bilgileri doğrulanabildiği kadar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Read-only owner AppSheet and recent-app details reports actual Android TV/normal launch points, min/target SDK, required feature support including GLES, installed APK lib ABI bounded scan, component counts, installer package, current signing certificate SHA-256, declared/granted permissions. No invented store trust or D-pad compatibility claim. Three JVM tests authored; native/device verification pending.
- **SX05 — Favori ve sık ayarlar**: Ayarı sabitle, son kullanılanlar ve ilgili hızlı panel kısayolu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E5-pinned-settings.md and E6-recent-settings.md: actual pinned rows and opt-in local 12-row navigation history, unique catalog IDs and no auto execution. Standalone JVM policy tests passed; physical D-pad and Android UI verification pending.
- **SX08 — Kumanda test laboratuvarı**: Basılı/uzun tuş, çift tıklama, gecikme, gamepad ekseni ve algılanan cihaz gösterimi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual native KeyTestPage laboratory down/up/repeat timing, matched hold, same-key gap and event uptime age (not end-to-end latency), real joystick axes from active MainActivity diagnostic route, device list and session-only log, owner-only mapping and reset. Preserve normal navigation, no input log persistence. Native compile/real remote tests pending.
- **SX10 — TV güvenli alan kalibrasyonu**: Ekran kenar işaretleri, overscan, metin ölçeği ve çözünürlük önizlemesi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual TV-only per display class 0–6% symmetric safe-area calibration preview with four corners, change draft/reset/cancel/explicit save readback; real outer page padding on home/settings/apps and other UI, zero default unchanged; video fullscreen, setup, screensaver and calibration exempt. Main owner only; physical TV verify pending.
- **SX16 — Ağ performans paneli**: Yerel bağlantı, DNS/NAT türü yalnız ölçülebilirse, gecikme, aktarılan veri ve ağ değişimi politikası.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Passive real app UID byte counters, monotonic delta with reset/network-change/long-gap rejection and 30-sample chart, Android validated/captive portal/estimated link and metered status, owner chooses start/stop/reset, no external speed probe. Three JVM tests authored; device/native checks pending.
- **SX17 — Ölçülü ağ politikası**: Mobil hotspot/ölçülü ağda ön yükleme, güncelleme, yüksek kalite ve arka plan veri sınırı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Two independent owner-only optional unmetered gates for automatic catalog startup and focused automatic card streams; unknown network fail closed if selected, stable default unchanged, re-evaluate focused video each second, explicit Player/record/manual update paths unaffected. Two unit tests authored; device/native checks pending.
- **SX19 — USB/harici depolama yöneticisi**: Android dosya seçicisi ile izin, boş alan ve yazma testi; aygıt ayrıldığında güvenli duruş.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual StorageOverview panel reached from existing USB setting: Android StorageManager volume state/capacity when available; user-selected SAF tree directory/flags; explicit 16-byte unique round-trip with exact readback and cleanup, owner rechecks, no persistable grant or pre-existing file touch. Physical removable media/provider permission and removal test pending.
- **SX20 — Gizlilik ve veri saklama süreleri**: İzleme/arama geçmişi, günlükler, eşleşmeler ve raporları ayrı tutma/silme seçenekleri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E12 isolates recent/last/resume/watched metadata by active Main/Child profile, Guest session-only, owner-only shared OS media history; real Home/Player/detail consumers updated, legacy Main retained. Three JVM policy tests; Android real preferences fixture added, build/runtime pending. Retention/PIN/privacy features not wholly verified.
- **SX21 — Güvenli yedek sınama**: Yedek dosyasını içeri aktarmadan doğrula; seçilmiş bölümleri geri yükle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Read-only bounded backup inspection, verified typed modern and legacy structure, section counts and SHA-256, optional file selection without clearing skipped files, owner-only rollback-aware legacy restore. Core and DataStore restored together; precise per-setting selection not claimed. Four source guards passed; five Android instrumentation scenarios authored, actual device test pending.

#### Temeli mevcut — yalnız eksik kapsam geliştirilecek (30)

- **A04 — Akıllı depolama analizi**: Büyük dosyalar, kayıtlar, önbellek; silmeden önce ayrı onay ve tahmini kazanım.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual native storage overview measures app-owned book/recording/HayCast/capture/wallpaper/image cache/component/update metadata, internal StatFs, file counts and largest size, bounded depth/entry count and no symlink traversal. Explicit confirmed image-cache-only clearing and measured difference; other files never auto-deleted. Android device test pending.
- **A05 — Güvenli uygulama merkezi**: Resmî mağaza ve doğrulanmış GitHub sürümleri, APK imza bilgisi, kullanıcı onaylı güncelleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/HayalUpdateManager.kt:637 — Launcher resmi güncellemesinde APK SHA256 ve imza denetimi mevcut; üçüncü taraf mağaza/katalog için doğrulanmış kaynak ve onay akışı ayrı açık.
- **A06 — Uygulama kullanım raporu**: İzin sağlanırsa cihazdaki ekran süresi, kullanım sıklığı ve aile profiline göre özet.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Pages.kt usage access and per-app history, usage report data; family profile and real screen-time acceptance.
- **A08 — Kısayol otomasyonları**: Kumanda uzun basışları ve zamanlanmış kullanıcı tanımlı işlemler; kilitli/kısıtlı işlemleri atlatmaz.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/Advanced.kt:419 — Kumanda kısayolları/uzun-çift basış zamanlamaları mevcut; zamanlanmış ve koşullu otomasyonlar açık.
- **AP02 — Kategori sekme stüdyosu**: Kategori ikon, renk, konum ve sıralama; açık kategoriye göre gerçek liste.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AppsPage customTabs groups and folders, groupEditor; independent icon/color/position controls open.
- **AP04 — Uygulama detay kartı**: Gerçek sürüm, depolama, son açılış, izin durumu ve resmi mağaza kısayolu.
  - Kaynakta kayıtlı kanıt / kalan kapsam: E1-app-details.md; RecentApps information dialog reports actual Android package dates/version, APK-only size, declared/granted permission flags, 7-day usage only with access, launcher history and explicit Play lookup; local source guards passed; JVM test authored, Android pending.
- **AP05 — Uygulama kartı görsel editörü**: Kart arka planı, icon pack, boyut, rozet ve yazı; gerçek uygulama değişmez.
  - Kaynakta kayıtlı kanıt / kalan kapsam: ThemeElementAppearancePrefs.get app.<pkg>, app appearance/editor controls; detailed real app-card visual acceptance.
- **AP06 — Klasör animasyonlu önizleme**: Klasördeki ilk ikonlar, açma kapama geçişi; D-pad odak tutarlılığı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual folder/group cards show up to 4 real distinct current profile-eligible non-hidden app icons, sorted by existing order, count, separate group/folder badge, fixed focus surface with optional bounded focus animation disabled in lite/motion-off. Open group header shows actual members and scrollable exit/edit on compact screens. Full opening/closing transition and physical D-pad acceptance pending.
- **AP08 — Uygulamalar görünüm yoğunluğu**: TV/telefon genişliğine göre sütun, kart ölçüleri, etiket ve boşluk ayarları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AppsPage layoutPrefs and compact/short width, adaptive layout; exhaustive TV/phone density acceptance.
- **AP13 — Uygulama açılış animasyonları**: Tema başına kısa geçiş; uygulama açılmazsa gerçek hata ve geri dönme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual local visible-app launch path distinguishes accepted intent, absent launch entry, OS security refusal and other failure, recovery dialog with retry/current permission check, owner-only Android app details, overlay back/menu integration. No actual app success claim from intent acceptance; theme transition animation still pending.
- **S02 — Kişisel ayar paketleri**: Performans, sinema, erişilebilirlik gibi hazır profil; değişiklik önizleme ve geri alma.
  - Kaynakta kayıtlı kanıt / kalan kapsam: 13 existing smart scenes now reuse one authoritative plan for actual apply and owner-only Settings preview with changed fields only (theme/widgets/modules/motion), explicit confirm, session undo with full conflict check. Direct existing unified editor path preserved. Custom named arbitrary packages, broader performance profiles and device verification pending.
- **S03 — Cihaz uyumluluk kontrolü**: TV modeline ve gerçek codec, RAM, API desteğine göre özellikleri etkinleştirip açıklama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: SystemDiagnosticsHelper and HayalPerformancePolicy, real RAM/API checks in MainActivity; full decoder matrix device test.
- **S04 — Performans merkezi**: Düşük güç ve dengeli mod, animasyon/ön yükleme bütçesi, ölçülen bellek ve açılış süresi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: MainActivity resolveProfile/apply HayalImageCache, safe-mode and lite budgets; real boot/latency benchmarks.
- **S05 — Sorun tanı sihirbazı**: Player, kaynak, kumanda, HayCast ve güncelleme için kullanıcıya uygun adım adım teşhis.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual searchable guide troubleshooting workflow for Player, HayCast, remote, HayBook and update; explicit local observations of Android validated connectivity, approval counts, input devices, free storage and installed version only when relevant; no secrets/routes exposed or automatic actions; user chooses existing section to investigate. Full per-screen automated fault diagnosis/device test pending.
- **S06 — Güvenli hata raporlama**: Kullanıcının inceleyebildiği ve onayladığı anonimleştirilmiş çökme raporu; şifre, token, özel URL ayıkla.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Existing crash report/share preview/sanitization; new local anonymous source and native playback reports with exact user preview and SAF chosen document, numeric/allowlisted fields only, readback and current scope revalidation. Actual crash and device SAF tests pending.
- **S09 — Taşınabilir yedek ve geri yükleme**: Tema, ayarlar, profil, favoriler ve izinli kaynakları kapsam seçerek şifrelenmiş yedek; sırlar ayrı onayla.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalBackup snapshots/filterSafe/restore, HayTv encrypted backup; cross-device full selective encrypted backup and restore verified on real hardware pending.
- **S11 — Canlı yardım ve eğitim modu**: Her ekranda kumandaya uygun kısa etkileşimli tur; işlemleri tetiklemeden gösterim.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual guide-based interactive nine-tile remote practice, three target selections, error feedback/restart/completion, no real app launch/action; visible target, ordinary TV focus and touch controls. Additional on-screen contextual tours and hardware verification pending.
- **SX02 — Ayar bağımlılık grafiği**: Bir özellik kapalıysa ona bağlı seçenekleri açıklayarak pasifleştir; çelişen seçenekleri önle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Settings Center wraps actual Player/Cast tab, heads-up child rows, body line limit and Drive OAuth-dependent rows with fresh blockReason checks; stored values preserved, explanatory badge and toast, no fake toggle. Dependency center lists current prerequisites and true blocked row count. Other dependency graph relationships require further audit.
- **SX03 — Ayar değişikliği karşılaştırma**: Mevcut ve yeni değer, etkilenen ekranlar ve yeniden başlatma gerekli mi bilgisi.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Settings Center previews and UnifiedHomeEditor pushUndo, theme style overwrite preview; global diff/impact summary open.
- **SX04 — Ayar geçmişi ve geri al**: Son değişiklikler, tek ayar veya kategori düzeyinde geri dönüş; varsayılan yedeği.
  - Kaynakta kayıtlı kanıt / kalan kapsam: UnifiedHomeEditor pushUndo and scoped element snapshot/reset, recent/favorite settings; global durable history not yet proven.
- **SX06 — Bağımsız profil ayarları**: Aile profiline özel ses, görsel, içerik ve erişilebilirlik; güvenli ortak sistem ayarları ayrı.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Detail dialog film/series favorite and watchlist preferences isolated by active profile; main legacy data preserved, child separate, guest never persisted, stale action rejected. Remaining other settings and physical device verification. Exam history and missed IDs now independent MAIN/CHILD, guest transient; owner-only imported/custom questions, profile-keyed session and stale mutation guard.
- **SX07 — Ayar durum rozeti**: Etkin, kapalı, izin bekliyor, cihaz desteklemiyor veya ağ gerekli; sahte etkin durum yok.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual prerequisite badge and current reason in normal and global search rows, existing permission/readiness cards govern permission/device state. Does not infer actual playback or connection merely from enabled parent; broader row state coverage and device verification pending.
- **SX12 — Sistem bildirim davranışı**: Sessiz saatler, kategori tercihi, bildirim stili ve kritik hata istisnası.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual owner-only daily local quiet-hours window in existing notification settings, cross-midnight, validated hour/minute with remote 30-minute controls; suppresses HayalOS heads-up only, clears pending and does not replay on resume. Android notification center, OS DND, capture safety indicator unchanged. Category/critical exception and device confirmation open. Actual per-category heads-up visibility: app-reported Android category maps to six bounded groups, owner selection independent from OS and center, unknown distinct, stale current/queue rejected; category is not trusted urgency, no critical bypass. Real category badge/filter in notification center intersects app/read/time filters, count and focus scope based on filter; no category transmission or OS mutation.
- **SX14 — Güvenli kullanıcı profili geçişi**: PIN, misafir süresi, geçmiş paylaşımı ve profil verisi temizliği.
  - Kaynakta kayıtlı kanıt / kalan kapsam: AdvancedPrefs profile, guest restrictions and HayPlayer source/history scopes; guest duration/every module isolation device tests.
- **SX15 — Ekran okuyucu ve odak sesleri**: TalkBack uyumu, yüksek kontrast, odak ses ve titreşim ayarı; cihazın desteklediği kadar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Actual FocusBox focus-gain standard Android navigation sound and haptic callbacks, opt-in profile-scoped MAIN/CHILD preferences, guest disabled, background denied and monotonic 150ms throttle. Device system sound/haptic settings respected. Physical remote and TalkBack/full accessibility validation pending.
- **SX18 — Depolama yönetim merkezi**: Medya, küçük resim, kitap, kayıt ve önbellek kotası; silme öncesi önizleme.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Linked actual A04 storage overview: measured category bytes/count/partial, explicit image-cache cleanup; recording/book/transfer quotas and selective file removal not implemented here.
- **SX22 — Otomatik bakım planlayıcı**: Yalnız uygulama verisinde güvenli önbellek yenileme, katalog bakım ve izinli hatırlatmalar.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Owner explicit 1/3/7-day WorkManager local metadata/storage/cache check, manual queued run, actual Android work state, safe low-space warning and most recent existing catalog check timestamp. No automatic deletion, network probe or silent install; automatic scheduled remote catalog refresh and richer reminders intentionally pending. Two JVM tests authored and source guard passed; native/device periodic acceptance pending.
- **SX23 — Çökme sonrası kurtarma merkezi**: Son sağlıklı tema ve ayara dönme, yerel teşhis, kullanıcı onaylı raporlama.
  - Kaynakta kayıtlı kanıt / kalan kapsam: HayalDiagnostics safe mode/recordCrash/sharePreview, MainActivity fallback, no proof last healthy theme restore in every case.
- **SX24 — Cihaz performans kıyaslaması**: Uygulamanın kendi açılış, raf çizim, oynatma ve dosya aktarım sürelerini ölç; hedef önerileri.
  - Kaynakta kayıtlı kanıt / kalan kapsam: Real user-started 10-second Android Window FrameMetrics sample in Performance Lab, excludes first draw, max600 actual durations, p50/p95 only >=5 valid, missed callbacks not dropped frames, owner local transient; lifecycle/background cancellation and listener removal. Existing startup/load metrics retained; independent raf/Player/file transfer benchmark and physical device acceptance pending.
- **SX25 — Özellik erişim kontrolü**: Cihaz/API, ağ ve izin kriteri sağlanmadan ilgili ayarın aktif görünmesini engelle.
  - Kaynakta kayıtlı kanıt / kalan kapsam: app/src/main/java/com/hayalos/launcher/SettingsDependencyPolicy.kt:10 — Gerçek ayar bağımlılık kısıtları var; bütün cihaz/API/ağ/izin kapıları için aynı kapsam açık.

#### İnceleme açık — henüz kod yok demek değil (1)

- **A02 — Otomatik açılış sahnesi**: TV başlatıldığında belirlenen ana ekran/profil veya kullanıcı onaylı uygulama kısayolu.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.

### Web / dağıtım / destek

#### Temeli mevcut — yalnız eksik kapsam geliştirilecek (1)

- **W03 — Kullanım akademisi**: Her bölüm için kısa görsel destekli rehber, kurulum ve izin açıklamaları.
  - Kaynakta kayıtlı kanıt / kalan kapsam: docs/KULLANIM-KILAVUZU.md:1 — Kullanım kılavuzu mevcut; yeni ekranların gerçek görselleri, güncel izin ve sürüm anlatımı açık.

#### İnceleme açık — henüz kod yok demek değil (4)

- **W01 — Etkileşimli tema galerisi**: Gerçek uygulama ekranlarını cihaz boyutlarında karşılaştır; tasarım ile uygulama görselini ayır.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **W02 — Canlı sürüm merkezi**: Cihaza uygun resmi APK, imza ve SHA-256, Türkçe sürüm geçmişi.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **W04 — Geri bildirim merkezi**: Anonim veya onaylı hata/öneri gönderimi, durum ve ilgili sürüm bağlantısı.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.
- **W05 — Topluluk tema paylaşımı**: İzinli bileşen paketleri, önizleme ve sürüm uyumluluğu; kaynak/lisans denetimi.
  - Kalan: Bu talebin gerçek uygulama yolunu ve üst üste gelen başlıkları doğrula; yalnız kanıtlanmış eksik kapsamı geliştir.

## 4. Rakip araştırması — ana iş listesine ikinci kez eklenmeyecek 137 referans

Kesin mükerrer beş not ayrı özellik sayılmaz. Diğerleri ilişkili ana başlığın kabul ölçütüne eklenebilir veya ayrı gerçek fark olarak kalabilir. Kaynak notundaki her kapsam korunur; ilişkili olması tamamlandığı anlamına gelmez.

### HayPlayer / medya

- **R2.01 — ✅ Planda var · TiviMate**: Çoklu liste, favoriler, arama, multiview, arşiv ve DVR/ebeveyn kontrolü: planımızda var. Asıl hedef TV kumandasında akıcılık ve kararlı yayın. *316 karşılığı: P02–P04/P10/P18/PX.* [Birincil kaynak](https://tivimate.com/)  
  - Ana kapsam: P02, P03, P04, P10, P18; Aynı kapsam — ana başlık altında takip.
  - Kanıt: Existing roadmap overlap explicitly stated by approved comparison; crosswalk links P02,P03,P04,P10,P18. No separate completion credit. All original requirements and device gates remain; broad prose scope retained.
- **R2.02 — 🔧 Geliştir · Sparkle TV**: Kaynak ve kategori/kanal bazında ayrı gizleme, sıralama ve toplu düzenleme. *316 karşılığı: PX06.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: PX06; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual owner source-identity+media-kind+raw-group visibility controls with bounded stored rules, paginated source/group search, independent from global category names, applied to browse/category/search/zap lists and mode counts, current active playback preserved; explicit mode switch avoids hidden initial entry. Episodes/direct links and home/global hide outside this browsing scope; physical tests pending.
- **R2.03 — 🔧 Geliştir · Sparkle TV**: EPG kartında program posteri + logo; cache ve görsel hatasında temiz fallback. *316 karşılığı: KI08/PX07.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: KI08, PX07; İnceleme açık — henüz kod yok demek değil.
- **R2.04 — 🆕 Yeni · Sparkle TV**: HDHomeRun fiziksel tuner keşfi ve backend timeshift; yalnız kullanıcı uyumlu donanımını bağlar. *316 karşılığı: P02/P18.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: P02, P18; İnceleme açık — henüz kod yok demek değil.
- **R2.05 — 🆕 Yeni · Sparkle TV**: Tvheadend HTSP, Enigma2, DVBViewer/PVR ve kişisel medya backend adaptörleri; öncelik Jellyfin ve Tvheadend, ayrı uyumluluk testleri. *316 karşılığı: PX kaynak türleri.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: Manuel eşleştirme gerekli; İnceleme açık — henüz kod yok demek değil.
- **R2.06 — 🔧 Geliştir · Sparkle TV**: Android TV Play Next’e izinli son yayın/kayıt bilgisi; HayalOS Watch Next zaten okuyor, kendi medya yazımı OS şartlarına bağlı. *316 karşılığı: P04/KI06.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: KI06, P04; İnceleme açık — henüz kod yok demek değil.
- **R2.07 — 🔧 Geliştir · Sparkle TV**: DVBSub, teletext, CC ve diğer altyazı biçimlerini gerçek test matrisiyle ayır. *316 karşılığı: P19/PX altyazı.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: P19; İnceleme açık — henüz kod yok demek değil.
- **R2.08 — ✅ Planda var · Sparkle TV**: Otomatik yenileme hızı, çoklu ses, kumanda ve sleep timer listede karşılanıyor; destekli TV’de test. *316 karşılığı: PX35 ve ses/kumanda.* [Birincil kaynak](https://www.sparkleplayer.com/)  
  - Ana kapsam: PX35; Aynı kapsam — ana başlık altında takip.
  - Kanıt: Existing roadmap overlap explicitly stated by approved comparison; crosswalk links PX35. No separate completion credit. All original requirements and device gates remain; broad prose scope retained.
- **R2.09 — 🆕 Yeni · Kodi PVR**: Seri kayıt kuralı: tüm/yeni bölüm, canlı, kanal ve zaman filtresi; kullanıcı izinli backend. *316 karşılığı: P18.* [Birincil kaynak](https://kodi.wiki/view/Add-on:PVR_WMC_Client)  
  - Ana kapsam: P18; İnceleme açık — henüz kod yok demek değil.
- **R2.10 — 🆕 Yeni · Kodi PVR**: Anahtar kelimeli otomatik kayıt, ön/son süre payı, tekrar önleme, öncelik ve saklama süresi. *316 karşılığı: P18.* [Birincil kaynak](https://kodi.wiki/view/PVR_recording_software)  
  - Ana kapsam: P18; İnceleme açık — henüz kod yok demek değil.
- **R2.11 — 🔧 Geliştir · Kodi IPTV Simple**: M3U/XMLTV kaynağını ayrı çift olarak bağla, bağımsız sağlık/yenileme ve logo eşlemesi. *316 karşılığı: PX kaynak merkezi.* [Birincil kaynak](https://github.com/kodi-pvr/pvr.iptvsimple)  
  - Ana kapsam: Manuel eşleştirme gerekli; İnceleme açık — henüz kod yok demek değil.
- **R2.12 — 🔧 Geliştir · Kodi IPTV Simple**: Arşiv penceresi gerçek sağlayıcı süresine bağlı; LIVE ve ARCHIVE görünümü/seçili tarih ayrı. *316 karşılığı: P02.* [Birincil kaynak](https://github.com/kodi-pvr/pvr.iptvsimple)  
  - Ana kapsam: P02; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Iptv.kt parses provider catchupDays, rejects invalid/future/outside retention program, archive selection separate. Provider real replay verification pending.
- **R2.13 — 🆕 Yeni · Kodi**: Kanal bazında EPG saat kayması/tolerans düzeltmesi, saat dilimini teşhis etme. *316 karşılığı: P04/PX07.* [Birincil kaynak](https://kodi.wiki/view/Advancedsettings.xml)  
  - Ana kapsam: P04, PX07; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: A4-epg-channel-time-correction.md; owner-only per-channel EPG correction, raw archive times preserved; Kotlin JVM test authored; local source integration tests pass, Android/CI pending.
- **R2.14 — 🔧 Geliştir · Kodi**: AND/OR koşullu otomatik akıllı koleksiyon; tür, yıl, izleme durumu, limit ve sıralama. *316 karşılığı: PX kişisel koleksiyon.* [Birincil kaynak](https://kodi.wiki/view/Smart_playlists/GUI_Method)  
  - Ana kapsam: Manuel eşleştirme gerekli; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: HayTvWatchCollections owner-only actual manual named collections and source-safe hashed identity. Automatic multi-condition/year rule builder not implemented.
- **R2.15 — 🆕 Yeni · Kodi**: Kullanıcının kendi arşivinde NFO yan dosyası ve yerel poster/film seti; internet gerektirmez. *316 karşılığı: PX09/KI06.* [Birincil kaynak](https://kodi.wiki/view/NFO_files/Movies)  
  - Ana kapsam: KI06, PX09; İnceleme açık — henüz kod yok demek değil.
- **R2.16 — 🆕 Yeni · Kodi**: İzinli EDL dosyasından kullanıcı sahne işaretlerini okuyabilme; DRM atlatma veya sayfa dışı içerik edinme yok. *316 karşılığı: P19.* [Birincil kaynak](https://kodi.wiki/view/Edit_decision_list)  
  - Ana kapsam: P19; Kısmi — zaman tabanlı yerel EDL işaretleri kodlandı; frame tabanlı dosyalar ve cihaz kabulü açık.
  - Kanıt: Yerel kullanıcı seçimi ve açık önizleme/onay, yalnız sahne eylemi 2; bir toplu kayıt, mevcut süre/kimlik/profil ve kayıtları yeniden doğrula. Kesme/sessiz/reklam atlama yok.
- **R2.17 — 🆕 Yeni · Jellyfin / Findroid**: Sürükleme zaman çizelgesinde trickplay kare önizlemesi; yalnız izinli/kişisel medya. *316 karşılığı: P19/PX içerik kartı.* [Birincil kaynak](https://github.com/jarnedemeulemeester/findroid)  
  - Ana kapsam: P19; İnceleme açık — henüz kod yok demek değil.
- **R2.18 — 🔧 Geliştir · Jellyfin**: Intro, recap, preview, outro için ayrı atlama tercihleri; gerçek segment verisi yoksa gizle. *316 karşılığı: P06.* [Birincil kaynak](https://jellyfin.org/docs/general/server/metadata/media-segments/)  
  - Ana kapsam: P06; İnceleme açık — henüz kod yok demek değil.
- **R2.19 — 🆕 Yeni · Findroid + Media3**: İzinli kişisel medya çevrimdışı indirme kuyruğu, depolama ve ağ kotası; DVR'dan ayrı. *316 karşılığı: P18/SX18.* [Birincil kaynak](https://developer.android.com/media/media3/exoplayer/downloading-media)  
  - Ana kapsam: P18, SX18; İnceleme açık — henüz kod yok demek değil.
- **R2.20 — 🆕 Yeni · Jellyfin**: Direct Play/Direct Stream/Transcode karar raporu; neden dönüştürme ve sunucu tarafında destekli codec. *316 karşılığı: PX31/P11.* [Birincil kaynak](https://jellyfin.org/docs/general/server/transcoding/)  
  - Ana kapsam: P11, PX31; İnceleme açık — henüz kod yok demek değil.
- **R2.21 — 🔧 Geliştir · Jellyfin**: Bağlantı/tuner kapasitesini multiview+record+preload arasında ortak bütçe olarak paylaş. *316 karşılığı: P03/P18/P01.* [Birincil kaynak](https://jellyfin.org/docs/general/server/live-tv/setup-guide.html/)  
  - Ana kapsam: P01, P03, P18; İnceleme açık — henüz kod yok demek değil.
- **R2.22 — 🔧 Geliştir · Findroid**: ExoPlayer/mpv opsiyonel motor seçimi; mevcut Media3 önce, alternatif motor APK/ABI/GPL maliyeti ayrı. *316 karşılığı: PX31.* [Birincil kaynak](https://github.com/jarnedemeulemeester/findroid)  
  - Ana kapsam: PX31; İnceleme açık — henüz kod yok demek değil.
- **R2.23 — 🔧 Geliştir · VLC Android**: Ses ve altyazı gecikmesi için 'duydum/gördüm' iki anlı kalibrasyon; dosya başına değeri hatırla. *316 karşılığı: PX33/P19.* [Birincil kaynak](https://docs.videolan.me/vlc-user/android/3.X/en/video/video_player.html)  
  - Ana kapsam: P19, PX33; İnceleme açık — henüz kod yok demek değil.
- **R2.24 — 🔧 Geliştir · VLC Android**: Yerel ağ depolama otomatik keşfi, manuel ekleme, güvenli SMB doğrulaması. *316 karşılığı: PX09.* [Birincil kaynak](https://docs.videolan.me/vlc-user/android/3.X/en/browse/local_network.html)  
  - Ana kapsam: PX09; İnceleme açık — henüz kod yok demek değil.
- **R2.25 — 🔧 Geliştir · VLC Android**: Kaynağa özgü hata, codec ve oynatma istatistiklerini kullanıcı önizlemeli dışa aktarım. *316 karşılığı: S06/P11.* [Birincil kaynak](https://docs.videolan.me/vlc-user/en/support/report_a_bug/android.html)  
  - Ana kapsam: P11, S06; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Owner-reviewed, anonymous exact JSON export of current source TCP history, actual catalog/delta and opt-in first frame; separate native playback sample includes measured allowlisted codec MIME/numeric values and exact current Media3 preparation-tag scoped error. Explicit SAF and readback; no address/identity/title/token; source/profile revalidation. Device/export verification pending.
- **R2.26 — 🆕 Yeni · mpv**: Dosya başına ses/track/altyazı tercihleri ve devam konumu; geçici playback profili ve eski ayara dönüş. *316 karşılığı: P16/PX40.* [Birincil kaynak](https://mpv.io/manual/stable/)  
  - Ana kapsam: P16, PX40; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Player actual profile-scoped VOD resume, track pickers and subtitle appearance; per-file audio/subtitle offset and full playback snapshot pending.
- **R2.27 — ✅ Planda var · Android Media3**: Kontrollü yakın öğe preload altyapısı; düşük RAM ve ölçülü bağlantıda kaynak bütçesi. *316 karşılığı: P01.* [Birincil kaynak](https://developer.android.com/media/media3/exoplayer/preloading-media/preloadmanager/concepts)  
  - Ana kapsam: P01; Aynı kapsam — ana başlık altında takip.
  - Kanıt: Existing roadmap overlap explicitly stated by approved comparison; crosswalk links P01. No separate completion credit. All original requirements and device gates remain; broad prose scope retained.
- **R2.28 — 🔧 Geliştir · Radio Browser (GitLab)**: UUID/ülke/dil/tag/codec/bitrate, ayna sunucular, sağlık verisi ve önbellek. Katalog verisi ile yayın telif hakkı ayrı. *316 karşılığı: PX29.* [Birincil kaynak](https://gitlab.com/radiobrowser/radiobrowser-api-rust)  
  - Ana kapsam: PX29; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Radio Browser stable existing UUID/countrycode/tags and mirror/cache adapter supplemented with actual local country/genre filter UI and counts, unknown explicit; no claims of verified stream licensing. Existing station bitrate/codec metadata and additional network mirrors/physical device validation pending.
- **R2.29 — 🔧 Geliştir · IPTV-org**: Kanal, rehber ve playlist verisine ayrı kimlik; diller arası kanal eşleme. Her açık URL dağıtım izni değildir. *316 karşılığı: PX03/PX07.* [Birincil kaynak](https://github.com/iptv-org/database)  
  - Ana kapsam: PX03, PX07; İnceleme açık — henüz kod yok demek değil.

### Ana ekran / tema / duvar kâğıdı / kart

- **R1.01 — 🆕 Yeni · Lounge**: Odak daraldıkça öne çıkan hero kartının ince başlığa dönüşmesi; alt raflarda görüntü alanı açılır. *316 karşılığı: KI01/LA02; odakla yeniden boyutlanma ayrı değil..* [Birincil kaynak](https://github.com/Gingerbreadfork/lounge)  
  - Ana kapsam: KI01, LA02; İnceleme açık — henüz kod yok demek değil.
- **R1.02 — 🔧 Geliştir · Lounge + Android TV**: Android Watch Next ile kullanıcı sunucularının devam et içeriklerini birleştirip doğru uygulamaya yönlendirme. HayalOS kodunda birleştirilmiş Watch Next zaten var; fark çift taraflı sunucu senkronu. *316 karşılığı: P17/KI06.* [Birincil kaynak](https://developer.android.com/training/tv/discovery/recommendations-channel)  
  - Ana kapsam: KI06, P17; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: TvHome.kt merges actual Android Watch Next entries in Continue shelf with inclusion filter. Personal Jellyfin/Emby/Plex sync still missing; device navigation pending.
- **R1.03 — 🆕 Yeni · L2TvLauncher**: Devam et rafında tek programı gizleme ve tüm sağlayıcıyı hariç tutma. HayalOS paket filtresi zaten var; program bazlı denetim ayrı. *316 karşılığı: KI12/AP12.* [Birincil kaynak](https://github.com/LeanBitLab/L2TvLauncher)  
  - Ana kapsam: AP12, KI12; Kaynakta yeni kodlandı — kabul doğrulaması açık.
  - Kanıt: PR #45 single item hide and restore from shared Continue renderer, bounded hashed profile preference; existing provider-package filter retained. Standalone CI passed; merged 0d70cb14; combined main 256 pending.
- **R1.04 — 🆕 Yeni · GlassLauncherTV**: Sabitlenmiş Android uygulama içi kısayollarını launcher rafına ekleme; örneğin belirli ayar sayfasını doğrudan aç. *316 karşılığı: AP07/A08.* [Birincil kaynak](https://github.com/namillis/GlassLauncherTV)  
  - Ana kapsam: A08, AP07; İnceleme açık — henüz kod yok demek değil.
- **R1.05 — 🆕 Yeni · Lounge**: Tek arama ekranında uygulamalar, yerel katalog ve izinli sağlayıcı sonuçlarının birleşmesi. *316 karşılığı: AP03/PX içerik arama ayrı.* [Birincil kaynak](https://github.com/Gingerbreadfork/lounge)  
  - Ana kapsam: AP03; İnceleme açık — henüz kod yok demek değil.
- **R1.06 — 🔧 Geliştir · FLauncher (GitLab)**: TV uygulaması/normal uygulama ayrımı, kategori başına satır veya grid, yerel uygulama bilgisine erişim. HayalOS'ta kategoriler ve araçlar mevcut; sade ve stabil UX hedefi. *316 karşılığı: AP01/AP14/LA02.* [Birincil kaynak](https://gitlab.com/flauncher/flauncher/-/raw/master/README.md)  
  - Ana kapsam: AP01, AP14, LA02; İnceleme açık — henüz kod yok demek değil.
- **R1.07 — 🔧 Geliştir · GlassLauncherTV**: Kullanım erişiminden gerçek kullanım sıralaması, yalnız gerektiğinde okuma ve yerel gizlilik. HayalOS 7 günlük foreground kullanım koduna sahip; veri minimizasyonu iyileştirmesi. *316 karşılığı: A03/A06/SX20.* [Birincil kaynak](https://github.com/namillis/GlassLauncherTV)  
  - Ana kapsam: A03, A06, SX20; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Pages real UsageStatsManager.queryUsageStats with permission, lastTimeUsed and totalTimeInForeground per package. Device permission/retention and privacy behavior pending.
- **R1.08 — 🔧 Geliştir · Projectivy + Lounge**: HDMI/AV girişini raf kartı ve başlangıç kaynağı olarak seçme. HayalOS mevcut TvInputManager ile girişleri listeliyor; kart ve varsa üreticiye uygun başlangıç seçimi yeni. *316 karşılığı: SX11/A02.* [Birincil kaynak](https://projectivylauncher.com/)  
  - Ana kapsam: A02, SX11; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: TvInputActivity and Advanced.kt use actual TvInputManager and input-specific opening fallback. Pinned home input card and compatible boot/CEC selection not verified.
- **R1.09 — 🔧 Geliştir · Projectivy**: Video/GIF, doygunluk ve kontrast, dinamik palet, ikon/font özelleştirme. Premium seçenekler var; HayalOS'ta ayrı maddeler var, bunları tek gerçek stüdyoda birleştir. *316 karşılığı: DW02/DW05/TX12/TX14.* [Birincil kaynak](https://projectivylauncher.com/)  
  - Ana kapsam: DW02, DW05, TX12, TX14; İnceleme açık — henüz kod yok demek değil.
- **R1.10 — 🆕 Yeni · Projectivy Wallpaper Provider**: Sürümlü sağlayıcı sözleşmesi, olay bazlı yenileme, cache/TTL. HayalOS eklentilerini izinli veri adaptörü ve doğrulanmış şema ile sınırlamak daha güvenli. *316 karşılığı: TX24.* [Birincil kaynak](https://github.com/spocky/projectivy-plugin-wallpaper-provider)  
  - Ana kapsam: TX24; İnceleme açık — henüz kod yok demek değil.
- **R1.11 — 🆕 Yeni · Projectivy**: Kişisel RTSP kamera akışını arka plan yapma; açık kullanıcı seçimi, ağ/şifre gizleme, erişim süresi. *316 karşılığı: DW02/DW07 yerel/video.* [Birincil kaynak](https://projectivylauncher.com/)  
  - Ana kapsam: DW02, DW07; İnceleme açık — henüz kod yok demek değil.
- **R1.12 — 🆕 Yeni · Aerial Views**: Immich, Nextcloud Memories, Samba/WebDAV, USB ve özel medya kaynaklarından ortam galerisi. *316 karşılığı: DW07/DW10 yalnız kişisel klasör genel.* [Birincil kaynak](https://github.com/theothernt/AerialViews)  
  - Ana kapsam: DW07, DW10; İnceleme açık — henüz kod yok demek değil.
- **R1.13 — 🆕 Yeni · Aerial Views**: Ortam ekranında fotoğraf tarihi/konumu, gerçek saat/müzik bilgisi ve değişen overlay konumları; kullanıcı gizlilik kontrolü. *316 karşılığı: DW11/LA05.* [Birincil kaynak](https://github.com/theothernt/AerialViews)  
  - Ana kapsam: DW11, LA05; İnceleme açık — henüz kod yok demek değil.
- **R1.14 — 🆕 Yeni · Aerial Views**: Ambient ekranında D-pad ile ileri/geri, hız, döngü, müzik ve desteklenen yenileme hızı. *316 karşılığı: DW02/DW10.* [Birincil kaynak](https://github.com/theothernt/AerialViews)  
  - Ana kapsam: DW02, DW10; İnceleme açık — henüz kod yok demek değil.
- **R1.15 — 🆕 Yeni · Aerial Views**: Ev otomasyon mesajı overlay'i; yalnız kimliği doğrulanmış, kısa ömürlü ve filtreli bildirim. Açık HTTP endpoint taklit edilmemeli. *316 karşılığı: NB03/KI08.* [Birincil kaynak](https://github.com/theothernt/AerialViews)  
  - Ana kapsam: KI08, NB03; İnceleme açık — henüz kod yok demek değil.
- **R1.16 — 🔧 Geliştir · L2TvLauncher**: README'sinde belirli TCL cihazda küçük bellek/açılış ölçümü ve boşta yeniden çizimin azaltılması. HayalOS için boşta gereksiz frame ve animasyon durdurma ayrı kabul kriteri; rakipten hızlı olduğumuz ölçülmedi. *316 karşılığı: S04/SX24.* [Birincil kaynak](https://github.com/LeanBitLab/L2TvLauncher)  
  - Ana kapsam: S04, SX24; İnceleme açık — henüz kod yok demek değil.
- **R1.17 — 🆕 Yeni · L2TvLauncher**: Anlık ağ hızı ve günlük/haftalık/aylık veri tüketimi durum çubuğu; Android izin ve ölçüm kapsamı belirtilmeli. *316 karşılığı: SX16.* [Birincil kaynak](https://github.com/LeanBitLab/L2TvLauncher)  
  - Ana kapsam: SX16; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: SX16 HayalNetworkLab real UID counters and bounded 30 sample chart, Android link/validated/metered; daily/weekly/monthly usage and status bar widget remain.
- **R1.18 — 🆕 Yeni · Glass/TVQuickActions**: Başka uygulama açıkken çağrılabilen ince hızlı dock, otomatik kapanma ve medya tuşu. Android overlay/erişilebilirlik onayı gerekli. *316 karşılığı: A03/L08/HM05.* [Birincil kaynak](https://tvqa.app/index.html)  
  - Ana kapsam: A03, HM05, L08; İnceleme açık — henüz kod yok demek değil.
- **R1.19 — 🔧 Geliştir · tvQuickActions**: Bir tuşa mini 5 yönlü eylem paneli, uygulama bağlamı ve çakışma çözümü. HayalOS kısa/uzun/çift/üçlü ve kombinasyon öğrenmeyi zaten kodluyor. *316 karşılığı: A08/PX09/PW08/SX08.* [Birincil kaynak](https://tvqa.app/index.html)  
  - Ana kapsam: A08, PW08, PX09, SX08; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Physical key capture short/long/double/triple, combinations and SX08 KeyInputLab actual held/repeat timing; app-specific five-way panel and conflict resolution remain.
- **R1.20 — 🆕 Yeni · tvQuickActions**: Açık etkinlik/oynatma/Bluetooth/zaman tetikleyicili IF/ELSE ve değişkenli makro. Güvenli eylem allowlist ile. *316 karşılığı: A08/L01.* [Birincil kaynak](https://tvqa.app/index.html)  
  - Ana kapsam: A08, L01; İnceleme açık — henüz kod yok demek değil.
- **R1.21 — 🆕 Yeni · tvQuickActions**: Oynatma bitince uyku zamanlayıcısı; fiziksel tuş paneli, aygıt destekliyorsa ayrı ekran/medya davranışı. *316 karşılığı: PX39.* [Birincil kaynak](https://tvqa.app/index.html)  
  - Ana kapsam: PX39; İnceleme açık — henüz kod yok demek değil.
- **R1.22 — 🔧 Geliştir · tvQuickActions**: Hızlı Bluetooth ses çıkışı paneli, HDMI seçimi ve ekran karartma; OS izinli yollarla. *316 karşılığı: SX11.* [Birincil kaynak](https://tvdevinfo.com/tvquickactions/actions/features/)  
  - Ana kapsam: SX11; İnceleme açık — henüz kod yok demek değil.
- **R1.23 — 🆕 Yeni · Projectivy**: Kalibrasyon desenleri, hareket judder, HDR test görünümü; desteklenmeyen HDR veya gerçek ölçülmeyen panel kabiliyeti iddia edilmez. *316 karşılığı: SX10.* [Birincil kaynak](https://projectivylauncher.com/)  
  - Ana kapsam: SX10; İnceleme açık — henüz kod yok demek değil.
- **R1.24 — 🆕 Yeni · Glass/Lounge**: Firmware güncellemesi sonrası varsayılan HOME/erişilebilirlik hizmeti kontrolü, sistem ayarından onarım ve güvenli hızlı geri dönüş. *316 karşılığı: S03/S05/S08.* [Birincil kaynak](https://github.com/namillis/GlassLauncherTV)  
  - Ana kapsam: S03, S05, S08; İnceleme açık — henüz kod yok demek değil.
- **R1.25 — 🆕 Yeni · Lounge**: Çocuk profilinde günlük süre, yatma saati, ön uyarı ve ebeveyn onaylı ek süre. Android sistem genelinde kesin engel iddia edilmez. *316 karşılığı: P10/BX çocuk/A07/SX14.* [Birincil kaynak](https://github.com/Gingerbreadfork/lounge)  
  - Ana kapsam: A07, P10, SX14; İnceleme açık — henüz kod yok demek değil.
- **R1.26 — 🔧 Geliştir · ATVTools**: Yetkili yerel geliştirici bağlantısıyla ekran görüntüsü, paket yedeği, işlem/donanım bilgisi. HayalOS APK export ve Shizuku ayrılmış yolları mevcut; cihazda güvenli doğrulama. *316 karşılığı: A03/A04/C04/C06/SX18/SX24.* [Birincil kaynak](https://atvtools.app/)  
  - Ana kapsam: A03, A04, C04, C06, SX18, SX24; İnceleme açık — henüz kod yok demek değil.
- **R1.27 — 🔧 Geliştir · LTvLauncher**: Uygulamaya göre bildirim filtreleme ve başka TV uygulamasında görünür overlay. HayalOS temalı heads-up ve bildirim işlemleri mevcut; OS izni, per-app filtre ve süre. *316 karşılığı: NB01–NB12.* [Birincil kaynak](https://github.com/leanbitlab-org/LtvLauncher)  
  - Ana kapsam: NB01, NB02, NB03, NB04, NB05, NB06, NB07, NB08, NB09, NB10, NB11, NB12; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: NotifPage package/time/read filters and grouping, actual muted packages, NotificationHeadsUp presentation. Cross-app system overlay not verified or claimed.
- **R1.28 — 🆕 Yeni · Lounge**: Seçilebilir yerel model veya kullanıcı anahtarlı dış model, kullanılan kaynak etiketi ve izinli içerik/TV eylemleri; varsayılan kapalı. *316 karşılığı: SA01/SA09/SA11.* [Birincil kaynak](https://github.com/Gingerbreadfork/lounge)  
  - Ana kapsam: SA01, SA09, SA11; İnceleme açık — henüz kod yok demek değil.

### HayCast / PWA / bildirim / sesli asistan

- **R3.01 — 🆕 Yeni · Google TV**: Android hızlı ayarlar panelinden kumanda açma; native companion tile gerekebilir, PWA tek başına bunu yapamaz. *316 karşılığı: PW/SX05.* [Birincil kaynak](https://support.google.com/googletv/answer/11136134)  
  - Ana kapsam: SX05; İnceleme açık — henüz kod yok demek değil.
- **R3.02 — ✅ Planda var · Google TV**: Yerel cihaz tarama → TV kodu → kumanda/klavye; üç adım, kurulum olmadan da kullanım. Plan karşılıyor, fiziksel cihaz doğrulaması şart. *316 karşılığı: CX17/PW01/PW05/PW11.* [Birincil kaynak](https://support.google.com/androidtv/answer/6122465)  
  - Ana kapsam: CX17, PW01, PW05, PW11; Aynı kapsam — ana başlık altında takip.
  - Kanıt: Existing roadmap overlap explicitly stated by approved comparison; crosswalk links CX17,PW01,PW05,PW11. No separate completion credit. All original requirements and device gates remain; broad prose scope retained.
- **R3.03 — 🔧 Geliştir · Home Assistant**: Gerçek key-down/up mesajları; bağlantı kopunca bütün basılı tuşlar bırakılır, sequence ID ve tekrar hızı. *316 karşılığı: PW08/CX02.* [Birincil kaynak](https://www.home-assistant.io/integrations/androidtv_remote/)  
  - Ana kapsam: CX02, PW08; İnceleme açık — henüz kod yok demek değil.
- **R3.04 — 🔧 Geliştir · Home Assistant**: Uygulamayı doğrulanmış paket kimliği veya izinli deep link ile açma; rakip API varsayımsal playback durumu gösteriyor, kendi HayPlayer için gerçek durum verilebilir. *316 karşılığı: PW12/SA08.* [Birincil kaynak](https://www.home-assistant.io/integrations/androidtv_remote/)  
  - Ana kapsam: PW12, SA08; İnceleme açık — henüz kod yok demek değil.
- **R3.05 — 🔧 Geliştir · KDE Connect**: Otomatik keşif yoksa manuel IP ve cihaz desteği varsa Bluetooth eşleşme. *316 karşılığı: CX17/CX20.* [Birincil kaynak](https://userbase.kde.org/KDEConnect#Pairing_devices_without_automatic_discovery)  
  - Ana kapsam: CX17, CX20; İnceleme açık — henüz kod yok demek değil.
- **R3.06 — 🔧 Geliştir · Unified Remote**: Kumanda görünümü/parametre ve yaşam döngüsü şablonlarını içe/dışa aktar; izinli eylem şeması, Lua/shell yok. *316 karşılığı: C02/PW07.* [Birincil kaynak](https://github.com/unifiedremote/Docs/blob/master/controls/layout.md)  
  - Ana kapsam: C02, PW07; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: PWA v91 actual local versioned portable appearance/gesture and custom-button profile; bounded strict schema and explicit review, no script/action outside allowlist, no connection identity/token/permissions/reconnect settings, stale raw/in-memory checks and write/readback rollback. Real Chromium export/preview/apply/reject verified. Lifecycle templates and primary layout macro export remain open.
- **R3.07 — 🆕 Yeni · KDE Connect**: Native Android Device Controls'tan kullanıcı tanımlı güvenli medya/kumanda kısayolları; PWA'da kendi uygulama içi shortcut. *316 karşılığı: PW12.* [Birincil kaynak](https://userbase.kde.org/KDEConnect#Run_Commands)  
  - Ana kapsam: PW12; İnceleme açık — henüz kod yok demek değil.
- **R3.08 — ✅ Planda var · LocalSend**: İnternet olmadan yerel TLS REST dosya transferi, manuel IP fallback; HayCast planında var, internet kapalıyken çift cihaz test et. *316 karşılığı: C04/CX20.* [Birincil kaynak](https://github.com/localsend/localsend)  
  - Ana kapsam: C04, CX20; Aynı kapsam — ana başlık altında takip.
  - Kanıt: Existing roadmap overlap explicitly stated by approved comparison; crosswalk links C04,CX20. No separate completion credit. All original requirements and device gates remain; broad prose scope retained.
- **R3.09 — 🔧 Geliştir · LocalSend**: Transferden önce metadata ve kullanıcı kabulü, her dosya için yetki tokeni, hash ve dosya adı güvenlik denetimi. *316 karşılığı: CX11/CX16/PW14.* [Birincil kaynak](https://github.com/localsend/protocol)  
  - Ana kapsam: CX11, CX16, PW14; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual PWA file review metadata and user confirmation linked CX11/CX16; existing session-scoped transfer and hash. Recipient per-file acceptance remains separate; no full LocalSend protocol parity claimed.
- **R3.10 — 🆕 Yeni · LocalSend**: Ters aktarım: TV'den telefon tarayıcısına süreli link/QR ile izinli dosya indir, özel uygulama zorunlu değil. *316 karşılığı: C04/PW01.* [Birincil kaynak](https://github.com/localsend/protocol/blob/main/README.md)  
  - Ana kapsam: C04, PW01; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Source audit (not new implementation): TV owner explicitly selects paired phone and sends an outgoing file; phone PWA displays scoped files and downloads via transfer/read or authorized transfer/download. No per-file timed QR/link, physical two-device test outstanding.
- **R3.11 — 🔧 Geliştir · PairDrop**: Kalıcı izinli cihaz kaydı, kısa komut oturumu, doğrulanmış dış ağ ve gerektiğinde TURN/P2P; herkese açık oda yok. *316 karşılığı: CX17/CX20/PW14.* [Birincil kaynak](https://github.com/schlagmichdoch/PairDrop)  
  - Ana kapsam: CX17, CX20, PW14; İnceleme açık — henüz kod yok demek değil.
- **R3.12 — 🔧 Geliştir · PairDrop**: Alıcıda dosya tek tek kabul/reddet, sayfayı aktarım sırasında yanlışlıkla kapatma uyarısı. *316 karşılığı: CX13/CX14.* [Birincil kaynak](https://github.com/schlagmichdoch/PairDrop)  
  - Ana kapsam: CX13, CX14; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual v91 dynamic beforeunload listener only during page-owned active upload/download; removed on completion/error. Chromium mock-TV upload verified synthetic DOM cancelable event. Actual browser close prompt may be unsupported, recipient independent reject and end-to-end interrupted transfer remain open.
- **R3.13 — 🔧 Geliştir · KDE Connect**: SFTP dosya gezgini fikri: yalnız kullanıcı SAF ile izin verdiği klasörde gezinme/indirme, silme-yazma teyidi. *316 karşılığı: CX15.* [Birincil kaynak](https://userbase.kde.org/KDEConnect#Remote_File_System_Browser)  
  - Ana kapsam: CX15; İnceleme açık — henüz kod yok demek değil.
- **R3.14 — 🔧 Geliştir · KDE Connect**: Panodaki metni manuel gönder/önizle; arka plan pano veya hassas OTP paylaşımı yok. *316 karşılığı: CX03/C05.* [Birincil kaynak](https://userbase.kde.org/KDEConnect#Clipboard)  
  - Ana kapsam: C05, CX03; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Existing manual clipboard preview strengthened: only explicit action with authorized current visible remote and open input panel, no silent truncate, warning against passwords/OTP, latest draft/session revalidated after async clip read; unchanged preview cleared on invalidation. Separate explicit send, one pending send, stale acknowledgement discarded. Real Chromium synthetic clipboard and mock TV confirmed. No auto/ambient clipboard, no OTP classification or reverse clipboard; physical permissions/IME open.
- **R3.15 — 🔧 Geliştir · scrcpy**: Encoder hata durumunda otomatik çözünürlük düşürme, H.264 varsayılan, yalnız cihaz+tarayıcı destekliyorsa HEVC/AV1. *316 karşılığı: CX21.* [Birincil kaynak](https://github.com/Genymobile/scrcpy/blob/master/doc/video.md)  
  - Ana kapsam: CX21; İnceleme açık — henüz kod yok demek değil.
- **R3.16 — 🔧 Geliştir · scrcpy**: Döndürmede görüntü, kayıt ve dokunma koordinatlarını aynı transform ile güncelle; buffer profilleri. *316 karşılığı: CX21.* [Birincil kaynak](https://github.com/Genymobile/scrcpy/blob/master/doc/video.md)  
  - Ana kapsam: CX21; İnceleme açık — henüz kod yok demek değil.
- **R3.17 — 🔧 Geliştir · Android MediaProjection**: Android 14+ destekli tek uygulama ekranı paylaşımı, oturum başına sistem onayı ve görünür gösterge. *316 karşılığı: CX22.* [Birincil kaynak](https://developer.android.com/media/grow/media-projection)  
  - Ana kapsam: CX22; İnceleme açık — henüz kod yok demek değil.
- **R3.18 — 🔧 Geliştir · scrcpy**: Video ve ses ayrı seçilir; ses izin/codec nedeniyle yoksa yalnız video ve açık uyarı. ADB yöntemlerini uzaktan kopyalama yok. *316 karşılığı: CX21.* [Birincil kaynak](https://github.com/Genymobile/scrcpy)  
  - Ana kapsam: CX21; İnceleme açık — henüz kod yok demek değil.
- **R3.19 — 🔧 Geliştir · AirDroid**: Gizlilik molası: kullanıcı gerektiğinde alıcı akışını kapatır ve onayla sürdürür; gözetimsiz erişim yok. *316 karşılığı: CX22.* [Birincil kaynak](https://help.airdroid.com/hc/en-us/articles/360024588014-How-to-Protect-privacy-on-AirDroid-Remote-Support)  
  - Ana kapsam: CX22; İnceleme açık — henüz kod yok demek değil.
- **R3.20 — 🆕 Yeni · AirDroid**: Aileme yardım et: kullanıcıya görünür ok, daire ve hareket rehberliği; kullanıcı işlemi kendi gerçekleştirir. *316 karşılığı: C06/C07.* [Birincil kaynak](https://www.airdroid.com/guide/personal-remote-support/)  
  - Ana kapsam: C06, C07; İnceleme açık — henüz kod yok demek değil.
- **R3.21 — 🆕 Yeni · KDE Connect**: Eşleşmiş telefonumu çaldır; PWA sesi foreground/izinle sınırlı, native yardımcı daha uygun. *316 karşılığı: PW13.* [Birincil kaynak](https://userbase.kde.org/KDEConnect#Ring_My_Phone)  
  - Ana kapsam: PW13; İnceleme açık — henüz kod yok demek değil.
- **R3.22 — 🆕 Yeni · KDE Connect**: Telefonda çağrı olduğunda izinli yardımcıdan sadece 'çağrı var' olayı; HayPlayer duraklat, isim/numara aktarılmaz. *316 karşılığı: SA/NB.* [Birincil kaynak](https://userbase.kde.org/KDEConnect#Pause_Media_During_Calls)  
  - Ana kapsam: Manuel eşleştirme gerekli; İnceleme açık — henüz kod yok demek değil.
- **R3.23 — 🔧 Geliştir · ntfy**: Bildirim tıklama hedefi, izinli eylem düğmesi, öncelik, sıra numarası ve zaman aşımı; hassas metin push payload'ında yok. *316 karşılığı: NB03–NB12.* [Birincil kaynak](https://docs.ntfy.sh/publish/)  
  - Ana kapsam: NB03, NB04, NB05, NB06, NB07, NB08, NB09, NB10, NB11, NB12; İnceleme açık — henüz kod yok demek değil.
- **R3.24 — 🔧 Geliştir · KDE Connect**: Yön bazlı bildirim yetkisi ve izinli RemoteInput ile gerçek cevap/dismiss. PWA diğer telefon uygulamalarını okuyamaz. *316 karşılığı: NB03/NB06/NB07.* [Birincil kaynak](https://userbase.kde.org/KDEConnect)  
  - Ana kapsam: NB03, NB06, NB07; İnceleme açık — henüz kod yok demek değil.
- **R3.25 — 🔧 Geliştir · Home Assistant Assist**: Yerel konuşma→intent→TTS zinciri; çevrimdışı temel komutlar, yalnız seçildiğinde bulut motoru. *316 karşılığı: SA01/SA09.* [Birincil kaynak](https://www.home-assistant.io/voice_control/voice_remote_local_assistant)  
  - Ana kapsam: SA01, SA09; İnceleme açık — henüz kod yok demek değil.
- **R3.26 — 🔧 Geliştir · Home Assistant**: Özel Türkçe cümle, oda/cihaz takma adı, parametre slotu ve sesli teyit; eylemler allowlist. *316 karşılığı: SA08.* [Birincil kaynak](https://www.home-assistant.io/voice_control/custom_sentences)  
  - Ana kapsam: SA08; İnceleme açık — henüz kod yok demek değil.
- **R3.27 — 🆕 Yeni · Home Assistant Assist**: Android desteklediğinde varsayılan dijital asistan veya mikrofon tuşu; bas-konuş ve çift işlemi engelle. *316 karşılığı: SA01.* [Birincil kaynak](https://www.home-assistant.io/voice_control/android/)  
  - Ana kapsam: SA01; İnceleme açık — henüz kod yok demek değil.
- **R3.28 — 🔧 Geliştir · Vosk**: Opsiyonel çevrimdışı Türkçe STT ve alan sözlüğü; mevcut HayalOS speechcomponent ile ayrı ölçüm ve cihaz RAM bütçesi. *316 karşılığı: SA09.* [Birincil kaynak](https://github.com/alphacep/vosk-api)  
  - Ana kapsam: SA09; İnceleme açık — henüz kod yok demek değil.
- **R3.29 — 🔧 Geliştir · ScreenStream**: JPEG (sessiz/statik), WebRTC (akıcı/görüntü+ses) ve isteğe bağlı yerel RTSP modunu ayrı, kabiliyetleri doğru etiketle. *316 karşılığı: CX20/CX21.* [Birincil kaynak](https://github.com/dkrivoruchko/ScreenStream)  
  - Ana kapsam: CX20, CX21; İnceleme açık — henüz kod yok demek değil.
- **R3.30 — 🆕 Yeni · Android RTSP ScreenCaster (GitLab)**: Tek kullanımlık, kullanıcı onaylı yerel VLC/RTSP bağlantısı opsiyon olarak incelenebilir. Eski proje, üretim bağımlılığı önerilmiyor; PWA RTSP'yi doğal oynatmaz. *316 karşılığı: CX21.* [Birincil kaynak](https://gitlab.com/warren-bank/Android-RTSP-ScreenCaster)  
  - Ana kapsam: CX21; İnceleme açık — henüz kod yok demek değil.

### HayBook / eğitim

- **R4.01 — 🆕 Yeni · Readium / KOReader**: OPDS 1.2/2.0 ile kişisel Calibre-Web/Kavita/BookLore kataloğu; izinli erişim ve indirme. *316 karşılığı: BX kaynak merkezi.* [Birincil kaynak](https://github.com/readium/kotlin-toolkit)  
  - Ana kapsam: Manuel eşleştirme gerekli; İnceleme açık — henüz kod yok demek değil.
- **R4.02 — 🆕 Yeni · BookLore**: İzinli USB/yerel/ağ klasörlerini artımlı takip, değişende güncelle, tüm arşivi tekrar tarama. *316 karşılığı: B01/BX07.* [Birincil kaynak](https://github.com/booklore-app/booklore-docs/blob/master/docs/getting-started.md)  
  - Ana kapsam: B01, BX07; İnceleme açık — henüz kod yok demek değil.
- **R4.03 — 🆕 Yeni · BookLore BookDrop**: Dosya ekleme kuyruğunda metadata, kapak, seri ve hedef rafı önizleyip onaylama. *316 karşılığı: BX07.* [Birincil kaynak](https://github.com/booklore-app/booklore)  
  - Ana kapsam: BX07; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Real existing local EPUB bounded OPF metadata inspection from owner book editor, unambiguous ISBN/publisher/description and explicit Calibre/EPUB3 series, preview, fill only empty fields, separate save and current record check; no network or file modification. Import queue/target shelf preview not yet done.
- **R4.04 — 🔧 Geliştir · BookLore**: Toplu ISBN, yayınevi, seri numarası, dil ve tür düzenleme; değişiklik önizleme. *316 karşılığı: BX02/BX07.* [Birincil kaynak](https://github.com/booklore-app/booklore-docs/blob/master/docs/bookdrop-advanced.md)  
  - Ana kapsam: BX02, BX07; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual owner-only device-local individual ISBN-10/13 checksum, publisher, series and volume, description editor; explicit save/clear, current record and prior metadata rechecked, local readback, original file retained. Bulk preview and cross-device metadata remain open. Bulk publisher/series name for explicitly selected up to 20 current collection results, per-book before/after review and one owner-validated preference commit. ISBN, volume, description preserved; bulk per-book ISBN/volume/language/genre still open.
- **R4.05 — 🆕 Yeni · BookLore**: Dosya adından yazar/kitap/yıl çıkarıp gerçek metadata ile birleştir; tahmini alanı işaretle. *316 karşılığı: BX07.* [Birincil kaynak](https://github.com/booklore-app/booklore-docs/blob/master/docs/bookdrop-advanced.md)  
  - Ana kapsam: BX07; Kısmi — gerçek yerel katalog düzeltmesi ve açık kaynak adı tahmini, yıl kaydı/genel metadata birleştirmesi açık.
  - Kanıt: Yeni 3 JVM testi ve native debug derlemesi geçti.
- **R4.06 — 🆕 Yeni · Calibre-Web**: Aynı kitabın EPUB, PDF veya izinli sesli kitap sürümlerini tek kitap kaydına bağlama. *316 karşılığı: BX07.* [Birincil kaynak](https://github.com/janeczku/calibre-web/releases)  
  - Ana kapsam: BX07; Kodlandı — fiziksel cihaz kabulü bekliyor.
  - Kanıt: Yeni 4 JVM testi ve native debug derlemesi geçti; dosyalar ve konumlar bağımsız, kullanıcı onaylı bağlama/açma/kaldırma.
- **R4.07 — 🔧 Geliştir · Komga / Kavita**: Aile profiline belirli izinli kitaplık ve yaş sınıfını açma; gerçek kütüphane yetkisi. *316 karşılığı: B08/BX22.* [Birincil kaynak](https://github.com/gotson/komga)  
  - Ana kapsam: B08, BX22; İnceleme açık — henüz kod yok demek değil.
- **R4.08 — 🔧 Geliştir · BookLore**: ISBN, yayınevi, seri, yazar, dil ve açıklama birleşik kurallı katalog araması. *316 karşılığı: BX05/BX25.* [Birincil kaynak](https://github.com/booklore-app/booklore-docs/blob/master/docs/integration/opds.md)  
  - Ana kapsam: BX05, BX25; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual smart collection query intersects title, author, language, genre, format and owner-entered ISBN/publisher/series/description with existing facets and saved filter rules. Turkish folding and normalized ISBN query; no inferred/provider metadata. Device verification pending.
- **R4.09 — 🆕 Yeni · Librera**: Büyük arşiv tararken bulunan kitapları anında göster, metadata/kapak tamamlanmasını arka planda yap. *316 karşılığı: BX07.* [Birincil kaynak](https://github.com/foobnix/LibreraReader/blob/master/CHANGELOG.md)  
  - Ana kapsam: BX07; İnceleme açık — henüz kod yok demek değil.
- **R4.10 — 🆕 Yeni · Readium**: EPUB 2/3 biçimini, CSS, görsel, başlık ve liste düzenini koruyan gerçek okuyucu. Mevcut HayBook sade metne dönüştürür; somut kod farkı. *316 karşılığı: B04/BX09.* [Birincil kaynak](https://github.com/readium/kotlin-toolkit)  
  - Ana kapsam: B04, BX09; İnceleme açık — henüz kod yok demek değil.
- **R4.11 — 🔧 Geliştir · Foliate / Readium**: EPUB CFI/Locator ile font ve ekran değişse de tam paragraf konumuna dönüş. *316 karşılığı: B03.* [Birincil kaynak](https://github.com/readium/kotlin-toolkit/blob/develop/docs/guides/navigator/navigator.md)  
  - Ana kapsam: B03; İnceleme açık — henüz kod yok demek değil.
- **R4.12 — 🆕 Yeni · Readest**: İki ayrı kitabı eşzamanlı bölünmüş ekranda göster; çift sayfa aynı kitap özelliğinden farklı. *316 karşılığı: BX09.* [Birincil kaynak](https://github.com/readest/readest/blob/main/README.md)  
  - Ana kapsam: BX09; İnceleme açık — henüz kod yok demek değil.
- **R4.13 — 🆕 Yeni · KOReader**: Kitap haritası, bölümler, thumbnail ve okunan/okunmayan sayfa görünümü. *316 karşılığı: BX12/BX14.* [Birincil kaynak](https://koreader.rocks/user_guide/)  
  - Ana kapsam: BX12, BX14; İnceleme açık — henüz kod yok demek değil.
- **R4.14 — 🆕 Yeni · Librera / LxReader (GitLab)**: DRM'siz MOBI/AZW/DjVu/RTF/DOC uyumluluk araştırması; format desteklenmiyorsa güvenli dönüştürme. *316 karşılığı: B07.* [Birincil kaynak](https://gitlab.com/coolreader-ng/lxreader/tree/0.7.6)  
  - Ana kapsam: B07; İnceleme açık — henüz kod yok demek değil.
- **R4.15 — 🆕 Yeni · KOReader/Kavita**: CBZ çizgi roman karelerine yakınlaşma, RTL manga, dikey Webtoon ve çift geniş sayfa. *316 karşılığı: BX09.* [Birincil kaynak](https://koreader.rocks/user_guide/)  
  - Ana kapsam: BX09; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual CBZ manga RTL physical spread order and full-screen D-pad horizontal direction, logical page/marks and explicit next/previous preserved. Per-book/profile 100/150/200% 3x3 viewport from bounded rendered bitmap; guest transient, original file untouched. Webtoon/pinch/panel detection still open; device tests pending.
- **R4.16 — 🆕 Yeni · Readium/Foliate**: Sayfadan ayrılmadan açılır dipnot, görsel tam ekran büyütme. *316 karşılığı: BX10.* [Birincil kaynak](https://github.com/johnfactotum/foliate/releases)  
  - Ana kapsam: BX10; İnceleme açık — henüz kod yok demek değil.
- **R4.17 — 🔧 Geliştir · Kavita**: Kitap/seri bazında otomatik okuma profili; manga çift sayfa, roman tek sayfa, ders geniş kenar. *316 karşılığı: B04/BX09.* [Birincil kaynak](https://github.com/Kareadita/Kavita/releases)  
  - Ana kapsam: B04, BX09; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: HayBookReadingProfiles has six styles and per-book snapshot saved/read/restored by actual reader; automatic format/series rules and page geometry validation pending.
- **R4.18 — 🔧 Geliştir · KOReader**: Gerçek renkli metin aralığı işaretleme, altını çizme, not kategorisi ve filtre. *316 karşılığı: BX10/BX12.* [Birincil kaynak](https://koreader.rocks/user_guide/)  
  - Ana kapsam: BX10, BX12; İnceleme açık — henüz kod yok demek değil.
- **R4.19 — 🆕 Yeni · Foliate**: Kişisel not ve seçili alıntıları gerçek kitap konumuyla Markdown/JSON dışa aktar. *316 karşılığı: BX12.* [Birincil kaynak](https://github.com/johnfactotum/foliate/blob/gtk4/docs/faq.md)  
  - Ana kapsam: BX12; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: HayBookAnnotationExport supports Markdown/JSON snapshot with page/character location and actual export route. Selection of arbitrary quote ranges not verified.
- **R4.20 — 🔧 Geliştir · Readium**: Erişilebilirlik metadata: alt metin, ekran okuyucu desteği, okuma sırası. *316 karşılığı: B04.* [Birincil kaynak](https://github.com/readium/kotlin-toolkit/blob/develop/README.md)  
  - Ana kapsam: B04; İnceleme açık — henüz kod yok demek değil.
- **R4.21 — 🔧 Geliştir · KOReader**: Kullanıcı lisanslı StarDict sözlüğünde çevrimdışı kelime anlamı ve sözlük sırası. *316 karşılığı: B05.* [Birincil kaynak](https://github.com/koreader/koreader)  
  - Ana kapsam: B05; İnceleme açık — henüz kod yok demek değil.
- **R4.22 — 🆕 Yeni · Readium**: Metin dil etiketi değişince TTS sesi/dili otomatik değişir; kurulu motor yoksa açık fallback. *316 karşılığı: B02/BX16.* [Birincil kaynak](https://github.com/readium/kotlin-toolkit/blob/develop/docs/guides/tts.md)  
  - Ana kapsam: B02, BX16; İnceleme açık — henüz kod yok demek değil.
- **R4.23 — 🆕 Yeni · Audiobookshelf**: M4B sesli kitap gerçek bölüm bilgisi, bölüm düzenleyici ve gezinti. *316 karşılığı: BX16.* [Birincil kaynak](https://github.com/audiobookshelf/audiobookshelf)  
  - Ana kapsam: BX16; İnceleme açık — henüz kod yok demek değil.
- **R4.24 — 🆕 Yeni · Audiobookshelf**: Yetkili kişisel kitap sunucusundan çevrimdışı sesli kitap indirme kuyruğu ve depolama sınırı. *316 karşılığı: B03/BX16.* [Birincil kaynak](https://github.com/audiobookshelf/audiobookshelf-docs/blob/master/docs/documentation/0.introduction.md)  
  - Ana kapsam: B03, BX16; İnceleme açık — henüz kod yok demek değil.
- **R4.25 — 🔧 Geliştir · Librera**: TTS MediaSession: kulaklık/TV medya tuşu ve sistem ses kontrollerinden duraklat/ilerle. *316 karşılığı: B02/BX16/SA03.* [Birincil kaynak](https://github.com/foobnix/librera.app)  
  - Ana kapsam: B02, BX16, SA03; İnceleme açık — henüz kod yok demek değil.
- **R4.26 — 🔧 Geliştir · Anki**: FSRS: tahmini unutma olasılığı ve istenen hatırlama oranıyla adaptif tekrar. *316 karşılığı: BX21.* [Birincil kaynak](https://docs.ankiweb.net/manual/deck-options)  
  - Ana kapsam: BX21; İnceleme açık — henüz kod yok demek değil.
- **R4.27 — 🆕 Yeni · Anki**: Cloze boşluk doldurma ve görsel bölge gizleme; ör. izinli trafik levhası çalışması. *316 karşılığı: BX21.* [Birincil kaynak](https://docs.ankiweb.net/manual/editing)  
  - Ana kapsam: BX21; İnceleme açık — henüz kod yok demek değil.
- **R4.28 — 🆕 Yeni · AnkiDroid**: İzinli kişisel CSV ve uygun .apkg paketinde ses/resim dahil içe-dışa aktarma. *316 karşılığı: BX20/BX21.* [Birincil kaynak](https://docs.ankiweb.net/importing/intro.html)  
  - Ana kapsam: BX20, BX21; İnceleme açık — henüz kod yok demek değil.
- **R4.29 — 🔧 Geliştir · Anki**: Sadece bugün yanlış, belirli konu veya çok unutulan kartlardan filtreli tekrar oturumu. *316 karşılığı: B06/BX19/BX21.* [Birincil kaynak](https://docs.ankiweb.net/manual/filtered-decks)  
  - Ana kapsam: B06, BX19, BX21; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Real exam last missed question review intersects current group and topic, 10/20/all up to 5000, plus retry just finished session missed items; original legacy MAIN history, independent CHILD history, GUEST only current session. Owner-only imported/custom question bank; no claim of dated or FSRS review. JVM and device verification pending.
- **R4.30 — 🔧 Geliştir · Moodle**: Öğrenme modunda anında geri bildirim/tekrar; gerçek denemede sonuç sonda ve isterse cevap güven derecesi. *316 karşılığı: BX18–BX20.* [Birincil kaynak](https://docs.moodle.org/501/en/question/behaviour)  
  - Ana kapsam: BX18, BX19, BX20; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Optional per-session three-level self-rated answer confidence, before revealing practice response or during timed exam, unselected/blank excluded, summary after finish only, score unchanged. Android/device verification pending.

### Uygulamalar / ayarlar / sistem

- **R5.01 — 🔧 Geliştir · Obtainium**: Kaynak URL bazında uygulama güncelleme merkezi; GitHub/GitLab/F-Droid gibi izinli kaynaklardan sürüm takibi. HayalOS kendi APK'sı için gelişmiş updater'a sahip; üçüncü taraf seçime dayalı takip ayrı. *316 karşılığı: A05/S07/W02.* [Birincil kaynak](https://github.com/ImranR98/Obtainium)  
  - Ana kapsam: A05, S07, W02; İnceleme açık — henüz kod yok demek değil.
- **R5.02 — 🆕 Yeni · Obtainium**: Sürüm filtreleri: stabil/beta, ABI, minimum sürüm yaşı, atlanan sürüm ve bilinen imzalayan sertifika. Kullanıcı her uygulama için kural koyar. *316 karşılığı: A05/W02.* [Birincil kaynak](https://github.com/ImranR98/Obtainium/blob/main/docs/DEVELOPER_GUIDE.md)  
  - Ana kapsam: A05, W02; İnceleme açık — henüz kod yok demek değil.
- **R5.03 — 🆕 Yeni · Obtainium**: Sadece takip: otomatik APK kurmadan yeni sürüm bildirim; kaynak erişilemezse son doğrulanmış görünüm ve manuel kontrol. *316 karşılığı: A05.* [Birincil kaynak](https://github.com/ImranR98/Obtainium)  
  - Ana kapsam: A05; İnceleme açık — henüz kod yok demek değil.
- **R5.04 — 🔧 Geliştir · Aurora Store (GitLab)**: Uygulama detayında açıklama, ekran görüntüsü, sürüm ve kullanıcı incelemesi. HayalOS yerel APK bilgisi var; resmi mağazaya bağlantı ve izinli metadata ile katalog zenginleştir, tersine mühendislik API'si kopyalama. *316 karşılığı: AP04/A05.* [Birincil kaynak](https://gitlab.com/AuroraOSS/AuroraStore)  
  - Ana kapsam: A05, AP04; İnceleme açık — henüz kod yok demek değil.
- **R5.05 — 🔧 Geliştir · AppManager**: Uygulamanın manifest, imzalayan sertifika, bileşen ve izin durumunu gösterebilen uzman detay raporu; paket görünürlüğü ve OS sınırı. *316 karşılığı: AP04/AP14/SX13.* [Birincil kaynak](https://github.com/MuntashirAkon/AppManager)  
  - Ana kapsam: AP04, AP14, SX13; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: AP14 actual manifest-derived Android metadata/feature/SDK/component counts/current signing cert/permissions in expert report, no raw full manifest or special system access claims; physical/device and full inspection pending.
- **R5.06 — 🔧 Geliştir · AppManager**: Kurulu APK/split dosyalarını arşivle ve yalnız uyumlu imzalı paketi geri yükle. HayalOS apkFiles ve split ZIP export kodu zaten var; dosya seti doğrulaması ve geri yükleme deneyimi eksikliği ayrı sınanmalı. *316 karşılığı: A05/A04/S09.* [Birincil kaynak](https://github.com/MuntashirAkon/AppManager)  
  - Ana kapsam: A04, A05, S09; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: HayalAppTools.apkFiles and managed export route actual APK split ZIP; verified split restore signature and device compatibility pending.
- **R5.07 — 🆕 Yeni · F-Droid / Droid-ify**: Uygulama kataloğunda kaynak lisansı, takip/reklam/bağımlılık uyarıları, kullanıcı seçimiyle filtre. Etiketler yalnız resmi metadata veya kanıtla. *316 karşılığı: A05/AP14.* [Birincil kaynak](https://f-droid.org/en/docs/Anti-Features/)  
  - Ana kapsam: A05, AP14; İnceleme açık — henüz kod yok demek değil.
- **R5.08 — 🆕 Yeni · F-Droid client**: Kullanıcı tarafından eklenen imzası doğrulanabilen katalog, kaynak sağlık ve yenileme durumu. Bilinmeyen repo izin ve güven uyarısıyla; gizli otomatik yükleme yok. *316 karşılığı: A05.* [Birincil kaynak](https://github.com/Droid-ify/client)  
  - Ana kapsam: A05; İnceleme açık — henüz kod yok demek değil.
- **R5.09 — 🔧 Geliştir · Key Mapper**: Koşullu fiziksel tuş makrosu: tetikleyici, belirli uygulama, izinli eylem ve tekrar. HayalOS basış türü/tuş öğrenme mevcut; kural simülasyonu ve çakışma çözümü ek ayrıntı. *316 karşılığı: A08/SX08.* [Birincil kaynak](https://github.com/keymapperorg/KeyMapper)  
  - Ana kapsam: A08, SX08; İnceleme açık — henüz kod yok demek değil.
- **R5.10 — 🆕 Yeni · Tasker**: Kural editörü profil/koşul/eylem/değişken ve sahne; ör. hafta içi 20:00 sinema sahnesi, izinli radyo kısayolu. Genel komut çalıştırma değil sınırlı eylem. *316 karşılığı: A08/L01/LA01.* [Birincil kaynak](https://tasker.joaoapps.com/userguide/en/activity_main.html)  
  - Ana kapsam: A08, L01, LA01; İnceleme açık — henüz kod yok demek değil.
- **R5.11 — 🆕 Yeni · Home Assistant**: Makro tekrar tetiklenirse tek çalıştır, yeniden başlat, sıraya al, sınırlı paralel; TV kaynaklarını koru, işlem günlüğü ve iptal. *316 karşılığı: A08/SX22.* [Birincil kaynak](https://www.home-assistant.io/docs/automation/modes/)  
  - Ana kapsam: A08, SX22; İnceleme açık — henüz kod yok demek değil.
- **R5.12 — 🆕 Yeni · Home Assistant**: Her kuralın hangi koşulda geçtiği/başarısız olduğu trace, başlatmadan önce örnek olayla deneme; hassas eylemlere onay. *316 karşılığı: S05/SX03.* [Birincil kaynak](https://www.home-assistant.io/docs/automation/troubleshooting/)  
  - Ana kapsam: S05, SX03; İnceleme açık — henüz kod yok demek değil.
- **R5.13 — 🔧 Geliştir · Android Macrobenchmark**: Soğuk/ılık/sıcak açılış ve raf kaydırma için ayrı ölçüm, p50/p95 süre; cihaz sınıfı ve gerçek TV koşulu. Kaynak taramasında Macrobenchmark modülü görünmedi. *316 karşılığı: S04/SX24/S12.* [Birincil kaynak](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview)  
  - Ana kapsam: S04, S12, SX24; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual opt-in Activity entry to first content draw callback latency, owner-only local 30 samples/30 days, process first vs later Activity creation explicitly not OS cold/warm/hot or rendered/fully usable. p50/p95 >=5 actual samples, no backfill, clear independently. Physical device validation and macrobenchmark still open.
- **R5.14 — 🆕 Yeni · Android Baseline Profiles**: Ana ekran, ayarlar, Player ve bağlantı akışı profili; cihazda profile açık/kapalı farkını ölç. Otomatik hız artışı iddiası değil. *316 karşılığı: S04.* [Birincil kaynak](https://developer.android.com/topic/performance/baselineprofiles/measure-baselineprofile)  
  - Ana kapsam: S04; İnceleme açık — henüz kod yok demek değil.
- **R5.15 — 🔧 Geliştir · Android JankStats**: Takılan kareyi bölüm ve UI durumu ile ilişkilendir; gerçek frametime/scroll raporu, yerel ve örneklenmiş kayıt. *316 karşılığı: SX24/S06.* [Birincil kaynak](https://developer.android.com/topic/performance/jankstats)  
  - Ana kapsam: S06, SX24; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Actual Android FrameMetrics TOTAL_DURATION owner foreground bounded manual lab, first draw excluded, p50/p95 from real samples. No inferred jank cause, no JankStats contextual attribution or device verification.
- **R5.16 — 🔧 Geliştir · ACRA**: Kullanıcı seçtiği hata raporunu inceleyip gönderir, çökme bağlamı, sürüm ve olay kimliği; kendi izinsiz telemetry sistemi kurma. HayalOS redaksiyon ve crash raporu mevcut; teşhis paketini standartlaştır. *316 karşılığı: S06/S05.* [Birincil kaynak](https://github.com/ACRA/acra)  
  - Ana kapsam: S05, S06; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: HayalDiagnostics redacts sensitive crash/system export, reviewedReport path; standard richer correlation and actual share/device acceptance pending.
- **R5.17 — 🆕 Yeni · F-Droid reproducible builds**: Temiz etiketli kaynaktan aynı APK'nın yeniden üretilebilirliği ayrı hedef. HayalOS CI imza+digest+runtime ile yeterli başlangıç; yeniden üretilebilirlik testini ayrı çalıştır. *316 karşılığı: W02/S07.* [Birincil kaynak](https://f-droid.org/docs/Reproducible_Builds/)  
  - Ana kapsam: S07, W02; İnceleme açık — henüz kod yok demek değil.
- **R5.18 — 🆕 Yeni · GitHub artifact attestations**: APK'nın kaynak SHA ve build iş akışına doğrulanabilir köken belgesi, SBOM bağımlılık listesi. SHA256 ve APK imzasını tamamlar; onların yerine geçmez. *316 karşılığı: S07/W02.* [Birincil kaynak](https://docs.github.com/en/actions/how-tos/secure-your-work/use-artifact-attestations/use-artifact-attestations)  
  - Ana kapsam: S07, W02; İnceleme açık — henüz kod yok demek değil.
- **R5.19 — 🆕 Yeni · Android code transparency**: Uygulama paketi doğruluğunu bağımsız inceleme yöntemi; Android kurulum imza denetimini değiştirmez. Yalnız uygun AAB dağıtımı için değerlendirme. *316 karşılığı: W02/S07.* [Birincil kaynak](https://developer.android.com/guide/app-bundle/code-transparency/)  
  - Ana kapsam: S07, W02; İnceleme açık — henüz kod yok demek değil.
- **R5.20 — 🔧 Geliştir · Android TV kalite rehberi**: 16:9 afiş, tutarlı D-pad ve düşük RAM regresyonu için otomatik kalite kapısı/manuel cihaz matrisi. HayalOS görsel testleri mevcut; gerçek referans farkı ve üretici uyumu ayrı. *316 karşılığı: S12/LA10.* [Birincil kaynak](https://developer.android.com/training/tv/publishing/checklist)  
  - Ana kapsam: LA10, S12; Temeli mevcut — yalnız eksik kapsam geliştirilecek.
  - Kanıt: Existing player reference geometry tests, Launcher regression and source gates compiled; physical Mi Box/Fire TV/Android TV focus, RAM and exact screen comparison still required.

## 5. Kabul kuralı

Geliştirme sadece kaynakta uygulama, APK üretimi, gerçek cihaz/arayüz doğrulaması ve kayıtlı sonuca göre kapatılır. Bu dosya yeni APK veya bütün başlıkların bittiği iddiası değildir. Kod, tasarımlar ve mevcut veri korunur. Rakip araştırması ayrı tutulur.

## Güncelleme — Dizi devamı ve kumanda (P06/PX23/PX09)

Dizi sayacı, son bölüm/film yeniden oynatma, seri kimliği normalleştirme, bölüm sayfa sınırı ve içerik türüne uygun yeşil/rehber düğmesi kaynakta eklendi. Sayım değişmedi; P06 jenerik atlama için güvenilir segment metadata ve fiziksel cihaz kabulü bekliyor, PX23 özel kullanıcı gruplaması açık. Ayrıntı: P06-PX23-PX09-series-continuation.md. Önceki rapordaki sayıların hiçbirisi yeni APK kanıtı değildir.

## Güncelleme — Tema bazlı widget görünümü (TX17)

Saat biçimi/renk/boyut/konum, üst menü ve analog saat ile hava efektleri artık tema kimliğine göre gerçek kayıt ve canlı çizim kullanır. Önceden global kalan ayarlar diğer temaları etkilemez; eski değerler korunur, referans temaların hava efekti ancak kullanıcı açıkça seçerse görünür. Ayrı tema sıfırlama, izin ve hareket azaltma korunur. Ayrıntı: TX17-widget-theme-look.md. Namaz tasarım kapsamı ve fiziksel cihaz kabulü açık.

**08:04 TRT birleşik doğrulama:** 866ce7e kaynak revizyonunda Android debug ve enstrümantasyon Kotlin derlemesi, varlık birleştirmesi ve 153 test sınıfında 519 JVM testi başarılı (sıfır hata/başarısız/atlanan). 280 Python kaynak/senaryo ve 46 regresyon kontrolü geçti. Gerçek emülatör, TV/telefon, imzalı APK yok.

## Güncelleme — HayBook sürüm bağlantıları ve katalog bilgileri (R4.05/R4.06)

PDF/EPUB/sesli kitap gibi biçimlerin gerçek yerel kayıtları, kitap ayrıntısından açık seçim ve onay ile bağlanabilir. Dosya, okuma konumu, not ve işaretler ayrıdır; kaybolan dosya bağlantısı korunur, tüm ilişkiyi kaldırma dosyayı silmez. Grup sınırı 64, sürüm sınırı 8, en az iki farklı biçim. Kitap/yazar düzenleme gerçek katalogda yerinde değişiklik ve kayıt doğrulaması; yeni yerel dosyalarda yalnız kaynak dosya adı, açık bir dosya adı şablonu varsa tahmini öneri, yıl doğrulanmamış bilgi. R4.05 kısmi (yıl kaydı/genel metadata birleştirmesi açık), R4.06 kodlandı, gerçek cihaz kabulü açık. 285 kaynak/senaryo ve 46 regresyon kontrolü geçti. **08:34 TRT:** a0ca852 kaynak revizyonunda 155 test sınıfında 526 JVM testi sıfır hata/başarısız/atlanan; AndroidTest Kotlin derlemesi ve varlık birleştirmesi geçti (9 dk 4 sn). Gerçek emülatör, TV/telefon ve imzalı APK henüz yok. 137 rakip referansı: 101 inceleme, 29 kısmi, 2 kodlanmış/kabul bekleyen, 5 mükerrer; ana 316 sayımı değişmedi.


## Güncelleme — HayCast/PWA v91 gerçek kumanda ve profil (R3.06/R3.12/R3.14, C02/PW07/PW10/CX04/CX03/CX13)

- Türkçe “Kumanda profili”: gerçek 19+6 ayarlanabilir görünüm/dokunmatik değerleri ve en fazla 12 izinli özel tuş, yerel JSON dışa aktarma, en fazla 16 KiB katı içe aktarma şeması, değişiklik önizlemesi ve ayrı onay. TV adresi, hesap, token, PIN, cihaz izinleri, eşleşme, otomatik bağlantı/güncelleme veya cihaz tuş seti taşınmaz. Önceki ayar saklama ve geri alma en iyi çaba ile, sonucu doğrulanmadan başarı yok.
- Touchpad: mesafe 60–160%, uzun hareket ivmesi 0–50%, dikey ters yön, süre 100–700 ms, dokunma toleransı 15–45‰, iki parmak bağlam tıklaması aç/kapa. Gerçek swipe koordinatında etkili; varsayılan eski davranışı korur; geçersiz ve kenarda sıfır hareket gönderilmez. İki parmak kaydırma ve OS fare hareketi ayrı açık.
- Pano: yalnız izinli etkin TV ve açık klavye, açık kullanıcı tıklaması, 512 karakter sınırı ve ayrı gönder, eski oturum/gecikmiş okuma ve değişen metin engeli; değişmemiş pano taslağı oturumda temizlenir. Çift metin iletimi ve eski TV yanıtları engellenir. Otomatik pano/şifre/OTP paylaşımı yok; manuel gönderim öncesi hassas içerik uyarısı.
- Sayfa sahipli gerçek dosya aktarımı sırasında dinamik ayrılma uyarısı; tamamlanma veya hatada kaldırılır. Tarayıcıya bağlı sistem uyarısı, alıcı ayrı kabul/reddetme ve gerçek cihaz testi açık.
- Android gömülü, bağımsız PWA ve Cloudflare kaynak kopyaları birebir eşit, sürüm/cache v91. Cloudflare canlı dağıtım yapılmadı.
- 94 Node testi, 285 Python kaynak/senaryo testi, 46 Launcher regresyon kontrolü, PWA bağlantı/komut sözleşmesi ve JS sözdizimi başarılı. Resmî Debian Chromium 156 headless ile iki gerçek tarayıcı senaryosu başarılı (yerel mock TV, gerçek Android TV/telefon veya canlı sunucu değil): profil dışa aktar/önizle/kaydet/geçersiz-eski ayarı engelle; gerçek kaydırma isteği/iki parmak tıklama kapatma, kontrollü pano gönderimi ve aktif aktarım sentetik beforeunload olayı.
- Geniş eski Chromium senaryosunda önceden değişmiş “Player ses ayarı” metninin eski beklentisi güncellendi. Sonraki WebRTC video oynatma zaman aşımı, aynı Chromium'da değişmemiş a53f4f5 PWA kaynağına karşı da aynı satırda tekrarlandı. Canlı çift yönlü ekran paylaşımı doğrulanmadı; bu yeni grubun hedefli testlerinde regresyon yok, eski tam WebRTC testi açık.


## Güncelleme — HayPlayer EDL sahne işareti (R2.16)

Film veya bölüm oynatıcı sahne işaretleri penceresine kullanıcı tarafından seçilen EDL metninden zaman tabanlı işaret içe aktarma. Yalnız sahne eylemi 2, saniye veya saat/dakika zamanları; üç sütunda bitiş zamanı. En fazla 64 KiB, 1024 satır, boş/yorum sayılmaz; bilinmeyen, çerçeve numaralı ve geçersiz satırlar ayrı, diğer eylemler yok sayılır. Kullanıcı mevcut ve yeni işaretleri önizler, açıkça onaylar; oynatma hazırlığı, süre, sahip profil, mevcut özel işaret listesi ve 24/256 kota tekrar doğrulanır. Notlar ve diğer filmler korunur, otomatik kesme, sessize alma, arşiv veya reklam atlama yapılmaz. [EDL biçimi](https://kodi.wiki/view/Edit_decision_list). 287 Python kaynak/senaryo, 46 regresyon, 94 JS testi ve iki hedefli Chromium mock senaryosu başarılı. Birleşik native debug/AndroidTest Kotlin derlemesi ve asset merge 5132bb4 kaynak revizyonunda başarıyla tamamlandı (8 dk 23 sn); 156 test sınıfı, 529 JVM testi, sıfır hata/başarısız/atlanan, bunların 3 tanesi yeni EDL testi. Çerçeve tabanlı EDL, gerçek SAF/TV cihaz testi ve tam WebRTC kabulü açık.


## 28 Aralık 09:30 TRT — Çalışma bloğunun nihai birleştirilmiş doğrulaması

**Biten kaynak grupları:** Player dizi devamı (gerçek bölüm bitişi; 5/10/15/20 saniye, iptal, hemen oynat; kaynak/seri/izin kontrolü), film/dizi tekrar oynatma ve yeşil kumanda tuşu; tema başına saat/hava görünümü ve bildirim kart ölçüsü; HayBook sürüm ilişkileri, yerel kitap/yazar düzeltme ve yeni yerel dosya adı önerisi; HayCast PWA v91 kişisel profil, dokunmatik hassasiyet, pano ve aktarım koruması; HayPlayer yerel EDL sahne işareti.

**Gerçek doğrulama:** 5132bb4 Android debug kaynak revizyonunda 156 sınıfta **529 JVM testi başarılı**, AndroidTest Kotlin derlemesi ve asset merge başarılı. 287 Python kaynak/senaryo, 46 Launcher regresyon, 94 JavaScript testi; iki gerçek Chromium yerel mock-TV senaryosu başarıyla tekrarlandı. Python içindeki simüle edilmiş APK/emülatör çıktıları gerçek cihaz testleri değildir. Üretim imzalı APK, fiziksel TV/telefon ve canlı sunucu/yayın kabulü yapılmadı. Geniş WebRTC mock video testi eski a53f4f5 ve yeni PWA üzerinde aynı zaman aşımına uğradı; bu kapsam açık.

**Ana 316 başlık:** 54 mevcut/doğrulama, 48 kodlanmış/kabul bekliyor, 185 kısmi, 29 denetim. 102 başlıkta kod bulundu veya yazıldı, tümü fiziksel kabul edilmiş değildir. **Rakip 137 referansı:** 96 denetim, 34 kısmi, 2 kodlanmış/kabul, 5 mükerrer. Bunlar ana 316 başlığa ek bağımsız iş sayısı değildir.

**Sonraki öncelik:** referans HTML ve 20 temanın gerçek TV/telefon ekran farkları; Player film/dizi ve tür bazlı paneller, veri kaynağı ve isteğe bağlı kayıt; HayCast iki gerçek cihazla WebRTC/izinli ekran paylaşımı ve geri bildirim; HayBook ve uygulama/ayar bütünlüğü. Sonra tek imzalı APK, mevcut imzayı koruyarak güncelleme zinciri ve gerçek cihaz kabulü; GitHub/GitLab yayını erişim/kota koşullarına bağlı. Tüm kapsam tamamlandı denmez.


## 28 Aralık — AI Studio Doğrulanmış Ek Güncelleme (`R4.05`, `DW05`, `PX26`, `CX07`, `PW16`)
- **`R4.05` (HayBook yayın yılı — kodlandı)**: `HayBookBibliographic`, `HayBookBibliographicPolicy.year`, `HayBookBibliographicStore` (eski 5 anahtar ve yeni 6 anahtar geriye uyumlu), `HayBookEpubBibliographic` (`dc:date` + `fillEmpty`), `HayBookBibliographicEditor` (alan + dosya adından onaylı öneri) ve `HayBookPage` ayrıntı görünümü güncellendi. `HayBookBibliographicPolicyTest` ve `HayBookEpubBibliographicTest` genişletildi.
- **`DW05` (Duvar kâğıdı kenar karartma — kodlandı)**: `WallpaperEdgeDimPolicy` (`0`, `25`, `45`, `65`) ve `WallpaperEdgeDimPolicyTest` eklendi; `WallpaperState`, `WallpaperLayer` (hafif `Brush.verticalGradient` scrim) ve `WallpaperCenterPage` güncellendi.
- **`PX26` (Yaş sınırı normalleştirme — kodlandı)**: `HayTvAgeRatingPolicy` (Türkçe `İ`/`ı` güvenli; eksik bilgiyi güvenli varsaymaz; `allowForChild` varsayılan olarak bilinmeyeni engeller) ve `HayTvAgeRatingPolicyTest` eklendi. `HayalMediaDetailMetadata` Cinemeta/TMDB (`release_dates`, `content_ratings`) bilgisini okur; `HayalMediaDetailDialog` rozet veya açık `Yaş bilgisi yok` etiketi gösterir.
- **`PX04` (doğrulandı — zaten mevcut)**: `HayTvPlayer.kt` içinde `categoryMemory` (`select`, `restore`, `clear`) zaten bağlı olduğu için yeniden yazılmadı.
- **`CX07` + `PW16` (HayCast PWA v92 — kodlandı)**: Olay bazlı titreşim desenleri (`triggerHaptic`) ve bağlantı tanısında gizlilik filtreli bellek içi uyarı geçmişi (en fazla 12 kayıt, adres/IP/token/kod maskeli) eklendi. `haycast-pwa/`, `app/src/main/assets/haycast/` ve `cloudflare/haycast-relay/src/index.ts` v92 olarak birebir eşitlendi.
- **Test sonucu**: `./gradlew :app:testDebugUnitTest --no-daemon` → **158 sınıf, 538 test başarılı (0 hata, 0 başarısız, 0 atlanan)**. `check_haycast_remote.py`, `node --check /tmp/haycast-inline.js`, `test_haybook_bibliographic.py`, `test_haybook_epub_bibliography.py`, `test_haybook_bibliographic_bulk.py` başarılı. `check_launcher_regressions.py` → 45/46 (`speechcomponent/build.gradle.kts` eksik).
- **Ortam kısıtları**: Git dal/PR, imzalı release APK, fiziksel TV/telefon/emülatör doğrulaması, canlı Cloudflare dağıtımı ve kalan 316/137 maddeler bu oturumda tamamlanmış değildir.


## 28 Aralık — Tüketici Bağlantıları Doğrulaması (`PX27`, `PX33`, `TX12`, `B01`, `BX05`, `CX02`/`W04`)
- `PX27`: `HayTvReminderReschedulePolicy` + `HayTvProgramReminders.rescheduleFromGuide` (`rescheduledAt`) + `HayTvPlayer.kt` + `HayTvGuideDialogs.kt` bağlı.
- `PX33`/`R2.23`: `HayTvSyncOffsetPolicy` + `HayTvSyncOffsetStore` hem `captionDialog` hem `playbackStatsDialog` içinde bağlı (canlı DSP uygulaması cihaz/işleyiciye bağlı olarak etiketlendi).
- `TX12`: `WallpaperPalettePolicy` `WallpaperCenterPage` salt okunur kontrastlı önizlemesine bağlı.
- `B01`/`BX05`: `HayBookReadingPaceStore` `HayBookPage.kt` ön plan sayfa süresine ve ayrıntı ETA'sına; `HayBookLeitnerStore` `HayBookExamPage.kt` `finish()` ve `Aralıklı tekrar (Leitner)` paneline bağlı.
- `CX02`/`W04` (HayCast **v93**): `buildDiagSummary()` ve kopyalama düğmesi; 3 PWA kopyası v93 olarak birebir eşitlendi (`check_haycast_remote.py`, `node --check` geçti).
- **Test**: `./gradlew :app:testDebugUnitTest --no-daemon` → **163 sınıf, 550 test başarılı (0 hata, 0 başarısız, 0 atlanan)**.
- **Takip dosyası**: `docs/roadmap/EXECUTION_PROGRESS_2026-12-28.md`. `.git`, `bcb2c75`/`9079050`, release keystore, `translationcomponent/`, `speechcomponent/`, `test_haycast_relay.mjs`, `test_haycast_sync_contract.mjs`, emülatör/ADB ve canlı Cloudflare/GitHub erişimi bu ortamda bulunmamaktadır.

## 2026-12-28 — Doğrulanan Ek Maddeler
Aşağıdaki maddeler gerçek tüketici bağlantıları ve birim testleriyle tamamlanıp `docs/roadmap/EXECUTION_PROGRESS_2026-12-28.md` içine kaydedildi (168 test sınıfı / 566 test başarılı, `compile_applet` başarılı):
- `SA04`, `SA05`: `HayalVoiceCommandPolicy.kt`, `HayalQuickPalette.kt`, `HayalVoiceCommandPolicyTest.kt`
- `NB07`: `NotificationReadSyncPolicy.kt`, `HayalNotificationListener.kt`, `NotificationReadSyncPolicyTest.kt`
- `TX16`: `NotificationUi.kt`
- `TX11`: `ThemeContrastAuditPolicy.kt`, `ThemeAppearancePresetPanel.kt`, `ThemeContrastAuditPolicyTest.kt`
- `NB08`: `NotificationCenterPolicy.kt`, `Pages.kt`, `NotificationCenterPolicyBurstTest.kt`
- `A04`: `StorageOverviewPolicy.kt`, `StorageOverview.kt`, `StorageOverviewPolicyTest.kt`

## 2026-12-28 — Doğrulanan Ek Maddeler (PX38, PX37)
- `PX38`: `HayTvConnectionPolicy.kt`, `HayTvPlayer.kt`, `HayTvSettingsDiagnosticsPanel.kt`, `HayTvConnectionPolicyTest.kt`
- `PX37`: `HayTvRecordingBudgetPolicy.kt`, `HayTvRecordingBudget.kt`, `HayTvRecordingBudgetPolicyTest.kt`
- Mevcut doğrulandı: `BX19`, `BX12`, `R1.24`/`S03`
- Test/derleme: **169 sınıf / 571 test başarılı**, `compile_applet` başarılı.
