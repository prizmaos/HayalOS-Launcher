package com.hayalos.launcher

import android.content.Context
import java.util.Locale

/**
 * Per-source-type connection timeout and bounded retry policy (PX38).
 * Keeps retries explicit and bounded; never hides errors or retries local files aggressively.
 */
internal object HayTvConnectionPolicy {
    enum class SourceProfile(
        val key: String,
        val label: String,
        val defaultConnectSec: Int,
        val defaultReadSec: Int,
        val defaultRetryDelayMs: Long,
        val defaultMaxRetries: Int
    ) {
        PACKAGED("packaged", "Hazır paket yayınlar", 5, 10, 1000L, 2),
        RADIO("radio", "Radyo / ses yayını", 7, 15, 1200L, 4),
        HLS_DASH("hls_dash", "HLS / DASH yayınları", 10, 18, 1500L, 3),
        PORTAL("portal", "Xtream / Stalker portal", 20, 20, 1500L, 3),
        LOCAL("local", "Yerel dosya / USB", 3, 5, 500L, 1),
        GENERIC("generic", "Genel M3U / HTTP kaynağı", 20, 20, 1500L, 3)
    }

    data class Override(
        val connectSec: Int,
        val readSec: Int,
        val retryDelayMs: Long,
        val maxRetries: Int
    )

    data class ResolvedRule(
        val profile: SourceProfile,
        val connectTimeoutMs: Int,
        val readTimeoutMs: Int,
        val retryDelayMs: Long,
        val maxRetries: Int,
        val customized: Boolean
    )

    val timeoutChoicesSec = listOf(5, 8, 10, 15, 20, 30, 45, 60)
    val retryDelayChoicesMs = listOf(500L, 1000L, 1500L, 2500L, 4000L)
    val maxRetryChoices = listOf(0, 1, 2, 3, 4, 5)

    fun classify(
        packaged: Boolean,
        isRadio: Boolean,
        sourceType: String?,
        streamUrl: String
    ): SourceProfile {
        val scheme = streamUrl.trim().substringBefore(':').lowercase(Locale.ROOT)
        if (scheme == "file" || scheme == "content") return SourceProfile.LOCAL
        if (packaged) return SourceProfile.PACKAGED
        val type = sourceType.orEmpty().trim().lowercase(Locale.ROOT)
        return when {
            isRadio || type == "radio-browser" -> SourceProfile.RADIO
            type == "hls" || type == "dash" -> SourceProfile.HLS_DASH
            type == "xtream" || type == "stalker" -> SourceProfile.PORTAL
            else -> {
                val path = streamUrl.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
                if (path.endsWith(".m3u8") || path.endsWith(".mpd")) SourceProfile.HLS_DASH
                else SourceProfile.GENERIC
            }
        }
    }

    fun clampOverride(raw: Override): Override = Override(
        connectSec = raw.connectSec.coerceIn(3, 60),
        readSec = raw.readSec.coerceIn(3, 60),
        retryDelayMs = raw.retryDelayMs.coerceIn(500L, 15_000L),
        maxRetries = raw.maxRetries.coerceIn(0, 5)
    )

    fun resolve(
        packaged: Boolean,
        isRadio: Boolean,
        sourceType: String?,
        streamUrl: String,
        sourceTimeoutSeconds: Int? = null,
        override: Override? = null
    ): ResolvedRule {
        val profile = classify(packaged, isRadio, sourceType, streamUrl)
        if (override != null) {
            val safe = clampOverride(override)
            return ResolvedRule(
                profile = profile,
                connectTimeoutMs = safe.connectSec * 1000,
                readTimeoutMs = safe.readSec * 1000,
                retryDelayMs = safe.retryDelayMs,
                maxRetries = safe.maxRetries,
                customized = true
            )
        }
        val sourceOverrideSec = sourceTimeoutSeconds?.coerceIn(5, 60)
        val connectSec = when {
            profile == SourceProfile.PACKAGED || profile == SourceProfile.LOCAL -> profile.defaultConnectSec
            sourceOverrideSec != null -> sourceOverrideSec
            else -> profile.defaultConnectSec
        }
        val readSec = when {
            profile == SourceProfile.PACKAGED || profile == SourceProfile.LOCAL -> profile.defaultReadSec
            sourceOverrideSec != null -> sourceOverrideSec
            else -> profile.defaultReadSec
        }
        return ResolvedRule(
            profile = profile,
            connectTimeoutMs = connectSec * 1000,
            readTimeoutMs = readSec * 1000,
            retryDelayMs = profile.defaultRetryDelayMs,
            maxRetries = profile.defaultMaxRetries,
            customized = false
        )
    }

    fun retryDelayForAttempt(rule: ResolvedRule, attempt: Int): Long {
        val step = attempt.coerceIn(1, 5)
        return (rule.retryDelayMs.coerceIn(500L, 15_000L) * step).coerceAtMost(15_000L)
    }

    fun summary(rule: ResolvedRule): String =
        "${rule.profile.label} • zaman aşımı ${rule.connectTimeoutMs / 1000}/${rule.readTimeoutMs / 1000} sn • ${rule.maxRetries} deneme • ilk bekleme ${rule.retryDelayMs} ms" +
            if (rule.customized) " (özel)" else ""
}

internal object HayTvConnectionPolicyStore {
    private const val PREFS = "haytv_connection_policy_v1"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(ctx: Context, profile: HayTvConnectionPolicy.SourceProfile): HayTvConnectionPolicy.Override? {
        val p = prefs(ctx)
        val prefix = profile.key + "_"
        if (!p.contains(prefix + "connect")) return null
        val connect = p.getInt(prefix + "connect", profile.defaultConnectSec)
        val read = p.getInt(prefix + "read", profile.defaultReadSec)
        val delay = p.getLong(prefix + "delay", profile.defaultRetryDelayMs)
        val retries = p.getInt(prefix + "retries", profile.defaultMaxRetries)
        return HayTvConnectionPolicy.clampOverride(HayTvConnectionPolicy.Override(connect, read, delay, retries))
    }

    fun save(ctx: Context, profile: HayTvConnectionPolicy.SourceProfile, value: HayTvConnectionPolicy.Override): Boolean {
        if (AdvancedPrefs.get(ctx).profile != HayalProfile.MAIN) return false
        val safe = HayTvConnectionPolicy.clampOverride(value)
        val prefix = profile.key + "_"
        return prefs(ctx).edit()
            .putInt(prefix + "connect", safe.connectSec)
            .putInt(prefix + "read", safe.readSec)
            .putLong(prefix + "delay", safe.retryDelayMs)
            .putInt(prefix + "retries", safe.maxRetries)
            .commit()
    }

    fun reset(ctx: Context, profile: HayTvConnectionPolicy.SourceProfile): Boolean {
        if (AdvancedPrefs.get(ctx).profile != HayalProfile.MAIN) return false
        val prefix = profile.key + "_"
        return prefs(ctx).edit()
            .remove(prefix + "connect")
            .remove(prefix + "read")
            .remove(prefix + "delay")
            .remove(prefix + "retries")
            .commit()
    }

    fun resolveFor(
        ctx: Context,
        packaged: Boolean,
        isRadio: Boolean,
        sourceType: String?,
        streamUrl: String,
        sourceTimeoutSeconds: Int? = null
    ): HayTvConnectionPolicy.ResolvedRule {
        val profile = HayTvConnectionPolicy.classify(packaged, isRadio, sourceType, streamUrl)
        return HayTvConnectionPolicy.resolve(packaged, isRadio, sourceType, streamUrl, sourceTimeoutSeconds, read(ctx, profile))
    }
}
