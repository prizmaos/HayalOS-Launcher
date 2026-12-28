package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class MediaDetailWindowPolicyTest {
 @Test fun compactRequiresEnoughRoomAndNeverChangesDefault(){
  assertFalse(MediaDetailWindowPolicy.layout(960,540,false).compact)
  val compact=MediaDetailWindowPolicy.layout(960,540,true)
  assertTrue(compact.compact)
  assertTrue(compact.widthFraction < .96f && compact.heightFraction < .96f)
  assertFalse(MediaDetailWindowPolicy.layout(360,800,true).compact)
  assertFalse(MediaDetailWindowPolicy.layout(800,320,true).compact)
 }
 @Test fun themeAndProfileSelectionsRemainIndependent(){
  assertNotEquals(MediaDetailWindowPolicy.key("MAIN","midnight"),MediaDetailWindowPolicy.key("CHILD","midnight"))
  assertNotEquals(MediaDetailWindowPolicy.key("MAIN","midnight"),MediaDetailWindowPolicy.key("MAIN","skin-aurora-tv"))
  assertNull(MediaDetailWindowPolicy.key("GUEST","midnight"))
  assertNull(MediaDetailWindowPolicy.key("MAIN",""))
 }
}
