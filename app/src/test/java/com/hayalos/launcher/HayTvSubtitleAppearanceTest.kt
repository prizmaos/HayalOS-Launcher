package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvSubtitleAppearanceTest {
    @Test fun defaultsPreserveOriginalSubtitleViewStyle() {
        val d = HayTvSubtitleAppearance.normalized(0, "outline", 8, "default")
        assertEquals(0, d.backgroundArgb)
        assertEquals(.08f, d.bottomFraction, .001f)
        assertEquals("outline", d.edge)
        assertEquals("default", d.font)
    }
    @Test fun allowedOptionsProduceActualBlackArgbAndFraction() {
        val s = HayTvSubtitleAppearance.normalized(70, "shadow", 18, "mono")
        assertEquals(0xb3000000.toInt(), s.backgroundArgb)
        assertEquals(.18f, s.bottomFraction, .001f)
        assertEquals("shadow", s.edge)
        assertEquals("mono", s.font)
        assertEquals(0xff000000.toInt(), HayTvSubtitleAppearance.normalized(100,"none",24,"bold").backgroundArgb)
    }
    @Test fun corruptPreferencesNeverCreateOutOfRangeValues() {
        val a = HayTvSubtitleAppearance.normalized(Int.MAX_VALUE, "custom", -50, "")
        assertEquals(HayTvSubtitleAppearance.normalized(0,"outline",8,"default"), a)
        val b = HayTvSubtitleAppearance.normalized(40,"none",12,"bold")
        assertEquals(0x66000000,b.backgroundArgb)
        assertEquals(.12f,b.bottomFraction,.001f)
    }
}
