# E4 — Ayar merkezi araması (S01, kısmi)

## Gerçek davranış
- Türkçe karakter, birleşik/ayrık Unicode, büyük-küçük harf ve kelime sıralamasından bağımsız yerel arama.
- Her arama kelimesi gerçek ayarın başlığı, kategorisi, açıklaması veya mevcut katalog değeri içinde bulunmalıdır.
- Tam başlık, başlık başlangıcı, başlık içinde ifade ve başlık kelimeleri önce; açıklama/değer sonuçları sonra. Eşit önem sırasında katalog sırası korunur.
- Temel görünümde de tüm gerçek ayarlar aranabilir; boş aramada temel görünümün mevcut kapsamı korunur.
- Yeni aramada sonuç listesinin başına dönülür; kategori gösterilir. Sonucun seçilmesi yalnız ayara gider, ayarı çalıştırmaz.
- Arama sonucu yoksa açık mesaj gösterilir. Yapay zekâ veya ağ sorgusu kullanılmaz, yeni ayar uydurulmaz.

## Doğrulama
- 5 JVM regresyonu, mevcut filtreye karşı ilk çalıştırmada 4 beklenen başarısızlık; yeni filtrede 5/5 başarı.
- Mevcut Android UI arama testi ters sözcük sırası ve Türkçe karakter yazılmadan giriş yapacak şekilde genişletildi; gerçek cihaz çalıştırması ayrı doğrulama.
- Kaynak ve JavaScript kontrolü başarılı. Tam Gradle test ve APK sonucu ayrı kayıt edilir.

## Sınırlar
Doğal dilde karmaşık komut yorumlama veya ayarların otomatik değiştirilmesi değildir. Fiziksel TV kumandası ve mobil arayüz testi ayrıca gereklidir.
