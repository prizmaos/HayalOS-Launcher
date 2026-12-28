package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayTvRadioFacetPolicyTest{
 @Test fun countryOnlyFromKnownRadioMetadataAndGenresNormalized(){
    val p=HayTvRadioFacetPolicy
    val m=p.metadata("radio-browser","tr","Türkçe Pop, Tur kce; TÜRKÇE POP|Rock")
    assertEquals("TR",m.country)
    assertEquals(3,m.tags.size)
    assertTrue(p.matches(m,"TR","turkce pop"))
    assertFalse(p.matches(m,"DE","turkce pop"))
    assertNull(p.metadata("m3u","TR","Rock").country)
    assertNull(p.metadata("radio-browser","XX","Rock").country)
    assertFalse(p.metadata("radio-browser","TR","https://private.example/?secret=yes").tags.isNotEmpty())
 }
 @Test fun unknownIsSeparateAndFacetIntersectionUsesActualTags(){
    val p=HayTvRadioFacetPolicy
    val unknown=p.metadata("m3u","","")
    assertTrue(p.matches(unknown,p.UNKNOWN,p.UNKNOWN))
    assertFalse(p.matches(unknown,"TR",null))
    val known=p.metadata("radio-browser","TR","Rock, Jazz")
    val facets=p.facets(listOf(unknown,known,known))
    assertEquals(2,facets.countries.first{it.key=="TR"}.count)
    assertEquals(1,facets.tags.first{it.key==p.UNKNOWN}.count)
    assertEquals(2,facets.tags.first{it.key=="rock"}.count)
 }
}
