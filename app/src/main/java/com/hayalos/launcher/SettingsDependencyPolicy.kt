package com.hayalos.launcher

/** Only relationships confirmed against actual backing preference and module paths.
 * Preference values are preserved; this policy never toggles parent modules.
 */
internal object SettingsDependencyPolicy {
    data class Facts(val player:Boolean,val cast:Boolean,val headsUp:Boolean,val previewBody:Boolean,val driveConfigured:Boolean,val automaticUpdates:Boolean=true,val scheduledBackup:Boolean=true)
    private val notificationChildren=setOf("Player odak modu","Bildirim sessiz saatleri","Bildirim kartı kategorileri","Bildirim kartı süresi","Bildirim uygulama simgesi",
        "Bildirim metin önizlemesi","Bildirim kartı konumu","Bildirim kartı saydamlığı","Bildirim kartı boyutu","Bildirim metin satır sınırı")
    fun blockReason(tab:Int,title:String,f:Facts):String?=when{
        tab==21&&!f.player -> "HayPlayer modülü kapalı. Modül merkezinden etkinleştir."
        tab==18&&!f.cast -> "HayCast modülü kapalı. Modül merkezinden etkinleştir."
        tab==10&&title in notificationChildren&&!f.headsUp -> "Ekran üstü bildirim kartı kapalı. Önce onu aç."
        tab==10&&title=="Bildirim metin satır sınırı"&&!f.previewBody -> "Bildirim metin önizlemesi kapalı."
        tab==10&&title=="Player odak modu"&&!f.player -> "HayPlayer modülü kapalı."
        tab==12&&title in setOf("Güncelleme kontrol sıklığı","Yalnızca Wi-Fi ile denetle","Yeni sürüm bildirimi","Uygulama açılışında kontrol")&&!f.automaticUpdates ->
            "Otomatik güncelleme kontrolü kapalı. Tercihler korunur."
        tab==13&&title=="Yedekleme sıklığı"&&!f.scheduledBackup -> "Otomatik şifreli yedekleme için önce yazılabilir klasör seç."
        tab==13&&(title in setOf("Google Drive appData bağlantısı","Drive yedeklerini listele","Drive’a şifreli yedek yükle")||title.startsWith("Drive yedeği:"))&&!f.driveConfigured ->
            "Google Drive OAuth yapılandırması gerekli. Yerel ve şifreli klasör yedeği ayrı çalışır."
        else -> null
    }
}
