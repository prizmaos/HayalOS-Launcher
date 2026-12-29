package com.hayalos.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import android.provider.DocumentsContract

/** Single user-selected SAF folder, non-recursive. No filesystem paths, upload or background work. */
internal object GalleryFolderSource{
    private const val FILE="hayalos_gallery_folder_private"
    private const val KEY="tree"
    private fun prefs(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
    fun owner(c:Context)=AdvancedPrefs.get(c).profile==HayalProfile.MAIN
    private fun granted(c:Context,uri:Uri)=runCatching{
        c.contentResolver.persistedUriPermissions.any{it.isReadPermission&&it.uri==uri}
    }.getOrDefault(false)
    fun selected(c:Context):Uri?{
        if(!owner(c))return null
        return runCatching{prefs(c).getString(KEY,null)?.let(Uri::parse)?.takeIf{it.scheme=="content"&&DocumentsContract.isTreeUri(it)&&granted(c,it)}}.getOrNull()
    }
    fun choose(c:Context,uri:Uri):Boolean{
        if(!owner(c)||uri.scheme!="content"||!DocumentsContract.isTreeUri(uri))return false
        if(!runCatching{c.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);granted(c,uri)}.getOrDefault(false))return false
        return owner(c)&&prefs(c).edit().putString(KEY,uri.toString()).commit()&&selected(c)==uri
    }
    fun clear(c:Context):Boolean=owner(c)&&prefs(c).edit().remove(KEY).commit()
    /** Never revoke a grant that may be shared with HayBook or another approved feature. */
    fun manual(c:Context):List<String>{
        if(!owner(c))return emptyList()
        val grants=runCatching{c.contentResolver.persistedUriPermissions.filter{it.isReadPermission}.map{it.uri.toString()}.toSet()}.getOrDefault(emptySet())
        return AmbientGalleryPrefs.photos(c).filter{it in grants}
    }
    fun scan(c:Context,signal:CancellationSignal):List<String>{
        val tree=selected(c)?:return emptyList()
        return runCatching{
            val uri=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            val projection=arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE)
            val found=mutableListOf<GalleryFolderPolicy.Child>()
            c.contentResolver.query(uri,projection,null,null,null,signal)?.use{cursor->
                var count=0
                while(count<GalleryFolderPolicy.MAX_SCAN_ROWS&&!signal.isCanceled&&cursor.moveToNext()){
                    count++
                    val id=cursor.getString(0).orEmpty()
                    val name=cursor.getString(1).orEmpty().take(256)
                    val mime=cursor.getString(2).orEmpty()
                    found+=GalleryFolderPolicy.Child(id,name,mime)
                }
            }
            if(signal.isCanceled||selected(c)!=tree)return@runCatching emptyList()
            GalleryFolderPolicy.visible(found,AmbientGalleryPolicy.MAX_PHOTOS).map{
                DocumentsContract.buildDocumentUriUsingTree(tree,it.id).toString()
            }
        }.getOrDefault(emptyList())
    }
    fun stillAuthorized(c:Context,value:String):Boolean{
        if(!owner(c))return false
        if(value in manual(c))return true
        val tree=selected(c)?:return false
        return runCatching{
            val uri=Uri.parse(value)
            DocumentsContract.isTreeUri(uri)&&uri.authority==tree.authority&&
                DocumentsContract.getTreeDocumentId(uri)==DocumentsContract.getTreeDocumentId(tree)
        }.getOrDefault(false)
    }
}
