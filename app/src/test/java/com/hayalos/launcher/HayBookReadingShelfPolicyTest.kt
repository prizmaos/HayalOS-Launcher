package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookReadingShelfPolicyTest {
    @Test fun snapshotOnlyPositiveRealFileRevisionAndValidPage() {
        val info=HayBookReadingShelfPolicy.Snapshot(2,12,1024L,123456L)
        assertEquals(info,HayBookReadingShelfPolicy.decode(HayBookReadingShelfPolicy.encode(info)))
        assertNull(HayBookReadingShelfPolicy.decode("12,12,1024,123456"))
        assertNull(HayBookReadingShelfPolicy.decode("2,12,0,123456"))
        assertNull(HayBookReadingShelfPolicy.decode("02,12,1024,123456"))
        assertNull(HayBookReadingShelfPolicy.decode("2,12,1024,123456,1"))
    }
    @Test fun shortReadOrderUsesMeasuredEtaAndSkipsUnknownOrCompleted() {
        val entries=listOf("long" to 60,"unknown" to null,"short" to 5,"same" to 5,"done" to 0)
        assertEquals(listOf("same","short","long"),HayBookReadingShelfPolicy.rank(entries,3).map{it.first})
        assertEquals(emptyList<Pair<String,Int>>(),HayBookReadingShelfPolicy.rank(entries,0))
        assertNull(HayBookReadingShelfPolicy.eta(HayBookReadingShelfPolicy.Snapshot(11,12,1024,123456),listOf(60L,60L)))
        assertEquals(10,HayBookReadingShelfPolicy.eta(HayBookReadingShelfPolicy.Snapshot(2,12,1024,123456),listOf(60L,60L)))
        assertNull(HayBookReadingShelfPolicy.eta(HayBookReadingShelfPolicy.Snapshot(2,12,1024,123456),listOf(60L)))
    }
}
