# HayalOS merkezi topluluk ve anonim teknik destek (Worker + D1)

**Kaynak hazır, hizmet yayımlanmadı.** Bu klasör yalnız opt-in bir servis uygulamasıdır. `docs/promotion/community-config.mjs` varsayılan olarak `null`; kullanıcı sayfası uydurma bir adrese istek yapmaz. `wrangler.example.jsonc` devre dışı bir örnektir; gerçek D1 ID, site origin ve sırlar içermez. Üretime geçiş ayrı kullanıcı/hesap sahibi onayı gerektirir.

## Kapsam ve veri sınırları

- **W04 anonim destek:** yalnız bölüm, sabit sorun türü, kaba cihaz sınıfı, isteğe bağlı Android ana sürümü, sıkı HayalOS sürüm biçimi ve açık onay. Serbest metin, kimlik, iletişim, dosya, IP, çerez, kaynak URL, özel medya veya cihazın tam modeli alınmaz. E-posta/kimlikli destek önceki yerel taslakta ayrı, kullanıcının e-posta uygulamasında kendi eylemine bağlıdır; merkezi sistem e-posta göndermez.
- **W05 topluluk teması:** yalnız şeması ve sabit bileşenleri doğrulanmış sayısal `.hayaltheme` V1, 20 bilinen native tema ID'si, sürüm, kullanıcının seçimleri için açık CC0-1.0 onayı ve paylaşım hakkı beyanı. Marka, resim, ses, font, üçüncü taraf referansı, metin, komut veya çalıştırılabilir kod gönderilmez. CC0 beyanı yalnız kullanıcının seçtiği sayısal değerlere aittir; HayalOS veya üçüncü taraf hakları için izin değildir.
- Sunucu 24 KiB üstü gövdeyi akış sırasında durdurur; bilinmeyen alanları reddeder. Paketi sabit şema ile yeniden doğrular/kod sırasına göre kanonikleştirir; SHA-256 kaydını her katalog/indirme döndüğünde doğrular. Tarayıcı indirilen paketi şema, tema, alan sayısı ve SHA-256 ile tekrar doğrular. Android uygulaması içe aktarma/tema uyumunu ayrıca denetler; servis ayar uygulamaz.
- Kayıt makbuzu bağımsız rastgele UUID ve 256 bit rastgele gizli anahtar içerir. Ham anahtar sadece oluşturma cevabında/yerel makbuzda yer alır; D1'de HMAC özeti bulunur. Kimlik hesabı yoktur; anahtara sahip olan kayıt durumunu okuyabilir/silebilir. Makbuzunuzu özel saklayın, açık destek kanallarına yüklemeyin. Kayıp makbuz için otomatik geri kazanım yok. Tarayıcı makbuzu kalıcı depolamaz, yalnız açık indirme veya yerel dosya seçimi.
- Açık durumlar gerçek DB kayıtlarıdır: destek `pending → reviewed → resolved/closed`; tema `pending → published/rejected`, yayımlanmış paket `withdrawn` olabilir. Yalnız moderatör yayın izni verebilir. İlgili makbuzla her iki tür kaydı açık onayla silmek mümkündür; sunucudan silme önceki indirilmiş kopyaları geri çağırmaz. Destek, bekleyen ve reddedilen temalar 30 gün sonra erişilemez; yayımlama anından itibaren tema için 180 gün. Saatlik cron süresi dolmuş kayıtları ve sayaçları siler. Hizmet kapanacaksa önce bekleyen saklama/silme yükümlülüklerini tamamlayın.
- D1 tür başına en fazla 1000 kayıt. Atomik koşullu SQL güncellemeleri ve kapılarıyla toplam dakika/saat sayacı: destek 12/40; tema 6/20; makbuz 80/400; katalog 250/2000; admin 120/500. Ham IP veya kişi bazlı anahtar tutulmadığı için toplam kapı adil kullanıcı sınırı değildir; kötüye kullanım diğer kullanıcıların kapasitesini azaltabilir. Üretimde WAF/bot/rate sınırları, maliyet bütçesi ve olay planı ayrıca gerekir.
- Uygulama istek gövdelerini, başlıkları, makbuz token'ını, admin anahtarını, hata içeriğini veya IP adreslerini loglamaz. CDN/altyapı erişim kayıtları ayrı olabilir; canlı yayından önce Workers izleme, sağlayıcı saklama, gizlilik metni ve veri bölgesi ayarlarını kontrol edin. Anahtarları query parametrelerine yazmayın.

## Gerçek API (V1)

Tarayıcı POST işlemleri yalnız yapılandırılmış tam HTTPS origin'i ve JSON içerik türünden, `credentials:omit` ile; CORS başka origin'e izin vermez. Origin doğrulaması bot kimlik doğrulaması değildir; anonim yazmalar için şema, toplam sayaç ve kapasite kapıları kullanılır.

