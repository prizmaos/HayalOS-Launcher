package com.hayalos.launcher

/** Scoped shortcuts for the actual existing shadow, glow and border rendering properties. */
internal object ThemeDepthPresetPolicy {
    enum class Preset(val label:String) {
        FLAT("Düz yüzey"),
        FLOATING("Havada yüzen"),
        HALO("Işık halkası"),
        SCULPTED("Kabartmalı")
    }
    fun apply(current:ThemeElementAppearance,preset:Preset):ThemeElementAppearance=when(preset){
        Preset.FLAT->current.copy(shadow=0,glow=0,borderWidth=0,borderStyle=0)
        Preset.FLOATING->current.copy(shadow=3,glow=0,borderWidth=1,borderStyle=0)
        Preset.HALO->current.copy(shadow=1,glow=3,borderWidth=2,borderStyle=1)
        Preset.SCULPTED->current.copy(shadow=2,glow=1,borderWidth=3,borderStyle=2)
    }
}
