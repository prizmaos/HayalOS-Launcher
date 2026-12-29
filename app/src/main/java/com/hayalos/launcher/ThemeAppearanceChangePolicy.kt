package com.hayalos.launcher

/** Raw values include inheritance markers, so undo can restore absence and false exactly. */
internal object ThemeAppearanceChangePolicy {
    data class FieldState(val value:Int?, val marker:Boolean?)
    data class Field(val key:String,val before:FieldState,val target:Int){
        val component get()=key.substringBeforeLast('.')
        val after get()=FieldState(target,true)
        val changed get()=before!=after
    }
    data class Review(val themeId:String,val fields:List<Field>){
        val changes get()=fields.filter { it.changed }
        val components get()=changes.map { it.component }.distinct()
        val requestedValues get()=fields.associate { it.key to it.target }
    }
    data class Undo(val themeId:String,val fields:List<Field>)

    private fun validTheme(themeId:String)=themeId.matches(Regex("[a-zA-Z0-9_-]{1,100}"))

    private fun state(raw:Map<String,*>,themeId:String,key:String):FieldState?{
        val name="$themeId::$key"
        val value=raw[name]
        val marker=raw[name+"_explicit"]
        if(raw.containsKey(name) && (value !is Int || !ThemeAppearancePresetPolicy.validValue(key,value)))return null
        if(raw.containsKey(name+"_explicit") && marker !is Boolean)return null
        return FieldState(value as? Int,marker as? Boolean)
    }

    fun review(themeId:String,raw:Map<String,*>,values:Map<String,Int>):Review?{
        if(!validTheme(themeId)||!ThemeAppearancePresetPolicy.validValues(values))return null
        val rows=mutableListOf<Field>()
        for((key,target) in values.toSortedMap()){
            val before=state(raw,themeId,key)?:return null
            rows.add(Field(key,before,target))
        }
        return Review(themeId,rows)
    }

    /** A stale dialog cannot overwrite changed appearance data, even its explicit markers. */
    fun selected(review:Review,raw:Map<String,*>,components:Set<String>):Undo?{
        if(components.isEmpty()||!review.components.toSet().containsAll(components))return null
        if(ThemeAppearanceChangePolicy.review(review.themeId,raw,review.requestedValues)!=review)return null
        val selected=review.changes.filter{it.component in components}
        return Undo(review.themeId,selected).takeIf(::validUndo)
    }

    fun validUndo(undo:Undo):Boolean=validTheme(undo.themeId) &&
        undo.fields.isNotEmpty() && undo.fields.size<=ThemeAppearancePresetPolicy.MAX_VALUES &&
        undo.fields.map{it.key}.distinct().size==undo.fields.size &&
        undo.fields.all { field ->
            field.changed && ThemeAppearancePresetPolicy.validValue(field.key,field.target) &&
                (field.before.value?.let { ThemeAppearancePresetPolicy.validValue(field.key,it) } != false)
        }

    /** Unrelated manual changes are preserved; a touched field changed afterward prevents undo. */
    fun canUndo(undo:Undo,raw:Map<String,*>):Boolean=
        validUndo(undo)&&undo.fields.all{state(raw,undo.themeId,it.key)==it.after}

    fun propertyLabel(key:String):String=when(key.substringAfterLast('.')){
        "background"->"Arka plan";"foreground"->"Ön renk";"border"->"Çerçeve rengi";"shadowColor"->"Gölge rengi";"glowColor"->"Işık rengi"
        "radius"->"Köşe";"width"->"Genişlik";"height"->"Yükseklik";"shadow"->"Gölge";"glow"->"Işık";"animation"->"Hareket"
        "font"->"Yazı tipi";"iconPack"->"İkon paketi";"backgroundPack"->"Arka plan paketi";"borderWidth"->"Çerçeve kalınlığı"
        "textSize"->"Yazı boyutu";"overlay"->"Katman";"artworkFit"->"Görsel sığdırma";"artworkPositionX"->"Görsel yatay konum";"artworkPositionY"->"Görsel dikey konum"
        "textAlignment"->"Yazı hizası";"textPositionY"->"Yazı konumu";"textPadding"->"Yazı boşluğu";"titleAlignment"->"Başlık hizası"
        "subtitleAlignment"->"Alt yazı hizası";"titleTextSize"->"Başlık boyutu";"subtitleTextSize"->"Alt yazı boyutu";"borderStyle"->"Çerçeve stili"
        "titlePositionY"->"Başlık konumu";"subtitlePositionY"->"Alt yazı konumu";"artworkZoom"->"Görsel yakınlığı"
        else->key.substringAfterLast('.')
    }
    fun valueLabel(key:String,value:Int):String=
        if(key.substringAfterLast('.') in setOf("background","foreground","border","shadowColor","glowColor"))
            "#"+value.toUInt().toString(16).padStart(8,'0').uppercase(java.util.Locale.ROOT)
        else "Seçenek "+value
    fun beforeLabel(field:Field):String{
        val value=field.before.value?:return "Değer kaydı yok"
        return when(field.before.marker){
            false->valueLabel(field.key,value)+" (miras)"
            null->valueLabel(field.key,value)+" (eski kayıt)"
            true->valueLabel(field.key,value)
        }
    }
}
