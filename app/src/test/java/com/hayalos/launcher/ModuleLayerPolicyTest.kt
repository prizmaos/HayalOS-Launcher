package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ModuleLayerPolicyTest {
    @Test fun invalidOrMissingPreferencesKeepApprovedDefault() {
        assertEquals(ModuleLayerPolicy.Placement.OFF,ModuleLayerPolicy.parse(null))
        assertEquals(ModuleLayerPolicy.Placement.OFF,ModuleLayerPolicy.parse("unknown"))
        assertEquals(ModuleLayerPolicy.Placement.BEHIND,ModuleLayerPolicy.parse("BEHIND"))
    }

    @Test fun layerOrderIsExplicitAndControlsStayInFrontOfBacklight() {
        assertEquals(listOf(ModuleLayerPolicy.DrawStep.CONTENT),
            ModuleLayerPolicy.drawOrder(ModuleLayerPolicy.Placement.OFF))
        assertEquals(listOf(ModuleLayerPolicy.DrawStep.LIGHT,ModuleLayerPolicy.DrawStep.CONTENT),
            ModuleLayerPolicy.drawOrder(ModuleLayerPolicy.Placement.BEHIND))
        assertEquals(listOf(ModuleLayerPolicy.DrawStep.CONTENT,ModuleLayerPolicy.DrawStep.LIGHT),
            ModuleLayerPolicy.drawOrder(ModuleLayerPolicy.Placement.FRONT))
    }

    @Test fun focusAndReducedDecorationsAlwaysPreserveOriginalSurface() {
        for (placement in ModuleLayerPolicy.Placement.values()) {
            assertEquals(ModuleLayerPolicy.Placement.OFF,ModuleLayerPolicy.effective(placement,true,true))
            assertEquals(ModuleLayerPolicy.Placement.OFF,ModuleLayerPolicy.effective(placement,false,false))
            assertEquals(placement,ModuleLayerPolicy.effective(placement,true,false))
        }
    }

    @Test fun independentKeysDoNotShareModuleOrTheme() {
        val scopes=ModuleLayerPolicy.Scope.values()
        assertEquals(scopes.size,scopes.map{ModuleLayerPolicy.key("midnight",it)}.toSet().size)
        assertNotEquals(ModuleLayerPolicy.key("midnight",scopes.first()),ModuleLayerPolicy.key("gold-parchment",scopes.first()))
    }
}
