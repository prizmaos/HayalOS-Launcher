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
            "midnight" -> MediaDetailLayout(wide, !wide, false, !wide, false, compact, 22, if(wide) 22 else 14, 14, .21f)
            "skin-nature" -> MediaDetailLayout(wide, !wide, wide, true, false, compact, 20, if(wide) 26 else 14, 14, .33f)
            "skin-islamic" -> MediaDetailLayout(wide, !wide, false, !wide, true, compact, 14, if(wide) 25 else 14, 16, .26f)
            "skin-space" -> MediaDetailLayout(wide, !wide, false, true, false, compact, 24, if(wide) 20 else 12, 12, .37f)
            "skin-nova-command" -> MediaDetailLayout(wide, !wide, false, !wide, false, compact, 12, if(wide) 24 else 14, 12, .24f)
            "skin-mosaic-pro" -> MediaDetailLayout(wide, !wide, false, true, false, true, 18, if(wide) 22 else 14, 12, .40f)
            "skin-ivory-lounge" -> MediaDetailLayout(wide, !wide, wide, !wide, true, compact, 10, if(wide) 24 else 14, 14, .22f)
            "skin-aurora-tv" -> MediaDetailLayout(wide, !wide, false, true, false, compact, 18, if(wide) 24 else 14, 13, .36f)
            "skin-gold-vista" -> MediaDetailLayout(wide, !wide, wide, !wide, true, compact, 16, if(wide) 26 else 14, 14, .27f)
            "skin-aurora-glass" -> MediaDetailLayout(wide, !wide, false, true, false, compact, 28, if(wide) 26 else 14, 14, .35f)
            "skin-obsidian-cinema" -> MediaDetailLayout(wide, !wide, false, true, false, true, 10, if(wide) 26 else 12, 14, .43f)
            "skin-solar-luxe" -> MediaDetailLayout(wide, !wide, wide, !wide, false, compact, 20, if(wide) 28 else 14, 16, .29f)
            "skin-web-aurora-experience" -> MediaDetailLayout(wide, !wide, false, true, false, compact, 26, if(wide) 28 else 14, 16, .41f)
            "skin-web-signature-studio" -> MediaDetailLayout(wide, !wide, wide, !wide, false, compact, 12, if(wide) 25 else 14, 12, .31f)
            "skin-eclipse-orbit" -> MediaDetailLayout(wide, !wide, false, true, false, compact, 20, if(wide) 22 else 12, 12, .38f)
            "skin-terra-atelier" -> MediaDetailLayout(wide, !wide, wide, !wide, true, compact, 12, if(wide) 20 else 12, 15, .30f)
            "skin-gold-aurora" -> MediaDetailLayout(wide, !wide, wide, true, false, compact, 22, if(wide) 24 else 14, 15, .34f)
            "skin-sky-cloud" -> MediaDetailLayout(wide, !wide, false, true, false, true, 30, if(wide) 27 else 14, 17, .39f)
            "skin-neon-circuit" -> MediaDetailLayout(wide, !wide, false, !wide, true, compact, 8, if(wide) 22 else 12, 10, .25f)
            "skin-grand-theater" -> MediaDetailLayout(wide, !wide, false, true, false, true, 14, if(wide) 28 else 12, 16, .44f)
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
