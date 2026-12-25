package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.data.Loaded
import io.github.khaledx5.kalteh.data.Repository
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.DoseTime
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Medicine
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.Tracking
import io.github.khaledx5.kalteh.domain.alarms
import io.github.khaledx5.kalteh.domain.doses
import io.github.khaledx5.kalteh.domain.nextDose
import io.github.khaledx5.kalteh.domain.otherDoses
import io.github.khaledx5.kalteh.domain.ownMealId
import io.github.khaledx5.kalteh.domain.ownMealLog
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.text
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.domain.usualOwnFoods
import io.github.khaledx5.kalteh.domain.warnings
import io.github.khaledx5.kalteh.domain.withDose
import io.github.khaledx5.kalteh.domain.withTimesCount
import io.github.khaledx5.kalteh.domain.withoutDose
import io.github.khaledx5.kalteh.domain.withoutMedicines
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicineTest {
    private val date = LocalDate.of(2026, 12, 24)
    private val vitamin =
        Medicine("v", "Vitamin", "2026-12-24T12:00", times = listOf(DoseTime("a", "21:00"), DoseTime("b", "01:00")))
    private val diary = Diary(medicines = listOf(vitamin))

    @Test
    fun `doses follow the diary day and start with the medicine`() {
        assertEquals(
            listOf(LocalDateTime.of(2026, 12, 24, 21, 0), LocalDateTime.of(2026, 12, 25, 1, 0)),
            diary.doses(date).map { it.due },
        )
        assertTrue(diary.doses(date.minusDays(1)).isEmpty())
    }

    @Test
    fun `a dose from before the medicine was added is not missed`() {
        val late = Diary(medicines = listOf(vitamin.copy(since = "2026-12-24T22:00")))
        assertEquals(listOf("v/b"), late.doses(date).map { it.key })
        assertEquals(2, late.doses(date.plusDays(1)).size)
        val next = late.nextDose("v", LocalDateTime.of(2026, 12, 25, 2, 0))
        assertEquals(LocalDateTime.of(2026, 12, 25, 21, 0), next)
    }

    @Test
    fun `chosen days leave the others free`() {
        val weekly = Diary(medicines = listOf(vitamin.copy(days = setOf(date.dayOfWeek))))
        assertEquals(2, weekly.doses(date).size)
        assertTrue(weekly.doses(date.plusDays(1)).isEmpty())
        assertEquals(2, weekly.doses(date.plusDays(7)).size)
    }

    @Test
    fun `a taken dose survives a moved time and a stopped medicine`() {
        val taken = diary.withDay(date) { it.withDose("v/a", vitamin, LocalDateTime.of(2026, 12, 24, 21, 5)) }
        val moved = vitamin.copy(times = listOf(DoseTime("a", "22:00")))
        assertNotNull(taken.copy(medicines = listOf(moved)).doses(date).single().taken)
        val stopped = taken.copy(medicines = emptyList())
        assertEquals("Vitamin", stopped.otherDoses(date).values.single().name)
        assertTrue(taken.withDay(date) { it.withoutDose("v/a") }.day(date).doses.isEmpty())
    }

    @Test
    fun `the store build follows food only, and keeps the medicines of a backup`() {
        assertTrue(diary.alarms(date).any { it.dose != null })
        Tracking.entries.forEach { tracking ->
            val store = diary.copy(settings = Settings(tracking = tracking)).withoutMedicines()
            assertEquals(Tracking.FOOD, store.settings.tracking)
            assertTrue(store.alarms(date).none { it.dose != null })
            assertEquals(listOf(vitamin), store.medicines)
        }
    }

    @Test
    fun `a rule holds for what was loaded and for every change, also a restored backup`() = runBlocking {
        val saved = mutableListOf<Diary>()
        val store = Repository(Loaded(diary), saved::add, rule = Diary::withoutMedicines)
        assertEquals(Tracking.FOOD, store.state.value.settings.tracking)
        store.change { diary.copy(settings = Settings(tracking = Tracking.MEDICINE)) }.join()
        assertEquals(Tracking.FOOD, store.state.value.settings.tracking)
        assertEquals(Tracking.FOOD, saved.single().settings.tracking)
    }

    @Test
    fun `the number of times grows and shrinks at the end`() {
        var id = 0
        val three = vitamin.copy(times = emptyList()).withTimesCount(3) { "${id++}" }
        assertEquals(listOf("09:00", "17:00", "01:00"), three.times.map { it.time })
        assertEquals(three.times.take(1), three.withTimesCount(1) { "x" }.times)
        assertTrue(diary.texts.schedule(three.copy(times = emptyList())).contains(diary.texts.whenNeeded))
    }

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

    @Test
    fun `food rules stay quiet when only medicines are followed`() {
        val checkup = Diary(checkupDay = date.plusDays(1).dayOfWeek)
        assertEquals(1, warnings(checkup, date).size)
        assertTrue(warnings(checkup.copy(settings = Settings(tracking = Tracking.MEDICINE)), date).isEmpty())
    }
}
