package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Slot
import io.github.khaledx5.kalteh.domain.SlotNote
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.domain.matchingNotes
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.ownMealId
import io.github.khaledx5.kalteh.domain.ownMealLog
import io.github.khaledx5.kalteh.domain.readSharedDays
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.sharedDays
import io.github.khaledx5.kalteh.domain.sharedDaysText
import io.github.khaledx5.kalteh.domain.text
import io.github.khaledx5.kalteh.domain.usualNotes
import io.github.khaledx5.kalteh.domain.usualOwnNotes
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotNoteTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val bread = Slot("bread", "العيش", 1, listOf(Food("baladi", "عيش بلدي", "2 رغيف")))
    private val fruit = Slot("fruit", "خضار أو فاكهة", 1, listOf(Food("f", "فاكهة", "1")))
    private val variant = Variant("v", "أساسي", listOf(bread, fruit))
    private val breakfast = Meal("breakfast", "الفطار", "09:00", "09:30", listOf(variant))
    private val picks = mapOf("bread" to mapOf("baladi" to 2.0), "fruit" to mapOf("f" to 1.0))

    private fun logged(date: LocalDate, notes: Map<String, String>) =
        mealLog(breakfast, variant, picks, date.atTime(9, 0).toString(), "", false, notes)

    private fun diary(vararg days: Pair<LocalDate, MealLog>) = Diary(
        plan = Plan(listOf(breakfast)),
        days = days.associate { (date, log) -> date.toString() to DayLog(mapOf("breakfast" to log)) },
    )

    @Test
    fun `a meal keeps the comment of each part and leaves out what is empty or not its own`() {
        val log = logged(today, mapOf("fruit" to " موز ", "bread" to "  ", "gone" to "x"))
        assertEquals(listOf(SlotNote("fruit", "خضار أو فاكهة", "موز")), log.notes)
        assertTrue(log.complete)
    }

    @Test
    fun `the most used comments of the same part come first`() {
        val diary = diary(
            today.minusDays(1) to logged(today.minusDays(1), mapOf("fruit" to "تفاح", "bread" to "رغيف صغير")),
            today.minusDays(2) to logged(today.minusDays(2), mapOf("fruit" to "موز")),
            today.minusDays(3) to logged(today.minusDays(3), mapOf("fruit" to "موز")),
        )
        assertEquals(listOf("موز", "تفاح"), diary.usualNotes(fruit, today))
        assertEquals(listOf("موز", "تفاح"), diary.usualNotes(fruit.copy(id = "in another meal"), today))
        assertEquals(listOf("رغيف صغير"), diary.usualNotes(bread, today))
    }

    @Test
    fun `typing narrows the comments and a finished one is not offered again`() {
        val usual = listOf("موز", "موز وتفاح", "Apple")
        assertEquals(usual, matchingNotes(usual, " "))
        assertEquals(listOf("موز وتفاح"), matchingNotes(usual, "موز"))
        assertEquals(listOf("Apple"), matchingNotes(usual, "app"))
    }

    @Test
    fun `the report says each comment under its part`() {
        val text = report(diary(today to logged(today, mapOf("fruit" to "موز"))), today, today, today).text()
        assertTrue(text, "خضار أو فاكهة: موز" in text)
    }

    @Test
    fun `a snack has a comment that only other snacks are offered`() {
        val snack = ownMealLog("سناكس", mapOf("زبادي" to 1), today.atTime(17, 0).toString(), " من غير سكر ")
        val day = DayLog(mapOf(ownMealId("1") to snack, "breakfast" to logged(today, mapOf("fruit" to "موز"))))
        val diary = Diary(plan = Plan(listOf(breakfast)), days = mapOf(today.toString() to day))
        assertEquals(listOf("من غير سكر"), diary.usualOwnNotes(today))
        assertEquals(listOf("موز"), diary.usualNotes(fruit, today))
        assertTrue("تعليق: من غير سكر" in report(diary, today, today, today).text())
        assertTrue(ownMealLog("سناكس", mapOf("زبادي" to 1), snack.time).notes.isEmpty())
    }

    @Test
    fun `comments reach the doctor and days without them still open`() {
        val texts = Texts.of(Language.ARABIC)
        val diary = diary(today to logged(today, mapOf("fruit" to "موز")))
        val shared = diary.sharedDays(today, today, today, today.atTime(20, 0))!!
        val read = readSharedDays(sharedDaysText(shared), texts, today).getOrThrow()
        assertEquals("موز", read.days.values.single().meals.values.single().notes.single().text)
        val old = """{"mealName":"الفطار","variantId":"v","time":"2026-12-20T09:00"}"""
        assertEquals(emptyList<SlotNote>(), Json.decodeFromString(MealLog.serializer(), old).notes)
    }
}
