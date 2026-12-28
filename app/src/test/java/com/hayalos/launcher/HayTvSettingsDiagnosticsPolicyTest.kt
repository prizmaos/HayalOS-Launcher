package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class HayTvSettingsDiagnosticsPolicyTest {
    private val policy = HayTvSettingsDiagnosticsPolicy
    @Test fun reportsOnlySupportedChangedValues() {
        val rows = policy.rows(mapOf("seek_seconds" to 10, "controls_hide_seconds" to 30, "secret_url" to "secret"))
        assertEquals(listOf("controls_hide_seconds"), rows.filter { it.changed }.map { it.key })
        assertTrue(rows.none { it.key == "secret_url" })
        assertEquals("30 sn",rows.first { it.key == "controls_hide_seconds" }.currentLabel)
        assertEquals("8 sn",rows.first { it.key == "controls_hide_seconds" }.defaultLabel)
    }
    @Test fun invalidOrStaleValuesCannotBeRestored() {
        val row = policy.rows(mapOf("seek_seconds" to 20)).first { it.key == "seek_seconds" }
        assertTrue(policy.canReset(row,20))
        assertFalse(policy.canReset(row,30))
        assertFalse(policy.canReset(row,null))
        assertFalse(policy.canUndo(row.key,"secret",false))
        assertFalse(policy.canUndo(row.key,20,true))
        assertTrue(policy.canUndo(row.key,20,false))
        assertFalse(policy.canUndo("secret_url","secret",false))
    }
}
