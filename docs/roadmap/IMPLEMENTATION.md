# HayalOS next generation — implementation and verification ledger

Baseline: the released, signed ci.248 / main 10ee53dde2efc2f6bf33307d71adbf1a0e117486.
The owner has approved implementing the original 316 candidates and the 137 competitor comparison findings.
The reference inventory contains 453 source IDs; these are not independent new features. Original text is retained,
including external primary-source references. The six phase files are an inventory, not a claim of completion.

## Approach
Incremental, tested changes against the actual code; no launcher rewrite, no regression of the 20 Turkish themes.
Keep users' settings, library/source data, keys and existing feature IDs. Preserve the approved HTML geometry.
Prioritize Android TV/D-pad, Android 8+ and low-memory Mi Box, then phone and PWA. User-visible text is Turkish.
No games, HayFeed/HayUniverse/HayLife, VPN/DNS, arbitrary executable plugins, unlicensed media, or fake OS permissions.
Source/media/notification credentials remain private, and outside dependencies require compatibility and licence review.

## Phases and acceptance
A: HayPlayer: actual playback/control, source/EPG health and data, recording and metadata; real local fixture and
supported backend checks. B: home/theme/wallpaper/card studio: actual independent layouts, D-pad and mobile
tests, image-reference comparisons, migrations. C: HayCast/PWA/notifications/voice: authenticated scoped pairing,
explicit consent, reconnect and browser integration; physical OS variants marked unverified. D: HayBook: reader
format fidelity, accessibility, library UX and legitimate education sources. E: apps/system/settings: capability
gates, accurate setting state, safe backup, performance measurement, safe updates. F: documentation/web:
verified real screenshots and actual signed release links. Cross-phase findings are reconciled to the actual
owner (e.g. notification feedback with Cast) so no duplicate feature is introduced.

Every reference must have an implementation record: audit_required -> existing_needs_verification / linked
duplicate / planned / implemented_pending_tests -> verified / blocked (specific external requirement).
A verified item must name code, test evidence and exact revision. Existing functions must be checked before adding.
A blocker must cite what is missing, not substitute a fake UI or hidden no-op. Phase PRs stay separate from stable
main until required build, unit, Android instrumentation, PWA and signed APK runtime checks pass. Review release
digest and publish only after gates. Record actual new improvements rather than marking entire phases complete.

## A1: Source health history (P13, partial)
- Current source health dialog has real manually-triggered TCP probe but its result is only retained in Compose
  state and lost upon dismissal/restart. Catalog counts and permissions already exist; keep them.
- Add pure policy for bounded, expiring per-source history. Store only source identity digest, timestamp, result
  and measured TCP latency; never source URL, credentials or stream payload. At most 12 checks per source, 30 days.
  Globally bounded to 128 source histories, clearable by owner. Guest/child profiles use session state only.
- Integrate into HayTvSourceCenter actual report and health list; show last check, counts and chronological
  history. Clear via explicit button with clear scope; no automatic external probes; inaccessible candidate remains
  unprobed. Changed source address must not inherit old result. Existing network check semantics unchanged.
- Test bounded history, expiry, corrupt values, source identity separation, profile gating and visible report.
  Full APK and Android tests in CI. P13 first frame / playback health metrics still separate, not marked complete.

### Kaynak yönetiminde profil sınırı (27 Aralık)
Ana profil kaynak merkezi, ekleme/düzenleme/silme, izin onayı, şifreli kaynak yedeği ve portal rapor erişimine sahip. Diğer profiller mevcut onaylı kaynakları sade seçim listesinde açabilir; gizli form ve yedek gösterilmez. Profil değişiminde hassas form alanları ve silme taslağı temizlenir; mutasyon, izin onayı ve gecikmiş dosya seçimi güncel profil üzerinden yeniden denetlenir. Bu kaynak sınırı mevcut oynatma/ebeveyn içerik filtrelerinin yerini almaz ve cihazda tüm profil izolasyonunun kanıtı değildir. 2 yeni kaynak denetimi red-green, Player ve Launcher kaynak denetimleri geçti; native derleme/cihaz testi bekler.

### HayCast PWA v85 — aktarım oturumunun yaşam döngüsü
Dosya liste yanıtı, tıklama işlemi, aktarım isteği ve indirme parçası yalnız aynı güncel medya oturumu/TV/bağlantı nesli ve izinle çalışır. Bağlantı kaybı, oturumu unutma, medya izni kaldırma, sayfa gizleme/çıkış eski aktarımı geçersiz kılar; listeyi kapatma/yeni pencere eski DOM ve isteği temizler. Geç kalmış dosya listesi veya başlat yanıtı yeni TV'nin listesine/kimliğine yazılmaz; eski sile/iptal eylemi başka TV'ye gönderilmez. Aynı aktif yetkili bağlantı içindeki kontrollü parça yeniden denemeleri korunur. Oturum kesildikten sonra TV'de kalmış yarım aktarım yalnız yenilenmiş yetkili liste üzerinden yönetilir; önceden teslim edilmiş işlem geri alınamaz. Tarayıcının kendi büyük dosya indirme yöneticisi devraldıysa tarayıcıdan iptal gerekir. 5 Node medya yaşam döngüsü testi (ilk 3 red-green) ve mevcut 22 HayCast diğer testleri, 63 statik kontrol ve 46 Launcher denetimi başarılı. Web/APK gömülü/röle kaynakları v85 birebir; canlı röle veya cihaz testi yok.
