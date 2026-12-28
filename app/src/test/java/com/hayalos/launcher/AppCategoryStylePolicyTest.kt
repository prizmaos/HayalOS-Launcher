package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class AppCategoryStylePolicyTest {
    @Test fun onlyKnownPresetValuesAreAccepted(){
        val preset=AppCategoryStylePolicy.Style("tv","blue")
        assertEquals(preset,AppCategoryStylePolicy.parse(AppCategoryStylePolicy.encode(preset)))
        assertEquals(AppCategoryStylePolicy.Style(),AppCategoryStylePolicy.parse("tv:unknown"))
        assertNull(AppCategoryStylePolicy.encode(AppCategoryStylePolicy.Style("bad","blue")))
        assertEquals(AppCategoryStylePolicy.Style(),AppCategoryStylePolicy.parse(null))
    }
    @Test fun groupFolderAndThemeAreIndependent(){
        val key=AppCategoryStylePolicy.key("glass","Grup:Ailem")
        assertNotNull(key)
        assertEquals(64,key!!.length)
        assertNotEquals(key,AppCategoryStylePolicy.key("glass","Klasör:Ailem"))
        assertNotEquals(key,AppCategoryStylePolicy.key("cloud","Grup:Ailem"))
        assertNull(AppCategoryStylePolicy.key("glass","Tümü"))
        assertNull(AppCategoryStylePolicy.key("glass","Grup:"))
    }
}
