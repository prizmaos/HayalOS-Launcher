package com.hayalos.launcher

import java.security.MessageDigest

/** Non-destructive crop of a rendered PDF page; original file remains unchanged. */
internal object HayBookPdfCropPolicy{
    val values=listOf(0,3,5,8,10,15)
    data class Crop(val horizontal:Int=0,val vertical:Int=0){fun valid()=horizontal in values&&vertical in values}
    data class Rect(val x:Int,val y:Int,val width:Int,val height:Int)
    fun geometry(width:Int,height:Int,crop:Crop):Rect?{
        if(width<=0||height<=0||!crop.valid())return null
        val x=(width.toLong()*crop.horizontal/100).toInt()
        val y=(height.toLong()*crop.vertical/100).toInt()
        return Rect(x,y,width-2*x,height-2*y)
    }
    fun key(profile:String,book:String):String?{
        if(profile !in setOf("MAIN","CHILD")||book.isBlank()||book.length>256)return null
        val hash=MessageDigest.getInstance("SHA-256").digest(book.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it.toInt() and 255)}
        return "pdf.crop.$profile.$hash"
    }
    fun encode(crop:Crop)="${crop.horizontal}|${crop.vertical}"
    fun decode(raw:String?):Crop?=runCatching{
        val fields=raw?.split('|')?:return@runCatching null
        if(fields.size!=2)return@runCatching null
        Crop(fields[0].toInt(),fields[1].toInt()).takeIf{it.valid()}
    }.getOrNull()
}
