package com.hayalos.launcher
import org.junit.Assert.*
import org.junit.Test
class HayalTroubleshootPolicyTest{
 @Test fun distinguishesUnknownNetworkFromOffline(){
  val unknown=HayalTroubleshootPolicy.rows(HayalTroubleshootPolicy.Topic.PLAYER,HayalTroubleshootPolicy.Snapshot())
  assertTrue(unknown.any{it.label=="İnternet"&&it.value=="Ölçülemedi"})
  val offline=HayalTroubleshootPolicy.rows(HayalTroubleshootPolicy.Topic.PLAYER,HayalTroubleshootPolicy.Snapshot(network=HayalTroubleshootPolicy.Network.OFFLINE,sources=0))
  assertTrue(offline.any{it.label=="İnternet"&&it.attention})
  assertTrue(offline.any{it.label=="Onaylı kaynaklar"&&it.attention})
 }
 @Test fun pairCountIsNotConnectionGuaranteeAndUpdateNotGuessed(){
  val cast=HayalTroubleshootPolicy.rows(HayalTroubleshootPolicy.Topic.CAST,HayalTroubleshootPolicy.Snapshot(paired=2))
  assertTrue(cast.any{it.label=="Onaylı cihazlar"&&it.value=="2"})
  assertTrue(cast.none{it.value.contains("Bağlantı başarılı")})
  val update=HayalTroubleshootPolicy.rows(HayalTroubleshootPolicy.Topic.UPDATE,HayalTroubleshootPolicy.Snapshot(freeMb=100,version="4.4.0"))
  assertTrue(update.any{it.label=="Boş depolama"&&it.attention})
  assertTrue(update.none{it.value.contains("Güncel")})
 }
 @Test fun hiddenCountsAndExactRoutes(){
  assertTrue(HayalTroubleshootPolicy.rows(HayalTroubleshootPolicy.Topic.CAST,HayalTroubleshootPolicy.Snapshot()).none{it.label=="Onaylı cihazlar"})
  assertEquals("keytest",HayalTroubleshootPolicy.Topic.REMOTE.route)
  assertEquals("update",HayalTroubleshootPolicy.Topic.UPDATE.route)
 }
}
