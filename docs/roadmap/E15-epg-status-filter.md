# E15 — EPG yayın durumu filtresi (P04, kısmi)

- Tek kanal ve tüm kanallar EPG ekranlarında ortak oturumluk Tümü / Şimdi / Yaklaşan / Geçmiş filtresi; kaydırılabilir odaklı gerçek HayPlayer tuşları.
- Seçili gün ve metin aramasıyla kesişir; düzeltilmiş program zamanını kullanır, hatalı sıfır/ters süreyi göstermez. Aktif filtre mevcut dakika saati ile yenilenir; oynatma ilerleme olaylarında tüm EPG tekrar hesaplanmaz.
- Bugün ve profil değişimi filtreyi sıfırlar; diske yazılmaz. Sonuç bulunamadığında açıklayıcı mesaj; servis hatasında yenileme korunur. Şimdi/sonra özetleri, EPG arşiv zamanları ve hatırlatma yetkisi değişmez.
- P04 sadece kısmi: tür odaklı kalıcı kişiselleştirilmiş öneri eklenmedi. Fiziksel kumanda/ekran, Android derleme ve cihaz testleri beklemede.
- İki kaynak sözleşme testi önce başarısız, sonra başarılı; üç JVM davranış testi yazıldı (Kotlin derleyicisi yok, çalıştırılmadı).
