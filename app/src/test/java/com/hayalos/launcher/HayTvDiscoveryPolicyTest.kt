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
    @Test fun catalogIndexKeepsFirstEligibleIdentityAndStableOrder(){
        data class Item(val source:String,val id:String,val visible:Boolean)
        val rows=listOf(Item("a","x",false),Item("a","x",true),Item("b","x",true),
            Item("a","x",true),Item("a|b","c",true),Item("a","b|c",true))
        val index=HayTvDiscoveryPolicy.catalogIndex(rows,{it.visible},{it.source to it.id})
        assertEquals(4,index.size)
        assertEquals(listOf(1,2),index.page(0,2))
        assertEquals(listOf(4,5),index.page(1,2))
        assertEquals(emptyList<Int>(),index.page(2,2))
        assertEquals(emptyList<Int>(),index.page(-1,2))
    }
    @Test fun largeCatalogRetainsOnlyPositionsAndLimitsPages(){
        val rows=(0 until 100_003).toList()
        val index=HayTvDiscoveryPolicy.catalogIndex(rows,{true},{"source" to it.toString()})
        assertEquals(100_003,index.size)
        assertEquals((99_984 until 100_003).toList(),index.page(4166,24))
        assertEquals(emptyList<Int>(),index.page(Int.MAX_VALUE,60))
        assertEquals(emptyList<Int>(),index.page(0,61))
    }
    @Test fun scanHonorsCancellation(){
        var checked=0
        try{
            HayTvDiscoveryPolicy.catalogIndex((0 until 1024).toList(),{true},{"a" to it.toString()},
                checkpoint={if(++checked==2)throw java.util.concurrent.CancellationException()})
            fail("Cancellation must propagate")
        }catch(_:java.util.concurrent.CancellationException){}
        assertEquals(2,checked)
    }

}
