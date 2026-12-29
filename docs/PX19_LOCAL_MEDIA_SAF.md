# PX19 — Yerel dosya klasörü (kaynak ve kabul)

Sadece Ana profil ve Player bölümünün etkin olduğu cihazda. Kullanıcı Android belge ağacı seçicisinde yerel platform sağlayıcısından bir klasör seçer; tüm depolama izni, ağ dizini URL'si veya arka planda tarama yoktur. Video/ses uzantısı ve MIME uyumu denetlenir; akış manifestleri, komutlar, sanal dosyalar ve diğer sağlayıcılar alınmaz. Yalnız okuma izni saklanabilir. Geçici izin durumunda sonraki oturumda yeniden seçim gerekir. Klasörün kendisi, sistem yedeklemesine dahil olmayan özel işaretçi dosyasında saklanır; medya kopyalanmaz ve katalog dışa aktarımına eklenmez. Unutma seçeneği bu tarayıcı tarafından alınmış kalıcı izni bırakır; önceden var olan ortak kalıcı izni iptal etmez.

Tarama: 6.000 incelenen belge (uygunsuzlar ve tekrarlar dahil), 256 klasör, 12 seviye, 1.200 medya üst sınırı. Erişim ve profil her klasörde, profil her satırda denetlenir. Sonuçlar yalnız bellekte; filtre ve Türkçe ad/klasör araması. İzin iptali veya dosya değişimi açılış anında yeniden denetlenir. Oynatma URI'si belge sağlayıcısının gerçek content:// URI'sidir.

## Entegrasyon (bu değişiklikte ortak Player dosyası değişmedi)

- Kütüphanenin Ana profile özel eyleminde `localMediaBrowserOpen = true; libraryDialog = false`; durum profil anahtarıyla resetlenir.
- `HayTvLocalMediaBrowser(onDismiss={localMediaBrowserOpen=false},onOpen={entry -> if(sourceOwner && !playerControlsLocked && mayBrowseHayTvLocalMedia(context)){localMediaBrowserOpen=false;openEntry(entry);controlsVisible=false}})`.
- Yeni pencere modalleri/otomatik gizleme denetimine dahil edilmeli; profil değiştirilirse pencere ve yerel oynatma kapanmalı.
- `HAYTV_LOCAL_SAF_SOURCE` için oynatma Ana profil ile sınırlı olmalı; ağ/kumanda/Cast URL aktarımı, dış yedekleme, kayıt ve arka plan planlama engellenmeli (ikincil gizlilik sınırı). Yerel dosya URI'si uzaktan görünür olmamalı. Yerel geçmiş kaydedilecekse URI/dosya adı aktarılmamalı; kaynak yalnız geçerli yerel izinle yeniden açılmalı.
- Cihaz testi: gerçek yerel SAF klasörü seç, video/ses aç; geçici izin, kalıcı izin, yeniden aç, yenile, seçiciyi iptal, dosya taşınması, izni iptal, Unut, profil geçişi, D-pad odak/geri tuşu ve tam ekran Player. Büyük/çevrimli ağaç, karışık dosyalar ve arama testleri ayrıca JVM policy testinde bulunur.
- Android belge sağlayıcısı/codec desteği cihaza göre değişir. Bir dosyanın listelenmesi tüm codec'lerin oynatılacağını garanti etmez. Bu kaynak paketinde cihaz/derleme doğrulaması veya canlı kurulum yapılmamıştır.
