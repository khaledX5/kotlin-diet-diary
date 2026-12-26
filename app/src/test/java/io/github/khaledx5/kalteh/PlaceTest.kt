package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Place
import io.github.khaledx5.kalteh.domain.lastOpenDate
import io.github.khaledx5.kalteh.domain.newDiary
import io.github.khaledx5.kalteh.domain.openedAt
import io.github.khaledx5.kalteh.domain.report
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceTest {
    private val friday = LocalDate.of(2026, 12, 25)
    private val saturday = friday.plusDays(1)

    @Test
    fun `the next day opens at noon and stays open through the night`() {
        assertEquals(friday, lastOpenDate(friday.atTime(5, 0)))
        assertEquals(friday, lastOpenDate(friday.atTime(11, 59)))
        assertEquals(saturday, lastOpenDate(friday.atTime(12, 0)))
        assertEquals(saturday, lastOpenDate(saturday.atTime(4, 30)))
        assertEquals("a new diary day starts", saturday, lastOpenDate(saturday.atTime(5, 0)))
    }

    @Test
    fun `the first time it opens on today`() {
        assertEquals("$friday", Place().openedAt(friday.atTime(9, 0)).date)
    }

    @Test
    fun `on the same day everything is as it was left`() {
        val left = Place(tab = 3, date = "$saturday", today = "$friday", mealId = "lunch")
        assertEquals(left, left.openedAt(friday.atTime(20, 0)))
    }

    @Test
    fun `the day after, today moves on and another day stays`() {
        val now = saturday.atTime(9, 0)
        val onToday = Place(tab = 1, date = "$friday", today = "$friday", mealId = "lunch").openedAt(now)
        assertEquals("$saturday" to 1, onToday.date to onToday.tab)
        assertNull(onToday.mealId)
        val older = Place(date = "2026-12-20", today = "$friday").openedAt(now)
        assertEquals("2026-12-20", older.date)
        val tomorrow = Place(date = "$saturday", today = "$friday").openedAt(now)
        assertEquals("$saturday", tomorrow.date)
    }

    @Test
    fun `a clock that was set back leaves no day that is still closed`() {
        val ahead = Place(date = "2027-01-09", today = "2027-01-10")
        assertEquals("$saturday", ahead.openedAt(LocalDateTime.of(friday, java.time.LocalTime.of(13, 0))).date)
    }

    @Test
    fun `the week of a day that has not come yet has a report`() {
        val sunday = saturday.plusDays(1)
        assertTrue(report(newDiary(), sunday, sunday.plusDays(6), saturday).days.isEmpty())
    }
}
