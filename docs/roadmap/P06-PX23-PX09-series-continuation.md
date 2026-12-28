# P06 / PX23 / PX09 — Dizi devamı, tekrar oynatma ve bağlama uygun kumanda

- HayPlayer'ın mevcut Media3 `STATE_ENDED` olayı artık sonraki bölüm için 5/10/15/20 saniyelik (varsayılan 10) seçilebilir, iptal edilebilir sayaç açar. Otomatik geçiş mevcut ayardan kapatılabilir; Şimdi izle / İptal düğmeleri ve kumanda odağı vardır.
- Sayaç herhangi bir URL veya parolayı kaydetmez. Mevcut bölüm, kaynak, dizi, sıradaki bölüm, seçim nesli ve profil bağlanır. Sıradaki bölüm yoksa veya PIN kilitliyse atlamaz. Açmadan hemen önce gerçek aktif Media3 medya kimliği, sona erme durumu, yetki, profil, güncel katalog ve kaynak yeniden denetlenir; değişiklikte güvenli iptal.
- Uygulamadan çıkma, arka plana geçme, PIP, kayıt durumu, başka pencere, manuel seçim, oynatma/duraklatma veya profil değişimi otomatik açılışı engeller. İptal halinde mevcut son bölüm/film tekrar oynatılabilir, yeniden başlatma ilk basışta çalışır.
- Boş eski/Stremio seri kimliği tek yöntemle normalleştirilir. Sayfa geçişi yalnız etkin kaynak/dizi bölümleri arasında kalır ve uçta aynı bölümü yeniden açmaz.
- Yeşil/rehber komutu yalnız Canlı TV'de EPG'yi açar; radyo, film ve dizide uygun katalog rayını gösterir, diğer panelleri kapatır. Yardım metni kırmızı/sarı/mavi komutlarını gerçeğe uygun anlatır.
- Jenerik/özet/credits atlama, gerçek sağlayıcı segment verisi olmadan eklenmedi. YouTube oynatıcısında veya canlı akışta sahte sona erme sayacı yok. Fiziksel TV/telefon kumanda ve yeni APK kabulü bekliyor.

7 kaynak sözleşmesi, mevcut Player kontrol kurtarma 5 testi ve 4 gerçek JVM politika testi başarılı. Birleşik Android debug Kotlin, AndroidTest Kotlin, varlık birleştirmesi ve 519 JVM testi 866ce7e kaynak sürümünde başarılı. Fiziksel cihaz, gerçek APK ve jenerik metadata doğrulanmadı.
