package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.diaryTime
import io.github.khaledx5.kalteh.domain.lastWeight
import io.github.khaledx5.kalteh.domain.stepped
import io.github.khaledx5.kalteh.domain.steppedAmount
import io.github.khaledx5.kalteh.domain.typedNumber
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountsTest {
    private val date = LocalDate.of(2026, 12, 24)

    @Test
    fun `small steps stay round and inside the range`() {
        val range = 30.0..80.4
        assertEquals(80.3, stepped(80.2, 0.1, range), 0.0)
        assertEquals(80.4, stepped(80.4, 0.1, range), 0.0)
        assertEquals(30.0, stepped(30.0, -0.1, range), 0.0)
    }

    @Test
    fun `the number inside an amount moves and never reaches zero`() {
        assertEquals("11 م.ك", steppedAmount("10 م.ك", 1))
        assertEquals("1.5 رغيف", steppedAmount("2.5 رغيف", -1))
        assertNull(steppedAmount("1 رغيف", -1))
        assertNull(steppedAmount("بولة صغيرة", 1))
    }

    @Test
    fun `a typed number may use either decimal mark`() {
        assertEquals(listOf(80.5, 80.5, 80.5, null), listOf("80.5", "80,5", " 80٫5", "x").map(::typedNumber))
    }

    @Test
    fun `hours before five belong to the night of the diary day`() {
        assertEquals(LocalDateTime.of(2026, 12, 25, 4, 59), diaryTime(date, LocalTime.of(4, 59)))
        assertEquals(LocalDateTime.of(2026, 12, 24, 5, 0), diaryTime(date, LocalTime.of(5, 0)))
    }

    @Test
    fun `the last weight ignores later days`() {
        val diary = Diary().withDay(date.minusDays(3)) { it.copy(weight = 81.0) }
            .withDay(date) { it.copy(weight = 80.0) }
        assertEquals(81.0, diary.lastWeight(date.minusDays(1))!!, 0.0)
        assertEquals(80.0, diary.lastWeight(date)!!, 0.0)
        assertNull(diary.lastWeight(date.minusDays(4)))
    }
}
