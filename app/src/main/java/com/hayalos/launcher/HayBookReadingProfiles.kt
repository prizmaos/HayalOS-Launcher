package com.hayalos.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class HayBookReadingStyle(val font:Int,val spacing:Int,val theme:Int,val texture:Int,val brightness:Float,val serif:Boolean,val doublePage:Boolean,val tracking:Boolean){
    fun normalize()=copy(font=font.coerceIn(12,32),spacing=spacing.coerceIn(2,12),theme=theme.coerceIn(0,3),texture=texture.coerceIn(0,2),brightness=brightness.takeIf{it.isFinite()}?.coerceIn(.4f,1f)?:1f)
}
internal object HayBookReadingProfiles {
    const val MAX_RECORDS=64
    private const val KEY="reading_styles"
    private data class Record(val id:String,val style:HayBookReadingStyle)
    val presets=listOf(
        "Gündüz" to HayBookReadingStyle(18,5,1,2,1f,true,true,true),
        "Sakin gece" to HayBookReadingStyle(20,7,2,2,.55f,true,false,true),
        "Kâğıt klasik" to HayBookReadingStyle(17,5,0,0,.9f,true,true,true),
        "Büyük yazı" to HayBookReadingStyle(30,9,1,2,.95f,false,false,true),
        "Çocuk odası" to HayBookReadingStyle(24,8,1,1,1f,false,false,true),
        "Mavi çalışma" to HayBookReadingStyle(21,6,3,2,.8f,false,false,true)
    )
    fun allowed(c:Context)=HayalSections.enabled(c,"book")&&AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun prefs(c:Context)=c.getSharedPreferences("haybook_reading_profiles_v1",Context.MODE_PRIVATE)
    private fun validId(id:String)=id.matches(Regex("[A-Za-z0-9_-]{1,80}"))
    private fun records(c:Context):List<Record>?{
        if(!allowed(c))return null
        return runCatching{
            val raw=prefs(c).getString(KEY,"[]")?:"[]";require(raw.length<=32000)
            val array=JSONArray(raw);require(array.length()<=MAX_RECORDS)
            val result=(0 until array.length()).map{i->
                val obj=array.getJSONObject(i);val id=obj.getString("id");require(validId(id))
                val style=HayBookReadingStyle(obj.getInt("font"),obj.getInt("spacing"),obj.getInt("theme"),obj.getInt("texture"),obj.getDouble("brightness").toFloat(),obj.getBoolean("serif"),obj.getBoolean("double"),obj.getBoolean("tracking"))
                require(style==style.normalize());Record(id,style)
            }
            require(result.map{it.id}.distinct().size==result.size);result
        }.getOrNull()
    }
    @Synchronized fun read(c:Context,bookId:String):HayBookReadingStyle?=records(c)?.singleOrNull{record->record.id==bookId}?.style
    @Synchronized fun save(c:Context,bookId:String,style:HayBookReadingStyle):Boolean{
        if(!allowed(c)||!validId(bookId)||HayBookLibrary.books(c).none{record->record.id==bookId})return false
        val current=records(c)?:return false
        val next=current.filterNot{record->record.id==bookId}+Record(bookId,style.normalize())
        if(next.size>MAX_RECORDS)return false
        return write(c,next)
    }
    @Synchronized fun remove(c:Context,bookId:String):Boolean{
        if(!allowed(c)||!validId(bookId))return false
        val current=records(c)?:return false
        return write(c,current.filterNot{record->record.id==bookId})
    }
    private fun write(c:Context,rows:List<Record>):Boolean{
        if(!allowed(c)||rows.size>MAX_RECORDS)return false
        val array=JSONArray()
        rows.forEach{record->
            val s=record.style
            array.put(JSONObject().put("id",record.id).put("font",s.font).put("spacing",s.spacing).put("theme",s.theme).put("texture",s.texture).put("brightness",s.brightness.toDouble()).put("serif",s.serif).put("double",s.doublePage).put("tracking",s.tracking))
        }
        return allowed(c)&&prefs(c).edit().putString(KEY,array.toString()).commit()&&records(c)==rows
    }
}
