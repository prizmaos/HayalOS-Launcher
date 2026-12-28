package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test
class HayTvCategoryAliasPolicyTest{
 @Test fun isolatedBySourceKindAndSeason(){
  val p=HayTvCategoryAliasPolicy;val key=p.key("one","live","SPOR")!!
  val aliases=mapOf(key to "Spor özel")
  assertEquals(listOf("Spor özel"),p.keys(aliases,"one","live","spor",false))
  assertEquals(true,p.matches(aliases,"one","live","spor",false,"Spor özel"))
  assertNull(p.keys(aliases,"two","live","spor",false))
  assertNull(p.keys(aliases,"one","radio","spor",false))
  assertNull(p.keys(aliases,"one","live","spor",true))
 }
 @Test fun invalidReservedAndSourceCredentialsAreNotUsed(){
  val p=HayTvCategoryAliasPolicy
  listOf("Tümü","FAVORI TV","favoriler","https://bad","").forEach{assertNull(p.label(it))}
  assertEquals("Çocuk ve aile",p.label(" Çocuk ve aile "))
  assertNull(p.key("external-share","live","x"))
 }
}
