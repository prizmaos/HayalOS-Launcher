package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayCastLocalResumePolicyTest {
    private val digest="a".repeat(64)
    private val id="b".repeat(32)
    @Test fun opaqueKeyNeedsExactTransferAndDigest(){
        val key=HayCastLocalResumePolicy.key(id,digest)
        assertTrue(key!!.matches(Regex("[a-f0-9]{64}")))
        assertNull(HayCastLocalResumePolicy.key("path",digest))
        assertNull(HayCastLocalResumePolicy.key(id,"not-verified"))
        assertNotEquals(key,HayCastLocalResumePolicy.key("c".repeat(32),digest))
    }
    @Test fun positionsAreNotGuessedOrOutOfRange(){
        assertNull(HayCastLocalResumePolicy.position(-1,1000))
        assertNull(HayCastLocalResumePolicy.position(1001,1000))
        assertNull(HayCastLocalResumePolicy.position(10,0))
        assertEquals(3000L,HayCastLocalResumePolicy.position(3000,10000)?.positionMs)
    }
    @Test fun matchRequiresRealComparableDuration(){
        assertTrue(HayCastLocalResumePolicy.compatibleDuration(100_000,100_500))
        assertFalse(HayCastLocalResumePolicy.compatibleDuration(100_000,90_000))
        assertFalse(HayCastLocalResumePolicy.compatibleDuration(0,1000))
    }
    @Test fun phoneProposalRequiresCurrentRevision(){
        assertTrue(HayCastLocalResumePolicy.acceptRevision("abc","abc"))
        assertFalse(HayCastLocalResumePolicy.acceptRevision("abc","def"))
        assertFalse(HayCastLocalResumePolicy.acceptRevision("",""))
    }
}
