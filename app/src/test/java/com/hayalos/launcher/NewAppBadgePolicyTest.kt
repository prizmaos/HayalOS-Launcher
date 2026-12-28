package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class NewAppBadgePolicyTest {
    @Test fun realInstallAndExpiry() {
        val now=NewAppBadgePolicy.WINDOW_MS+100L
        assertTrue(NewAppBadgePolicy.visible("app.demo", now-1, now, emptySet()))
        assertFalse(NewAppBadgePolicy.visible("app.demo", 100, now, emptySet()))
        assertFalse(NewAppBadgePolicy.visible("app.demo", now+1, now, emptySet()))
        assertFalse(NewAppBadgePolicy.visible("app.demo", 0, now, emptySet()))
    }
    @Test fun seenIsExactAndReinstallCanReappear() {
        val seen= setOf(NewAppBadgePolicy.key("app.demo",100L)!!)
        assertFalse(NewAppBadgePolicy.visible("app.demo",100,102,seen))
        assertTrue(NewAppBadgePolicy.visible("app.demo",101,102,seen))
        assertTrue(NewAppBadgePolicy.visible("app.other",100,102,seen))
        assertFalse(seen.first().contains("app.demo"))
        assertEquals(emptySet<String>(),NewAppBadgePolicy.prune(seen, emptySet(),102))
    }
    @Test fun boundedAndExpiredRecordsArePruned() {
        val now=NewAppBadgePolicy.WINDOW_MS+1000
        val current=(1..300).map{NewAppBadgePolicy.key("app.$it",now-it)!!}.toSet()
        val stale=NewAppBadgePolicy.key("app.expired",1)!!
        val retained=NewAppBadgePolicy.prune(current+stale,current+stale,now)
        assertEquals(NewAppBadgePolicy.MAX_SEEN,retained.size)
        assertFalse(stale in retained)
    }
}
