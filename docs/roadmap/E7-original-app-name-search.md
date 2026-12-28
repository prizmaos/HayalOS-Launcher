# E7 — Özel uygulama adı ile gerçek uygulama kimliğini birlikte ara (AP03)

- Mevcut HayalOS yeniden adlandırma özelliği korunur; cihazdaki uygulama veya
  paket değiştirilmez. `TvApp.originalLabel` yalnız kurulu uygulamadan okunan
  etiketi saklar; kullanıcıya ait özel görünür ad `label` olarak kalır.
- HayApps, ana uygulama araması ve grup üyesi seçicisinde özgün/yeni ad,
  paket adı ve tür birlikte aranır. Türkçe karakter farkları ve birden fazla
  kelime çalışır. Arama sırasında alaka sırası kullanılır; eşit puanda
  mevcut sıra, boş sorguda kullanıcının mevcut sıralama ayarı korunur.
- Film/Dizi ve TV/Canlı sağlayıcı kategorileri artık kullanıcı takma adına
  göre kaymaz; kurulu uygulama etiketi ve paket adı kullanılır.
- Yeniden adlandırma penceresinde, işlem panelinde ve genel arama kartlarında
  özgün ad gösterilir. Arama yalnız daha önce izin verilmiş/görünür listedeki
  öğeleri değerlendirir, gizli/çocuk profili kısıtlarını kaldırmaz.
- 3 yeni JVM testi (toplam AppSearchPolicyTest 6): isimler arası eşleştirme,
  alaka sırası ve eşitlerde kararlılık, gerçek sağlayıcı kimliği. Android arama
  ekranı testi: özgün/takma ad araması ve açık tıklamadan önce uygulamanın
  başlatılmaması. Fiziksel cihaz testi ayrıca gereklidir.
