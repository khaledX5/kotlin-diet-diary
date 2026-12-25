package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Extra
import io.github.khaledx5.kalteh.domain.ExtraKind
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Picks
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.diaryDate
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.parsePlan
import io.github.khaledx5.kalteh.domain.planChanges
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.slotStates
import io.github.khaledx5.kalteh.domain.suggest
import io.github.khaledx5.kalteh.domain.text
import io.github.khaledx5.kalteh.domain.updatePrompt
import io.github.khaledx5.kalteh.domain.warnings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainTest {
    private val date = LocalDate.of(2026, 12, 24) // Thursday
    private val breakfast = defaultPlan.meals[0]
    private val lunch = defaultPlan.meals[1]
    private val main = breakfast.variants[0]
    private val arabic = Texts.of(Language.ARABIC)
    private fun log(meal: Meal, picks: Picks, time: String, ready: Boolean = false) =
        mealLog(meal, meal.variants[0], picks, time, "", ready)

    @Test fun `every suggestion completes its meal and never uses a pending food`() {
        repeat(200) { seed ->
            defaultPlan.meals.forEach { meal ->
                meal.variants.forEach { v ->
                    val picks = suggest(Diary(), date, v, emptyMap(), Random(seed))
                    val log = mealLog(meal, v, picks, "2026-12-24T15:00", "", false)
                    assertTrue("${meal.id}/${v.id} $log", log.complete)
                    assertTrue(
                        v.slots.flatMap { it.options }.none {
                            it.pending &&
                                log.foods.any { f -> f.foodId == it.id }
                        },
                    )
                }
            }
        }
    }

    @Test fun `suggestion keeps what was picked and avoids what was eaten`() {
        val eaten = log(lunch, mapOf("protein" to mapOf("chicken" to 0.25)), "2026-12-23T20:00")
        val diary = Diary().withDay(date.minusDays(1)) { it.copy(meals = mapOf("lunch" to eaten)) }
        repeat(100) {
            val s = suggest(diary, date, lunch.variants[0], mapOf("carb" to mapOf("rice" to 10.0)), Random(it))
            assertEquals(mapOf("rice" to 10.0), s["carb"])
            assertFalse("chicken" in s.getValue("protein"))
        }
    }

    @Test fun `breakfast says what is missing and what is over`() {
        val log = log(
            breakfast,
            mapOf(
                "bread" to mapOf("baladi" to 4.0),
                "alt" to mapOf("egg" to 1.0),
                "veg" to mapOf("fruit" to 1.0),
            ),
            "2026-12-24T14:30",
        )
        assertEquals(listOf("البدائل"), log.missing)
        assertEquals("البدائل (فاضل 2)", arabic.missing(log))
        assertEquals("Sides (2 left)", Texts.of(Language.ENGLISH).missing(log))
        assertEquals(listOf("العيش"), log.over)
        assertEquals(2.0, slotStates(main, mapOf("veg" to mapOf("veg" to 2.0)))[2].got, 0.0)
    }

    @Test fun `dinner after midnight belongs to the day before`() {
        assertEquals(date, diaryDate(LocalDateTime.of(2026, 12, 25, 0, 30)))
        assertEquals(date.plusDays(1), diaryDate(LocalDateTime.of(2026, 12, 25, 5, 0)))
    }

    @Test fun `rules warn about gap, market, ready meals and the day before the check-up`() {
        val day = DayLog(
            meals = mapOf(
                "breakfast" to log(breakfast, emptyMap(), "2026-12-24T17:00", true),
                "lunch" to log(lunch, emptyMap(), "2026-12-24T20:59", true),
            ),
            extras = List(2) { Extra(ExtraKind.SUPERMARKET, "شيبسي", "2026-12-24T18:00") },
        )
        val diary = Diary(checkupDay = DayOfWeek.FRIDAY).withDay(date) { day }
        assertEquals(4, warnings(diary, date).size)
        assertEquals(LocalDate.of(2026, 12, 18), diary.week(date).first())
        assertTrue(warnings(Diary(), date).isEmpty())
    }

    @Test fun `week report has every day, times and totals`() {
        val full =
            mealLog(breakfast, main, suggest(Diary(), date, main, emptyMap(), Random(1)), "2026-12-24T14:30", "", false)
        val diary = Diary(checkupDay = DayOfWeek.TUESDAY).withDay(date) {
            DayLog(mapOf("breakfast" to full), waterCups = 8, weight = 90.5)
        }
        val text = report(diary, diary.week(date).first(), diary.week(date).last(), date).text()
        assertTrue("وجبات متسجلة: 1" in text)
        assertTrue("2:30" in text && "2 لتر" in text && "90.5" in text)
        assertEquals(1, Regex("📅").findAll(text).count())
    }

    @Test fun `pasted plan round-trips and shows only real changes`() {
        val prompt = updatePrompt(defaultPlan)
        val same = parsePlan("أكيد:\n```json\n" + prompt.substring(prompt.indexOf('{')) + "\n```", arabic).getOrThrow()
        assertTrue(planChanges(defaultPlan, same, arabic).isEmpty())
        val edited = parsePlan(prompt.substring(prompt.indexOf('{')).replace("10 م.ك", "8 م.ك"), arabic).getOrThrow()
        assertEquals(
            listOf("✏️ الغدا، رز عادي: 10 م.ك ← الغدا، رز عادي: 8 م.ك"),
            planChanges(defaultPlan, edited, arabic),
        )
    }

    @Test fun `bad answers are refused`() {
        listOf("مش عارف", "{", "{}", "{\"meals\":[]}", "{\"meals\":[{\"id\":\"a\"}]}").forEach {
            assertTrue(it, parsePlan(it, arabic).isFailure)
        }
    }
}
