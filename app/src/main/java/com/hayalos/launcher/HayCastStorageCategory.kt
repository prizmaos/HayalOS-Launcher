package com.hayalos.launcher

import java.util.Locale

/** Storage organization only: does not grant an open/install permission. */
internal enum class HayCastStorageCategory(val folder:String,val label:String){
    VIDEO("video","Videolar"),AUDIO("audio","Ses dosyaları"),IMAGE("images","Görseller"),
    DOCUMENT("documents","Belgeler"),PACKAGE("packages","APK dosyaları"),LINK("links","Bağlantılar"),OTHER("other","Diğer");
    companion object{
        fun of(name:String):HayCastStorageCategory=when(name.substringAfterLast('.', "").lowercase(Locale.ROOT)){
            "mp4","m4v","mkv","webm","mov","avi","ts","mpeg","mpg"->VIDEO
            "mp3","m4a","aac","ogg","opus","wav","flac"->AUDIO
            "jpg","jpeg","png","webp","gif","bmp"->IMAGE
            "pdf","txt","csv","doc","docx","xls","xlsx","pptx","haysecure"->DOCUMENT
            "apk"->PACKAGE
            "url"->LINK
            else->OTHER
        }
    }
}
