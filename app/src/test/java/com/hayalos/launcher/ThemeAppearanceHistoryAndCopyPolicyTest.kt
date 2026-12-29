package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeAppearanceHistoryAndCopyPolicyTest{
    private fun version(n:Int)=ThemeAppearanceRevisionHistory.Revision(n.toLong(),
        ThemeAppearanceChangePolicy.Undo("skin-main",listOf(
            ThemeAppearanceChangePolicy.Field("dock.container.width",ThemeAppearanceChangePolicy.FieldState(null,null),n%5))))
    @Test fun historyBoundedAndNewestFirst(){
        var saved=emptyList<ThemeAppearanceRevisionHistory.Revision>()
        for(i in 1..8)saved=ThemeAppearanceRevisionHistory.push(saved,version(i))!!
        assertEquals(listOf(8L,7L,6L,5L,4L),saved.map{it.timestamp})
        assertNull(ThemeAppearanceRevisionHistory.pop(saved,version(7).undo))
        assertEquals(saved.drop(1),ThemeAppearanceRevisionHistory.pop(saved,version(8).undo))
    }
    @Test fun copyFiltersMissingComponentsAndPrivateContent(){
        val values=mapOf("dock.container.width" to 3,"top.clock.width" to 2,"html.cards.width" to 1,
            "shelf.movie.private-id.background" to 5,"dock.container.radius" to 99)
        val result=ThemeComponentCopyPolicy.compatible(values,setOf(ThemeAddonCatalog.Area.HORIZONTAL_DOCK,ThemeAddonCatalog.Area.HTML_CARDS))
        assertEquals(mapOf("dock.container.width" to 3,"html.cards.width" to 1),result)
        assertEquals(mapOf("html.cards.width" to 1),ThemeComponentCopyPolicy.select(result,setOf("html.cards")))
    }
}
