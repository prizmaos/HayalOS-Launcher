package com.hayalos.launcher

/** Only launcher-observed local safety findings; an Android app category is never proof of criticality. */
internal object NotificationCriticalPolicy {
    val LOW_STORAGE_BYTES=128L*1024*1024
    data class Finding(val title:String,val detail:String,val route:String)
    fun actual(safeMode:Boolean?,freeBytes:Long?):Finding? = when{
        safeMode==true->Finding("HayalOS güvenli başlangıç etkin","Yerel çökme kurtarma modu etkin; sistem sağlığına bak.","perf")
        freeBytes!=null&&freeBytes>=0L&&freeBytes<LOW_STORAGE_BYTES->Finding("Dahili depolama kritik az","Android ölçümü: "+(freeBytes/(1024L*1024L))+" MiB boş.","storage_overview")
        else->null
    }
}
