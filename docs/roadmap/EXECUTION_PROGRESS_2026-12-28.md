# HayalOS Launcher — ID Bazlı Uygulama ve Doğrulama İlerleme Dosyası (2026-12-28)

Bu dosya `docs/roadmap/RECONCILED_BACKLOG_2026-12-28.md` içindeki 316 ana başlık ve 137 rakip referansı için gerçek, kanıta dayalı durumu tutar. Kanıtı olmayan hiçbir madde tamamlandı olarak işaretlenmez.

## Durum Anahtarı
- `KODLANDI + TEST EDİLDİ`: Kaynak kodu ve gerçek UI/tüketici bağlantısı yazıldı, JVM veya Python/Node testi geçti (fiziksel cihaz kabulü ayrıdır).
- `DOĞRULANDI (MEVCUT)`: Kod zaten mevcut ve bağlı olduğu için mükerrer yazılmadı.
- `DOĞRULAMA BEKLİYOR (CİHAZ)`: Gerçek Android TV / telefon / emülatör / ses / dokunmatik kabulü bekliyor.
- `BLOKELİ (HARİCİ)`: Bu ortamda Git deposu, release keystore, eksik alt modüller (`translationcomponent/`, `speechcomponent/`), canlı Cloudflare, OAuth istemci kimliği veya GitHub/GitLab yayın erişimi yok.

## Doğrulanmış Maddeler

