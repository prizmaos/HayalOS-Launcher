package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class MediaShelfStatusPolicyTest {
 @Test fun realStatusOnly(){
    assertNull(MediaShelfStatusPolicy.label(false,false,0,0))
    assertEquals("● Kayıt",MediaShelfStatusPolicy.label(false,false,0,0,recording=true)?.text)
    assertTrue(MediaShelfStatusPolicy.label(true,false,0,0,recording=true)!!.description.contains("Favori"))
    assertEquals("Favori",MediaShelfStatusPolicy.label(true,false,0,0)?.text)
    assertEquals("Listemde",MediaShelfStatusPolicy.label(false,true,0,0)?.text)
    assertEquals("%50",MediaShelfStatusPolicy.label(false,false,60_000,120_000)?.text)
    assertEquals("★ %50",MediaShelfStatusPolicy.label(true,true,60_000,120_000)?.text)
    assertTrue(MediaShelfStatusPolicy.label(true,true,60_000,120_000)!!.description.contains("İzleme listemde"))
    assertNull(MediaShelfStatusPolicy.label(false,false,120_001,120_000))
 }
}
