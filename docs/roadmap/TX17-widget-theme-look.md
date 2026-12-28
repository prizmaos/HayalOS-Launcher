# TX17 — Tema bazlı saat ve hava durumu görünümü

Gerçek hata: Saat ve hava görsel tercihleri daha önce tek bir global dosya ve ilk yükleme cache'i kullanıyordu. Bir temada yapılan değişiklik, bütün temalara yansıyabiliyordu. Üstelik referans temalarda hava efekti, ayar açık görünse bile ekrana çizilmiyordu.

- 50 saat biçimi, renk, boyut ve konum ile hava efektinin renk, biçim, yoğunluk ve açık/kapalı seçimi doğrudan seçilen tema kimliğine kaydedilir. Saatin üst menüsü, normal widget, analog saat ve editörü aynı gerçek tema kaydını okur.
- Kullanıcının eski değerleri silinmez; yeni tema anahtarı bulunmazsa eski global değer güvenli, salt-okunur varsayılan olarak kullanılır.
- Hava efekti, daha önce hiç çizilmeyen referans temalarda varsayılan olarak kapalıdır; kullanıcı o tema için açarsa mevcut Canvas tabanlı hava efekti gerçekten görünür. Hareket azaltma mevcut global politika tarafından korunur. Hava verisi yoksa efekt çizilmez.
- Her tema kendi saat/hava efektini sıfırlayabilir; diğer temaların seçimi değişmez. Eski, tüm Launcher ayarlarını sıfırlama işlemi aynı kullanıcı onayı kapsamındadır.
- Temanın etkin olmadığını tespit eden gecikmiş editör eylemleri veya ana profil dışı kalıcı yazma girişimleri güvenli biçimde reddedilir. Ezan zamanı, ses ve gerçek hava verileri değiştirilmez.
- Namaz widget'ının ayrı yeni görünüm varyantları ve fiziksel TV ekran kabulü açık.

Üç yeni kaynak sözleşmesi, 280 Python kaynak/senaryo kontrolü ve 46 Launcher regresyonu başarılı. Simüle test logları gerçek Android cihaz testi değildir. Native debug Kotlin ve AndroidTest Kotlin derlendi, 519 JVM testi (3 yeni widget politika testi dahil) sıfır hata/başarısız/atlama ile geçti. Gerçek cihaz ve yeni APK bekliyor.
