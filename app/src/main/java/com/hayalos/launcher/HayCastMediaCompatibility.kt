package com.hayalos.launcher

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.ParcelFileDescriptor
import android.webkit.MimeTypeMap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files

/**
 * Explicit, local compatibility probe on an already owner-authorized private
 * file. No playback, full pixel decode, APK installation or external access is
 * attempted. Reports observations, not guarantees of successful rendering.
 */
internal object HayCastMediaCompatibility {
    private val mimePattern=Regex("[a-z0-9.+-]{1,45}/[a-z0-9.+-]{1,75}")

    fun inspect(context:Context,file:File,declaredMime:String):JSONObject {
        val name=file.name.substringAfter('-')
        val category=HayCastStorageCategory.of(name)
        val kind=when(category){
            HayCastStorageCategory.VIDEO,HayCastStorageCategory.AUDIO->"media"
            HayCastStorageCategory.IMAGE->"image"
            HayCastStorageCategory.PACKAGE->"apk"
            else->if(name.endsWith(".pdf",true))"pdf"else"document"
        }
        fun result(code:String)=JSONObject().put("ok",true).put("kind",kind).put("result",code)
        if(!file.isFile||Files.isSymbolicLink(file.toPath())||file.length() !in 1L..HayCastFileTransferStore.DEFAULT_MAX_FILE_BYTES)return result("unreadable")
        if(!HayCastContentTypePolicy.matches(file,name))return result("signature_mismatch")
        return runCatching{
            when(kind){
                "media"->inspectMedia(file,result("tracks_read"),result("unreadable"))
                "image"->{
                    val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                    BitmapFactory.decodeFile(file.absolutePath,options)
                    if(options.outWidth<=0||options.outHeight<=0)result("unreadable")
                    else result("bounds_read").put("width",options.outWidth).put("height",options.outHeight)
                }
                "pdf"->{
                    val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer=try{PdfRenderer(fd)}catch(error:Throwable){fd.close();throw error}
                    try{val count=renderer.pageCount;if(count>0)result("pages_read").put("pages",count)else result("unreadable")}
                    finally{renderer.close()}
                }
                "apk"->{
                    @Suppress("DEPRECATION")
                    val info=context.packageManager.getPackageArchiveInfo(file.absolutePath,0)
                    result(if(info!=null)"manifest_read"else"unreadable")
                }
                else->{
                    val mime=declaredMime.substringBefore(';').trim().lowercase().takeIf{it!="application/octet-stream"&&mimePattern.matches(it)}
                        ?:MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
                    if(mime==null||!mimePattern.matches(mime))result("viewer_unknown")
                    else result(if(Intent(Intent.ACTION_VIEW).setType(mime).resolveActivity(context.packageManager)!=null)"viewer_registered"else"viewer_unknown")
                }
            }
        }.getOrElse{result("unreadable")}
    }

    private fun inspectMedia(file:File,success:JSONObject,failed:JSONObject):JSONObject {
        val extractor=MediaExtractor()
        try{
            extractor.setDataSource(file.absolutePath)
            if(extractor.trackCount !in 1..64)return failed
            val rows=JSONArray()
            val codecs=runCatching{MediaCodecList(MediaCodecList.REGULAR_CODECS)}.getOrNull()
            for(index in 0 until extractor.trackCount){
                val format=extractor.getTrackFormat(index)
                val mime=runCatching{format.getString(MediaFormat.KEY_MIME)}.getOrNull()?.lowercase()
                    ?.takeIf{mimePattern.matches(it)&&(it.startsWith("audio/")||it.startsWith("video/"))}?:continue
                val decoder=codecs?.let{runCatching{it.findDecoderForFormat(format)!=null}.getOrNull()}
                val row=JSONObject().put("mime",mime).put("decoder",decoder?:JSONObject.NULL)
                fun dimension(key:String):Int?=runCatching{format.getInteger(key)}.getOrNull()?.takeIf{it in 1..65535}
                dimension(MediaFormat.KEY_WIDTH)?.let{row.put("width",it)}
                dimension(MediaFormat.KEY_HEIGHT)?.let{row.put("height",it)}
                rows.put(row)
            }
            return if(rows.length()>0)success.put("tracks",rows)else failed
        }finally{extractor.release()}
    }
}
