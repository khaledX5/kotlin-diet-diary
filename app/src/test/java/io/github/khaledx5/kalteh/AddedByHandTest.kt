package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.SentPlan
import io.github.khaledx5.kalteh.domain.Slot
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.domain.addedByHand
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.newDiary
import io.github.khaledx5.kalteh.domain.parseNewPlan
import io.github.khaledx5.kalteh.domain.planFileText
import io.github.khaledx5.kalteh.domain.planLink
import io.github.khaledx5.kalteh.domain.readPlanFile
import io.github.khaledx5.kalteh.domain.readPlanLink
import io.github.khaledx5.kalteh.domain.updatePrompt
import io.github.khaledx5.kalteh.domain.withNewPlan
import io.github.khaledx5.kalteh.domain.withSentPlan
import java.time.LocalDate
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddedByHandTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val texts = Texts.of(Language.ARABIC)
    private val dates = Food("dates", "بلح", "3", byHand = true)
    private val snack = meal("s", "سناك", "18:00", slot("x", "أي حاجة", Food("nuts", "مكسرات", "1", byHand = true)))
        .copy(byHand = true)
    private val first = Plan(
        listOf(
            meal("b", "الفطار", "09:00", slot("bread", "العيش", Food("baladi", "عيش بلدي", "1"))),
            meal("l", "الغدا", "15:00", slot("p", "البروتين", Food("fish", "سمك", "1"))),
        ),
        notes = listOf("امشي"),
    )
    private val second = Plan(
        listOf(meal("m1", "الفطار", "10:00", slot("s1", "العيش", Food("toast", "توست", "2")))),
        notes = listOf("اشرب مياه"),
    )

    private fun slot(id: String, name: String, vararg foods: Food) = Slot(id, name, 1, foods.toList())

    private fun meal(id: String, name: String, start: String, vararg slots: Slot) =
        Meal(id, name, start, start, listOf(Variant("main", "أساسي", slots.toList())))

    private fun Plan.foods() =
        meals.associate { m -> m.name to m.variants.flatMap { it.slots }.flatMap { it.options }.map { it.name } }

    private fun Plan.adding(food: Food, mealAt: Int = 0) = copy(
        meals = meals.mapIndexed { i, meal ->
            if (i != mealAt) return@mapIndexed meal
            val variant = meal.variants.single()
            val slot = variant.slots.first()
            meal.copy(variants = listOf(variant.copy(slots = listOf(slot.copy(options = slot.options + food)))))
        },
    )

    @Test
    fun `an import clears the import before it and leaves what was added by hand`() {
        val mine = first.adding(dates).let { it.copy(meals = it.meals + snack) }
        val byPhoto = parseNewPlan(
            planFileText(SentPlan(second)).substringAfter("\"plan\":").substringBeforeLast("\"doctor\""),
            texts,
        ).getOrThrow()
        val byFile = readPlanFile(planFileText(SentPlan(second)), texts).getOrThrow()
        val byLink = readPlanLink(planLink(SentPlan(second, "د. سارة", "منى", "id-1")), texts).getOrThrow()
        val diary = newDiary().copy(plan = mine)
        listOf(
            diary.withNewPlan(byPhoto, today),
            diary.withSentPlan(byFile, today),
            diary.withSentPlan(byLink, today),
        ).forEach {
            assertEquals(mapOf("الفطار" to listOf("توست", "بلح"), "سناك" to listOf("مكسرات")), it.plan.foods())
            assertEquals(listOf("اشرب مياه"), it.plan.notes)
            assertEquals(mine, it.previousPlan)
        }
    }

    @Test
    fun `it stays through many imports, and each import goes with the next`() {
        val diary = newDiary().copy(plan = first.adding(dates)).withNewPlan(second, today).withNewPlan(first, today)
        assertEquals(mapOf("الفطار" to listOf("عيش بلدي", "بلح"), "الغدا" to listOf("سمك")), diary.plan.foods())
    }

    @Test
    fun `a food by hand keeps its meal when the new plan has no such meal`() {
        val plan = newDiary().copy(plan = first.adding(dates, mealAt = 1)).withNewPlan(second, today).plan
        assertEquals(mapOf("الفطار" to listOf("توست"), "الغدا" to listOf("بلح")), plan.foods())
        assertEquals(
            mapOf("الفطار" to listOf("عيش بلدي"), "الغدا" to listOf("سمك", "بلح")),
            newDiary().copy(plan = plan).withNewPlan(first, today).plan.foods(),
        )
    }

    @Test
    fun `a food that the new plan has too is there once, with the new amount`() {
        val toast = Food("t", "توست", "1", byHand = true)
        val slot = newDiary().copy(plan = first.adding(toast)).withNewPlan(second, today)
            .plan.meals.single().variants.single().slots.single()
        assertEquals(listOf(Food("toast", "توست", "2", byHand = true)), slot.options)
    }

    @Test
    fun `the same link again changes nothing`() {
        val once = newDiary().copy(plan = first.adding(dates)).withSentPlan(SentPlan(second), today)
        assertEquals(once, once.withSentPlan(SentPlan(second), today))
    }

    @Test
    fun `what someone else added by hand is an import here, and the marks are not sent to be read`() {
        val sent = readPlanFile(planFileText(SentPlan(first.adding(dates))), texts).getOrThrow()
        assertTrue(sent.plan.addedByHand(texts).isEmpty())
        assertFalse("\"byHand\": true" in updatePrompt(first.adding(dates)))
    }

    @Test
    fun `an import leaves the days as they were`() {
        val diary = newDiary().copy(plan = first).withDay(today) { DayLog(waterCups = 5, note = "تمام") }
        assertEquals(diary.days, diary.withNewPlan(second, today).days)
    }

    @Test
    fun `an older diary tells what was typed in the app by its ids, unless a doctor typed it`() {
        val typed = Food(UUID.randomUUID().toString(), "بلح", "3")
        val old = Diary(plan = first.adding(typed), schema = 1)
        assertEquals(listOf("الفطار: بلح"), old.migrated().plan.addedByHand(texts))
        val sent = old.withSentPlan(SentPlan(old.plan, "د. سارة", "منى", "id-1"), today)
        assertTrue(sent.migrated().plan.addedByHand(texts).isEmpty())
    }
}
