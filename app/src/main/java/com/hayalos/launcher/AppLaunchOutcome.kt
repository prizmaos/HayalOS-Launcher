package com.hayalos.launcher

internal enum class AppLaunchOutcome(val title:String,val detail:String) {
    REQUESTED("Açılış istendi","Android uygulamayı başlatma isteğini kabul etti."),
    NO_ENTRY("Açılış ekranı bulunamadı","Android görünür ve başlatılabilir bir etkinlik bulamadı. Uygulama kaldırılmış, devre dışı veya cihazla farklı şekilde uyumlu olabilir."),
    BLOCKED("Android açılışı engelledi","Cihazın güvenlik veya uygulama izinleri başlatmaya izin vermedi."),
    FAILED("Başlatma tamamlanamadı","Android açılış isteği sırasında hata döndürdü. Yeniden deneyebilir veya uygulama bilgilerine bakabilirsin.");
    val canRecover get()=this!=REQUESTED
}
