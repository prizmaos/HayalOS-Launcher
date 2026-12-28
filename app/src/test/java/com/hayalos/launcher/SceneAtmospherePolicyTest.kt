package com.hayalos.launcher

import org.junit.Test
import org.junit.Assert.*

class SceneAtmospherePolicyTest {
 @Test fun overnightFadeAndNoDaytimeDimming(){
    val settings=SceneAtmospherePolicy.Settings(nightEnabled=true,startHour=22,endHour=6,shade=30)
    assertEquals(0f,SceneAtmospherePolicy.nightAlpha(settings,21*60+59),.001f)
    assertEquals(0f,SceneAtmospherePolicy.nightAlpha(settings,22*60),.001f)
    assertEquals(.15f,SceneAtmospherePolicy.nightAlpha(settings,22*60+15),.001f)
    assertEquals(.3f,SceneAtmospherePolicy.nightAlpha(settings,0),.001f)
    assertEquals(.15f,SceneAtmospherePolicy.nightAlpha(settings,5*60+45),.001f)
    assertEquals(0f,SceneAtmospherePolicy.nightAlpha(settings,6*60),.001f)
 }
 @Test fun daytimeIntervalDisabledInvalidAndStrictEncoding(){
    val s=SceneAtmospherePolicy.Settings(effect=SceneAtmospherePolicy.Effect.RAIN,nightEnabled=true,startHour=12,endHour=14,shade=20)
    assertEquals(.2f,SceneAtmospherePolicy.nightAlpha(s,13*60),.001f)
    assertEquals(0f,SceneAtmospherePolicy.nightAlpha(s.copy(nightEnabled=false),13*60),.001f)
    assertEquals(0f,SceneAtmospherePolicy.nightAlpha(s.copy(endHour=12),13*60),.001f)
    assertEquals(0f,SceneAtmospherePolicy.nightAlpha(s,-1),.001f)
    assertEquals(s,SceneAtmospherePolicy.decode(SceneAtmospherePolicy.encode(s)))
    assertNull(SceneAtmospherePolicy.decode("RAIN|100|true|12|14|20"))
 }
 @Test fun boundedMotionOnlyWhenForegroundAndEnabled(){
    assertEquals(0,SceneAtmospherePolicy.particleCount(SceneAtmospherePolicy.Effect.OFF,true))
    assertEquals(8,SceneAtmospherePolicy.particleCount(SceneAtmospherePolicy.Effect.RAIN,false))
    assertEquals(18,SceneAtmospherePolicy.particleCount(SceneAtmospherePolicy.Effect.SNOW,true))
    assertFalse(SceneAtmospherePolicy.animate(SceneAtmospherePolicy.Effect.SNOW,true,false))
    assertFalse(SceneAtmospherePolicy.animate(SceneAtmospherePolicy.Effect.SUNSET,true,true))
    assertTrue(SceneAtmospherePolicy.animate(SceneAtmospherePolicy.Effect.STARS,true,true))
 }
}
