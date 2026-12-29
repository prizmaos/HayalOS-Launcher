# HayBook gerçek PDF içindekiler ve sesli kitap bölümleri

## PDF component (B07/BX13)

- `IPdfText` AIDL mevcut 4 işlem sırası korunur; yeni `outlineDocument(sessionId)` en sona eklenir. İmzalı PDF component sürüm kodu 3; eski imzalı v2 mevcut PDF metin çıkarma işlerinde yetkili kalır. İçindekiler çağrısı yalnız aynı HayalOS imzalı v3'te çalışır ve eski/uyumsuz Binder yöntemi güvenli biçimde hata olarak gösterilir.
- Aynı component oturumuna aynı Binder UID ve imza şartı, read-only local PDF descriptor, 120 MiB mevcut PDF dosya sınırı, en çok iki oturum ve kapatma/idle temizlik mekanizması korunur. Okuma için yeni ağ izni, URL, işlemci talimatı veya APK çalıştırma eklenmedi.
- PDFBox'ın gerçek COS outline/destination ve page tree nesneleri kullanılır. Recursive page/name tree API'si yerine sınırlandırılmış iteratif identity-dedup tarama: 100.000 sayfa, 120.000 sayfa ağacı düğümü, 4.096 isim ağacı düğümü, 8.192 isim çifti, 2.048 outline düğümü, 12 seviye, 256 sonuç, 180 karakter başlık, 192 KiB Binder cevap. Gerçek yerel page dictionary ve standart PDF destination türü olmadan sayfa hedefi kabul edilmez. Doğrudan ve yerel isimli hedefler desteklenir; dış bağlantı, uzak sayfa sayısı, JavaScript, Launch ve GoToR çalıştırılmaz veya geri verilmez. Bozuk/cyclic/kısmi sayfa ağacı yanlış sayfa indeksine çevrilmez. Başlığı/hedefi çözülemeyenler atlanır; liste yoksa başlık uydurulmaz.
- Launcher aynı iç HayBook kaydı, canonical dosya kapsamı, uzunluk/değişim zamanı, Ana profil ve gerçek Android PdfRenderer sayfa sayısı ile doğrular. İşlem görünür mevcut PDF için kullanıcı tuşuyla, yerel olarak çalışır. Sonuç yalnız kullanıcı tıklayınca sıfır tabanlı doğrulanmış sayfa indeksine gider. Okuma konumu veya PDF otomatik değişmez. İzin/kitap/profil değişirse sonuç kullanılmaz; binding ve oturum finally kapatılır.
- `HayalComponents.isInstalled(PDF)` imzalı v2 veya v3 metin çıkarma uyumluluğunu korur; `pdfOutlineAvailable` yalnız imzalı exact v3. Kullanıcının açık isteğiyle mevcut bileşen kurulum sayfası v2'den v3'e yükseltebilir; APK doğrulaması yeni requiredVersion=3 ile imza, hash ve mimariyi denetler. Yeni component APK'nın imzalı olarak yayımlanması ve dağıtım metadata/hash'inin tekrar oluşturulması daha sonraki derleme/yayın aşamasının şartıdır. Bu kaynak paketinde component APK derlenmemiş veya yayımlanmamıştır.

## Yerel ses dosyası bölümleri

Mevcut Media3 **1.11.1** gerçek `androidx.media3.extractor.metadata.Chapter` erişimi kullanılır. Kütüphaneye zaten alınmış yerel MP3 ID3 CHAP veya MP4/M4A/M4B Nero/QuickTime bölüm metadata'sı, mevcut ExoPlayer'ın seçili audio track Format.metadata nesnesinden okunur; başka oynatıcı veya ayrı dosya parser'ı başlatılmaz. Bir dönemli gerçek mevcut dosyanın exact local URI'si ve Timeline.Window.positionInFirstPeriodUs zaman farkı kontrol edilir. Ana profil ve aktif kitap/foreground desteği olmadan gösterim/atlama yapılmaz. 2.048 metadata/track girdisi ve 512 bölüm üst sınırı; gizli/çakışan/geçersiz işaretler atlanır, bilinmeyen başlık veya bitiş bilgisi uydurulmaz. Aktif bölüm yalnız gerçek bitiş zamanı mevcutsa belirtilir. Seçilen gerçek başlangıca atlama mevcut seek fonksiyonunu kullanır; oynatıcının gerçek seek/duration desteği tekrar kontrol edilir. Metadata yoksa dürüst açıklama ve mevcut zaman çizelgesi korunur.

## Reader bağlantısı

- `HayBookPdfOutlinePanel(book, active=foreground&&!busy, isCurrent={...}, onPage={target -> if(target in 0 until total) jump(target)})`: PDF dialog içinde sıfır tabanlı sayfa hedefi.
- `HayBookMetadataChapters(player,book,pos,duration,seekable,foreground&&current(),isCurrent={...},onSeek={seekActual(it)})`: mevcut audio timeline sonrası, aynı oyuncu ve aynı seek fonksiyonu.
- İki hook ayrı HayBookPage çalışma dalının sahibiyle koordine edilmiştir; bu kaynak paketinde HayBookPage.kt değiştirilmemiştir.

PDF component için iki gerçek yerel in-memory PDFBox Android instrumentation testi, app için üç JVM politika testi eklenmiştir. Çalıştırılmamış testler başarı olarak sunulmaz. Fiziksel kabul: v2 metin çıkarma, v3 imzalı component kurma, gerçek yerel/isimli outline, harici eylem atlama, bozuk page tree, profil/kitap/yönelim değişikliğinde iptal, çevrimdışı test; MP3/M4A/M4B gerçek metadata ile atlama ve başlıksız metadata/no metadata dosyaları. Hiçbir telifli ses/PDF örneği dışarıdan alınmadı.

Birincil API belgeleri: PDFBox Android 2.0.27.0 kaynak kodu (TomRoush/PdfBox-Android), Media3 exact 1.11.1 Chapter API (https://github.com/androidx/media/blob/1.11.1/libraries/extractor/src/main/java/androidx/media3/extractor/metadata/Chapter.java).
