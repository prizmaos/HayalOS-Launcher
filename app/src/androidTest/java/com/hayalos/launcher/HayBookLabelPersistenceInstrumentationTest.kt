package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HayBookLabelPersistenceInstrumentationTest {
    @Test fun legacyAndNewMetadataRoundTrip(){
        val legacy=HayBookBibliographic(isbn="9780306406157",description="Not",year="2024")
        val oldJson=HayBookBibliographicStore.encode(legacy)
        assertFalse(JSONObject(oldJson).has("labels"))
        assertEquals(legacy,HayBookBibliographicStore.decode(oldJson))
        val tagged=legacy.copy(labels=listOf("Aile","Şiir"))
        assertEquals(tagged,HayBookBibliographicStore.decode(HayBookBibliographicStore.encode(tagged)))
        assertTrue(runCatching{HayBookBibliographicStore.decode(JSONObject(oldJson).put("labels",org.json.JSONArray(listOf("Şiir","siir"))).toString())}.isFailure)
    }
    @Test fun legacyAndNewSavedRulesRoundTrip(){
        val legacy=HayBookSavedCollections.Rule("Ailem",null,HayBookSmartCollections.Status.ALL,null,null,false,null,"",HayBookSmartCollections.Sort.TITLE)
        assertFalse(legacy.toJson().has("label"))
        assertEquals(legacy,HayBookSavedCollections.parse(legacy.toJson()))
        val tagged=legacy.copy(label="Şiir")
        assertEquals(tagged,HayBookSavedCollections.parse(tagged.toJson()))
        assertTrue(runCatching{HayBookSavedCollections.parse(tagged.toJson().put("label",""))}.isFailure)
    }
}
