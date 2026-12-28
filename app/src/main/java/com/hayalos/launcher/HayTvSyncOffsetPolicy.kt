package com.hayalos.launcher

import android.content.Context
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Calibrates optional subtitle and audio sync offsets without modifying source streams. */
internal object HayTvSyncOffsetPolicy {
    const val SUBTITLE_MIN_MS = -5_000
    const val SUBTITLE_MAX_MS = 5_000
    const val SUBTITLE_STEP_MS = 250

    const val AUDIO_MIN_MS = -500
    const val AUDIO_MAX_MS = 500
    const val AUDIO_STEP_MS = 25

    fun clampSubtitle(ms: Int): Int {
        val clamped = ms.coerceIn(SUBTITLE_MIN_MS, SUBTITLE_MAX_MS)
        return (Math.round(clamped / SUBTITLE_STEP_MS.toFloat()) * SUBTITLE_STEP_MS)
            .coerceIn(SUBTITLE_MIN_MS, SUBTITLE_MAX_MS)
    }

    fun clampAudio(ms: Int): Int {
        val clamped = ms.coerceIn(AUDIO_MIN_MS, AUDIO_MAX_MS)
        return (Math.round(clamped / AUDIO_STEP_MS.toFloat()) * AUDIO_STEP_MS)
            .coerceIn(AUDIO_MIN_MS, AUDIO_MAX_MS)
    }

    fun format(ms: Int): String {
        if (ms == 0) return "0 ms"
        val sign = if (ms > 0) "+" else "−"
        val absMs = kotlin.math.abs(ms)
        return if (absMs >= 1000) {
            val fmt = DecimalFormat("0.##", DecimalFormatSymbols(Locale("tr", "TR")))
            "$sign${fmt.format(absMs / 1000.0)} sn"
        } else {
            "$sign$absMs ms"
        }
    }

    fun scopeKey(sourceId: String, itemId: String): String {
        val cleanSource = sourceId.trim().take(120)
        val cleanItem = itemId.trim().take(120)
        return if (cleanSource.isBlank() || cleanItem.isBlank()) "global" else "$cleanSource|$cleanItem"
    }
}

internal data class HayTvSyncOffsets(val subtitleMs: Int = 0, val audioMs: Int = 0)

internal object HayTvSyncOffsetStore {
    private const val PREFS = "haytv_sync_offsets_v1"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(ctx: Context, sourceId: String = "", itemId: String = ""): HayTvSyncOffsets {
        val p = prefs(ctx)
        val key = HayTvSyncOffsetPolicy.scopeKey(sourceId, itemId)
        val sub = if (p.contains("sub:$key")) p.getInt("sub:$key", 0) else p.getInt("sub:global", 0)
        val aud = if (p.contains("aud:$key")) p.getInt("aud:$key", 0) else p.getInt("aud:global", 0)
        return HayTvSyncOffsets(
            HayTvSyncOffsetPolicy.clampSubtitle(sub),
            HayTvSyncOffsetPolicy.clampAudio(aud)
        )
    }

    fun save(ctx: Context, offsets: HayTvSyncOffsets, sourceId: String = "", itemId: String = ""): Boolean {
        if (AdvancedPrefs.get(ctx).profile != HayalProfile.MAIN) return false
        val key = HayTvSyncOffsetPolicy.scopeKey(sourceId, itemId)
        val sub = HayTvSyncOffsetPolicy.clampSubtitle(offsets.subtitleMs)
        val aud = HayTvSyncOffsetPolicy.clampAudio(offsets.audioMs)
        val edit = prefs(ctx).edit()
        if (sub == 0) edit.remove("sub:$key") else edit.putInt("sub:$key", sub)
        if (aud == 0) edit.remove("aud:$key") else edit.putInt("aud:$key", aud)
        return edit.commit()
    }

    fun reset(ctx: Context, sourceId: String = "", itemId: String = ""): Boolean {
        if (AdvancedPrefs.get(ctx).profile != HayalProfile.MAIN) return false
        val key = HayTvSyncOffsetPolicy.scopeKey(sourceId, itemId)
        return prefs(ctx).edit().remove("sub:$key").remove("aud:$key").commit()
    }
}
