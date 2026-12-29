package com.hayalos.launcher

import kotlin.math.roundToInt

/** Closed vocabulary: never enumerate raw preferences, credentials, PINs or media/source data. */
internal object HayTvSettingsDiagnosticsPolicy {
    data class Descriptor(val key:String,val name:String,val default:Any,val valid:(Any)->Boolean,val label:(Any)->String)
    data class Row(val key:String,val label:String,val raw:Any?,val changed:Boolean,val currentLabel:String,val defaultLabel:String)
    data class Change(val key:String,val previous:Any)
    private fun integer(key:String,name:String,value:Int,range:IntRange,unit:String)=
        Descriptor(key,name,value,{ it is Int && it in range },{ "$it $unit" })
    private fun floating(key:String,name:String,value:Float,low:Float,high:Float,label:(Float)->String)=
        Descriptor(key,name,value,{ it is Float && it.isFinite() && it in low..high },{ label(it as Float) })
    private fun choice(key:String,name:String,value:Any,options:Map<out Any,String>)=
        Descriptor(key,name,value,{ it in options },{ options[it] ?: "Geçersiz" })
    private fun flag(key:String,name:String,value:Boolean)=choice(key,name,value, mapOf(true to "Açık",false to "Kapalı"))
    val descriptors = listOf(
        integer("controls_hide_seconds","Kontrolleri gizleme",8,0..60,"sn"),
        integer("seek_seconds","İleri / geri sarma",10,5..60,"sn"),
        choice("player_aspect_mode","Görüntü oranı",0,mapOf(0 to "Sığdır", 1 to "Yakınlaştır", 2 to "Doldur")),
        choice("info_panel_position","Bilgi paneli konumu","left",mapOf("left" to "Sol","right" to "Sağ","bottom" to "Alt")),
        floating("info_panel_scale","Bilgi paneli boyutu",1f,.8f,1.2f){ "${(it*100).roundToInt()}%" },
        floating("subtitle_text_size","Altyazı boyutu",18f,12f,32f){ "${it.roundToInt()} sp" },
        choice("subtitle_background_percent","Altyazı zemini",0,HayTvSubtitleAppearance.backgrounds.associateWith { "%$it" }),
        choice("subtitle_edge","Altyazı kenarı","outline",mapOf("outline" to "Kontur","shadow" to "Gölge","none" to "Kapalı")),
        choice("subtitle_bottom_percent","Altyazı alt boşluğu",8,HayTvSubtitleAppearance.bottoms.associateWith { "%$it" }),
        choice("subtitle_font","Altyazı yazı tipi","default",mapOf("default" to "Standart","bold" to "Kalın","mono" to "Tek aralıklı")),
        flag("radio_screen_off","Radyo ekranını karart",false),
        flag("start_with_favorites","Favorilerle başlat",false),
        flag("night_volume_enabled","Gece ses sınırı",false),
        integer("night_volume_limit","Gece ses yüzdesi",25,10..50,"%"),
        flag("quality_highest","En yüksek kalite tercihi",false),
        flag("resume_enabled","Kaldığı yerden devam",true),
        flag("keep_vod_controls","Film/dizi kontrolleri açık",false),
        flag("touch_gestures","Dokunma hareketleri",true),
        flag("remember_catalog_category","Katalog kategorisini hatırla",false)
    )
    fun rows(values:Map<String,*>):List<Row> = descriptors.map { d ->
        val raw = values[d.key]
        val value = raw ?: d.default
        Row(d.key,d.name,raw,raw != null && raw != d.default,
            if(d.valid(value))d.label(value) else "Geçersiz değer",d.label(d.default))
    }
    fun canReset(expected:Row,current:Any?):Boolean =
        descriptors.any{it.key==expected.key} && expected.changed && current!=null && current==expected.raw
    fun canUndo(key:String,previous:Any,alreadySet:Boolean):Boolean =
        !alreadySet && descriptors.any{it.key==key && it.valid(previous) && previous!=it.default}
}
