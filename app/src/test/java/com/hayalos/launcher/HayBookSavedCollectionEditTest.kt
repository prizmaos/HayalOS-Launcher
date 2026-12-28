package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookSavedCollectionEditTest {
    private val rule=HayBookSavedCollections.Rule("Aile",null,HayBookSmartCollections.Status.ALL,null,null,false,null,"",HayBookSmartCollections.Sort.TITLE)
    @Test fun replacesOnlyExpectedRulePreservingOrder() {
        val other=rule.copy(name="Diğer")
        val revised=rule.copy(name="Ailem",favoriteOnly=true)
        assertEquals(listOf(other,revised),HayBookSavedCollections.replaceRule(listOf(other,rule),rule,revised))
        assertNull(HayBookSavedCollections.replaceRule(listOf(other,rule.copy(query="farklı")),rule,revised))
        assertNull(HayBookSavedCollections.replaceRule(listOf(other,rule),rule,revised.copy(name="dİĞER")))
        assertNull(HayBookSavedCollections.replaceRule(listOf(other,rule),rule,revised.copy(name=" ")))
    }
    @Test fun refusesMalformedOrDuplicateSnapshot() {
        assertNull(HayBookSavedCollections.replaceRule(listOf(rule,rule),rule,rule.copy(name="Yeni")))
        assertNull(HayBookSavedCollections.replaceRule(listOf(rule),rule,rule))
    }
}
