package com.hayalos.launcher

import kotlin.math.roundToInt

/** Supported text-cue renderer options; corrupt preferences always fall back safely. */
@ConsistentCopyVisibility
internal data class HayTvSubtitleAppearance private constructor(
    val backgroundPercent: Int,
    val edge: String,
    val bottomPercent: Int,
    val font: String
) {
    val backgroundArgb: Int get() = ((backgroundPercent * 255f / 100f).roundToInt() shl 24)
    val bottomFraction: Float get() = bottomPercent / 100f

    companion object {
        val backgrounds = listOf(0, 40, 70, 100)
        val edges = listOf("outline", "shadow", "none")
        val bottoms = listOf(8, 12, 18, 24)
        val fonts = listOf("default", "bold", "mono")
        fun normalized(background: Int, edge: String, bottom: Int, font: String) =
            HayTvSubtitleAppearance(
                background.takeIf { it in backgrounds } ?: 0,
                edge.takeIf { it in edges } ?: "outline",
                bottom.takeIf { it in bottoms } ?: 8,
                font.takeIf { it in fonts } ?: "default"
            )
    }
}
