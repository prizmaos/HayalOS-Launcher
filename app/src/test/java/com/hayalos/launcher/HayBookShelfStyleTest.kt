package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookShelfStyleTest{
    @Test fun defaultAndFourExplicitChoices(){
        assertEquals(HayBookShelfStyle.THEME,HayBookShelfStyle.parse(null))
        assertEquals(HayBookShelfStyle.THEME,HayBookShelfStyle.parse("invalid"))
        assertEquals(5,HayBookShelfStyle.entries.size)
        assertEquals(9,HayBookShelfStyle.parse("WOOD").edgeDp)
        assertEquals(2,HayBookShelfStyle.parse("MINIMAL").edgeDp)
    }
}
