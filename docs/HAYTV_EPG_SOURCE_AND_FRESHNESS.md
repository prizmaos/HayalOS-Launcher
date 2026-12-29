# HayPlayer EPG gerçek kaynak ve güncellik

## Kaynak sınırları

- Kullanıcının belirlediği XMLTV adresi önceliklidir. Xtream sağlayıcısının kendi XMLTV yolu ve M3U'nun açıkça ilan ettiği tek HTTPS XMLTV adresi mevcut destek olarak korunur. Özel Nexus kaynağına Türkiye veya başka bir sağlayıcının varsayılan XMLTV adresi otomatik atanmaz.
- Paketli Türkiye topluluk dizini için mevcut kişisel kullanım izni gerekir. Daha önce kullanılan ayrı topluluk XMLTV yedeği **varsayılan kapalıdır**; yalnız exact paketli Nexus kaynağı ve değişmemiş varsayılan XMLTV üzerinde Ana profil cihazda ek kaynağı açıkça onaylarsa kullanılır. Bu diğer topluluk dizini yayın izni belgesi değildir. Kullanıcıya URL gösterilir, kapatma mümkündür. Özel XMLTV adresi verildiğinde başka sağlayıcıya otomatik gidilmez.
- Ek kaynak yalnız eksik kanal/önümüzdeki gün kapsamasında denenebilir. Birincil programlarla çakışan zaman aralıkları asla ezilmez. Hesap, parola veya kaynak kimlik doğrulama başlıkları ek kaynağa gönderilmez. Kimlik bilgili/query içeren rehberlerde başka origin yönlendirmesi reddedilir; güvenli doğrudan rehber adresi gerekir.
- Bu çalışma internetten kanal, film, dizi, radyo akışı veya gerçek EPG verisi çekmemiştir.

## XMLTV ayrıştırma ve durum

Plain/gzip giriş 50 MiB ile sınırlıdır. UTF-8, UTF-16 ve yaygın Türkçe/Latin XMLTV kodlamaları deklarasyon/BOM ile sıkı çözülür. Başka XML/HTML kökü reddedilir. Basit standart XMLTV dış DTD deklarasyonu kaldırılır; DTD dış çözümlemesi, iç entity ve entity tanımları kabul edilmez. Geçersiz zaman, boş başlık, yabancı kaynak programı yok sayılır; en fazla 250.000 raw, 60.000 gösterilebilir program. Yakın güncel programlar önce tutulur; kısmi liste dürüstçe belirtilir. Sadece kaynak ve canlı TV kanalına bağlı program kimlikleri eşlenir; Stalker JSON rehberi de gerçek kaynak kanalına tekil eşlenir. Ana profilin mevcut manuel XMLTV kimlik düzeltmesi korunur; yanlış/eski kimlik yeni eşlemede eski cache olarak kullanılmaz.

Yeni rapor hata nedenini ayırır: XMLTV adresi yok; canlı kanal yok; program kaydı yok; kanal eşleşmedi; program tarihleri eski; HTTP 401/403; diğer HTTP; zaman aşımı; ağ; hatalı XML; boyut sınırı; yetki veya sebebi kesinleştirilemeyen durum. Programı olmayan veya tarihi geçen rehber yeni güncel başarı olarak sayılmaz. Eski altı saatlik Nexus cache'in her 15 dakikada taze başarı sanılması kaldırıldı. Yeni hafıza cache'i yalnız başarısız yenilemede, exact kaynak kimliği, kanal+manual mapping ve ek kaynak izni değişmemişse, en fazla iki Ana profil cache kaydı ve altı saat; güncel/gelecek program kalmadıysa cache gösterilmez. Kaynak bilgileri veya parola kalıcı depoya yazılmaz.

## Player entegrasyonu (bu bağımsız kaynak paketinde ortak Player dosyası değiştirilmedi)

- Player `loadHayTvEpgReport(context,source,guideEntries,force,guideMappings)` çağırır; `report.programs` gerçek çıktı, `report.fresh` yeni başarı denetimi, `report.cached` cache göstergesi, `report.message()` kesinleşen durum. Yalnız fresh sonuç cache zamanını günceller ve program hatırlatıcılarını otomatik yeniden planlayabilir. Hata/cached/stale durumunda eski Player cache girdisi kaldırılır; raporun kendi kaynak bağlı programları varsa açık stale etiketi ile gösterilir.
- `HayTvEpgCoveragePanel(..., reportMessage=report.message())` artık genel eşleşme dışında şu anda geçerli programı olan gerçek kanal sayısını da gösterir.
- Ana profile özel ek rehber eylemi yalnız `HayTvEpgFallbackConsent.eligible(source)` ise görünür: açıkça URL ve kişisel kullanım açıklaması ile `set(context,source,enabled)`. Varsayılan kapalı; tercih değişiminde `epgCache.remove(source)`, `epgRefreshSignal++`; guideScope ve katalog anahtarına `enabled(context,source)` durumu dahil edilerek önceki sonuç anında gizlenir.
- Manuel XMLTV kanal kimliği kaydı mevcut cache temizleme ve refresh sinyalini korur. `force` çağrısı her zaman yetkili mevcut kaynağa yeni istek dener; merkezi cache sadece başarısızlıkta kullanılır.
- Fiziksel kabul: gerçek yetkili sağlayıcıyla çalışan rehber, eksik/yanlış adres, 401/403, zaman aşımı, bozuk XML, gzip ve Türkçe karakter, geçmiş program, kısmi kaynak, manuel kimlik değişimi, ek kaynak onay/iptal ve profil geçişi. Eski cache'in otomatik planlama işlemlerinde fresh sanılmadığını doğrula. Beş JVM test grubu kaynakta, ancak JVM/Android build, canlı EPG veya cihaz doğrulaması bu pakette çalıştırılmadı.
