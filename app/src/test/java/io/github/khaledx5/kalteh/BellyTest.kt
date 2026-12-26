package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.BellyLine
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Hours
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.lastBelly
import io.github.khaledx5.kalteh.domain.report
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BellyTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val texts = Texts.of(Language.ARABIC)

    @Test
    fun `the last measure of each line may come from another day, and never from the day itself`() {
        val diary = Diary(
            days = mapOf(
                "2026-12-26" to DayLog(belly = mapOf(BellyLine.NAVEL to 90.0)),
                "2026-12-19" to DayLog(belly = mapOf(BellyLine.NAVEL to 92.0)),
                "2026-12-12" to DayLog(belly = mapOf(BellyLine.NAVEL to 95.0, BellyLine.ABOVE to 88.0)),
            ),
        )

        assertEquals(mapOf(BellyLine.NAVEL to 92.0, BellyLine.ABOVE to 88.0), diary.lastBelly(today))
    }

    @Test
    fun `says how far the belly moved since the last time`() {
        assertEquals("محيط السرة: 90.5 سم", texts.belly(BellyLine.NAVEL, 90.5))
        assertEquals("آخر مرة: 92 سم، نزل 1.5 سم", texts.bellyBefore(92.0, 90.5))
        assertEquals("آخر مرة: 92 سم، زاد 1 سم", texts.bellyBefore(92.0, 93.0))
        assertEquals("آخر مرة: 92 سم", texts.bellyBefore(92.0, 92.0))
        assertEquals("آخر مرة: 92 سم", texts.bellyBefore(92.0, null))
    }

    @Test
    fun `the report of several days says the last measure and how far it moved`() {
        val diary = Diary(
            days = mapOf(
                "2026-12-12" to DayLog(belly = mapOf(BellyLine.NAVEL to 95.0)),
                "2026-12-20" to DayLog(belly = mapOf(BellyLine.NAVEL to 93.0, BellyLine.BELOW to 97.0)),
                "2026-12-26" to DayLog(belly = mapOf(BellyLine.NAVEL to 92.5, BellyLine.BELOW to 98.0)),
            ),
        )
        val from = today.minusDays(6)

        val summary = report(diary, from, today, today).summary
        assertEquals(
            listOf("محيط السرة: 92.5 سم، نزل 2.5 سم", "محيط أسفل السرة: 98 سم، زاد 1 سم"),
            summary.takeLast(2),
        )
        val someHours = report(diary, from, today, today, Hours(LocalTime.of(9, 0), LocalTime.of(12, 0)))
        assertTrue(someHours.summary.none { "السرة" in it })
    }
}
