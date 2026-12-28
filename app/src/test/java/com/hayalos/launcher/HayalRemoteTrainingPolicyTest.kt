package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
class HayalRemoteTrainingPolicyTest{
 @Test fun validProgressWrongTargetAndCompletion(){
    val first=HayalRemoteTrainingPolicy.State()
    val wrong=HayalRemoteTrainingPolicy.press(first,"player")
    assertEquals(0,wrong.step);assertEquals(1,wrong.mistakes)
    val next=HayalRemoteTrainingPolicy.press(wrong,"settings")
    assertEquals(1,next.step)
    val final=HayalRemoteTrainingPolicy.press(HayalRemoteTrainingPolicy.press(next,"player"),"cast")
    assertTrue(final.complete);assertEquals(1,final.mistakes)
    assertEquals(final,HayalRemoteTrainingPolicy.press(final,"home"))
 }
 @Test fun unknownTargetsAreIgnored(){
    val initial=HayalRemoteTrainingPolicy.State()
    assertEquals(initial,HayalRemoteTrainingPolicy.press(initial,"unrecognized"))
    assertEquals("settings",HayalRemoteTrainingPolicy.target(initial)?.id)
 }
}
