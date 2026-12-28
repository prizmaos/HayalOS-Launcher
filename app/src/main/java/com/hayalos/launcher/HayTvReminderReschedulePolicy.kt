package com.hayalos.launcher

import java.util.Locale

/** Matches pending EPG reminders to updated program guide entries and computes safe reschedules. */
internal object HayTvReminderReschedulePolicy {
    const val MAX_SHIFT_WINDOW_MS = 6 * 3_600_000L
    const val MIN_DRIFT_MS = 60_000L

    data class Update(
        val old: HayTvReminder,
        val newStart: Long,
        val newEnd: Long,
        val newAt: Long
    )

    internal fun normalizeTitle(raw: String): String = raw
        .trim()
        .replace('İ', 'I')
        .replace('ı', 'i')
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9ğüşıöç]+"), " ")
        .trim()

    fun plan(
        reminders: List<HayTvReminder>,
        sourceId: String,
        programs: List<IptvProgram>,
        channelMatches: (IptvProgram, HayTvReminder) -> Boolean,
        now: Long
    ): List<Update> {
        if (sourceId.isBlank() || reminders.isEmpty() || programs.isEmpty()) return emptyList()
        val updates = mutableListOf<Update>()
        for (reminder in reminders) {
            if (!reminder.pending || reminder.sourceId != sourceId) continue
            val targetTitle = normalizeTitle(reminder.title)
            if (targetTitle.length < 2) continue
            val candidates = programs.filter { prog ->
                prog.endMillis > prog.startMillis &&
                    prog.endMillis > now &&
                    normalizeTitle(prog.title) == targetTitle &&
                    kotlin.math.abs(prog.startMillis - reminder.start) <= MAX_SHIFT_WINDOW_MS &&
                    channelMatches(prog, reminder)
            }.sortedBy { kotlin.math.abs(it.startMillis - reminder.start) }
            val best = candidates.firstOrNull() ?: continue
            // If two distinct entries are equally close, avoid guessing ambiguously.
            if (candidates.size > 1 &&
                kotlin.math.abs(candidates[1].startMillis - reminder.start) == kotlin.math.abs(best.startMillis - reminder.start) &&
                candidates[1].startMillis != best.startMillis
            ) continue
            val startDrift = kotlin.math.abs(best.startMillis - reminder.start)
            val endDrift = kotlin.math.abs(best.endMillis - reminder.end)
            if (startDrift < MIN_DRIFT_MS && endDrift < MIN_DRIFT_MS) continue
            val newAt = HayTvGuidePolicy.reminderAt(best.startMillis, best.endMillis, now, reminder.lead) ?: continue
            updates += Update(reminder, best.startMillis, best.endMillis, newAt)
        }
        return updates
    }
}
