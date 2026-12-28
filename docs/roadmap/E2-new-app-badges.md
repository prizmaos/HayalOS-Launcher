# E2 • AP09 Yeni yüklenen uygulama rozeti

HayApps'in mevcut gerçek kurulum tarihi ve 7 günlük rozetine, kullanıcının ilk açık açma girişiminde etiketi kaldırma davranışı eklendi. Odak gezinmesi tek başına görüldü sayılmaz. MAIN/CHILD ayrı karekterize kurulum anahtarları (paket adı SHA-256 + kurulum zamanı) kullanır; GUEST yalnız sayfa oturumunda tutulur. Yeniden kurulumun ilk kurulum tarihi farklıysa tekrar görünür. Kendiliğinden süre geçmişse dakikalık ekrana bağlı kontrol etiketi kaldırır. Saklama 256 anahtarla sınırlı; eski/kurulu olmayan anahtarlar temizlenir. Başka ekranlardan uygulama açılması bu HayApps rozetini doğrudan değiştirmez.

Kaynak sözleşme testleri ve mevcut kaynak denetimleri geçti. Kotlin JVM/Android cihaz ve temalara özel gerçek ekran testleri bu yeni değişiklik için henüz yapılmadı. Bir önceki APK bu değişikliği içermez.
