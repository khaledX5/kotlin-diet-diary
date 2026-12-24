package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.EntryState
import io.github.khaledx5.kalteh.domain.Extra
import io.github.khaledx5.kalteh.domain.ExtraKind
import io.github.khaledx5.kalteh.domain.Hours
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.text
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportTest {
    private val date = LocalDate.of(2026, 12, 24)
    private val evening = Hours(LocalTime.of(19, 0), LocalTime.of(1, 0))
    private val diary = Diary().withDay(date) {
        DayLog(
            meals = mapOf(
                "breakfast" to MealLog("الفطار", "main", "2026-12-24T14:30"),
                "dinner" to MealLog("العشا", "main", "2026-12-25T00:30"),
            ),
            waterCups = 8,
            extras = listOf(
                Extra(ExtraKind.SUPERMARKET, "شيبسي", "2026-12-24T18:00"),
                Extra(ExtraKind.SUGAR, "", "2026-12-24T20:00"),
            ),
            weight = 80.5,
        )
    }

    @Test
    fun `hours can pass midnight but not the turn of the diary day`() {
        assertTrue(LocalTime.of(19, 0) in evening && LocalTime.of(0, 30) in evening && LocalTime.of(1, 0) in evening)
        assertFalse(LocalTime.of(1, 1) in evening || LocalTime.of(18, 59) in evening)
        val morning = Hours(LocalTime.of(5, 0), LocalTime.of(12, 0))
        assertTrue(LocalTime.of(5, 0) in morning)
        assertFalse(LocalTime.of(4, 59) in morning)
    }

    @Test
    fun `some hours keep only what happened or was due in them`() {
        val day = report(diary, date, date, date, evening).days.single()
        assertEquals(
            listOf(EntryState.NOT_LOGGED, EntryState.COMPLETE, EntryState.EXTRA),
            day.entries.map { it.state },
        )
        assertEquals(listOf("الغدا", "العشا"), day.entries.take(2).map { it.name })
        assertTrue(day.totals.isEmpty())
    }

    @Test
    fun `totals follow the chosen hours`() {
        val whole = report(diary, date.minusDays(3), date.plusDays(3), date)
        val part = report(diary, date.minusDays(3), date.plusDays(3), date, evening)
        assertEquals(1, whole.days.size)
        assertTrue("وجبات كاملة: 2 من 3" in whole.summary && "سوبر ماركت: 1" in whole.summary)
        assertTrue("الوزن: 80.5 كجم" in whole.summary)
        assertTrue("وجبات كاملة: 1 من 2" in part.summary && "سوبر ماركت: 0" in part.summary)
        assertFalse(part.summary.any { "الوزن" in it || "المياه" in it })
    }

    @Test
    fun `text names the hours and every entry`() {
        val text = report(diary, date, date, date, evening).text()
        assertTrue(text, "من 7:00 م لحد 1:00 ص" in text)
        assertTrue(text, "*العشا - 12:30 ص* ✅" in text && "معلقة سكر أو عسل - 8:00 م" in text)
        assertFalse(text, "الفطار" in text)
    }

    @Test
    fun `days without any entry say so`() {
        val empty = report(diary, date.minusDays(9), date.minusDays(2), date)
        assertTrue(empty.days.isEmpty())
        assertEquals(1, empty.summary.size)
    }

    @Test
    fun `a meal that left the plan stays in old reports`() {
        val smaller = diary.copy(plan = diary.plan.copy(meals = diary.plan.meals.dropLast(1)))
        val names = report(smaller, date, date, date).days.single().entries.map { it.name }
        assertTrue(names.toString(), "العشا" in names)
    }
}
