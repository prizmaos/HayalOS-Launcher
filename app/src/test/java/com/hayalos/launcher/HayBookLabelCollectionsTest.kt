package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayBookLabelCollectionsTest {
    private fun entry(id:String,format:String="epub",opened:Boolean=true,favorite:Boolean=true,labels:List<String> = emptyList()) =
        HayBookSmartCollections.Entry(HayBookRecord(id,id,"Yazar",format,"unused"),opened,favorite,
            HayBookTags(language="Türkçe",genre="Roman"),bibliographic=HayBookBibliographic(labels=labels))

    @Test fun labelsAreBoundedAndUniquelyFolded(){
        assertEquals(listOf("Aile","Şiir"),HayBookBibliographicPolicy.parseLabels(" Aile , Şiir "))
        assertEquals(emptyList<String>(),HayBookBibliographicPolicy.parseLabels(" "))
        assertNull(HayBookBibliographicPolicy.parseLabels("Şiir, siir"))
        assertNull(HayBookBibliographicPolicy.parseLabels("Aile,"))
        assertNull(HayBookBibliographicPolicy.parseLabels("Aile\n"))
        assertNull(HayBookBibliographicPolicy.parseLabels("x".repeat(25)))
        assertNull(HayBookBibliographicPolicy.labels((1..9).map{"Etiket"+it}))
        assertNull(HayBookBibliographicPolicy.labels(listOf("a,b")))
    }

    @Test fun labelFacetIsExactAndIntersectsOtherRules(){
        val entries=listOf(entry("a",labels=listOf("Şiir")),entry("b",labels=listOf("Şiirler")),
            entry("c",format="pdf",labels=listOf("Şiir")),entry("d",favorite=false,labels=listOf("Şiir")))
        assertEquals(listOf("a"),HayBookSmartCollections.filter(entries,"epub",HayBookSmartCollections.Status.OPENED,
            "Roman","Türkçe",true,label="siir").map{it.record.id})
        assertEquals(listOf("a","b","c","d"),HayBookSmartCollections.filter(entries,null,
            HayBookSmartCollections.Status.ALL,null,null,false,query="siir").map{it.record.id})
        assertTrue(HayBookSmartCollections.filter(entries,null,HayBookSmartCollections.Status.ALL,null,null,false,label="Yok").isEmpty())
    }

    @Test fun bulkAddsAndRemovesOnlySelectedExactLabels(){
        val a=entry("a",labels=listOf("Aile"));val b=entry("b",labels=listOf("Şiir"))
        val before=a.bibliographic.copy(isbn="9780306406157",series="Seri",volume="2",publisher="Yayınevi",description="Not",year="2024")
        val selected=listOf(HayBookBibliographicBulkPolicy.Selection(a.record,before),HayBookBibliographicBulkPolicy.Selection(b.record,b.bibliographic))
        val added=HayBookBibliographicBulkPolicy.preview(selected,null,null,"siir")!!
        assertEquals(1,added.size)
        assertEquals(before.copy(labels=listOf("Aile","siir")),added.single().after)
        val removed=HayBookBibliographicBulkPolicy.preview(selected,null,null,"şiir",true)!!
        assertEquals(listOf("b"),removed.map{it.record.id})
        assertEquals(emptyList<String>(),removed.single().after.labels)
        val full=before.copy(labels=(1..8).map{"Etiket"+it})
        assertNull(HayBookBibliographicBulkPolicy.preview(listOf(HayBookBibliographicBulkPolicy.Selection(a.record,full)),null,null,"Yeni"))
    }

    @Test fun savedRulesDistinguishLabelAndPreserveLegacyDefaults(){
        val legacy=HayBookSavedCollections.Rule("Ailem",null,HayBookSmartCollections.Status.ALL,null,null,false,null,"",HayBookSmartCollections.Sort.TITLE)
        assertNull(legacy.label)
        assertTrue(legacy.valid())
        assertTrue(legacy.copy(label="Şiir").valid())
        assertFalse(legacy.copy(label=" Şiir").valid())
        assertFalse(legacy.copy(label="x".repeat(25)).valid())
        assertEquals(listOf(legacy.copy(label="Şiir")),HayBookSavedCollections.replaceRule(listOf(legacy),legacy,legacy.copy(label="Şiir")))
    }
}
