package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookReadAloudHistoryPolicyTest {
    private fun record(n:Int=1,result:HayBookReadAloudPolicy.Result=HayBookReadAloudPolicy.Result(8,7,1,87))=
        HayBookReadAloudHistoryPolicy.Record("00000000-0000-0000-0000-"+n.toString().padStart(12,'0'),123456789L,result)

    @Test fun numericSummaryRoundTripAndNoText(){
        val original=listOf(record(),record(2))
        val encoded=requireNotNull(HayBookReadAloudHistoryPolicy.encode(original))
        assertEquals(original,HayBookReadAloudHistoryPolicy.decode(encoded))
        assertTrue(encoded.startsWith("HAYBOOK_PRACTICE_SUMMARY_V1\n"))
        assertFalse(encoded.contains("speech"))
        assertEquals(emptyList<HayBookReadAloudHistoryPolicy.Record>(),HayBookReadAloudHistoryPolicy.decode(requireNotNull(HayBookReadAloudHistoryPolicy.encode(emptyList()))))
    }
    @Test fun malformedOrForgedRecordsAreRejected(){
        val encoded=requireNotNull(HayBookReadAloudHistoryPolicy.encode(listOf(record())))
        assertNull(HayBookReadAloudHistoryPolicy.decode(encoded.replace("|87\n","|99\n")))
        assertNull(HayBookReadAloudHistoryPolicy.decode(encoded.replace("|8|7|1|","|8|7|0|")))
        assertNull(HayBookReadAloudHistoryPolicy.decode(encoded+"book title\n"))
        assertNull(HayBookReadAloudHistoryPolicy.decode(encoded.dropLast(1)))
        assertNull(HayBookReadAloudHistoryPolicy.decode("a".repeat(4097)))
        assertNull(HayBookReadAloudHistoryPolicy.encode(listOf(record(),record())))
        assertNull(HayBookReadAloudHistoryPolicy.encode(listOf(record(result=HayBookReadAloudPolicy.Result(8,70,62,0)))))
    }
    @Test fun noAutomaticEvictionAndExactDelete(){
        val full=(1..20).map{record(it)}
        assertNull(HayBookReadAloudHistoryPolicy.add(full,record(21)))
        val removed=requireNotNull(HayBookReadAloudHistoryPolicy.remove(full,record().id))
        assertEquals(full.drop(1),removed)
        assertNull(HayBookReadAloudHistoryPolicy.remove(removed,record().id))
        assertEquals(listOf(record(21))+removed,HayBookReadAloudHistoryPolicy.add(removed,record(21)))
        assertNull(HayBookReadAloudHistoryPolicy.add(removed,record(2)))
    }
    @Test fun actualReadAloudComparisonRemainsValid(){
        listOf("bir iki üç dört","bir üç dört","bambaşka söz")
            .forEach{heard->
                val result=requireNotNull(HayBookReadAloudPolicy.compare("bir iki üç dört",heard))
                assertTrue(HayBookReadAloudHistoryPolicy.validResult(result))
            }
    }
}