| ID | Alan | Başlık | Durum | Kanıt |
| --- | --- | --- | --- | --- |
| `R4.05` | HayBook | Yayın yılı metaverisi (isteğe bağlı, geriye uyumlu) | `KODLANDI + TEST EDİLDİ` | `HayBookBibliographicPolicy.kt`, `HayBookBibliographicStore.kt` (5/6 anahtar), `HayBookEpubBibliographic.kt` (`dc:date`), `HayBookBibliographicEditor.kt`, `HayBookPage.kt`; `HayBookBibliographicPolicyTest`, `HayBookEpubBibliographicTest` geçti |
| `DW05` | Ana ekran / Duvar kâğıdı | Okunabilirlik kenar karartma (scrim) | `KODLANDI + TEST EDİLDİ` | `WallpaperEdgeDimPolicy.kt`, `Wallpaper.kt` (`WallpaperState.edgeDim`, `WallpaperLayer`, `WallpaperCenterPage`); `WallpaperEdgeDimPolicyTest` geçti |
| `TX12` | Ana ekran / Duvar kâğıdı | Akıllı duvar kâğıdı renk paleti çıkarıcı | `KODLANDI + TEST EDİLDİ` | `WallpaperPalettePolicy.kt`, `Wallpaper.kt` (`WallpaperCenterPage` salt okunur kontrastlı önizleme); `WallpaperPalettePolicyTest` geçti |
| `PX26` | HayPlayer / Medya | Yaş sınırı normalleştirme ve eksik bilgi politikası | `KODLANDI + TEST EDİLDİ` | `HayTvAgeRatingPolicy.kt` (Türkçe `İ`/`ı` uyumlu; eksikte güvenli varsaymaz), `HayalMediaDetailMetadata.kt` (Cinemeta + TMDB), `HayalMediaDetailDialog.kt`; `HayTvAgeRatingPolicyTest` geçti |
| `PX27` | HayPlayer | EPG değişince otomatik hatırlatıcı yeniden planlama | `KODLANDI + TEST EDİLDİ` | `HayTvReminderReschedulePolicy.kt`, `HayTvProgramReminders.rescheduleFromGuide()` (`rescheduledAt` kalıcı alan), `HayTvPlayer.kt:1390`, `HayTvGuideDialogs.kt` (`EPG saatine göre güncellendi`); `HayTvReminderReschedulePolicyTest` geçti |
| `PX33` / `R2.23` | HayPlayer | Kanal bazlı / genel altyazı & ses zamanlama kalibrasyonu | `KODLANDI + TEST EDİLDİ` | `HayTvSyncOffsetPolicy.kt`, `HayTvSyncOffsetStore`, `HayTvPlayer.kt` (`captionDialog` ayar + `playbackStatsDialog` durum gösterimi); `HayTvSyncOffsetPolicyTest` geçti (canlı DSP uygulaması cihaz/işleyiciye bağlı olarak dürüstçe etiketlendi) |
| `PX04` | HayPlayer | Kategori hafızası | `DOĞRULANDI (MEVCUT)` | `HayTvPlayer.kt` içinde `categoryMemory` (`select`, `restore`, `clear`) zaten aktif |
| `PX22` | HayPlayer | İzleme koleksiyonları yeniden adlandırma/sıralama | `DOĞRULANDI (MEVCUT)` | `HayTvWatchCollectionDialog.kt` içinde mevcut ve bağlı |
| `CX07` | HayCast / PWA | Olay bazlı titreşim geri bildirimi | `KODLANDI + TEST EDİLDİ` | `haycast-pwa/index.html` (`triggerHaptic`), `app/src/main/assets/haycast/`, `cloudflare/haycast-relay/src/index.ts`; `check_haycast_remote.py` geçti |
| `PW16` | HayCast / PWA | Gizlilik filtreli bağlantı/komut uyarı geçmişi | `KODLANDI + TEST EDİLDİ` | `remoteErrorLog`, `sanitizeDiagMessage`, `BAĞLANTI TANISI`; `check_haycast_remote.py` ve `node --check` geçti |
| `CX02` / `W04` | HayCast / PWA | Gizlilik filtreli tanılama özeti kopyalama (v93) | `KODLANDI + TEST EDİLDİ` | `buildDiagSummary()`, `copyDiagSummary`; 3 PWA kopyası **v93** olarak birebir eşitlendi, `check_haycast_remote.py` ve `node --check` geçti |
| `B01` / `BX05` | HayBook | Gerçek sayfa süresi ölçümü ve tahmini bitiş süresi (ETA) | `KODLANDI + TEST EDİLDİ` | `HayBookReadingPacePolicy.kt`, `HayBookReadingPaceStore.kt`, `HayBookPage.kt` (ön planda sesli olmayan kitaplarda sayfa çevirme süresi ölçümü + ayrıntı panelinde ETA); `HayBookReadingPacePolicyTest` geçti |
| `BX05` / Sınav | HayBook | 5 kutulu Leitner aralıklı tekrar planlayıcı | `KODLANDI + TEST EDİLDİ` | `HayBookLeitnerPolicy.kt`, `HayBookLeitnerStore.kt` (profil bazlı MAIN/CHILD, misafirde saklamaz), `HayBookExamPage.kt` (`finish()` kaydı + `Aralıklı tekrar (Leitner)` paneli); `HayBookLeitnerPolicyTest` geçti |
| `SA04` / `SA05` | Ses / Hızlı palet | Türkçe sesli ayar arama, kanal/kategori eşleştirme ve mikrofon girişi | `KODLANDI + TEST EDİLDİ` | `HayalVoiceCommandPolicy.kt` (Türkçe `İ`/`ı` ve fonetik kanal alias uyumlu; `ayarlarda ... ara` ayarı değiştirmeden ayarlar aramasını açar; sahip dışı kullanıcıyı korur), `HayalQuickPalette.kt` (`rememberHayVoice`, `48.dp` mikrofon düğmesi, gizlilik notu); `HayalVoiceCommandPolicyTest` geçti |
| `NB07` | Bildirimler | Gizlilik korumalı SHA-256 okundu durumu eşitleme sözleşmesi | `KODLANDI + TEST EDİLDİ` | `NotificationReadSyncPolicy.kt` (yalnız SHA-256 anahtar özeti/bool/zaman damgası, deterministik LWW birleştirme, katı çözümleyici), `HayalNotificationListener.kt` (`KEY_READ_SYNC_LOG`, `exportReadStateSyncSnapshot`, `mergeRemoteReadState`); `NotificationReadSyncPolicyTest` geçti (canlı telefon/TV taşıması cihaz kabulü bekler) |
| `TX16` | Bildirimler / Tema | Tema ve kategori uyumlu açılır bildirim stili (açık/koyu kontrast) | `KODLANDI + TEST EDİLDİ` | `NotificationUi.kt` (`NotificationCategoryPolicy.Group` bazlı kenarlık/etiket rengi; açık ve koyu temada yüksek kontrastlı uyarı tonları; `48.dp` dokunma alanı) |
| `TX11` | Tema / Kontrast | 20 tema için otomatik WCAG panel kontrast denetimi | `KODLANDI + TEST EDİLDİ` | `ThemeContrastAuditPolicy.kt` (mevcut `ThemeContrastPolicy` üzerinde 20 temanın ana metin/vurgu/ikincil kontrast kontrolü), `ThemeAppearancePresetPanel.kt` (etkin tema için canlı kontrast özeti); `ThemeContrastAuditPolicyTest` (20/20 tema >= 4.5:1) geçti |
| `NB08` | Bildirimler | Ardışık benzer bildirimleri sayaçlı grup olarak daraltma | `KODLANDI + TEST EDİLDİ` | `NotificationCenterPolicy.groupConsecutive()`, `Pages.kt` (`NotifPage` `Benzerleri grupla` anahtarı, `Grubu aç/kapat`, `Grubu okundu`); `NotificationCenterPolicyBurstTest` geçti |
| `A04` | Sistem / Depolama | Ölçülen depolama özeti, en büyük kategori ve güvenli önbellek kazanım tahmini | `KODLANDI + TEST EDİLDİ` | `StorageOverviewPolicy.kt` (taşma korumalı toplam, kısmi taramada sahte kazanım göstermez, yüzde payı), `StorageOverview.kt` (özet kartı + kategori yüzdesi); `StorageOverviewPolicyTest` geçti |
| `PX38` | HayPlayer | Kaynak türü başına bağlantı zaman aşımı, yeniden deneme aralığı ve vazgeçme eşiği | `KODLANDI + TEST EDİLDİ` | `HayTvConnectionPolicy.kt`, `HayTvConnectionPolicyStore`, `HayTvPlayer.kt` (gerçek HTTP connect/read timeout, `recoverPlayback()` deneme/bekleme, `playbackStats` kural özeti), `HayTvSettingsDiagnosticsPanel.kt` (profil bazlı ayar/sıfırlama); `HayTvConnectionPolicyTest` geçti |
| `PX37` | HayPlayer / Kayıt | Düşük alan ön uyarısı ve tahmini kayıt süresi (4/8 Mbps) | `KODLANDI + TEST EDİLDİ` | `HayTvRecordingBudgetPolicy.kt` (`safeRecordableBytes`, `isLowHeadroom`, `estimatedMinutes`), `HayTvRecordingBudget.kt` (`HayTvRecordingBudgetPanel` canlı gösterim ve ön uyarı); `HayTvRecordingBudgetPolicyTest` geçti |
| `BX19` | HayBook / Sınav | Sınav sonucu konu haritası | `DOĞRULANDI (MEVCUT)` | `HayBookExamPage.kt` içinde `HayExamTopicMap.summarize` ve sayfalı konu haritası zaten aktif |
| `BX12` | HayBook | Yer işaretleri görsel zaman çizelgesi | `DOĞRULANDI (MEVCUT)` | `HayBookBookmarkTimeline.kt`, `HayBookPage.kt` ve `HayBookAnnotationExport.kt` içinde zaten aktif |
| `R1.24` / `S03` | Sistem / Hazırlık | Varsayılan ana ekran, erişim ve cihaz hazırlık kontrolü | `DOĞRULANDI (MEVCUT)` | `HayalExperienceReadiness.kt` (`Perf.kt` içinde gösteriliyor) ve `HayalAppCompatibility.kt` zaten aktif |

