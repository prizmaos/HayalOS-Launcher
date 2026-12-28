# BX25 / BX12 — Yazar koleksiyonları ve kişisel not araması

HayBook > Kitap ara veya Kitap filtreleri > Yazar koleksiyonları, yalnız zaten kütüphanede bulunan gerçek kitap kayıtlarının yazar etiketlerini gruplar. Beyaz boşluk ve Türkçe büyük/küçük harf farkları giderilir; boş yazar alanı ayrı "Yazarı bilinmiyor" grubudur. Aynı yazarlı kitaplar başlığa göre Türkçe sıralanır, yazar veya kitabın başlığı birden fazla arama terimiyle ve aksan toleransıyla taranır, her yazar ve kitap listesi altı öğe ile sayfalanır; kitap doğrudan mevcut okuyucuya açılır. Seri metadata şeması henüz yok, kimliği aynı adla eşleşen yazarların aynı kişi olduğu iddia edilmez.

Mevcut kitapla sınırlı not ekranında "Notlarda ara", Türkçe aksan toleranslı çok terimli kişisel not araması gerçekleştirir. Arama, kullanıcı düğmeye bastığında alınan değişmez liste/terim görüntüsüyle arka planda çalışır; eski iş iptal edilebilir, geçişte eski sonuç gösterilmez. Altı notluk sayfalama, orijinal kaynak indeksiyle doğru notu silme ve gerçek konuma dönme işlevlerini korur; filtre dışı notlar değişmez. Markdown/JSON arşivi tüm seçili kitap notlarını içerir, yalnız filtrelenmiş listeyi değil. Her şey yerel; internet, kişisel izleme, yeni veri deposu veya dış kaynak yok.

Gerçek Kotlin/JUnit politika testleri ve kaynak sözleşmeleri; cihazdaki kumanda/odak, performans ve seri metadata desteği ayrıca doğrulanmalıdır.
