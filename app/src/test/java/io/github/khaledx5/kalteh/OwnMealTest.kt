package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.ownMealId
import io.github.khaledx5.kalteh.domain.ownMealLog
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.text
import io.github.khaledx5.kalteh.domain.usualOwnFoods
import io.github.khaledx5.kalteh.domain.warnings
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnMealTest {
    private val date = LocalDate.of(2026, 12, 24)

    @Test
    fun `a snack is remembered and reported but does not break the gap between meals`() {
        val snack = ownMealLog("سناكس", mapOf("تفاحة" to 2, "موز" to 0), "2026-12-24T16:00")
        val day = Diary().withDay(date) {
            it.copy(
                meals = mapOf(
                    "breakfast" to MealLog("الفطار", "main", "2026-12-24T14:30"),
                    ownMealId("1") to snack,
                    "lunch" to MealLog("الغدا", "main", "2026-12-24T19:00"),
                ),
            )
        }
        assertTrue(warnings(day, date).isEmpty())
        assertEquals(listOf("تفاحة"), day.usualOwnFoods(date.plusDays(1)))
        val text = report(day, date, date, date).text()
        assertTrue(text.contains("تفاحة ×2"))
        assertFalse(text.contains("()"))
    }
}