## Test ve Derleme Özeti
- **JVM birim testleri**: `./gradlew :app:testDebugUnitTest --no-daemon` → **169 sınıf, 571 test başarılı (0 hata, 0 başarısız, 0 atlanan)**.
- **APK derlemesi (`compile_applet`)**: `Build succeeded - the applet is compiled`.
- **OkHttp ve Updater incelemesi**: `app/build.gradle.kts` içinde `com.squareup.okhttp3:okhttp:4.12.0` ve `project(":updater")` mevcut. `updater/` altında mükerrer `Updater` sınıfı yok; tek sınıf `updater/src/main/java/dev/veneranative/updater/Updater.kt` (FileProvider `${applicationId}.updater`).
- **HayCast / PWA sözleşme**: `scripts/check_haycast_remote.py` (63 kontrol, **v93**, 3 kopya eşitliği) + `node --check /tmp/haycast-inline.js` + `node --check haycast-pwa/sw.js` geçti. Not: `.github/workflows/haycast-pwa.yml` içindeki `scripts/test_haycast_relay.mjs` ve `scripts/test_haycast_sync_contract.mjs` bu çalışma dizininde mevcut değil.
- **Python testleri**: `python3 -m unittest discover -s scripts -p 'test_*.py'` → **80/82 başarılı** (`PIL` eksikliği ve `test_audit_ready_catalog` dış kaynak hatası). `check_launcher_regressions.py` → **45/46** (`speechcomponent/build.gradle.kts` bu dizinde yok).

## Blokeli / Harici ve Cihaz Gerektiren Maddeler
- **`BLOKELİ (HARİCİ)` — Git `bcb2c75` / `9079050` karşılaştırması, dal/PR/push**: Bu konteynerde `.git` deposu yok (`fatal: not a git repository`).
- **`BLOKELİ (HARİCİ)` — Eksik alt modüller**: `translationcomponent/` ve `speechcomponent/` bu içe aktarılan dizinde yok; `ocrcomponent/` ve `pdfcomponent/` diskte mevcut fakat hızlı `:app` derlemesi için `settings.gradle.kts` dışındadır (`include(":app", ":updater")`).
- **`BLOKELİ (HARİCİ)` — İmzalı release APK / CI iş akışları / canlı yayın**: Release keystore, GitHub Actions, Cloudflare canlı dağıtımı ve gerçek Google Drive OAuth istemci kimliği bu ortamda mevcut değildir; imzalı release APK üretilemez ve yayımlanmaz.
- **`DOĞRULAMA BEKLİYOR (CİHAZ)`**: Fiziksel Android TV/telefon/emülatör kabulü, D-pad/uzun basış, 20 tema HTML görsel fark raporu, canlı yayın/kayıt/zaman kaydırma, WebRTC çift yönlü ekran paylaşımı ve `:app:compileDebugAndroidTestKotlin` / `lintDebug` (bu konteynerde 15 dk RPC sınırına takıldığı için ayrı CI koşusu önerilir).
