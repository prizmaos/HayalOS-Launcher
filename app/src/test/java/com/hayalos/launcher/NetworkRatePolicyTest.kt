package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class NetworkRatePolicyTest {
    private val first=NetworkRatePolicy.Sample(1000L,100L,200L,20L)
    @Test fun calculatesActualCounterDeltaAndNoTraffic() {
        val current=NetworkRatePolicy.Sample(3000L,2148L,1224L,20L)
        val delta=NetworkRatePolicy.delta(first,current)!!
        assertEquals(1024.0,delta.rxBytesSec,0.0)
        assertEquals(512.0,delta.txBytesSec,0.0)
        assertEquals(0.0,NetworkRatePolicy.delta(first,first.copy(elapsedMs=3000))!!.rxBytesSec,0.0)
    }
    @Test fun rejectsResetUnsupportedNetworkChangeAndLongPause() {
        assertNull(NetworkRatePolicy.delta(first,first.copy(elapsedMs=3000,rx=-1)))
        assertNull(NetworkRatePolicy.delta(first,first.copy(elapsedMs=3000,rx=1)))
        assertNull(NetworkRatePolicy.delta(first,first.copy(elapsedMs=3000,network=21)))
        assertNull(NetworkRatePolicy.delta(first,first.copy(elapsedMs=3000,network=null)))
        assertNull(NetworkRatePolicy.delta(first,first.copy(elapsedMs=12000)))
        assertNull(NetworkRatePolicy.delta(first,first.copy(elapsedMs=1000)))
    }
    @Test fun historyRetainsOnlyRecentThirty() {
        var h=emptyList<NetworkRatePolicy.Rate>()
        (1..40).forEach{h=NetworkRatePolicy.append(h,NetworkRatePolicy.Rate(it.toDouble(),0.0))}
        assertEquals(30,h.size)
        assertEquals(11.0,h.first().rxBytesSec,0.0)
    }
}
