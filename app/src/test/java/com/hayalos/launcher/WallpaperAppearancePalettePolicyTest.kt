package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WallpaperAppearancePalettePolicyTest{
    @Test fun paletteTargetsOnlyStableSectionsAndPreservesGeometry(){
        val swatch=WallpaperPalettePolicy.Swatch("Ana ton",0xFF233455.toInt(),0xFFFFFFFF.toInt(),5.0)
        val data=WallpaperAppearancePalettePolicy.proposals(swatch)
        assertTrue(ThemeAppearancePresetPolicy.validValues(data))
        assertEquals(14,data.size)
        assertEquals(0x44233455,data["dock.container.background"])
        assertEquals(0xFF233455.toInt(),data["shelf-palette.movie.background"])
        assertTrue(data.keys.none{it.endsWith(".width")||it.endsWith(".height")})
    }
    @Test fun userExplicitStyleAndUnsetDefaultsNeverLost(){
        assertEquals(4,WallpaperAppearancePalettePolicy.effective(4,true,9,true))
        assertEquals(9,WallpaperAppearancePalettePolicy.effective(4,false,9,true))
        assertNull(WallpaperAppearancePalettePolicy.effective(4,false,9,false))
    }
}
