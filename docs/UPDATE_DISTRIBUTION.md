# HayalOS Güncelleme Merkezi — imzalı genel APK kanalı

## Neden güncelleme görünmüyordu?

Kaynak deposu `prizmaos/HayalOS-Launcher` özeldir. Yetkisiz GitHub istekleri özel depolarda HTTP 404 döndürür. 29 Aralık 2026 tarihli anonim kontrol, `releases/tags/latest` ve `releases/tags/v4.4.0-ci.100018` için 404 döndürdü. Bu, APK imzasının ya da sürüm numarasının bozuk olduğunu göstermez; normal TV'nin dağıtıma erişemediğini gösterir.

## Ayrı yayın deposu

- Genel APK deposu: `prizmaos/HayalOS-Updates`. Kaynak depo özel kalır. Yalnızca genel dağıtım için ayrılmış depo kullanılmalıdır; başka ürünün güncelleme deposu kullanılmamalıdır.
- Cihazın sabit metaveri adresi: `https://api.github.com/repos/prizmaos/HayalOS-Updates/releases/tags/latest`
- Alias başlığı: `HayalOS 4.4.0-ci.<numara>`; uygulama bundan değişmez `v4.4.0-ci.<numara>` sürümünü çözümler.
- Doğrudan APK: `https://github.com/prizmaos/HayalOS-Updates/releases/download/v4.4.0-ci.<numara>/HayalOS-4.4.0-ci.<numara>.apk`; ABI'ye uygun imzalı alternatifler de aynı sürümde bulunur.
- Yalnızca **genel dağıtımı onaylanmış, kalıcı imzalı** beş APK yüklenir. Kaynak ağacı, özel notlar, debug APK, arşiv, erişim anahtarları veya imzalama dosyaları aktarılmaz. GitHub'un otomatik oluşturduğu kaynak arşivi sadece ayrı genel depo başlangıç dosyalarını içerir.
- Uygulama HTTPS, tam depo/sürüm/dosya adresi ve SHA-256, boyut, paket kimliği, kurulu uygulamadan büyük versionCode ve kurulu imzayla aynı sertifikayı zorunlu tutar. Android kurulum onayı kaldırılmaz.

## İmzalı yerel acil sürümden geçiş

30 Aralık 2026'da dağıtılan `4.4.0-local.100035` APK'sının Android versionCode değeri 100035'tir. Yeni resmî CI serisi 101000 + GITHUB_RUN_NUMBER (Android versionCode: bu sıra + 9) kullanır; böylece yerel acil sürüm de OTA'dan daha yeni sürüme yükseltilebilir. Yerel APK'yı CI etiketiyle yeniden adlandırmak gerekmez ve yapılmamalıdır. Tarihî artefaktlar doğrulanabilir, ancak yeni yayın beş ABI ve çalışma zamanı testlerinin tüm güvenlik kapılarından geçmelidir.

## İlk yapılandırma (depo sahibi)

1. Ayrı **genel**, kaynak kodu içermeyen ve başlangıç dalı bulunan `prizmaos/HayalOS-Updates` deposu oluşturulur (sadece kısa dağıtım açıklaması).
2. Bu ayrı depoya sınırlı fine-grained Contents: Read and write anahtarı, **özel kaynak deposunun Actions Secrets** bölümüne `HAYALOS_PUBLIC_RELEASE_TOKEN` adıyla eklenir. Cihaza, APK'ya, kaynak dosyaya veya genel depoya konmaz. Var olan özel kaynak token'ıyla karıştırılmaz.
3. Yeni kodun derlemesi mevcut özgün imza, ABI, Android çalışma zamanı, birebir APK SHA-256 ve aynı commit Android TV testlerinden geçmelidir. Workflow, doğrulanmış özel yayından sonra bu ayrı genel kanala yalnızca beş imzalı APK'yı aktarır. Her yüklenen dosyanın boyut/digest bilgisi tekrar doğrulanır; farklı mevcut dosyanın üzerine yazılmaz. Alias yalnızca tam doğrulama sonrasında güncellenir; eski sürüm yeni sürümün üzerine yazılamaz.
4. Anahtar tanımlanmamışsa workflow genel aktarımın yapılandırılmadığını açıkça yazar; özel imzalı yayın korunur. Başarılı genel dağıtım iddiası ancak anonim metaveri ve APK indirimi doğrulandıktan sonra yapılabilir.
5. Önceden kurulu 100018 ve daha eski APK'lar yeni genel kanal adresini bilmez. Kullanıcıya imzası aynı olan yeni APK bir kez güvenli bağlantıdan kurdurulur (eskisini kaldırmadan). Sonraki sürümler Güncelleme Merkezi içerisinden anahtarsız alınabilir. Eski kurulumlarda yetkili cihaz okuma anahtarı zaten tanımlıysa özel güncelleme akışı korunur; anahtar silinince yeni genel kanal seçilir. Debug sürümü özel kanalda kalır.
6. Cihazda denetim: Güncelleme Merkezi → Kontrol et → yeni sürüm ve notlar → Güncelle → indirme ve SHA-256/imza doğrulaması → Android onayı → aynı paket ve ayarlar korunarak yeni sürüm. Fiziksel Mi Box/Android TV'de ayrıca doğrulanmalıdır.

## Durum

Bu belge ve istemci/publisher değişikliği canlı genel depo, secret veya yayın oluşturmaz. Genel uç noktanın erişimi ve gerçek cihaz güncellemesi ayrıca doğrulanmadan bu iş tamamen bitmiş sayılmaz.
