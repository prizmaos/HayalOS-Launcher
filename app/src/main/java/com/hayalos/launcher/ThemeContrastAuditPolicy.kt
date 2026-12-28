package com.hayalos.launcher

import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt

/**
 * Pure WCAG contrast audit helper for the 20 HayalOS themes (TX11).
 * Reuses ThemeContrastPolicy on solid theme swatches only; never claims measured photo/gradient contrast.
 */
internal object ThemeContrastAuditPolicy {
    const val MIN_TEXT_AA = 4.5
    const val MIN_UI_AA = 3.0

    data class SwatchCheck(
        val label: String,
        val ratio: Double,
        val minimum: Double,
        val recommendedForegroundArgb: Int
    ) {
        val passes: Boolean get() = ratio >= minimum
        val formattedRatio: String get() = "${(ratio * 10.0).roundToInt() / 10.0}:1"
    }

    data class ThemeReport(
        val themeId: String,
        val title: String,
        val textOnPanel: SwatchCheck,
        val accentOnPanel: SwatchCheck,
        val mutedOnPanel: SwatchCheck
    ) {
        val checks: List<SwatchCheck> get() = listOf(textOnPanel, accentOnPanel, mutedOnPanel)
        val warnings: List<String> get() = checks.filterNot { it.passes }.map {
            "${it.label} (${it.formattedRatio} < ${it.minimum}:1)"
        }
        val allPass: Boolean get() = warnings.isEmpty()
    }

    fun audit(theme: AppTheme): ThemeReport {
        val panel = theme.panelFill.toArgb()
        val base = theme.hues.b.toArgb()
        val ink = homeInk(theme).toArgb()
        val muted = homeMuted(theme).toArgb()
        val accent = theme.hues.a.toArgb()

        val textEval = ThemeContrastPolicy.evaluate(panel, ink, base)
        val accentEval = ThemeContrastPolicy.evaluate(panel, accent, base)
        val mutedEval = ThemeContrastPolicy.evaluate(panel, muted, base)

        return ThemeReport(
            themeId = theme.id,
            title = theme.title,
            textOnPanel = SwatchCheck("Ana metin", textEval.ratio, MIN_TEXT_AA, textEval.recommendedForeground),
            accentOnPanel = SwatchCheck("Vurgu rengi", accentEval.ratio, MIN_UI_AA, accentEval.recommendedForeground),
            mutedOnPanel = SwatchCheck("İkincil metin", mutedEval.ratio, MIN_UI_AA, mutedEval.recommendedForeground)
        )
    }

    fun auditAll(themes: List<AppTheme>): List<ThemeReport> = themes.map(::audit)

    fun summaryLine(report: ThemeReport): String {
        val base = "Kontrast (panel) • Metin ${report.textOnPanel.formattedRatio} • Vurgu ${report.accentOnPanel.formattedRatio} • İkincil ${report.mutedOnPanel.formattedRatio}"
        return if (report.allPass) "$base • AA uygun"
        else "$base • Uyarı: ${report.warnings.joinToString(", ")}"
    }
}
