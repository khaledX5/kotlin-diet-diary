package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.DoseTime
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Medicine
import io.github.khaledx5.kalteh.domain.Reminder
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.Tracking
import io.github.khaledx5.kalteh.domain.alarms
import io.github.khaledx5.kalteh.domain.alarmsBetween
import io.github.khaledx5.kalteh.domain.nextAlarmTime
import io.github.khaledx5.kalteh.domain.withDose
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val date = LocalDate.of(2026, 12, 24)
    private val breakfast = MealLog("الفطار", "main", "2026-12-24T14:30")
    private val afterBreakfast = Diary().withDay(date) { it.copy(meals = mapOf("breakfast" to breakfast)) }
    private val vitamin = Medicine("v", "Vitamin", "2026-12-24T12:00", times = listOf(DoseTime("a", "01:00")))
    private val onMedicine = Diary(medicines = listOf(vitamin), reminders = emptyList())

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
        val medicineOnly = afterBreakfast.copy(settings = Settings(tracking = Tracking.MEDICINE))
        listOf(lunch, off, medicineOnly).forEach { assertTrue(it.alarms(date).isEmpty()) }
    }

    @Test
    fun `a dose after midnight rings until it is taken`() {
        assertEquals(at(25, 1), onMedicine.nextAlarmTime(at(24, 20)))
        assertEquals("v/a", onMedicine.alarmsBetween(at(25, 1), at(25, 1, 5)).single().dose?.key)
        val taken = onMedicine.withDay(date) { it.withDose("v/a", vitamin, at(24, 23)) }
        assertEquals(at(26, 1), taken.nextAlarmTime(at(24, 23, 30)))
        assertNull(onMedicine.copy(settings = Settings(medicineAlarms = false)).nextAlarmTime(at(24, 20)))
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
