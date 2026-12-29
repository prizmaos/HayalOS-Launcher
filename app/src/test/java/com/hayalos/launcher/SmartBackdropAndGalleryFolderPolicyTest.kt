package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class SmartBackdropAndGalleryFolderPolicyTest{
    @Test fun adaptiveFollowsActualFocusAndDialog(){
        val settings=SmartBackdropPolicy.Settings(SmartBackdropPolicy.Mode.ADAPTIVE,12)
        val header=SmartBackdropPolicy.effect(settings,"header",false,true)
        val body=SmartBackdropPolicy.effect(settings,"body",false,true)
        val dialog=SmartBackdropPolicy.effect(settings,"body",true,true)
        assertTrue(header.blurDp<body.blurDp&&body.blurDp<dialog.blurDp)
        assertEquals(12,dialog.blurDp)
        val fallback=SmartBackdropPolicy.effect(settings,"body",true,false)
        assertEquals(0,fallback.blurDp)
        assertTrue(fallback.dim>dialog.dim)
        assertEquals(SmartBackdropPolicy.Effect(0,0f),SmartBackdropPolicy.effect(SmartBackdropPolicy.Settings(),null,true,true))
        assertNull(SmartBackdropPolicy.settings("ADAPTIVE|200"))
    }
    @Test fun folderOnlyBoundedImagesAndStableOrder(){
        val rows=listOf(GalleryFolderPolicy.Child("c","Z.jpg","image/jpeg"),
            GalleryFolderPolicy.Child("a","B.png","image/png"),GalleryFolderPolicy.Child("b","a.jpg","image/jpeg"),
            GalleryFolderPolicy.Child("directory","Folder","vnd.android.document/directory"),
            GalleryFolderPolicy.Child("video","v.mp4","video/mp4"),GalleryFolderPolicy.Child("a","B.png","image/png"))
        assertEquals(listOf("b","a","c"),GalleryFolderPolicy.visible(rows,30).map{it.id})
        assertEquals(listOf("b"),GalleryFolderPolicy.visible(rows,1).map{it.id})
        val beyond=(1..200).map{GalleryFolderPolicy.Child("bad$it","x","video/mp4")}+rows
        assertTrue(GalleryFolderPolicy.visible(beyond,30).isEmpty())
    }
    @Test fun folderAndManualAreDistinctAndLimited(){
        val manual=(1..25).map{"content://example/$it"}
        val folder=(20..70).map{"content://example/$it"}+listOf("file:///private","https://example.invalid/x")
        val combined=GalleryFolderPolicy.combined(manual,folder)
        assertEquals(30,combined.size)
        assertEquals(30,combined.distinct().size)
        assertEquals(manual,combined.take(25))
        assertTrue(combined.all{it.startsWith("content://")})
    }
}
