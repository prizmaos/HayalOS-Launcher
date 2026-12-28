# HayPlayer: içerik uyarlamalı oynatıcı düzenleri

Mevcut Klasik, Cinema Glass, Canlı Merkez ve üç tema düzeni korunmuştur.
Yeni Atlas sol liste/sağ bilgi, Prism alt şerit/sağ modlar ve Signature sağ
iki sütunlu (yeterli genişlikte) mozaik/sol bilgi seçenekleri vardır. **İçeriğe
Özel** seçiminde TV sol kanal/sağ EPG, film alt poster şeridi ve film bilgisi /
izlemeye devam, dizi sağ sezon/bölüm listesi otomatik seçilir. Dar ekranda mevcut
kategori/içerik çekmecesi ve ortak kontrol barı korunur. Kumandadan OK ile
kontroller, Tam ekran ile yalnızca görüntü; ayarlı otomatik gizleme devam eder.
Her düzen aynı oynatıcı ve kaynak/izin kontrolünü kullanır. Aurora TV için Atlas,
Gold Vista için Signature varsayılandır; kişisel seçim saklanır.

TV'de EPG yalnız gerçek program verisiyle doldurulur. Film/dizide gerçek oynatma
süresi ve sarılabilirlik olmadan ilerleme veya arama çubuğu gösterilmez.
Sezon/bölüm bilgileri açıkça belirtilen sağlayıcı alanları ve tanınan başlıklardan
alınır; bilinmiyorsa numara gösterilmez. Tamamlanma, gerçek oynatıcının
bitirme olayıyla kullanıcı profiline kaydedilir; misafir geçmişi kalıcı değildir.
Gömülü sağlayıcı oynatıcılarının bitiş bildirimleri desteklemiyorsa tamamlanma
işareti verilmez. Otomatik sonraki bölüm, aynı dizinin gerçek bölüm listesi
bitince durur. Film devam kartları yalnız ana profilde kaynak kataloğunda
mevcut, PIN kilidi olmayan kayıtlarından oluşturulur. Örnek görsellerdeki film,
kanal, kalite ve süre bilgileri tasarım örneğidir; ürüne sahte veri eklenmemiştir.

Ekran görüntüsü ve UI testleri için etiketler:
- `hayplayer_style_card_atlas`, `hayplayer_style_card_prism`, `hayplayer_style_card_signature`, `hayplayer_style_card_content_adaptive`
- `hayplayer_layout_<style>` (kontroller açıkken)
- `hayplayer_context_<style>_rail`, `hayplayer_context_signature_grid`
- `hayplayer_context_tv_info`, `hayplayer_context_film_info`, `hayplayer_context_series_info`
- `hayplayer_context_tv_controls`, `hayplayer_context_film_controls`, `hayplayer_context_series_controls`, `hayplayer_context_categories`
- `hayplayer_context_tv_epg`, `hayplayer_context_series_seasons`, `hayplayer_context_series_next`
- `hayplayer_context_film_continue` (yalnız gerçek devam kaydı varsa), `hayplayer_context_seek` (destek varsa)
- `hayplayer_context_previous`, `hayplayer_context_next`

Fiziksel TV ve Android emulator doğrulaması, gerçek yayın değil yerel izinli
test medyası ve EPG fixture'larıyla yapılmalıdır.

## Kontrol katmanı kenarları ve panel sınırları

Atlas, Prizma, İmza ve İçeriğe Özel düzenlerinin üst menü, yan katalog ve alt
kontrol şeritleri kalibre edilmiş kullanılabilir alanın kenarlarına oturur.
Onaylı HTML düzenlerindeki orantılı dış kenar boşluğu (34/1280), panel aralığı
(13/1280) ve görüntü içi yüzen EPG korunur. Kontrollerin açılması ve gizlenmesi
aynı oynatma oturumunu kullanır.

Alt yığının gerçek ölçülen yüksekliği; kategori, kanal/poster şeridi, zaman
çizgisi ve taşıma düğmeleri dahil olmak üzere yan paneller ile çerçeveli
görüntünün alt sınırını belirler. Üst araç satırı ölçülerek panel başlangıcı
hesaplanır; dizi kategori şeridi gerçek sağ katalog genişliğinden kalan
alana sığar. Bölüm ekranında sezon filtresi yalnızca kanal/bölüm panelindedir.
Güvenli alan açıksa, çerçeveli görüntü ile kontrol panelleri aynı koordinat
sistemine oturur; kontroller gizlenince tam ekran görüntü değişmez.

Yerel fixture UI denetimleri önceki yedi ekran yakalamasını korurken alt/yan
kenar hizasını, video-katalog sınırını, kategori ile sağ panel ayrımını ve
alt şeritlerin üst üste binmemesini de kontrol eder. Fiziksel TV kabulü ayrıdır.
