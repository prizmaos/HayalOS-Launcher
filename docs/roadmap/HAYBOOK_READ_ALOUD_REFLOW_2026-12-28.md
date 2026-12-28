# BX17, B07/BX13 · Yerel sesli okuma denemesi ve PDF sayfası

- Türkçe açık metinden kısa gerçek örnek. Android 12+ mevcut cihaz içi tanıma hizmeti, açık mikrofon izni, tek kullanıcı başlatmalı 15 saniye oturum, durdurma ve ekran kapanınca iptal. Çevrimiçi motor yok; ses dosyası ve geçmiş tutulmaz. Tanınan kelimeler sıralı edit mesafesiyle karşılaştırılır, telaffuz veya sağlık değerlendirmesi yapılmaz. Desteklenmeyen cihazda açıklama görünür.
- PDF: yalnız seçili gerçek sayfa, mevcut PDF bileşeniyle gömülü metin; boşsa kullanıcı ayrıca Latin OCR seçebilir. Gerçek sayfa kontrolü, dosya revizyonu, sınır, bitmap geri dönüşümü; özgün PDF ve okuma yeri korunur. Okunabilir metin, yazı boyutu ve bölüm gezintisi. OCR hataları dürüstçe işaretlenir. Tüm belge reflow / başlık çıkarımı değildir; bu mevcut altyapıya ek tek sayfa görünümüdür.
- B03 ilerleme aktarımı kaynak incelemesinde Kotlin ifade gövdesi dönüşleri blok gövdelerine dönüştürüldü, davranış değişmedi.

JVM testleri yazıldı. Android, gerçek PDF/OCR bileşenleri ve mikrofon donanımı doğrulaması bekliyor.
