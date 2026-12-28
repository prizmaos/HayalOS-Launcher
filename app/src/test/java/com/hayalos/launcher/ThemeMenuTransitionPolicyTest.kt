package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class ThemeMenuTransitionPolicyTest{
    @Test fun onlyNavigationPagesNotMediaOrSensitiveScreens(){
        assertTrue(ThemeMenuTransitionPolicy.allowedRoute("apps"))
        assertTrue(ThemeMenuTransitionPolicy.allowedRoute("settings"))
        listOf("haytv","haybook","haycast","phone_edit","permissions","setup","home","unknown").forEach{assertFalse(ThemeMenuTransitionPolicy.allowedRoute(it))}
    }
    @Test fun boundedTransformAndDirection(){
        val p=ThemeMenuTransitionPolicy
        val c=ThemeMenuTransitionPolicy.Config(ThemeMenuTransitionPolicy.Mode.SLIDE,ThemeMenuTransitionPolicy.Direction.RIGHT,250)
        assertEquals(1f,p.transform(c,1f).alpha)
        assertEquals(0f,p.transform(c,1f).dx)
        assertEquals(12f,p.transform(c,0f).dx)
        assertEquals(-12f,p.transform(c.copy(direction=ThemeMenuTransitionPolicy.Direction.LEFT),0f).dx)
        assertEquals(12f,p.transform(c.copy(direction=ThemeMenuTransitionPolicy.Direction.DOWN),0f).dy)
        assertEquals(1f,p.transform(c.copy(mode=ThemeMenuTransitionPolicy.Mode.OFF),0f).alpha)
        assertEquals(c,p.decode(p.encode(c)))
        assertEquals(ThemeMenuTransitionPolicy.Config(),p.decode("SLIDE|RIGHT|9000"))
    }
}
