package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class QuickPalettePolicyTest {
    private fun entry(id:String,label:String,owner:Boolean=false)=QuickPalettePolicy.Entry(id,label,"Sistem",QuickPalettePolicy.Kind.PAGE,"settings",owner)
    @Test fun ranksTurkishQueryAndNeverReturnsRestrictedItem(){
        val visible=entry("one","Güncelleme")
        val restricted=entry("two","Guncelleme gelişmiş",true)
        assertEquals(listOf(visible),QuickPalettePolicy.rank(listOf(visible,restricted),"guncelleme",false))
        assertEquals(2,QuickPalettePolicy.rank(listOf(visible,restricted),"guncelleme",true).size)
    }
    @Test fun actionsAreAllowlisted(){
        assertTrue(QuickPalettePolicy.safeBrowse("radio"))
        assertFalse(QuickPalettePolicy.safeBrowse("https://example.com"))
        assertFalse(QuickPalettePolicy.safePage("factory_reset"))
        assertTrue(QuickPalettePolicy.safePage("settings"))
    }
    @Test fun queryIsOwnerOnlyAndExpires(){
        val q=QuickPalettePolicy.query(" ağ ",100,true)!!
        assertEquals("ağ",QuickPalettePolicy.consume(q,100,true))
        assertNull(QuickPalettePolicy.consume(q,15100,true))
        assertNull(QuickPalettePolicy.consume(q,100,false))
        assertNull(QuickPalettePolicy.query("gizlilik",100,false))
    }
}
