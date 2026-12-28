package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID
class HayBookQuestionPolicyTest {
    private val draft=HayBookQuestionPolicy.Draft(" Matematik ","Sayıl ar","2+2?",listOf("4","5"),0,"Açıklama")
    private fun q(i:Int)=HayBookQuestionPolicy.question("custom-"+UUID(0,i.toLong()),draft)!!
    @Test fun validatesAndRejectsDuplicateOrImpossibleOptions(){
        val valid=HayBookQuestionPolicy.normalized(draft)!!
        assertEquals("Matematik",valid.exam)
        assertNull(HayBookQuestionPolicy.normalized(draft.copy(options=listOf("4"," 4 "))))
        assertNull(HayBookQuestionPolicy.normalized(draft.copy(correct=2)))
        assertNull(HayBookQuestionPolicy.normalized(draft.copy(stem=" ")))
        assertNull(HayBookQuestionPolicy.question("math-1",draft))
    }
    @Test fun editReplacesIdentityAndRejectsStaleSelection(){
        val first=q(1); val second=q(2)
        val result=HayBookQuestionPolicy.change(listOf(first),first,second)
        assertEquals(listOf(second),result)
        assertNull(HayBookQuestionPolicy.change(result!!,first,q(3)))
        assertNull(HayBookQuestionPolicy.change(result,null,second))
    }
    @Test fun capPreventsAppendingPastLimitButAllowsRevision(){
        val rows=(1..500).map(::q)
        assertNull(HayBookQuestionPolicy.change(rows,null,q(501)))
        assertEquals(500,HayBookQuestionPolicy.change(rows,rows.first(),q(501))!!.size)
    }
}
