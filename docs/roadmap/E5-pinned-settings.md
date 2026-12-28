# E5 — Sabit ayarlar (SX05, kısmi)

Ayar kategorisi favorilerinden bağımsız olarak gerçek ayarı kart/OK
uzun basışı ile sabitle veya kaldır. Ayarlar üst işlem çubuğunda
Sabit ayarlar penceresi mevcut canlı katalogdan en fazla 24 ayarı
saklanma sırasıyla gösterir. Bir öğeyi seçmek yalnız ilgili gerçek
ayar satırına gider; silme/sıfırlama veya sistem izni gibi işlemler
otomatik yürütülmez.

Ayarın sabit kimliği sekme ID'si ve tam başlığının SHA-256 özetidir.
Değerler veya ham metin depolanmaz. Katalogda eşadlı belirsiz
kayıtlar sabitlenmez; kaldırılmış/yeniden adlandırılmış kayıtlar
gösterilmez, kullanıcı isteğiyle temizlenir. Kapasite dolarsa eski
öğeler sessizce atılmaz. Kategori favorileri eski biçiminde korunur.

3 JVM testi gerçek politikayı (kimlik, sınır, sıralama, benzersiz
eşleşme, eylem çalıştırmama) doğrular. Arama ve sabit ayar üzerinden
gerçek satıra yönlenmeyi sınayan Android UI testi mevcut. Fiziksel
Android TV uzun basış ve diyalog odağı ayrıca sınanmalıdır.
