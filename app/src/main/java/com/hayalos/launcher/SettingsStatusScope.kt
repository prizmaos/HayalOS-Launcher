package com.hayalos.launcher

/** Filter only the actual collected setting status, not words in a description. */
internal enum class SettingsStatusScope(val label:String) {
    ALL("Tümü"), READY("İşleme hazır"), BLOCKED("Ön koşul"), ON("Açık"), OFF("Kapalı");
    fun matches(value:String):Boolean=when(this){
        ALL->true
        READY->value!="Ön koşul"
        BLOCKED->value=="Ön koşul"
        ON->value=="Açık"
        OFF->value=="Kapalı"
    }
}
