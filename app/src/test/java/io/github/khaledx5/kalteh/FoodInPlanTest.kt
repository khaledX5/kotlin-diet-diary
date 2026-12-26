package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.withFoodIn
import org.junit.Assert.assertEquals
import org.junit.Test

class FoodInPlanTest {
    private val meal = defaultPlan.meals[0]
    private val variant = meal.variants[0]
    private val slot = variant.slots[0]
    private val falafel = Food("new", "طعمية", "3", byHand = true)

    private fun adding(food: Food) = defaultPlan.withFoodIn(meal.id, variant.id, slot.id, food)

    @Test
    fun `a food goes to its own part and nothing else changes`() {
        val plan = adding(falafel)

        assertEquals(slot.options + falafel, plan.meals[0].variants[0].slots[0].options)
        assertEquals(variant.slots.drop(1), plan.meals[0].variants[0].slots.drop(1))
        assertEquals(defaultPlan.meals.drop(1), plan.meals.drop(1))
    }

    @Test
    fun `a food that the part has already is not added twice`() {
        assertEquals(defaultPlan, adding(falafel.copy(name = slot.options[0].name)))
    }
}
