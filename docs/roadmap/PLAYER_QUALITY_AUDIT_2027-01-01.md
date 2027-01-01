# HayPlayer yayın kalitesi ve kurtarma denetimi — 1 Ocak 2027

Taban: `7851a0158268617ddc20c0b119a68f7d22e06a4e`.

## Düzeltmenin kapsamı

- Hazır TV/radyo dizininde bir bağlantı başarısız olunca son başarısız bağlantı değil, SHA-256 özetleriyle en çok 8 farklı bağlantı için 15 dakikalık ayrı bekleme uygulanır. Önceki tek kayıt biçimi okunur. Bir başka bağlantının oynaması ilk bağlantının düzeldiğine kanıt değildir; yalnızca oynayan bağlantının beklemesi kaldırılır. Hiçbir geçerli listedeki bağlantı silinmez, yalnız önceliği düşürülür.
- TV için yalnız medya zamanının ilerlemesi başarı kaydı oluşturmaz: aynı oynatma etiketinde çizilen bir video karesi ve pozitif görüntü boyutu gerekir. Radyo için video gerekmez. Oynatma erişimi ve ana profil sınırı korunur.
- Üst kalite tercihi açılırken geçici ilk açılış bit hızı sınırı ve önceki video sınırları kaldırılır. Kapalıyken oynatıcı normal uyarlanabilir seçime döner. Açıkken aynı kaynağın cihazca desteklenen üst bit hızı tercih edilir; düşük bant genişliği nedeniyle takılma olabileceği belirtilir. Farklı URL'lerin birbirine benzer çözünürlük sunduğu veya 4K olduğu varsayılmaz.

## Doğrulanmış sınırlar

Hazır katalogdaki 144 TV / 690 radyo girdisi için yayıncı telif/yeniden iletim izni belgelenmemiştir. Katalog bildirimi, canlı oynatma veya 4K doğrulaması değildir; kaynak listesine yeni yayın eklenmedi. Yerel kullanıcı izni ve yayıncı hakları ayrımı korunur. Bu denetimde yayın adreslerine ağ isteği gönderilmedi; kullanıcı içeriği ya da yayın indirilmedi.

Test: JVM politika testlerine çoklu hata, alternatif başarısı, son kaynağın korunması, zaman aşımı, sınır ve TV/radyo kanıtı senaryoları eklendi. Fiziksel cihazda gerçek yayıncı izinli HLS/DASH, ilk video karesi, gerçek bit hızı, donanım kod çözücü ve ağ koşulları ayrıca sınanmalıdır. 4K garantisi verilemez.
