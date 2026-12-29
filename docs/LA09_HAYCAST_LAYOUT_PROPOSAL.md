# LA09 — HayCast yerel ana ekran yerleşim önerisi

Bu paket, telefonun yazma yetkisine sahip olmadan yalnızca veri temelli **öneri** göndermesi için kaynak sağlar. TV sahibi önerinin farklarını inceler; fiziksel TV onayı olmadan hiçbir tercih yazılmaz. Üretim taşıyıcısı ve gerçek atomik bölüm yerleşimi bağlanmadan özellik kullanılabilir sayılmaz.

## İzin ve yaşam döngüsü

- Yeni ayrı izin: `layout_proposal`. Varsayılan, misafir, sıradan kumanda ve mevcut eşleşmelerde kapalı; TV sahibinin ayrı açık onayıyla verilir. İlk sürüm sadece **yerel LAN eşleşmesi**; relay/uzaktan yayın yolu kapalı. Gönderim yalnız aynı-origin POST ve mevcut doğrulanmış eşleşme çerezi ile iletilir, URL'ye çerez/token/kimlik yazılmaz.
- Bir `HayCastLayoutGrant()` nesnesi yalnız güvenilir TV taşıyıcısında, doğrulanmış aynı onaylı `BrowserDeviceSession` nesnesinin bu izin dönemi için yaratılır. Nesne telefonun veri alanı değildir; sunucu belleğinden çıkmaz. İzin değişince, bağlantı iptalinde, oturum değişiminde, profilden çıkışta, sunucu duruşunda queue.revoke / clear zorunlu. Yeniden eşleşme eski grant nesnesini kullanmaz. Her istek için mevcut exact session nesnesi + aktif yetki tekrar kontrol edilir; guest/relay reddedilir.
- `HayCastLayoutProposalQueue` taşıyıcının kendi oturum kilidi altında çağrılır. Kilit sırası her zaman oturum kilidi → queue; `authorized` callback aynı kilitte salt okuma yapar. TV onayında oturum kilidi CAS işlemi bitene kadar tutulur; aksi takdirde iptal/uygulama yarışı olabilir. UI callbacks güvensiz HTTP yoldan çağrılmaz. Queue kendisi kimlik doğrulama altyapısı değildir.
- Bir oturumda tek bekleyen öneri, en fazla sekiz kayıt, 5 saniye gönderim aralığı, monotonik süreyle 3 dakika geçerlilik. Önerilerin içeriği ve kimliği kayıt dosyasına, ağ günlüğüne, telemetriye veya yedeğe yazılmaz; cihaz adı, kullanıcı bilgisi, URL, medya içeriği, anahtar veya çalıştırılabilir kod yok.

## Taşıyıcı sözleşmesi (bağlantı için; mevcut ağ yolları burada değiştirilmedi)

- TV'deki aktif temanın açık ID'si, `UnifiedHomeSections.defaultShelfOrder.toSet()`, policy'nin sabit anahtarları ve seçili ölçek sınırları; PWA formu sadece bu tanınmış değerleri gösterir. Gerçek tema düzeninin görüntüsünü/kişisel medya bilgilerini istemez.
- POST /layout/propose: Content-Length zorunlu 1..2048; okumadan önce sınır. İçerik `text/plain; charset=us-ascii` veya mevcut güvenli JSON zarfında yalnız aynı byte dizisinin eşdeğeri; JSON katmanı da sınırlandırılmalı. Örnek:
```
HAYALOS_LAYOUT_PROPOSAL_V1
THEME=midnight
SIZE.poster=120
VISIBLE.movies=0
```
- ORDER yalnız gerçek `defaultShelfOrder` üyelerinin eksiksiz permütasyonu. Boyut %80–120 (10 adım). Üst menüyü, dock'u, içerik izin uyarısını, erişim kontrolünü, profilleri ve global devam et görünürlüğünü gizleme yok. Bilinmeyen alanlar, tekrarlar, boş veya aşırı büyük payload, başka tema ve URL/kod reddedilir.
- POST sonucu yalnız güvenli durum ve rastgele UUID öneri kimliği; GET /layout/status yalnız exact aynı grant, onaylı scope ve kimlik ile durum döndürür. Öneri başka telefona, yeniden eşleşmiş oturuma veya anonim kullanıcıya ait veri olarak dönmez. TV onay düğmesi için HTTP/RPC erişimi **olmaz**. Reddetme yalnız TV panelinde.
- Queue yapılandırması: `HayCastLayoutProposalQueue({SystemClock.elapsedRealtime()},{UUID.randomUUID().toString()},Themes.map{it.id}.toSet(),UnifiedHomeSections.defaultShelfOrder.toSet())`. Snapshot mevcut tema + policy'nin görünürlük ve boyut anahtarları + tam raf sırası. `owner()` gerçek Ana profil, misafir kapalı, HayCast etkin, yerleşim kilidi kapalı, aktif temanın hâlâ aynı olduğu durumda true. Öneri gönderme sırasında tema kontrolü de yapılmalı; farklı tema hiç kabul edilmez.

## TV bağlayıcısı

PhoneEditCenter içine sadece Ana profil için “Telefon yerleşim önerileri” butonu; paneli açınca `HayCastLayoutReviewPanel(ownerAllowed, pending, preview, reject, confirm, onDismiss)`. Callback'ler taşıyıcının aynı kilidinde queue metodlarına gider. TV'de mevcut bölüm düzeni değişmişse eski önizleme geçersiz; yenilemek için yeniden aç. Görünürlük, boyut ve sıra farkları şematik olarak gösterilir; gerçek ekranın bu aşamada değiştirilmesi yasak.

Gerçek mutasyon `queue.confirm(preview, owner, authorized, current, apply)` içindeki `apply(review, stillAuthorized)` callback'idir. `UnifiedHomeSections` atomik CAS işlemi beklenir: aynı aktif tema, profil, kilit durumu, raw/etkin önceki snapshot ve exact grant yetkisi yeniden kontrol; sadece bölüm düzeni anahtarları tek SharedPreferences edit/commit ile yazılır; sonuç geri okunur. Ayrı ayrı `set`, `resize`, `setShelfOrder` ardışık çağrıları geçerli bir CAS **değildir**. Atomic API eklenene kadar onay başarısız (false) dönmeli, hiçbir kısmi değişiklik yazılmamalı. TV tarafında olmayan remote approval protokolü eklenmemeli.

## Kabul

Süre dışı, farklı cihaz/grant, misafir, izni kaldırılan oturum, farklı aktif tema, kilit, eşzamanlı yerleşim değişikliği, mükerrer kimlik/alan, bilinmeyen bölüm, boyut ve raf sırası saldırıları, tekrar onay, başarısız yazma. Dört JVM test grubu eklenmiştir. Bu ayrı kaynak paketinde hiçbir uzak endpoint veya gerçek ayar yazma bağlayıcısı açılmamış, cihaz/CI/derleme doğrulaması yapılmamıştır.
