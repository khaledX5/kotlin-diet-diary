package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.EVERY_MEAL
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Reminder
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.alarms
import io.github.khaledx5.kalteh.domain.alarmsBetween
import io.github.khaledx5.kalteh.domain.betweenMealsReminder
import io.github.khaledx5.kalteh.domain.nextAlarmTime
import io.github.khaledx5.kalteh.domain.starterPlan
import io.github.khaledx5.kalteh.domain.withNewPlan
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val date = LocalDate.of(2026, 12, 24)
    private val breakfast = MealLog("الفطار", "main", "2026-12-24T14:30")
    private val afterBreakfast = Diary().withDay(date) { it.copy(meals = mapOf("breakfast" to breakfast)) }
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test
    fun `lunch is prepared four hours after breakfast`() {
        assertNull(Diary().nextAlarmTime(at(24, 12)))
        assertEquals(at(24, 18, 30), afterBreakfast.nextAlarmTime(at(24, 14, 31)))
        val alarm = afterBreakfast.alarmsBetween(at(24, 18, 30), at(24, 18, 31)).single()
        assertEquals("حضّر الغدا", alarm.title)
        assertEquals("عدّى 4 ساعات على الفطار", alarm.text)
        assertNull(afterBreakfast.nextAlarmTime(at(24, 18, 30)))
    }

    @Test
    fun `it stays quiet when lunch is logged or it is switched off`() {
        val lunch = afterBreakfast.withDay(date) { it.copy(meals = it.meals + ("lunch" to breakfast)) }
        val off = afterBreakfast.copy(reminders = afterBreakfast.reminders.map { it.copy(on = false) })
        listOf(lunch, off).forEach { assertTrue(it.alarms(date).isEmpty()) }
    }

    @Test
    fun `between meals it rings after the last one that was logged, and names the next`() {
        val diary = afterBreakfast.copy(reminders = listOf(Diary().betweenMealsReminder("m")))
        val first = diary.alarms(date).single()
        assertEquals(at(24, 18, 30), first.at)
        assertEquals("معاد الوجبة الجاية", first.title)
        val english = diary.copy(settings = Settings(language = Language.ENGLISH))
        assertEquals("Time for the next meal", english.alarms(date).single().title)
        assertEquals("عدّى 4 ساعات على الفطار، الجاي: الغدا", first.text)

        val lunch = MealLog("الغدا", "main", "2026-12-24T20:00")
        val afterLunch = diary.withDay(date) { it.copy(meals = it.meals + ("lunch" to lunch)) }
        val second = afterLunch.alarms(date).single()
        assertEquals(at(25, 0), second.at)
        assertNotEquals("the notice of breakfast goes away", first.tag, second.tag)

        val dinner = MealLog("العشا", "bread", "2026-12-25T00:30")
        val done = afterLunch.withDay(date) { it.copy(meals = it.meals + ("dinner" to dinner)) }
        assertTrue(done.alarms(date).isEmpty())
    }

    @Test
    fun `a new plan keeps the reminder between meals`() {
        val diary = Diary(reminders = listOf(Diary().betweenMealsReminder("m")))
        val moved = diary.withNewPlan(starterPlan(Language.ARABIC), date)
        assertEquals(EVERY_MEAL to true, moved.reminders.single().run { afterMeal to on })
    }

    @Test
    fun `a diary from before still opens, without its medicines`() {
        val old = """{"medicines":[{"id":"v","name":"Vitamin","since":"2026-12-24T12:00"}],
            "settings":{"tracking":"MEDICINE","medicineAlarms":true},
            "days":{"2026-12-24":{"waterCups":3,"doses":{"v/a":{"medicineId":"v","name":"Vitamin","dose":1.0,"unit":"TABLET","time":"2026-12-24T21:00"}}}}}"""
        val diary = Json { ignoreUnknownKeys = true }.decodeFromString<Diary>(old)
        assertEquals(3, diary.day(date).waterCups)
    }

    @Test
    fun `a fixed reminder keeps to its days`() {
        val weekly = Diary(reminders = listOf(Reminder("w", "الوزن", "08:00", setOf(date.dayOfWeek))))
        assertEquals(at(24, 8), weekly.nextAlarmTime(at(24, 7)))
        assertEquals(at(31, 8), weekly.nextAlarmTime(at(24, 8)))
    }

    @Test
    fun `durations read well in both languages`() {
        val arabic = Texts.of(Language.ARABIC)
        assertEquals(
            listOf("ساعة و30 دقيقة", "ساعتين", "45 دقيقة"),
            listOf(90, 120, 45).map(arabic::duration),
        )
        assertEquals("4 hours 15 min", Texts.of(Language.ENGLISH).duration(255))
    }
}
