package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayBookCursorPolicyTest{
 @Test fun engineLineSentenceAndSearchRanges(){
    val text="Merhaba dünya. Yeni cümle burada."
    val s=text.indexOf("dünya")
    val engine=HayBookCursorPolicy.Range(s,s+5)
    assertEquals(engine,HayBookCursorPolicy.range(text,s,s+5,HayBookCursorPolicy.Mode.ENGINE,emptyList(),"tr-TR"))
    assertEquals(HayBookCursorPolicy.Range(0,14),HayBookCursorPolicy.range(text,s,s+5,HayBookCursorPolicy.Mode.SENTENCE,emptyList(),"tr-TR"))
    assertEquals(HayBookCursorPolicy.Range(0,15),HayBookCursorPolicy.range(text,s,s+5,HayBookCursorPolicy.Mode.LINE,listOf(0,15),"tr-TR"))
    assertEquals(engine,HayBookCursorPolicy.range(text,s,s+5,HayBookCursorPolicy.Mode.LINE,emptyList(),"tr-TR"))
 }
 @Test fun rejectsInvalidRangesAndDoesNotSplitSurrogatePairs(){
    val text="A😀B"
    assertFalse(HayBookCursorPolicy.validEngineRange(text,2,3,4))
    assertTrue(HayBookCursorPolicy.validEngineRange(text,1,3,4))
    assertFalse(HayBookCursorPolicy.validEngineRange(text,1,4,3))
    assertNull(HayBookCursorPolicy.range(text,4,4,HayBookCursorPolicy.Mode.ENGINE,emptyList(),"tr-TR"))
    assertEquals(HayBookCursorPolicy.Range(1,3),HayBookCursorPolicy.range(text,1,1,HayBookCursorPolicy.Mode.ENGINE,emptyList(),"tr-TR"))
 }
 @Test fun perProfileModeKeysAndCycle(){
    assertNotEquals(HayBookCursorPolicy.key("MAIN"),HayBookCursorPolicy.key("CHILD"))
    assertNull(HayBookCursorPolicy.key("GUEST"))
    assertEquals(HayBookCursorPolicy.Mode.ENGINE,HayBookCursorPolicy.parse("invalid"))
    assertEquals(HayBookCursorPolicy.Mode.LINE,HayBookCursorPolicy.Mode.ENGINE.next())
    assertEquals(HayBookCursorPolicy.Mode.ENGINE,HayBookCursorPolicy.Mode.SENTENCE.next())
 }
}
