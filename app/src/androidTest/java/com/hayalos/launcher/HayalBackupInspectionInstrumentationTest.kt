package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HayalBackupInspectionInstrumentationTest {
    private fun root() = JSONObject().put("application","com.hayalos.launcher").put("format",1)
        .put("launcher",JSONObject().put("theme",JSONObject().put("type","string").put("value","test")))
        .put("advanced",JSONObject())
    @Test fun validBackupReportsCountsWithoutValues() {
        val source=root().apply { getJSONObject("launcher").put("api_key",JSONObject().put("type","string").put("value","secret-example")) }.toString()
        val result=HayalBackup.inspect(source)!!
        assertEquals(1,result.sections["launcher"])
        assertEquals(1,result.protectedCount)
        assertFalse(result.toString().contains("secret-example"))
        assertFalse(result.toString().contains("api_key"))
        assertEquals(64,result.fingerprint.length)
    }
    @Test fun malformedOptionalSectionCannotMeanEmptySection() {
        assertNull(HayalBackup.inspect(root().put("widgets","bad").toString()))
        assertNull(HayalBackup.inspect(root().put("appearance",JSONObject().put("hayalos_unified_home",false)).toString()))
    }
    @Test fun typedValuesRejectCoercionAndUnknownTypes() {
        listOf("unknown" to 1, "int" to 1.5, "int" to 2147483648L, "boolean" to "true", "string" to 1).forEach { (type,value) ->
            val source=root().apply { getJSONObject("launcher").put("wrong",JSONObject().put("type",type).put("value",value)) }.toString()
            assertNull(HayalBackup.inspect(source))
        }
    }
    @Test fun skippedOptionalFilesAreAbsentFromRestorePayload() {
        val backup=root().put("widgets",JSONObject()).put("prayer",JSONObject()).put("dataStore",JSONObject())
        val selected=JSONObject(HayalBackup.selectOptionalSections(backup.toString(),setOf("prayer"))!!)
        assertTrue(selected.has("launcher"))
        assertTrue(selected.has("advanced"))
        assertTrue(selected.has("dataStore"))
        assertTrue(selected.has("prayer"))
        assertFalse(selected.has("widgets"))
        assertNull(HayalBackup.selectOptionalSections(backup.toString(),setOf("unknown")))
    }
    @Test fun legacyBackupIsReadOnlyAndTyped() {
        val old=JSONObject().put("app","HayalOS").put("prefs",JSONObject().put("theme",JSONObject().put("t","s").put("v","test")))
        assertTrue(HayalBackup.inspect(old.toString())!!.legacy)
        old.getJSONObject("prefs").put("broken",JSONObject().put("t","b").put("v",1))
        assertNull(HayalBackup.inspect(old.toString()))
    }
}
