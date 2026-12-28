package com.hayalos.launcher

/** App-reported Android notification categories. Not a priority, urgency or safety guarantee. */
object NotificationCategoryPolicy {
    enum class Group(val label:String){
        COMMUNICATION("Mesaj / e-posta / sosyal"), CALL("Arama"), REMINDER("Alarm / takvim / hatırlatıcı"),
        SYSTEM("Sistem / hata / durum"), PROMOTION("Tanıtım / öneri"), OTHER("Diğer / kategorisiz")
    }
    fun classify(raw:String?):Group=when(raw){
        "msg","email","social"->Group.COMMUNICATION
        "call","missed_call"->Group.CALL
        "alarm","reminder","event"->Group.REMINDER
        "sys","err","status","service","progress","sys_health"->Group.SYSTEM
        "promo","recommendation"->Group.PROMOTION
        else->Group.OTHER
    }
    fun <T> filter(rows:List<T>,group:Group?,category:(T)->Group):List<T> = if(group==null)rows else rows.filter{category(it)==group}
    fun decode(names:Set<String>)=Group.entries.filter{it.name in names}.toSet()
}
