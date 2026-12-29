package com.hayalos.launcher

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Owner-approved existing photo entries and current persistable read grants only. */
internal object PersonalWallpaperAccess{
    data class Ref(val id:String,val label:String)
    private fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun granted(c:Context):Set<String> = runCatching{
        c.contentResolver.persistedUriPermissions.filter{it.isReadPermission}.map{it.uri.toString()}.toSet()
    }.getOrDefault(emptySet())
    private fun approved(c:Context):List<String>{
        if(!owner(c))return emptyList()
        val allowed=granted(c)
        return AmbientGalleryPrefs.photos(c).filter{it in allowed}
    }
    fun list(c:Context):List<Ref> = approved(c).mapIndexedNotNull{i,uri->
        PersonalWallpaperPolicy.id(uri)?.let{Ref(it,"Fotoğraf ${i+1}")}
    }
    fun resolve(c:Context,id:String):String?=PersonalWallpaperPolicy.find(id,approved(c))
    fun canSelect(c:Context,id:String?)=id==null||resolve(c,id)!=null
}

/** Separate state from the normal artwork decoder, so lost grants or profile changes hide old photos. */
@Composable
internal fun PersonalWallpaperBitmap(choice:PersonalWallpaperPolicy.Choice,theme:AppTheme,maxDimension:Int=1920):ImageBitmap?{
    val context=LocalContext.current
    val owner=AdvancedPrefs.get(context).profile==HayalProfile.MAIN
    if(!owner)return null
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val galleryRevision=AmbientGalleryPrefs.photoRevision
    val lowRam=(context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager)?.isLowRamDevice==true
    val limit=maxDimension.coerceIn(320,if(lowRam)1280 else 1920)
    val resolved=key(choice.id,galleryRevision,owner){
        produceState<String?>(null,choice.id,lifecycle,galleryRevision){
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
                try{
                    while(true){
                        value=withContext(Dispatchers.IO){PersonalWallpaperAccess.resolve(context,choice.id)}
                        delay(30_000L)
                    }
                }finally{value=null}
            }
        }.value
    }
    // Reset the bitmap when the lease changes, not merely after the new coroutine starts.
    return key(choice,resolved,theme.id,galleryRevision,limit){
        produceState<ImageBitmap?>(null,choice,resolved,theme.id){
            value=withContext(Dispatchers.IO){
                val bitmap=resolved?.let{uri->
                    if(PersonalWallpaperAccess.resolve(context,choice.id)!=uri)null
                    else decodeGalleryPhoto(context,Uri.parse(uri),limit)?.let{decoded->
                        if(PersonalWallpaperAccess.resolve(context,choice.id)==uri)decoded
                        else { decoded.recycle(); null }
                    }
                }
                if(AdvancedPrefs.get(context).profile!=HayalProfile.MAIN){
                    bitmap?.recycle()
                    null
                }else{
                    (bitmap ?: runCatching{
                        GalleryArtRenderer.bitmap(context,choice.art,choice.palette,theme)
                    }.getOrNull())?.asImageBitmap()
                }
            }
        }.value
    }
}
