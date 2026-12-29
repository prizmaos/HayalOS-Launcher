package com.hayalos.launcher

internal object GalleryFolderPolicy{
    const val MAX_SCAN_ROWS=200
    data class Child(val id:String,val name:String,val mime:String)
    fun visible(children:List<Child>,limit:Int):List<Child> =
        children.take(MAX_SCAN_ROWS).filter{it.id.isNotBlank()&&it.id.length<=1024&&it.mime.startsWith("image/")&&it.mime.length<=120}
            .distinctBy{it.id}.sortedWith(compareBy<Child>{it.name.lowercase(java.util.Locale.ROOT)}.thenBy{it.id})
            .take(limit.coerceIn(0,AmbientGalleryPolicy.MAX_PHOTOS))
    fun combined(manual:List<String>,folder:List<String>)=
        (manual+folder).filter{it.startsWith("content://")}.distinct().take(AmbientGalleryPolicy.MAX_PHOTOS)
}
