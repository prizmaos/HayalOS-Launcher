package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookRelatedCatalogPolicyTest{
    private val a=HayBookCatalog(1,"Alfa","Ömer Seyfettin",language="tr")
    private val b=HayBookCatalog(2,"Beta","Ömer Seyfettin",language="tr",wikiPage="Beta")
    private val sameEdition=a.copy()
    private val translation=a.copy(language="en")
    private val different=a.copy(id=3,author="Ömer")
    @Test fun onlyExactNormalizedAuthorLabelAndCatalogEditionsMatch(){
        val entries=listOf(a,b,sameEdition,different,translation,a.copy(id=-1),b.copy(id=4))
        val result=HayBookRelatedCatalogPolicy.matches("  Ömer   Seyfettin  ",entries)
        assertEquals(setOf(a,b,translation),result.toSet())
        assertEquals(3,result.size)
        assertEquals(listOf("Alfa","Alfa","Beta"),result.map{it.title})
    }
    @Test fun blankUnknownAndPartialLabelsDoNotInventCatalogRelations(){
        assertTrue(HayBookRelatedCatalogPolicy.matches("",listOf(a)).isEmpty())
        assertTrue(HayBookRelatedCatalogPolicy.matches("Yazarı bilinmiyor",listOf(a)).isEmpty())
        assertTrue(HayBookRelatedCatalogPolicy.matches("Seyfettin",listOf(a)).isEmpty())
        assertTrue(HayBookRelatedCatalogPolicy.matches("Ömer S.",listOf(a)).isEmpty())
    }
}
