package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Activity
import io.github.khaledx5.kalteh.domain.BodyValue
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Eaten
import io.github.khaledx5.kalteh.domain.EatenFood
import io.github.khaledx5.kalteh.domain.Extra
import io.github.khaledx5.kalteh.domain.ExtraKind
import io.github.khaledx5.kalteh.domain.Hours
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.analysis
import io.github.khaledx5.kalteh.domain.burnedCalories
import io.github.khaledx5.kalteh.domain.caloriesOfOne
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.estimatedCalories
import io.github.khaledx5.kalteh.domain.ownMealId
import io.github.khaledx5.kalteh.domain.ownMealLog
import io.github.khaledx5.kalteh.domain.starterPlan
import io.github.khaledx5.kalteh.domain.withCalories
import io.github.khaledx5.kalteh.domain.withEstimates
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val today = monday.plusDays(3)

    private fun meal(name: String, time: String, vararg foods: Pair<String, String>, count: Int = 1) =
        MealLog(name, "main", time, foods.map { (food, amount) -> EatenFood("s", food, food, amount, count) })

    /** Two eggs, rice, half a loaf: 156 + 225 + 110. */
    private fun fullDay(date: LocalDate) = mapOf(
        "breakfast" to meal("الفطار", "${date}T14:30", "بيض" to "1", count = 2),
        "lunch" to meal("الغدا", "${date}T20:00", "رز عادي" to "10 م.ك"),
        "dinner" to meal("العشا", "${date.plusDays(1)}T00:30", "عيش" to "نص رغيف"),
    )

    private val diary = Diary().withDay(monday) { it.copy(meals = fullDay(monday)) }

    @Test
    fun `every food of the built-in plan has an estimate`() {
        val foods = defaultPlan.meals.flatMap { it.variants }.flatMap { it.slots }.flatMap { it.options }
        foods.forEach { assertNotNull(it.name + it.amount, estimatedCalories(it.name, it.amount)) }
    }

    @Test
    fun `a plan in English has the same estimates as in Arabic`() {
        val foods = Language.entries.map { language ->
            starterPlan(language).meals.flatMap { it.variants }.flatMap { it.slots }.flatMap { it.options }
                .map { estimatedCalories(it.name, it.amount) }
        }
        assertFalse(null in foods.first())
        assertEquals(foods.first(), foods.last())
    }

    @Test
    fun `an estimate follows a changed number but not a changed unit`() {
        assertEquals(180, estimatedCalories("رز عادي", "8 م.ك"))
        assertEquals(192, estimatedCalories("مكرونة", "12 م.ك"))
        assertNull(estimatedCalories("رز عادي", "بولة متوسطة"))
        assertNull(estimatedCalories("كيك", "1"))
        assertEquals("typed without an amount", 78, estimatedCalories("بيض", ""))
    }

    @Test
    fun `only days with every meal logged are averaged`() {
        val withLunchOnly = diary.withDay(monday.plusDays(1)) { it.copy(meals = fullDay(monday) - "dinner") }
        val result = analysis(withLunchOnly, monday, monday.plusDays(6), today)
        assertEquals(491, result.average)
        assertEquals(1, result.countedDays)
        assertEquals("days that did not come yet stay out", 4, result.days.size)
        assertEquals(listOf(true, true, false, false), result.days.map { it.logged })
    }

    @Test
    fun `days before the first entry stay out`() {
        assertEquals(monday, analysis(diary, monday.minusDays(20), today, today).days.first().date)
        assertNull(analysis(Diary(), monday, today, today).average)
    }

    @Test
    fun `chosen hours count only what was eaten in them`() {
        val evening = Hours(LocalTime.of(19, 0), LocalTime.of(2, 0))
        val result = analysis(diary, monday, today, today, evening)
        assertEquals(335, result.average)
        assertEquals(1, result.countedDays)
    }

    @Test
    fun `snacks, extras and off-plan food count once their calories are known`() {
        val time = "${monday}T17:00"
        val day = diary.withDay(monday) {
            it.copy(
                meals = it.meals + (ownMealId("1") to ownMealLog("سناكس", mapOf("كيك" to 2), time)) +
                    ("lunch" to it.meals.getValue("lunch").copy(other = "بسبوسة")),
                extras = listOf(Extra(ExtraKind.SUGAR, "", time), Extra(ExtraKind.SUPERMARKET, "شيبسي", time)),
            )
        }
        val before = analysis(day, monday, today, today)
        assertEquals(511, before.average)
        assertEquals(setOf("كيك", "بسبوسة", "شيبسي"), before.unknown.map { it.name }.toSet())
        val cake = before.unknown.first { it.name == "كيك" }
        assertEquals(911, analysis(day.withCalories(cake, 200), monday, today, today).average)
    }

    @Test
    fun `the user's number wins, is saved, and can go back to the estimate`() {
        val rice = Eaten("رز عادي", "10 م.ك", 1.0, "")
        val cake = Eaten("كيك", "", 1.0, "")
        val changed = diary.withCalories(rice, 300).withCalories(cake, 250)
        val saved = Json.decodeFromString(Diary.serializer(), Json.encodeToString(Diary.serializer(), changed))
        assertEquals(300, saved.caloriesOfOne(rice))
        val back = saved.withEstimates(listOf(rice, cake))
        assertEquals(225, back.caloriesOfOne(rice))
        assertEquals("nothing to go back to", 250, back.caloriesOfOne(cake))
    }

    @Test
    fun `the weight change starts from the last weight before the period`() {
        val weighed = diary.withDay(monday.minusDays(5)) { it.copy(weight = 90.0) }
            .withDay(monday.plusDays(1)) { it.copy(weight = 88.6) }
        val week = analysis(weighed, monday, monday.plusDays(6), today)
        assertEquals(-1.4, week.weightChange!!, 0.0001)
        assertEquals(1, week.weights.size)
        assertNull(analysis(weighed, monday.minusDays(7), monday.minusDays(1), today).weightChange)
    }

    @Test
    fun `burning comes from the scale, or from fat and weight`() {
        assertNull(diary.burnedCalories(today))
        val fat = diary.withDay(monday) { it.copy(weight = 80.0, body = mapOf(BodyValue.FAT_PERCENT to 25.0)) }
        assertEquals("(370 + 21.6 * 60) * 1.2", 1999, fat.burnedCalories(today))
        val measured = fat.withDay(today) { it.copy(body = mapOf(BodyValue.DAILY_CALORIES to 1600.0)) }
        assertEquals(1920, measured.burnedCalories(today))
        assertEquals("the test of that time", 1999, measured.burnedCalories(monday))
        assertEquals("the first one after", 1999, measured.burnedCalories(monday.minusDays(9)))
        assertEquals(2200, measured.copy(settings = Settings(activity = Activity.LIGHT)).burnedCalories(today))
    }

    @Test
    fun `an unlogged day is no day of zero calories`() {
        assertFalse(analysis(diary, monday, today, today).days.last().counted)
        assertTrue(analysis(diary, monday, today, today).days.first().counted)
    }
}
