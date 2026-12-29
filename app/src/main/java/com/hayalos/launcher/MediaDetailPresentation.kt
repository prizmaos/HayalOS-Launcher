package com.hayalos.launcher

/** Pure detail-window policy. Presentation changes never change a playback entitlement. */
internal data class MediaDetailLayout(
    val wide: Boolean,
    val heroStacked: Boolean,
    val posterOnRight: Boolean,
    val landscapeArtwork: Boolean,
    val guideFirst: Boolean,
    val stackedGuide: Boolean,
    val radius: Int,
    val horizontalPadding: Int,
    val spacing: Int,
    val posterFraction: Float
)

internal object MediaDetailPresentation {
    fun layout(
        themeId: String, widthDp: Float, heightDp: Float,
        template: MediaDetailAppearancePolicy.Template = MediaDetailAppearancePolicy.Template.THEME,
        density: MediaDetailAppearancePolicy.Density = MediaDetailAppearancePolicy.Density.THEME
    ): MediaDetailLayout {
        val wide = widthDp >= 620f
        val compact = !wide || heightDp < 300f
        val base = when (themeId) {
            "skin-nova-command" -> MediaDetailLayout(wide, !wide, false, !wide, false, compact, 12, if(wide) 24 else 14, 12, .24f)
            "skin-mosaic-pro" -> MediaDetailLayout(wide, !wide, false, true, false, true, 18, if(wide) 22 else 14, 12, .40f)
            "skin-ivory-lounge" -> MediaDetailLayout(wide, !wide, wide, !wide, true, compact, 10, if(wide) 24 else 14, 14, .22f)
            else -> MediaDetailLayout(wide, !wide, false, !wide, false, compact, 22, if(wide) 22 else 14, 14, .21f)
        }
        // Responsive constraints take precedence over user preference.
        val selected = when (template) {
            MediaDetailAppearancePolicy.Template.THEME -> base
            MediaDetailAppearancePolicy.Template.POSTER_LEFT -> base.copy(
                heroStacked = !wide, posterOnRight = false, landscapeArtwork = !wide,
                guideFirst = false, stackedGuide = compact, posterFraction = .23f
            )
            MediaDetailAppearancePolicy.Template.POSTER_RIGHT -> base.copy(
                heroStacked = !wide, posterOnRight = wide, landscapeArtwork = !wide,
                guideFirst = true, stackedGuide = compact, posterFraction = .23f
            )
            MediaDetailAppearancePolicy.Template.CINEMA -> base.copy(
                heroStacked = !wide, posterOnRight = false, landscapeArtwork = true,
                guideFirst = false, stackedGuide = compact, posterFraction = .40f
            )
            MediaDetailAppearancePolicy.Template.STACKED -> base.copy(
                heroStacked = true, posterOnRight = false, landscapeArtwork = true,
                guideFirst = false, stackedGuide = true, posterFraction = .28f
            )
        }
        return when (density) {
            MediaDetailAppearancePolicy.Density.THEME -> selected
            MediaDetailAppearancePolicy.Density.COMPACT -> selected.copy(
                horizontalPadding = if(wide) 14 else 10, spacing = 8
            )
            MediaDetailAppearancePolicy.Density.SPACIOUS -> selected.copy(
                horizontalPadding = if(wide) 28 else 16, spacing = if(wide) 18 else 12
            )
        }
    }

    fun canOpen(sourceId: String, sourceItemId: String, packageName: String, intentUri: String, streamUrl: String): Boolean =
        packageName.isNotBlank() || intentUri.isNotBlank() || streamUrl.isNotBlank() ||
            (sourceId.isNotBlank() && sourceId != "builtin-stremio-cinemeta" && sourceItemId.isNotBlank())

    fun playLabel(canOpen: Boolean, live: Boolean, series: Boolean, hasResume: Boolean, externalSearch: Boolean): String = when {
        !canOpen && live -> "Kaynak bilgisi"
        !canOpen || externalSearch -> "Yayın yerini ara"
        live -> "Canlı izle"
        hasResume -> "Devam et"
        series -> "Oynatıcıda bölüm seç"
        else -> "Oynat"
    }

    fun selectedSeason(seasons: List<Int>, requested: Int): Int =
        requested.takeIf { it in seasons } ?: seasons.sorted().firstOrNull() ?: requested
}