| Yöntem | Yol | Açıklama |
|---|---|---|
| GET | /v1/info | Yalnız yapılandırılmış servisin yeteneği |
| POST | /v1/support | Açık onaylı küçük teknik sınıflandırma → özel makbuz (201) |
| POST | /v1/themes | Açık CC0/şema onaylı veri paketi → özel makbuz (201, pending) |
| POST | /v1/receipt/status | `kind,id,token` ile yalnız kayıt sahibinin durumu |
| POST | /v1/receipt/delete | Aynı makbuz + `confirm:true` ile yalnız o kayıt |
| GET | /v1/themes?after=... | Yalnız yayımlanmış ve süresi geçmemiş kayıtlar; 40 sonuç + cursor |
| GET | /v1/themes/{id}/pack | Yalnız yayımlanmış, doğrulanmış sayısal veri |
| GET | /v1/admin/queue?kind=support veya theme&state=pending | Yöneticinin en fazla 30 kayıt kuyruğu |
| POST | /v1/admin/moderate | Yönetici: `kind,id,expected,next` ile geçiş; eskimiş karar 409 |

Admin uçları tarayıcı origin'i kabul etmez; yalnız sunucu/CLI tarafında 256 bit, ayrı bearer sırrı ile çalışır. Token sabit uzunluklu özetle karşılaştırılır. Anahtarı çıkartan veya değiştiren bir endpoint, web admin formu, kullanıcı hesabı, geniş Cloudflare API yetkisi yoktur. Admin kuyruğu makbuz anahtarını/özetini vermez. Etkin tema yayın kararında hem beklenen durum hem tam incelenen payload tekrar eşleşmelidir. Moderatör onayı kaynak uyumuna yönelik insan incelemesidir; cihazda görünüm testi iddiası değildir.

## Kurulum kontrol listesi (henüz yapılmadı)

1. Hesap sahibi onayından sonra yalnız bu servis adına D1 veritabanı ve Worker oluşturun; mevcut HayCast/Oracle/VPN kaynaklarına dokunmayın. Ücretli kaynak veya plan yükseltmesi yapılmadan kapasiteyi ve güncel limitleri kontrol edin.
2. Örnek Wrangler yapılandırmasını geçerli ayrı yapılandırma olarak kopyalayın; gerçekte oluşturulan D1 ID'sini ve kesin site HTTPS origin'ini girin. `COMMUNITY_ENABLED` başlangıçta `false` kalır. `schema.sql` D1'e ayrı yerel/önizleme ve üretim migration olarak uygulanmalıdır. Üretim başlangıcında kayıt tablosu boş olmalı.
3. İki bağımsız yüksek entropili sır (`ADMIN_TOKEN`, `RECEIPT_PEPPER`, kesin 64 küçük hex karakter) yalnız Worker secret mekanizmasında saklanmalıdır. Kaynak, tarayıcı yapılandırması, komut günlükleri ve CI çıktısında hiçbir değer bulunmamalı. Pepper değişirse önceki makbuzların doğrulanamayacağı bilinmelidir; admin anahtarı bağımsız döndürülebilir.
4. Yerel/önizleme Worker+D1 kabullerini, gerçek CORS/origin, rate/kapasite, makbuz erişimi, 30/180 gün saklama, cron, admin kuyruk ve yayın/yayından kaldırma akışını deneyin; yetkili origin dışında engellendiğini kontrol edin. İzleme ve sağlayıcı loglarında sır/header/body ifşası olmadığını, veri işleme ve WAF bütçesini doğrulayın. Gizlilik koşulları ve moderasyon sorumlusu onaylanmadan canlıya açmayın.
5. Yalnız doğrulanmış üretim Worker HTTPS origin'ini `docs/promotion/community-config.mjs` içine girin. `COMMUNITY_ENABLED=true` açık sahip onayı sonrasında etkinleştirin. Web paketinde yalnız genel servis origin'i vardır; secret/DB ID yoktur. Kullanıcı Hizmeti kontrol et düğmesine basmadıkça istek gönderilmez. Gerçek hizmet başarısız/erişilemezse yerel araçlar korunur.

## Test kapsamı

`node --test cloudflare/hayalos-community/test/community.test.mjs` — Node 24 `node:sqlite` in-memory adaptörüyle gerçek SQL ifadeleri, route ve tarayıcı istemcisi davranışı; dış API/hesap/deployment yok. Bu test gerçek Cloudflare D1/Worker ortam doğrulamasının yerine geçmez.

Birincil platform belgeleri: [D1 prepared statements](https://developers.cloudflare.com/d1/worker-api/prepared-statements/), [D1 koşullu atomik yazma](https://developers.cloudflare.com/d1/best-practices/query-d1/), [D1 SQL](https://developers.cloudflare.com/d1/sql-api/sql-statements/), [Workers Logs ve traces](https://developers.cloudflare.com/workers/observability/logs/workers-logs/).
