package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Extra
import io.github.khaledx5.kalteh.domain.ExtraKind
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.Sleep
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.ThemeMode
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.parsePlan
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.text
import io.github.khaledx5.kalteh.domain.updatePrompt
import io.github.khaledx5.kalteh.domain.warnings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {
    private val date = LocalDate.of(2026, 12, 24)
    private val json = Json { ignoreUnknownKeys = true }
    private val english = Texts.of(Language.ENGLISH)
    private val arabic = Texts.of(Language.ARABIC)
    private val arabicLetter = Regex("[ء-ي]")
    private val foods = defaultPlan.meals.flatMap { it.variants }.flatMap { it.slots }.flatMap { it.options }

    private fun log(meal: Int, time: String, ready: Boolean = false) = defaultPlan.meals[meal].let {
        mealLog(it, it.variants[0], mapOf("alt" to mapOf("egg" to 1.0)), time, "", ready)
    }

    @Test
    fun `every word of the built-in plan has an english one`() {
        val slots = defaultPlan.meals.flatMap { it.variants }.flatMap { it.slots }.map { it.name }
        val variants = defaultPlan.meals.flatMap { it.variants }.map { it.name }
        val words = defaultPlan.meals.map { it.name } + variants + slots + foods.flatMap { listOf(it.name, it.amount) }
        assertEquals(emptyList<String>(), words.filter { arabicLetter in english.plan(it) })
        assertEquals("أكلة جديدة", english.plan("أكلة جديدة"))
    }

    @Test
    fun `the day is named apart from its date`() {
        val wednesday = LocalDate.of(2026, 12, 23)
        val (arabic, english) = listOf(Language.ARABIC, Language.ENGLISH).map(Texts::of)
        assertEquals("الأربعاء" to "23 ديسمبر", arabic.dayName(wednesday) to arabic.dayAndMonth(wednesday))
        assertEquals("Wednesday" to "23 December", english.dayName(wednesday) to english.dayAndMonth(wednesday))
    }

    @Test
    fun `english report and warnings have no arabic`() {
        val day = DayLog(
            meals = mapOf("breakfast" to log(0, "2026-12-24T14:30", true), "lunch" to log(1, "2026-12-24T16:00", true)),
            extras = List(2) { Extra(ExtraKind.SUPERMARKET, "chips", "2026-12-24T18:00") },
            weight = 80.5,
            sleep = listOf(Sleep("23:30", "07:00")),
        )
        val diary = Diary(checkupDay = DayOfWeek.FRIDAY, settings = Settings(language = Language.ENGLISH))
            .withDay(date) { day }
        val text = report(diary, diary.week(date).first(), diary.week(date).last(), date).text() + warnings(diary, date)
        assertFalse(text, arabicLetter in text)
        assertTrue(text, "Less than 4 hours between Breakfast and Lunch" in text)
    }

    @Test
    fun `the gap rule can be changed`() {
        val meals = mapOf("breakfast" to log(0, "2026-12-24T14:30"), "lunch" to log(1, "2026-12-24T19:00"))
        val diary = Diary().withDay(date) { DayLog(meals) }
        val stricter = diary.copy(plan = diary.plan.copy(rules = diary.plan.rules.copy(minHoursBetweenMeals = 5)))
        assertEquals(emptyList<String>(), warnings(diary, date))
        assertEquals(listOf("بين الفطار والغدا أقل من 5 ساعات"), warnings(stricter, date))
    }

    @Test
    fun `meal times can be changed and may cross midnight`() {
        val plan = defaultPlan.withMealTime("dinner", LocalTime.of(23, 30), LocalTime.of(0, 30))
        assertEquals("11:30 PM - 12:30 AM", english.mealTime(plan.meals[2]))
        assertEquals("2:30 - 3:00 PM", english.mealTime(plan.meals[0]))
        assertEquals("2:30 - 3:00 م", arabic.mealTime(plan.meals[0]))
    }

    @Test
    fun `a plan with a wrong time is refused`() {
        val answer = updatePrompt(defaultPlan).replace("14:30\"", "25:30\"")
        assertEquals(
            english.badRules,
            parsePlan(answer.substring(answer.indexOf('{')), english).exceptionOrNull()?.message,
        )
    }

    @Test
    fun `a diary of the first version keeps its days and gets times and tray amounts`() {
        val old = """{"plan":{"meals":[{"id":"lunch","name":"الغدا","time":"8 - 8:30","variants":[{"id":"main",
            "name":"الغدا","slots":[{"id":"carb","name":"النشويات","need":1,"options":[
            {"id":"pizza","name":"صواني: بيتزا","amount":"2","pending":true},
            {"id":"rice","name":"رز عادي","amount":"8 م.ك"}]}]}]}]},
            "days":{"2026-12-23":{"waterCups":5}}}"""
        val diary = json.decodeFromString(Diary.serializer(), old).migrated()
        val options = diary.plan.meals[0].variants[0].slots[0].options
        assertEquals("20:00" to "20:30", diary.plan.meals[0].run { start to end })
        assertEquals(foods.first { it.id == "pizza" }, options[0])
        assertEquals("8 م.ك", options[1].amount)
        assertEquals(5, diary.day(date.minusDays(1)).waterCups)
        assertEquals(diary, diary.migrated())
    }

    @Test
    fun `settings survive saving`() {
        val diary = Diary(settings = Settings(ThemeMode.DARK, Language.ENGLISH)).migrated()
        val text = json.encodeToString(Diary.serializer(), diary)
        assertEquals(diary, json.decodeFromString(Diary.serializer(), text))
    }
}
