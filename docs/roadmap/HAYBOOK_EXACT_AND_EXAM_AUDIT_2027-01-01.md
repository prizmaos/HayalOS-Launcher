# HayBook — doğrulanmış basım kurtarma ve resmî sınav kaynakları (1 Ocak 2027)

İnceleme tabanı: `7851a0158268617ddc20c0b119a68f7d22e06a4e`. Bu kaynak düzeltmesi APK yayını veya cihaz kabulü değildir.

## Basım yayını

- CI `53000328018`, isteğe bağlı iş `164133336236`: 62 sabitlenmiş basımdan 50 Gutenberg metni yayımlanmış; 12 `wiki100.epub`–`wiki111.epub` eksik. Ana APK/OTA ayrı ve başarılı.
- 1 Ocak 2027 tarihinde GitHub REST: [mevcut basım etiketi](https://api.github.com/repos/prizmaos/HayalOS-Launcher/releases/tags/haybook-editions-v1) HTTP 200, 50 dosya, hiçbir wiki EPUB yok. Eski `yataypak/HayalOS-Launcher` etiketleri, mevcut Launcher ve Updates depolarının `v4.4.0-ci.25` etiketi HTTP 404. Eksik 12 özgün dosyaya erişim doğrulanmadı.
- `editions.json` ve basım kimlikleri değiştirilmedi. Yeni Wikisource EPUB oluşturmak eski bit dizisiyle eşdeğer değildir; yeni hash yazmak veya oluşturulmuş içerik koymak yasaktır. Eski APK checksum sabit kalır.
- Sahip tarafından gerçek birebir yedek sağlanırsa önce ağ/yayın yapmadan `python3 scripts/haybook_editions.py --audit-recovery-dir /gercek/yedek` ile denetlenebilir. Yetkili yayın sırasında `--publish --verified-directory /gercek/yedek` seçeneği kullanılabilir; özgün APK varsa `--original-apk /gercek/eski.apk`. Sembolik bağlantı, boyut sınırı dışı, yanlış hash ve doğrulanmamış hak kayıtlı materyal kabul edilmez. Var olan yayın dosyaları korunur. Eksik materyal kalırsa iş başarılı yayın diye raporlanmaz.
- [Vikikaynak gerçek kategori](https://tr.wikisource.org/wiki/Kategori:T%C3%BCrkiye%27de_yay%C4%B1mlanan_kamu_mal%C4%B1_eserler) güncel API'de eski şablon kısa adı yerine tam kategori adı veriyor. 12 başlığın doğrudan API kategori denetiminde Nutuk, Kürk Mantolu Madonna, İstanbul'da Semai Kahveleri ve Meydan Şairleri, İstiklâl Harbimizin Esasları bu kategoride. Diğer 8 başlıkta aynı açık kamu malı kategorisi doğrulanmadı; Yalnız Efe için telif bilgisi ve kaynak belirsizliği kategorileri mevcut. Tek başına "yayımı serbest" etiketi kamu malı kanıtı kabul edilmedi. Bu veri yeniden dağıtım hakkının nihai hukuk incelemesi değildir. Hem Android hem CI, açık kategori/metin kimliği ve çelişkili hak bilgisi denetimi yapar.
- Uygulamanın mevcut resmî kaynak yolu ile yeni kaynaktaki doğrulanabilen Güncel EPUB'a erişim denenebilir; bu ayrı kaynak yüklemesi eski yayın hash'inin kurtarıldığı anlamına gelmez.
- Sonuç: on iki özgün EPUB'ın birebir yedekleri ve güncel hak bilgisi sağlanmadan tamamlanmış yayın ilan edilemez. Hiçbir içerik veya hash uydurulmadı.

## Ehliyet

- Uygulama zaten 10 tarihli 2016–2018 resmî MEB yazılı sınav bağlantısı içeriyor; 100 yerel soru ise MIT lisanslı **iki yerel alıştırma denemesi**, MEB'in son 10 gerçek e-sınav soru bankası değil. Bu ayrım korunur. On tarih ve resmî yayın kimliği doğrudan ÖDSGM sitesi arama kayıtlarından doğrulandı (08.10.2016–04.08.2018).
- [MEB'in gerçek e-sınav sorularına ilişkin 2023 duyurusu](https://odsgm.meb.gov.tr/www/meb-motorlu-tasit-surucu-kursiyerleri-e-sinavi-sorulari-yayimlandi/icerik/1085), kullanılan soruların **bir kısmının** açıklandığını bildirir. On modern tam oturuma erişim doğrulanmadı.
- [Resmî örnekler ve cevaplar](https://odsgm.meb.gov.tr/www/motorlu-tasit-surucu-kursiyerleri-icin-e-sinav-denemesi-yayimlandi/icerik/760) (15.10.2026 güncellemesi) üç örneği ayrı gösterir. Uygulama her birini ve yetkili kişisel sonuç sorgulamayı MEB ekranında açar; kişisel kimlik bilgisi toplamaz veya dış sonuçları yerel deneme geçmişine eklemez.
- [2027 resmî kılavuz sayfası](https://odsgm.meb.gov.tr/www/motorlu-tasit-surucu-kursiyerleri-e-sinav-basvuru-ve-uygulama-kilavuzu-2027/icerik/1810) (31.12.2026 güncellemesi) güncel olarak eklendi, 2026 eski kılavuz açıkça arşiv olarak işaretlendi. Sınav arşivi ve örnek ekranları ayrı tutulur. Soru kitapçığı/cevap anahtarı içerikleri APK içine kopyalanmadı.

## Doğrulama

Kurtarma birim senaryoları 8/8 (yanlış hash, symlink, eksik dosya, hak bilgisi belirsizliği, kısmi yayın dahil), resmî kaynak kimlik testleri 2/2 geçti. Android/Kotlin ve fiziksel cihaz ile gerçek PDF açma/e-sınav giriş testleri henüz yapılmadı. Canlı yayın, ana dal, imza veya CI çalıştırması değiştirilmedi.
