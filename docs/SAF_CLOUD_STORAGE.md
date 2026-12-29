# HayalOS bulut hedefleri ve doğrulama

## Kullanıcıya sunulan seçenekler

- **Google Drive kayıtları:** mevcut Google AuthorizationRequest, Drive scope ve doğrulanan resumable yükleme korunur. Google hesabı kullanıcının onayıyla bağlanır.
- **Google Drive şifreli ayar yedeği:** mevcut, yalnız `drive.appdata` kapsamlı gerçek API bağlantısı korunur. Artık upload yanıtı tek başına başarı değildir; dönen geçerli dosya kimliğiyle, aynı hesap yetkisi altında şifreli baytlar tekrar okunup aynılığı doğrulanır. API yanıtları işlem türüne göre byte sınırıyla okunur.
- **OneDrive, Dropbox, diğerleri:** yalnız Android'in belge sağlayıcısı olarak kullanıcıya yazılabilir klasör sunan kurulu ve oturumu açık uygulamalarda, sistemin gerçek klasör seçicisi ile erişilir. Ayrı doğrudan OAuth veya çalışmayan varsayılan servis uydurulmaz.
- **WebDAV:** mevcut HTTPS uç nokta, cihazda şifreli kimlik bilgileri ve digest doğrulaması korunur; sunucu ve kimlik bilgilerini kullanıcı girer.
- Google Cloud Drive API etkin olmalı; proje sahibinin Android OAuth istemcisinde `com.hayalos.launcher` paket adı ve yayımlanan imza sertifikasının SHA-1 parmak izi kayıtlı olmalı; mevcut `HAYALOS_GOOGLE_DRIVE_OAUTH_CLIENT_ID` yapılandırması gerektiğinde gerçek değer verilmelidir. Bu kaynak değişikliği hesap, istemci sırrı veya dış servis oluşturmaz, kayıtlı kimliği değiştirmez. Google Drive/OneDrive/Dropbox hesaplarına canlı bağlanma ve gerçek cihaz yükleme denemesi yapılmamıştır.

## SAF güvenli kapsam

Sistem belge ağacı seçicisiyle verilmiş exact `content://…/tree/…` ve kalıcı okuma+yazma izinleri şart. Klasörün sağlayıcı kimliği, ağacın belge kimliği ve yazılabilir klasör yeteneği doğrulanır. Sadece seçilen ağacın çocukları işlenir; tüm disk, ağ adresi veya e-posta/parola istenmez. Belge adları ve URI ilişkisinin yanı sıra yeni belge ID'sinin önceden bulunmadığı görülür. Sağlayıcı aynı isimde dosya döndürür, isim değiştirir, izni kaldırır veya dosyayı eksik okutur ise başarı bildirilmez. Okuma/işleme üst sınırları: klasör başına 12.000 belge, aktarım başına 2.000.000 çocuk satırı; her gerçek dosya okuması beklenen byte sayısıyla sınırlıdır.

- Kayıt önce yerelde bitirilir. Uzak yazma akışı kapatıldıktan sonra dosya tekrar açılır; aynı byte sayısı ve SHA-256 zorunlu. Olası HLS segmentleri önce, manifest sonra, tamamlanma işareti `title.txt` en son yazılır. Hedefte önceden aynı kayıt varsa yalnız bütün dosya listesi ve içerikleri eşleştiğinde başarı dönülür; eksik/farklı eski kayıt üzerine yazılmaz. Kaynak dosya değişirse kopya onaylanmaz.
- Hata veya iptalde yalnız bu işlemde yaratıldığı doğrulanan exact belge kimlikleri, hâlâ aynı üst klasörde ve aynı isimdeyse temizlenir; ortak üst klasörler, mevcut dosyalar, tanınmayan içerik, boş olmayan yeni klasör ve yerel kayıt silinmez. Sağlayıcı iptal ya da izin kaldırılması yüzünden temizliğe izin vermeyebilir; güvenli olmayan silme denenmez, yerel kayıt korunur.
- Otomatik şifreli ayar yedekleme mevcut şifreleme biçimini değiştirmez. Aynı SAF yardımcı katmanı ile hedef seçilir, yeni belge oluşturulur, gerçek şifreli veri tekrar okunur ve AES-GCM doğrulanan düz içerik de karşılaştırılır. Otomatik yedek kapatılınca hedef kaydı ve parola kaldırılır ve ilgili işler durdurulur. Başka kayıt hedeflerinin kullanabileceği ortak Android klasör izni otomatik geri alınmaz; dilersen cihazın belge/uygulama izinlerinden kaldırabilirsin.
- Kaynakta doğrudan Drive yükleme doğrulaması eklenmiştir; canlı Drive/Dropbox/OneDrive kota/oturum/sağlayıcı erişimi, internet, fiziksel TV ve yeniden başlatma testi ayrı kabul gerektirir. Bulut sağlayıcısının çevrimdışı önbelleği tekrar okutabildiği durumda bu, sağlayıcının belgeyi okunabilir olarak kabul ettiğini doğrular; uzak sunucuya eşitlemenin bittiğini garanti etmez.

Resmi Android SAF rehberi: https://developer.android.com/training/data-storage/shared/documents-files. Gerçek cihaz doğrulaması olmadan sağlayıcıya özel uyumluluk iddiası yoktur.
