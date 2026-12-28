package com.hayalos.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HayTvReminderReschedulePolicyTest {
    private val baseNow = 1_700_000_000_000L
    private val hour = 3_600_000L

    private fun reminder(
        key: String = "a".repeat(64),
        sourceId: String = "src1",
        itemId: String = "ch1",
        title: String = "Akşam Haberleri",
        start: Long = baseNow + 2 * hour,
        end: Long = baseNow + 3 * hour,
        lead: Int = 15,
        status: String = "Planlandı"
    ) = HayTvReminder(key, sourceId, itemId, "Kanal 1", title, start, end, start - lead * 60_000L, lead, "w1", status)

    private fun program(
        title: String = "AKŞAM HABERLERİ",
        start: Long,
        end: Long,
        channelId: String = "ch1"
    ) = IptvProgram(channelId = channelId, title = title, startMillis = start, endMillis = end, sourceId = "src1")

    @Test fun reschedulesWhenTitleMatchesAndTimeShifts() {
        val rem = reminder()
        val shifted = program(start = baseNow + 2 * hour + 30 * 60_000L, end = baseNow + 3 * hour + 30 * 60_000L)
        val updates = HayTvReminderReschedulePolicy.plan(
            reminders = listOf(rem),
            sourceId = "src1",
            programs = listOf(shifted),
            channelMatches = { p, r -> p.channelId == r.itemId },
            now = baseNow
        )
        assertEquals(1, updates.size)
        assertEquals(shifted.startMillis, updates[0].newStart)
        assertEquals(shifted.startMillis - 15 * 60_000L, updates[0].newAt)
    }

    @Test fun ignoresSubMinuteDriftAndOtherSourcesAndCompletedReminders() {
        val rem = reminder()
        val tinyDrift = program(start = rem.start + 30_000L, end = rem.end + 30_000L)
        val canceled = rem.copy(key = "b".repeat(64), status = "İptal edildi")
        val otherSource = rem.copy(key = "c".repeat(64), sourceId = "src2")
        val updates = HayTvReminderReschedulePolicy.plan(
            reminders = listOf(rem, canceled, otherSource),
            sourceId = "src1",
            programs = listOf(tinyDrift),
            channelMatches = { _, _ -> true },
            now = baseNow
        )
        assertTrue(updates.isEmpty())
    }

    @Test fun skipsAmbiguousTiesAndProgramsOutsideWindow() {
        val rem = reminder()
        val tooFar = program(start = rem.start + 8 * hour, end = rem.end + 8 * hour)
        val tieA = program(start = rem.start - 30 * 60_000L, end = rem.end - 30 * 60_000L)
        val tieB = program(start = rem.start + 30 * 60_000L, end = rem.end + 30 * 60_000L)
        assertTrue(HayTvReminderReschedulePolicy.plan(listOf(rem), "src1", listOf(tooFar), { _, _ -> true }, baseNow).isEmpty())
        assertTrue(HayTvReminderReschedulePolicy.plan(listOf(rem), "src1", listOf(tieA, tieB), { _, _ -> true }, baseNow).isEmpty())
    }
}
