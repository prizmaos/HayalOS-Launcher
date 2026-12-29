package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayCastPointerPolicyTest {
    @Test fun explicitActivationMonotonicMovesAndHideRejectStaleOrOutOfScope(){
        val state=HayCastPointerPolicy.State()
        val id="a".repeat(32);val other="b".repeat(32)
        fun request(sequence:Long,activate:Boolean=false,visible:Boolean=true,mode:String=id,x:Double=.4)=
            HayCastPointerPolicy.Request(mode,sequence,activate,visible,x,.6)
        assertFalse(state.accept(request(1),1000))
        assertTrue(state.accept(request(1,activate=true),1000))
        assertFalse(state.accept(request(2,mode=other),1200))
        assertFalse(state.accept(request(2,x=Double.NaN),1200))
        assertFalse(state.accept(request(2),1010))
        assertTrue(state.accept(request(2),1200))
        assertFalse(state.accept(request(2),1300))
        assertTrue(state.accept(request(3,visible=false),1201))
        assertFalse(state.accept(request(4),1500))
        assertTrue(state.accept(request(1,activate=true,mode=other),1600))
        state.clear()
        assertFalse(state.accept(request(2,mode=other),1800))
    }
}
