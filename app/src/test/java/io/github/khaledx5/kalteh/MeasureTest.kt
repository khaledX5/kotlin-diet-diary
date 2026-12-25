package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.EatenFood
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Measure
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Slot
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.domain.analysis
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.measure
import io.github.khaledx5.kalteh.domain.number
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.slotStates
import io.github.khaledx5.kalteh.domain.suggest
import io.github.khaledx5.kalteh.domain.text
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureTest {
    private val date = LocalDate.of(2026, 12, 24)
    private val arabic = Texts.of(Language.ARABIC)
    private val english = Texts.of(Language.ENGLISH)

    private fun mealOf(food: Food, need: Int = 1) = Meal(
        "breakfast",
        "الفطار",
        "09:00",
        "10:00",
        listOf(Variant("main", "الفطار", listOf(Slot("s", "العيش", need, listOf(food))))),
    )

    private fun logOf(amount: String, eaten: Double, need: Int = 1, name: String = "عيش بلدي") =
        mealOf(Food("f", name, amount), need).let {
            mealLog(it, it.variants[0], mapOf("s" to mapOf("f" to eaten)), "2026-12-24T09:00", "", false)
        }

    @Test
    fun `an amount is taken apart into its number and its unit`() {
        assertEquals(Measure(2.0, 2.0, "رغيف"), measure("2 رغيف"))
        assertEquals(Measure(2.0, 2.0, "رغيف"), measure("٢ رغيف"))
        assertEquals(Measure(14.0, 16.0, "م.ك"), measure("14 - 16 م.ك"))
        assertEquals(Measure(1.0, 1.0, ""), measure("1"))
        assertEquals(Measure(0.5, 0.5, "رغيف"), measure("نص رغيف"))
        assertEquals(Measure(1.5, 1.5, "رغيف"), measure("رغيف ونص"))
        assertEquals(Measure(0.25, 0.25, ""), measure("ربع"))
        assertEquals(Measure(0.25, 0.25, ""), measure("a quarter"))
        assertEquals(Measure(0.5, 0.5, "loaf"), measure("Half a loaf"))
        assertEquals("the first way to say it", Measure(6.0, 6.0, "لارج"), measure("6 لارج أو 1 وسط كاملة"))
    }

    @Test
    fun `an amount without a number is one of itself`() {
        listOf("بولة صغيرة", "قطعة قد 4 صوابع", "2x3", "0 م.ك", "").forEach {
            assertEquals(Measure(1.0, 1.0, it, isNumbered = false), measure(it))
        }
    }

    @Test
    fun `every amount of the built-in plan can go up and down`() {
        defaultPlan.meals.flatMap { it.variants }.flatMap { it.slots }.flatMap { it.options }.forEach {
            val planned = measure(it.amount)
            assertTrue(it.amount, planned.step > 0 && planned.step <= planned.low)
            assertEquals(it.amount, 1.0, planned.portions(planned.low), 0.0)
        }
    }

    @Test
    fun `steps fit what is counted`() {
        val steps = mapOf(
            "2 رغيف" to 0.5,
            "10 م.ك" to 1.0,
            "1" to 1.0,
            "ربع" to 0.25,
            "بولة صغيرة" to 0.5,
            "150 جم" to 10.0,
        )
        assertEquals(steps, steps.mapValues { measure(it.key).step })
    }

    @Test
    fun `the eaten amount is written with its unit`() {
        val written = { amount: String, eaten: Double -> arabic.amount(measure(amount), eaten) }
        assertEquals("3 رغيف", written("2 رغيف", 3.0))
        assertEquals("نص رغيف", written("2 رغيف", 0.5))
        assertEquals("ربع", written("ربع", 0.25))
        assertEquals("نص", written("ربع", 0.5))
        assertEquals("بولة صغيرة", written("بولة صغيرة", 1.0))
        assertEquals("نص بولة صغيرة", written("بولة صغيرة", 0.5))
        assertEquals("1.5 × بولة صغيرة", written("بولة صغيرة", 1.5))
        assertEquals("3 loaves", english.amount(measure("2 رغيف"), 3.0))
    }

    @Test
    fun `less and more than planned are noticed and the planned range is right`() {
        assertEquals(listOf("العيش"), logOf("2 رغيف", 1.0).missing)
        assertTrue("no part left of a single one", logOf("2 رغيف", 1.0).left.isEmpty())
        assertEquals(listOf("العيش"), logOf("2 رغيف", 3.0).over)
        listOf(14.0, 15.0, 16.0).forEach { assertTrue("$it", logOf("14 - 16 م.ك", it).complete) }
        assertFalse(logOf("14 - 16 م.ك", 17.0).complete)
    }

    @Test
    fun `two of a food can fill two parts`() {
        assertTrue(logOf("1", 2.0, need = 2, name = "بيض").complete)
        val started = logOf("3 م.ك", 4.0, need = 3, name = "فول")
        assertEquals(mapOf("العيش" to 2), started.left)
    }

    @Test
    fun `thirds add up to a whole`() {
        val foods = listOf("a", "b", "c").map { Food(it, it, "3 م.ك") }
        val variant = Variant("v", "v", listOf(Slot("s", "s", 1, foods)))
        val state = slotStates(variant, mapOf("s" to foods.associate { it.id to 1.0 })).single()
        assertTrue(state.left == 0 && !state.over)
    }

    @Test
    fun `a suggestion may need the same food twice`() {
        listOf("1 - 2", "2 رغيف", "بولة صغيرة").forEach { amount ->
            val variant = mealOf(Food("f", "سمك", amount), need = 2).variants[0]
            val state = slotStates(variant, suggest(Diary(), date, variant, emptyMap())).single()
            assertTrue(amount, state.left == 0 && !state.over)
        }
    }

    @Test
    fun `what was eaten is saved, reported and counted in calories`() {
        val log = logOf("2 رغيف", 3.0)
        val diary = Diary(plan = Plan(listOf(mealOf(Food("f", "عيش بلدي", "2 رغيف")))))
            .withDay(date) { DayLog(mapOf("breakfast" to log)) }
        val saved = Json.decodeFromString(Diary.serializer(), Json.encodeToString(Diary.serializer(), diary))
        assertEquals(diary, saved)
        assertEquals(3.0, saved.day(date).meals.getValue("breakfast").foods.single().number, 0.0)
        assertTrue("عيش بلدي (3 رغيف)" in report(saved, date, date, date).text())
        assertEquals(675, analysis(saved, date, date, date).average)
    }

    @Test
    fun `days of older versions keep their meaning`() {
        assertNull("nothing extra is written when it is as planned", logOf("2 رغيف", 2.0).foods.single().eaten)
        val old = EatenFood("alt", "egg", "بيض", "1", 2)
        assertEquals("بيض (1) ×2", arabic.food(old))
        assertEquals(2.0, old.number, 0.0)
    }
}
