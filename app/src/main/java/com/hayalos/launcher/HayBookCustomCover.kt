package com.hayalos.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri

internal enum class HayBookCoverFit(val label:String){FIT("Sığdır"),CROP("Doldur")}
internal enum class HayBookCoverPalette(val label:String,val color:Int){
    INK("Gece",0xFF172331.toInt()),WALNUT("Ceviz",0xFF523526.toInt()),FOREST("Orman",0xFF254538.toInt()),
    VIOLET("Mor",0xFF403559.toInt()),OCEAN("Okyanus",0xFF254F68.toInt()),GARNET("Bordo",0xFF572936.toInt())
}
internal data class HayBookCoverStyle(val fit:HayBookCoverFit=HayBookCoverFit.CROP,val palette:HayBookCoverPalette=HayBookCoverPalette.INK,val title:Boolean=true)

/** Bounded on-device cover composer, no provider request or write until explicit save. */
internal object HayBookCustomCover {
    const val MAX_SOURCE_BYTES=8*1024*1024
    const val MAX_SOURCE_PIXELS=16_777_216L
    const val WIDTH=480
    const val HEIGHT=720
    fun allowed(c:Context)=HayalSections.enabled(c,"book")&&AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    fun decode(c:Context,uri:Uri):Bitmap {
        require(allowed(c)){"Kapak düzenleme yalnız ana profilde açık."}
        val bytes=c.contentResolver.openInputStream(uri)?.use{stream->
            val out=java.io.ByteArrayOutputStream()
            val buffer=ByteArray(16384);var total=0
            while(true){val n=stream.read(buffer);if(n<0)break;total+=n;require(total<=MAX_SOURCE_BYTES){"Görsel en fazla 8 MiB olabilir."};out.write(buffer,0,n)}
            out.toByteArray()
        }?:error("Görsel açılamadı.")
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        require(bounds.outMimeType in setOf("image/jpeg","image/png","image/webp")&&bounds.outWidth in 1..4096&&bounds.outHeight in 1..4096&&bounds.outWidth.toLong()*bounds.outHeight<=MAX_SOURCE_PIXELS){"JPEG, PNG veya WebP görseli 4096 × 4096 sınırında seçin."}
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>1440)sample*=2
        return BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=Bitmap.Config.ARGB_8888})
            ?:error("Görsel çözümlenemedi.")
    }
    fun render(source:Bitmap?,entry:HayBookRecord,style:HayBookCoverStyle):Bitmap {
        val result=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(result)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawColor(style.palette.color)
        paint.shader=LinearGradient(0f,0f,WIDTH.toFloat(),HEIGHT.toFloat(),style.palette.color,Color.rgb(12,18,29),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,WIDTH.toFloat(),HEIGHT.toFloat(),paint)
        paint.shader=null
        if(source!=null&&source.width>0&&source.height>0){
            val sx=WIDTH.toFloat()/source.width;val sy=HEIGHT.toFloat()/source.height
            val scale=if(style.fit==HayBookCoverFit.FIT)minOf(sx,sy)else maxOf(sx,sy)
            val w=source.width*scale;val h=source.height*scale
            val x=(WIDTH-w)/2;val y=(HEIGHT-h)/2
            canvas.drawBitmap(source,null,RectF(x,y,x+w,y+h),paint)
        }
        if(style.title||source==null){
            val boxTop=if(source==null)240f else 450f
            paint.shader=LinearGradient(0f,boxTop,0f,HEIGHT.toFloat(),Color.TRANSPARENT,0xEC10131C.toInt(),Shader.TileMode.CLAMP)
            canvas.drawRect(0f,boxTop,WIDTH.toFloat(),HEIGHT.toFloat(),paint);paint.shader=null
            paint.color=0xFFDFC8A0.toInt();paint.strokeWidth=2f;canvas.drawLine(36f,boxTop+45f,WIDTH-36f,boxTop+45f,paint)
            paint.color=Color.WHITE;paint.textSize=30f;paint.typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
            val maxWidth=WIDTH-72f
            var rest=entry.title.take(160).replace(Regex("\\s+")," ").trim();var baseline=boxTop+88f
            repeat(3){line->
                if(rest.isNotBlank()){
                    val count=paint.breakText(rest,true,maxWidth-(if(line==2)paint.measureText("…")else 0f),null).coerceAtLeast(1).coerceAtMost(rest.length)
                    val segment=rest.take(count)
                    val cut=if(count<rest.length&&line<2)segment.lastIndexOf(' ').takeIf{it>0}?:count else count
                    canvas.drawText(rest.take(cut)+(if(line==2&&cut<rest.length)"…"else ""),36f,baseline,paint)
                    rest=rest.drop(cut).trimStart();baseline+=38f
                }
            }
            paint.textSize=19f;paint.color=0xFFDFD7CA.toInt()
            val author=entry.author.take(100).replace(Regex("\\s+")," ").trim()
            if(author.isNotBlank()){
                val count=paint.breakText(author,true,maxWidth-paint.measureText("…"),null).coerceIn(0,author.length)
                canvas.drawText(author.take(count)+(if(count<author.length)"…"else ""),36f,minOf(HEIGHT-34f,baseline+12f),paint)
            }
        }
        return result
    }
}
