# HayalOS-Launcher güncellemeleri

## Cihaz kurulumu

1. [Resmi imzalı sürümü](https://github.com/prizmaos/HayalOS-Launcher/releases/tag/latest) indir. Farklı imzalı kurulumun üzerine yükleme yapma. Uygulamayı kaldırmak yerel verileri silebilir.
2. Kaynak depo özeldir. Henüz doğrulanmış genel APK dağıtım adresi yapılandırılmamıştır; normal kullanıcılara kaynak depo token'ı dağıtılmaz.
3. Yalnız yetkili depo sahibi kendi cihazında test etmek isterse GitHub'dan yalnız yeni depoya Contents → Read-only izinli, kısa süreli fine-grained token oluşturabilir. Güncelleme Merkezi → Ayarlar → GitHub erişimi (depo sahibi) alanına gir. Eski depoya ait kayıtlı anahtar otomatik kullanılmaz. Anahtarı sohbete, APK'ya, kaynak koda veya loglara yazma. Anahtar Android Keystore ile şifreli saklanır; istediğinde silebilirsin.
4. Kurulum Android onayı gerektirir. APK paketi, sürüm, ABI, boyut, SHA-256 ve kurulu uygulamanın imzası doğrulanır. Kimlik bilgisi yalnız resmi GitHub API isteğine gider, CDN yönlendirmelerine eklenmez.

## Yayın sırası

`main` üzerindeki Android değişiklikleri otomatik yayımlanır. Seçili bir dal için depo sahibi Actions → HayalOS → Run workflow üzerinden `publish` seçeneğiyle yayın isteyebilir. Aynı commit için HayalOS Android Tests başarılı olmalıdır. PR tek başına yayın yapmaz.

- Kalıcı HayalOS sertifikası SHA-256 `89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f`. GitHub Secrets içindeki mevcut imzalama değerleri kullanılır.
- `latest` ve `latest-debug` başlıkları sürümü gösterir. APK dosyası numaralı `v4.4.0-ci.N` veya `v4.4.0-debug.N` etiketinden indirilir. Ses, çeviri ve OCR bileşenleri `hayalos-components-v1` etiketindedir.
- HTTP 401/403 durumunda cihazın erişim iznini, 403/429 için API kotasını, 404 için hem erişimi hem yayının gerçekten oluşup oluşmadığını kontrol et. HTTP 404 güncel sürüm olduğu anlamına gelmez.

## APK ve isteğe bağlı içerik

- Beş release çıktısı için `./gradlew -PhayalAbiSplits=true assembleRelease` çalıştır. Kalıcı imza yalnızca mevcut mevcut HayalOS anahtarıyla oluşturulur. Son eki olmayan dosya evrenseldir. Diğer dosyalarda `armeabi-v7a`, `arm64-v8a`, `x86` veya `x86_64` son eki vardır. Tek APK kur. Eski sürümden geçişte uygulamayı silme.
- Güncelleyici Android'in bildirdiği işlemci sırasına uyar. Uyumlu sürüm yoksa evrensel dosyayı kullanır. Tüm çeşitler aynı sürüm kodunu ve imzayı taşır. Debug güncellemesi evrenseldir. Sıkıştırılmış yerel kitaplıklar kurulumda açıldığı için indirme boyutu ile cihazdaki alan kullanımı farklıdır.
- HayCast ve WebRTC ana APK'dadır. Kurulum ekranından veya özelliğe ilk girişte ses tanıma, çeviri ve OCR bileşenleri ayrı ayrı kurulabilir. Her biri kalıcı HayalOS imzasını ve Android onayını gerektirir. Çeviri modelleri bileşenin özel alanında saklanır. Önceki sürümde indirilmiş modeller için yeniden indirme gerekebilir. OCR sayfa görüntüsünü ağ üzerinden göndermez.
- HayBook kataloğunda **Tam kitabı indir** seçimiyle yalnızca ilgili kitap alınır. Önceden kurulan kitaplar yerinde kalır. Özel resmi depoda `haybook-editions-v1` altında #25 baskıları bulunur. İlk yayında doğrulanmış #25 APK'sından çıkarılır. Her kitap APK içindeki SHA-256 ile karşılaştırılır. Arşive erişim yoksa mevcut Gutenberg ve Vikikaynak kaynakları kullanılabilir.

## Depo geçişi ve sürüm kimliği

- Eski yataypak/HayalOS-Launcher ve latest erişimi 404; yeni özel prizmaos/HayalOS-Launcher'da bu değişiklik öncesi yalnız latest-pwa yayın kaydı vardı. APK yayınını garanti eden aynı commit Android TV testleri, Android 13 release runtime + SHA-256 ve eski sertifika pin'i korunur.
- Uygulamanın yeni GitHub CI derleme sıra numarası 101000 + GITHUB_RUN_NUMBER, Android versionCode = 9 + bu sıra numarasıdır. APK adı, release etiketi ve kanal başlığı aynı sıra numarasını kullanır. Actions artifact adları ham run numarasını korur. Önceki bilinen 3433, GitLab 10000+CI_PIPELINE_IID, önceki 100000+GitHub run serisi ve yerelde dağıtılan imzalı 100035 APK'sından yükseltme için tasarlanmıştır; cihazda fiilen kurulu versionCode ve imza yine kontrol edilir. Aynı CI run'ın yeniden denenmesi aynı sürüm kimliğini kullanır; değişik run yeni numara alır, sınır aşımı reddedilir.
- İsteğe bağlı HayBook tam baskılarının eski APK #25 kaynağı kayıp olabilir. Baskı hash doğrulaması değişmedi; ayrı yayın işi başarısızlığını açıkça raporlar, imzalı uygulama ve latest kanalına engel olmaz.
- Eski kurulu APK yalnız kayıp eski URL'yi biliyorsa ona değişikliği kendiliğinden iletmek mümkün değildir. Önce testleri geçen, aynı sertifikalı ve daha yüksek versionCode'lu APK bir kez Android yükleme ekranı ile mevcut kurulum üzerine yüklenir; uygulama silinmez. İmza/sürüm farklıysa durulur.
- Genel kullanıcı için kalıcı, doğrulanmış, yalnız yayın dosyalarını sunan HTTPS dağıtım adresi gerekir (özel kaynak kodu/depo kimlik bilgisi açılmadan). Uygulama kurulumu her zaman Android sistem onayıyla gerçekleşir. Bu değişiklik yeni genel sunucu oluşturmamış, kaynağın gizliliğini değiştirmemiş ve imzalı APK yayımlamamıştır.
