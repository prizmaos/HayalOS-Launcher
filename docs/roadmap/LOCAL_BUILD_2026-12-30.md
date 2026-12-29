# HayalOS 30 Aralık 2026 yerel derleme kaydı

- Derlenen kaynak: `422f74dd636d5520e2c97f6ee44199c14782b635`.
- Yerel sürüm: 4.4.0-local.100034; versionCode 100034, applicationId com.hayalos.launcher, minSdk 26.
- JVM: 910 test, 280 suite, 0 failure/error. Debug APK ve Android instrumentation test Kotlin derlemesi başarılı.
- Release: R8 ayrı aşamada ve assembleRelease/lintVital başarıyla tamamlandı. APK 30,413,469 bayt; arm64-v8a, armeabi-v7a, x86, x86_64; ZIP bütünlüğü başarılı.
- APK SHA-256: cbafd57d15161697eb68319665165948e2f68ebe0e87828970d90bba4373ebae
- v2 imza doğrulandı; eski sertifika SHA-256: 89ad589c3971e726de2d11501e6e68655df16c265fdde70c7f9b92d662db8a3f.
- 143 Python, 22 Node, 46 launcher regresyonu, 5 referans yerleşim kontrolü ve PWA 63 statik kontrolü başarılı (farklı kontrol aileleri).
- Gerçek Android 13/TV çalıştırma ve fiziksel Mi Box/sağlayıcı kabulü henüz doğrulanmadı. Bu APK kişisel test içindir; otomatik güncelleme yayını yapılmadı.
- GitHub Actions ücretsiz kullanım kotası dolu. Kaynak aktarımı push CI tetiklemeden kaydedildi; kota açıldığında resmi runtime/TV ve yayın kapıları normal şekilde çalıştırılmalı. 
