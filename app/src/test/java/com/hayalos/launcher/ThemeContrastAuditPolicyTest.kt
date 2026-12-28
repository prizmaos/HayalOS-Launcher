package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastAuditPolicyTest {

    @Test
    fun auditsAllTwentyThemesWithStableBodyTextContrast() {
        assertEquals(20, Themes.size)
        val reports = ThemeContrastAuditPolicy.auditAll(Themes)
        assertEquals(20, reports.size)

        val weakBody = reports.filterNot { it.textOnPanel.passes }
        assertTrue(
            "Expected all 20 themes to keep readable primary text (>= 4.5:1), weak: ${weakBody.joinToString { "${it.themeId}=${it.textOnPanel.formattedRatio}" }}",
            weakBody.isEmpty()
        )
    }

    @Test
    fun summaryLineReportsTurkishLabelsAndStatus() {
        val report = ThemeContrastAuditPolicy.audit(Themes.first())
        val summary = ThemeContrastAuditPolicy.summaryLine(report)
        assertTrue(summary.contains("Kontrast (panel)"))
        assertTrue(summary.contains("Metin "))
        assertTrue(summary.contains("Vurgu "))
        assertTrue(summary.contains("İkincil "))
    }
}
