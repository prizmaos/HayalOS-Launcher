package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ComponentFocusStylePolicyTest{
    @Test fun onlyKnownHomeSectionsAndExplicitHeroUseScopedSettings(){
        assertEquals(ComponentFocusStylePolicy.Group.HEADER,ComponentFocusStylePolicy.group("top_nav","header",null))
        assertEquals(ComponentFocusStylePolicy.Group.SHELF,ComponentFocusStylePolicy.group("shelf_movie_Aksiyon","body",null))
        assertEquals(ComponentFocusStylePolicy.Group.DOCK,ComponentFocusStylePolicy.group("dock","body",null))
        assertEquals(ComponentFocusStylePolicy.Group.HERO,ComponentFocusStylePolicy.group("home","body",ComponentFocusStylePolicy.Group.HERO))
        assertNull(ComponentFocusStylePolicy.group("media_dialog","header",ComponentFocusStylePolicy.Group.HERO))
        assertNull(ComponentFocusStylePolicy.group("settings","body",null))
    }
    @Test fun interactionPriorityAndIndependentStateMarks(){
        val base=ComponentFocusStylePolicy.Settings()
        val chosen=base.withMark(ComponentFocusStylePolicy.State.FOCUS,ComponentFocusStylePolicy.Mark.OUTLINE)
            .withMark(ComponentFocusStylePolicy.State.PRESSED,ComponentFocusStylePolicy.Mark.LINE)
            .copy(curve=ComponentFocusStylePolicy.Curve.SPRING,millis=300,delay=60,damping=75)
        assertEquals(chosen,ComponentFocusStylePolicy.decode(ComponentFocusStylePolicy.encode(chosen)!!))
        assertEquals(ComponentFocusStylePolicy.Mark.INHERIT,chosen.mark(ComponentFocusStylePolicy.State.SELECTED))
        assertEquals(ComponentFocusStylePolicy.State.PRESSED,ComponentFocusStylePolicy.state(true,true,true,true,true))
        assertEquals(ComponentFocusStylePolicy.State.FOCUS,ComponentFocusStylePolicy.state(true,true,true,false,true))
        assertNull(ComponentFocusStylePolicy.state(false,true,true,true,true))
        assertNull(ComponentFocusStylePolicy.encode(chosen.copy(delay=999)))
    }
}
