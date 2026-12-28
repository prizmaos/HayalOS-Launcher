package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class MediaDetailListPolicyTest {
    @Test fun legacyMainPreservedChildIndependentGuestNeverPersists(){
        assertEquals("fav.movie|1",MediaDetailListPolicy.key("MAIN","fav","movie|1"))
        assertEquals("child.fav.movie|1",MediaDetailListPolicy.key("CHILD","fav","movie|1"))
        assertEquals("child.watch.movie|1",MediaDetailListPolicy.key("CHILD","watch","movie|1"))
        assertNull(MediaDetailListPolicy.key("GUEST","fav","movie|1"))
        assertNull(MediaDetailListPolicy.key("unknown","watch","movie|1"))
    }
    @Test fun invalidFlagsAndKeysRejected(){
        assertNull(MediaDetailListPolicy.key("MAIN","other","movie|1"))
        assertNull(MediaDetailListPolicy.key("MAIN","fav",""))
        assertNull(MediaDetailListPolicy.key("CHILD","watch","x".repeat(2049)))
    }
}
