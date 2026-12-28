package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test

class ScenePresetPolicyTest{
 @Test fun actualPlansMaintainExistingMeaning(){
  val p=ScenePresetPolicy
  val cinema=p.plan("cinema"){if(it=="midnight")0 else 5}
  assertEquals(0,cinema["theme"]);assertEquals(false,cinema["wPrayer"]);assertEquals(true,cinema["wWeather"])
  val focus=p.plan("focus"){0}
  assertEquals(false,focus["anim"]);assertEquals(false,focus["module.media"])
  val default=p.plan("default"){0}
  assertEquals(true,default["module.media"]);assertEquals(false,default["bigText"]);assertEquals(true,default["wClock"])
 }
 @Test fun previewIncludesOnlyChangesAndRejectsStaleUndo(){
  val p=ScenePresetPolicy
  val current=mapOf<String,Any>("anim" to true,"boot" to true,"theme" to 4)
  val resolved=mapOf<String,Any>("anim" to false,"boot" to true)
  val v=p.preview("saver",current,resolved)!!
  assertEquals(mapOf("anim" to true),v.before);assertEquals(mapOf("anim" to false),v.after)
  assertTrue(p.matches(current,v.before));assertFalse(p.matches(current,v.after))
  assertTrue(p.matches(current+("anim" to false),v.after))
  assertNull(p.preview("missing",current,resolved))
 }
}
