package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvDiscoveryPolicyTest {
    private val scope="a".repeat(64)
    @Test fun kindAndExplicitSourceMustMatch(){
        val rule=HayTvDiscoveryPolicy.Rule("Aile", "movie", "İSTANBUL","Aile",scope)
        assertTrue(HayTvDiscoveryPolicy.matches(rule,"movie","İstanbul Macerası","AİLE",scope))
        assertFalse(HayTvDiscoveryPolicy.matches(rule,"series","İstanbul Macerası","Aile",scope))
        assertFalse(HayTvDiscoveryPolicy.matches(rule,"movie","İstanbul Macerası","Aile","b".repeat(64)))
        assertFalse(HayTvDiscoveryPolicy.matches(rule,"movie","İstanbul Macerası","Spor",scope))
    }
    @Test fun malformedOrLinkLikeRulesAreRejected(){
        val rule=HayTvDiscoveryPolicy.Rule("Aile","all","","","")
        assertTrue(rule.valid())
        assertFalse(rule.copy(title="").valid())
        assertFalse(rule.copy(kind="episode").valid())
        assertFalse(rule.copy(source="source").valid())
        assertFalse(rule.copy(term="https://secret").valid())
        assertFalse(rule.copy(group="a\nb").valid())
    }
    @Test fun lowRamPagesAreBounded(){
        assertEquals(24,HayTvDiscoveryPolicy.pageSize(true))
        assertEquals(60,HayTvDiscoveryPolicy.pageSize(false))
    }
}
