package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.FoodArt
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Rules
import io.github.khaledx5.kalteh.domain.SentPlan
import io.github.khaledx5.kalteh.domain.Slot
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.domain.artFor
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.emptyPlan
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.mealsOutsidePlan
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.newDiary
import io.github.khaledx5.kalteh.domain.newPlanPrompt
import io.github.khaledx5.kalteh.domain.parseNewPlan
import io.github.khaledx5.kalteh.domain.parsePlan
import io.github.khaledx5.kalteh.domain.planFileText
import io.github.khaledx5.kalteh.domain.readPlanFile
import io.github.khaledx5.kalteh.domain.withMeal
import io.github.khaledx5.kalteh.domain.withNewPlan
import io.github.khaledx5.kalteh.domain.withPlan
import io.github.khaledx5.kalteh.domain.withoutMeal
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnPlanTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val texts = Texts.of(Language.ARABIC)
    private val today = LocalDate.of(2026, 12, 24)

    private fun meal(id: String, start: String, need: Int = 1, points: Int = 1) = Meal(
        id,
        id,
        start,
        start,
        listOf(Variant("main", id, listOf(Slot("s", "s", need, listOf(Food("f", "شوفان", "40 جم", points)))))),
    )

    private fun saved(diary: Diary) =
        json.decodeFromString(Diary.serializer(), json.encodeToString(Diary.serializer(), diary)).migrated()

    private fun answer(vararg meals: Meal, rules: Rules = Rules()) = Json {
        encodeDefaults = true
        prettyPrint = true
    }.encodeToString(Plan.serializer(), Plan(meals.toList(), rules))

    @Test
    fun `a diary saved without its plan still has the plan it was using`() {
        val old = json.decodeFromString(Diary.serializer(), """{"schema":1,"days":{"2026-12-23":{"waterCups":5}}}""")
        assertEquals(defaultPlan, old.migrated().plan)
        assertTrue("written out from now on", "\"plan\"" in json.encodeToString(Diary.serializer(), old))
    }

    @Test
    fun `a new user starts without anybody's plan and stays so after saving`() {
        assertEquals(emptyPlan, newDiary().plan)
        assertTrue(newDiary().reminders.isEmpty())
        assertEquals(newDiary(), saved(newDiary()))
    }

    @Test
    fun `the request for a new plan shows an example that the app itself accepts`() {
        val prompt = newPlanPrompt()
        val example = parseNewPlan(prompt.substring(prompt.indexOf("{\n")), texts).getOrThrow()
        assertTrue(example.meals.size > 1 && example.notes.isNotEmpty())
        assertTrue(FoodArt.entries.all { it.name in prompt })
    }

    @Test
    fun `a picture nobody drew and a short time do not lose the plan`() {
        val text = answer(meal("breakfast", "09:00"))
            .replace("\"09:00\"", "\"9:00\"").replace("\"points\"", "\"art\": \"PIZZA\", \"points\"")
        val plan = parsePlan(text, texts).getOrThrow()
        assertEquals("09:00", plan.meals.single().start)
        assertNull(plan.meals.single().variants.single().slots.single().options.single().art)
    }

    @Test
    fun `a photo that is no plan says so`() {
        assertEquals(texts.noPlanInAnswer, parseNewPlan("""{"meals": []}""", texts).exceptionOrNull()?.message)
    }

    @Test
    fun `numbers that would hang or break the app are refused`() {
        listOf(
            answer(meal("a", "09:00", need = 2_000_000_000)),
            answer(meal("a", "09:00", points = 1000)),
            answer(meal("own-a", "09:00")),
            answer(meal("a", "09:00"), rules = Rules(sugarSpoonsPerDay = -1)),
        ).forEach { assertTrue(it, parsePlan(it, texts).isFailure) }
    }

    @Test
    fun `a new plan is put in order and its own times do not break the gap rule`() {
        val plan = parseNewPlan(
            answer(meal("late", "00:30"), meal("b", "12:00"), meal("a", "09:30")),
            texts,
        ).getOrThrow()
        assertEquals(listOf("a", "b", "late"), plan.meals.map { it.id })
        assertEquals(2, plan.rules.minHoursBetweenMeals)
    }

    @Test
    fun `a plan file comes back as it was sent`() {
        val plan = defaultPlan.copy(notes = listOf("امشي نص ساعة"), rules = Rules(waterLiters = 3.0))
        assertEquals(SentPlan(plan), readPlanFile(planFileText(SentPlan(plan)), texts).getOrThrow())
    }

    @Test
    fun `other files and newer plan files are refused with a reason`() {
        val file = planFileText(SentPlan(defaultPlan))
        val newer = file.replaceFirst("\"version\": 1", "\"version\": 2")
        assertEquals(texts.newerPlanFile, readPlanFile(newer, texts).exceptionOrNull()?.message)
        listOf("", "hello", "[]", "{}", "{\"meals\":[]}", file.dropLast(20)).forEach {
            assertEquals(it, texts.notPlanFile, readPlanFile(it, texts).exceptionOrNull()?.message)
        }
    }

    @Test
    fun `meals are added in order, changed and removed`() {
        val plan = emptyPlan.withMeal(meal("lunch", "15:00")).withMeal(meal("breakfast", "09:00"))
        assertEquals(listOf("breakfast", "lunch"), plan.meals.map { it.id })
        val moved = plan.withMeal(meal("lunch", "07:00"))
        assertEquals(listOf("lunch", "breakfast"), moved.meals.map { it.id })
        assertEquals("a changed meal leaves the rules alone", 4, moved.rules.minHoursBetweenMeals)
        assertEquals(3, plan.withMeal(meal("snack", "12:00")).rules.minHoursBetweenMeals)
        assertEquals(listOf("breakfast"), plan.withoutMeal("lunch").meals.map { it.id })
    }

    @Test
    fun `the plan before a new one is kept, but an empty one is not worth keeping`() {
        val mine = Plan(listOf(meal("a", "09:00")))
        val first = newDiary().withNewPlan(mine, today)
        assertNull(first.previousPlan)
        assertEquals(mine, first.withNewPlan(defaultPlan, today).previousPlan)
    }

    @Test
    fun `a reminder follows its meal by name, or is switched off and says why`() {
        val moved = Diary().withNewPlan(Plan(listOf(meal("x1", "09:00").copy(name = "الفطار"))), today)
        assertEquals("x1" to true, moved.reminders.single().run { afterMeal to on })
        val lost = Diary().withPlan(defaultPlan.withoutMeal("breakfast"), today)
        assertFalse(lost.reminders.single().on)
        assertEquals(texts.reminderWithoutMeal, texts.reminderTime(lost.reminders.single(), lost.plan))
    }

    @Test
    fun `a meal logged before the plan changed can still be reached`() {
        val log = MealLog("الفطار", "main", "2026-12-24T09:00")
        val meals = mapOf("breakfast" to log, "own-1" to log, "a" to log)
        val diary = Diary().withDay(today) {
            it.copy(meals = meals)
        }.withNewPlan(Plan(listOf(meal("a", "09:00"))), today)
        assertEquals(setOf("breakfast"), diary.mealsOutsidePlan(diary.day(today)).keys)
    }

    @Test
    fun `a plan far too big to show is refused`() {
        val many = answer(*Array(13) { meal("m$it", "09:00") })
        val long = answer(meal("a", "09:00").copy(name = "a".repeat(1000)))
        listOf(many, long).forEach {
            assertEquals(texts.planTooBig, parsePlan(it, texts).exceptionOrNull()?.message)
        }
    }

    @Test
    fun `a food is drawn by its picture or else by its name`() {
        assertEquals(FoodArt.CHICKEN, artFor("صدور الفراخ المشوية"))
        assertEquals(FoodArt.RICE, artFor("رز أبيض"))
        assertEquals(FoodArt.EGG, artFor("2 Boiled eggs"))
        assertNull(artFor("حاجة مش معروفة"))
        val fish = Food("x", "وجبة البحر", "1", art = FoodArt.FISH)
        val sea = Meal("m", "m", "09:00", "09:00", listOf(Variant("v", "v", listOf(Slot("s", "s", 1, listOf(fish))))))
        val log = mealLog(sea, sea.variants[0], mapOf("s" to mapOf("x" to 1.0)), "2026-12-24T09:00", "", false)
        assertEquals(FoodArt.FISH, log.foods.single().art)
    }
}
