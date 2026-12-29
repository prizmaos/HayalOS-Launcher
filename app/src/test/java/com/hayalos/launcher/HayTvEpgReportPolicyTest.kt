package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvEpgReportPolicyTest {
    private val p=HayTvEpgReportPolicy
    private val now=1_770_000_000_000L
    private val id="source-a"
    private fun programme(channel:String,start:Long,end:Long,source:String=id,title:String="Programme")=
        IptvProgram(channel,title,now+start,now+end,source,"","")
    private fun report(vararg rows:IptvProgram)=p.report(HayTvParsedGuide(rows.toList(),rows.size),id,now,now)
    @Test fun distinguishNoProgramsNoMappingAndStaleFromFresh() {
        assertEquals(HayTvGuideCause.NO_PROGRAMMES,p.report(HayTvParsedGuide(emptyList(),0),id,now,now).cause)
        assertEquals(HayTvGuideCause.NO_MATCH,p.report(HayTvParsedGuide(emptyList(),10),id,now,now).cause)
        assertEquals(HayTvGuideCause.NO_MATCH,report(programme("one",0,3000,"source-b")).cause)
        assertEquals(HayTvGuideCause.STALE,report(programme("one",-5000,-1000)).cause)
        assertTrue(report(programme("one",-1000,5000)).fresh)
    }
    @Test fun partialFallbackFillsMissingWithoutOverwritingPrimary() {
        val original=programme("one",0,5000,title="Primary")
        val primary=report(original)
        val fallback=report(programme("one",1000,3000,title="Conflict"),programme("one",5000,9000,title="Gap"),
            programme("two",0,9000,title="Missing channel"),programme("foreign",0,5000,"source-b"))
        val merged=p.merge(primary,fallback,id,now)
        assertEquals(setOf("Primary","Gap","Missing channel"),merged.programs.map{it.title}.toSet())
        assertEquals(2,merged.fallbackCount)
        assertTrue(merged.fresh)
    }
    @Test fun failedRefreshDoesNotBecomeFreshAndOldCacheExpires() {
        val old=report(programme("one",0,5000))
        val failure=p.failure(HayTvGuideCause.TIMEOUT)
        val retained=p.retained(failure,old,1000,now)
        assertEquals(HayTvGuideCause.TIMEOUT,retained.cause)
        assertTrue(retained.cached)
        assertFalse(retained.fresh)
        assertEquals(old.programs,retained.programs)
        assertTrue(p.retained(failure,old,p.CACHE_AGE_MS,now).programs.isEmpty())
        assertTrue(p.retained(failure,old,1000,now+6000).programs.isEmpty())
    }
    @Test fun decodeTurkishXmltvAndRemoveOnlySafeExternalDtd() {
        val xml="""<?xml version="1.0" encoding="ISO-8859-9"?><!DOCTYPE tv SYSTEM "xmltv.dtd"><tv><channel id="1"><display-name>İstanbul</display-name></channel></tv>"""
        val decoded=p.decodeXml(xml.toByteArray(java.nio.charset.Charset.forName("ISO-8859-9")))
        assertTrue(decoded.contains("İstanbul"))
        assertFalse(p.safeXml(decoded).contains("<!DOCTYPE"))
        assertTrue(p.safeXml(decoded).contains("<tv>"))
        assertTrue(runCatching{p.safeXml("""<!DOCTYPE tv [<!ENTITY x SYSTEM "file:///local">]><tv/>""")}.isFailure)
        assertTrue(runCatching{p.safeXml("<!DOCTYPE html><tv/>")}.isFailure)
    }
    @Test fun packagedFallbackNeverAppliesToCustomOrChangedGuide() {
        val packaged=HAYALOS_BUILTIN_IPTV_SOURCES.first{it.type=="nexus"}
        assertTrue(HayTvEpgFallbackConsent.eligible(packaged))
        assertFalse(HayTvEpgFallbackConsent.eligible(packaged.copy(id="custom")))
        assertFalse(HayTvEpgFallbackConsent.eligible(packaged.copy(address="https://another.invalid/by-country/tr.json")))
        assertFalse(HayTvEpgFallbackConsent.eligible(packaged.copy(epgUrl="https://another.invalid/guide.xml")))
    }
}
