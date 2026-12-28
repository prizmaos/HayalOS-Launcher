# E14 — HayCast giriş yaşam döngüsü (PW08/CX02, kısmi)
- Komut kuyruğu, bağlantı kesilince / unutulunca, pencere odağı kaybolunca, sayfa gizlenince veya Kumanda izni kaldırılınca nesil değiştirir. Aynı TV ve token geri gelse de eski kuyruk yürütülmez. Yeni geçerli komutlar çalışmaya devam eder; eski sonuçlar bağlantı durumunu değiştirmez.
- Dokunmatik yüzeyin bekleyen tek/çift tıklama ve uzun basma zamanlayıcıları ile kumanda tekrarları temizlenir. Aktif işaretçi yakalaması kaybolursa bekleyen giriş temizlenir; normal pointerup sonrası tek tıklama korunur.
- PWA v84, gömülü APK ve relay shell kaynakları birebir aynı. Henüz dağıtım yok.
- Test: dört yeni Node giriş yaşam döngüsü testi önce başarısız, sonra başarılı; toplam 22 HayCast Node testi, 63 statik kumanda kontrolü, 46 launcher regresyonu, JavaScript sözdizimi başarılı.
- Sınır: TV'ye önceden ulaşan bir komut geri alınamaz; beklenen eski komutlar gönderilmez. Mevcut Android analog 750 ms watchdog korunur; fiziksel gamepad nötrleşmesi / ağ kopma senaryoları gerçek cihazda henüz doğrulanmadı. Android APK derleme ve fiziksel test bu aşamada yapılmadı.
