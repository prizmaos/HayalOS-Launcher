# P09 — Gece ses sınırı (kısmi uygulama)

HayPlayer > Ayarlar > Ses ve altyazı: kapalı varsayılan, aç/kapat ve %10/%15/%25/%35/%50 çıkış sınırı. İstenen ses seviyesi korunur; kapatıldığında önceki seviyeye döner. Sessize alma ve ses odağının kısma faktörü sınırdan sonra uygulanır. ExoPlayer ve HayPlayer'ın YouTube API çağrısı aynı politikayı kullanır. Mini radyoya geçişte üst sınır aktarılır; mini radyonun kendi ayarları geçişten sonra bağımsızdır. Ayar yerel `haytv_player` tercihlerinde saklanır.

Bu özellik dinamik aralık sıkıştırma, ses frekansı/diyalog işleme, sistem veya donanım sesi kontrolü, çoklu ekran ses sınırı ya da parlaklık kontrolü değildir. YouTube iframe kendi kontrollerini kullanabilir. Fiziksel TV/telefon çıkış düzeyi ve kumanda odağı ayrıca test edilmelidir. P09'un bu diğer bileşenleri tamamlanmış sayılmaz.

Doğrulama: yeni kaynak sözleşmesi uygulamadan önce başarısız, sonra başarılı; tam kaynak ve JS regresyon denetimleri başarılı. `HayTvNightVolumePolicyTest` istenen seviyenin korunması, cap/duck/mute ve geçersiz değerleri sınar.
