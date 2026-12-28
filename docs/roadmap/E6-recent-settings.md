# E6 — Ayar geçmişi ve gerçek satıra yönlendirme (SX05, kısmi)

- Ana Ayarlar işlem şeridinden **Son ayarlar / Ayar geçmişi** penceresi açılır.
- Geçmiş varsayılan kapalıdır. Kullanıcı etkinleştirirse seçtiği en çok 12 benzersiz
  gerçek ayarın yalnız sabit kimliği (sekme+başlığın SHA-256 özeti) en yeniden eskiye
  sıralanır; ayar değeri, sorgu, ham başlık, URL veya zaman damgası saklanmaz.
- Geçmişi kapatmak saklanan veriyi siler; açıkken de temizlenebilir. Odaklanma,
  uzun basış ve aramanın yazılması geçmişe girmez. Normal seçme veya geçmiş/sabit
  ayardan ilgili satıra yönlenme kimliği kayda alır.
- Artık katalogda olmayan ve eşadlı belirsiz kayıtlar görüntülenmez. Seçilen
  geçmiş kaydı canlı katalogdaki ayar satırına yönlendirir; ayar eylemini
  kendiliğinden çalıştırmaz. Arama/sabit/geçmiş hedefinde ana kategori seçimi
  de gerçek sekmeye eşitlenir.
- 3 JVM politika testi (sınır, sıralama, geçersiz giriş, kapalı geçmiş,
  belirsiz/silinmiş kayıt ve eylem çalıştırmama), gerçek Ayarlar ekranında
  opt-in ve navigasyon Android instrumentation testi eklendi. Cihaz testi
  ayrı gereklidir. Bu çalışma ayar değişikliği geçmişi/geri yükleme (SX04) değildir.
