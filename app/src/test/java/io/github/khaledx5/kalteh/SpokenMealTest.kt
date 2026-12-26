package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.OffPlanFood
import io.github.khaledx5.kalteh.domain.SpokenMeal
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.mealLog
import io.github.khaledx5.kalteh.domain.readSpokenFoods
import io.github.khaledx5.kalteh.domain.readSpokenMeal
import io.github.khaledx5.kalteh.domain.starterPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenMealTest {
    private val breakfast = defaultPlan.meals[0]
    private val lunch = defaultPlan.meals[1]
    private val dinner = defaultPlan.meals[2]

    private fun heard(meal: Meal, vararg said: String) = readSpokenMeal(said.toList(), meal.variants)!!

    private fun SpokenMeal.foods() = picks.values.fold(emptyMap<String, Double>()) { all, slot -> all + slot }

    private fun foods(meal: Meal, said: String) = heard(meal, said).foods()

    @Test
    fun `picks what is in the meal and keeps the rest as off the plan`() {
        val spoken = heard(breakfast, "عايز أفطر فول وطعمية")

        assertEquals(mapOf("alt" to mapOf("foul" to 3.0)), spoken.picks)
        assertEquals(listOf("طعمية"), spoken.other)
        assertEquals("عايز أفطر فول وطعمية", spoken.said)
    }

    @Test
    fun `finds foods that are said without a word between them`() {
        val spoken = heard(breakfast, "فول طعمية بيض جبنة")

        assertEquals(setOf("foul", "egg", "cheese"), spoken.foods().keys)
        assertEquals(listOf("طعمية"), spoken.other)
    }

    @Test
    fun `reads numbers in words, in digits and in the dual`() {
        assertEquals(mapOf("egg" to 2.0), foods(breakfast, "بيضتين"))
        assertEquals(mapOf("egg" to 3.0), foods(breakfast, "تلات بيضات"))
        assertEquals(mapOf("egg" to 3.0), foods(breakfast, "٣ بيضات"))
        assertEquals(mapOf("egg" to 2.0), foods(breakfast, "بيض اتنين"))
    }

    @Test
    fun `reads units that the plan counts in`() {
        assertEquals(mapOf("baladi" to 1.0, "foul" to 5.0), foods(breakfast, "رغيف عيش بلدي و 5 معالق فول"))
        assertEquals(mapOf("baladi" to 1.5), foods(breakfast, "رغيف ونص عيش"))
        assertEquals(mapOf("baladi" to 2.5), foods(breakfast, "عيش رغيفين ونص"))
        assertEquals(mapOf("baladi" to 0.5, "egg" to 1.0), foods(breakfast, "نص رغيف وبيضة"))
        assertEquals(mapOf("chicken" to 0.5), foods(lunch, "نص فرخة مشوية"))
        assertEquals(mapOf("zucchini" to 2.0), foods(lunch, "طبقين كوسة"))
    }

    @Test
    fun `keeps the planned amount when the unit is another one`() {
        assertEquals(mapOf("foul" to 3.0), foods(breakfast, "طبق فول"))
        assertEquals(mapOf("foul" to 3.0), foods(breakfast, "2 فول"))
    }

    @Test
    fun `a half that starts the next food is not added to the one before`() {
        assertEquals(mapOf("bread-small" to 2.0, "chicken" to 0.5), foods(lunch, "عيش ونص فرخة"))
    }

    @Test
    fun `picks the closest of foods that share a word`() {
        assertEquals(setOf("rice"), foods(lunch, "رز").keys)
        assertEquals(setOf("rice"), foods(lunch, "أرز أبيض").keys)
        assertEquals(setOf("basmati"), foods(lunch, "رز بسمتي").keys)
        assertEquals(setOf("bechamel"), foods(lunch, "مكرونة بالبشاميل").keys)
        assertEquals(setOf("pasta"), foods(lunch, "مكرونة").keys)
        assertEquals(setOf("pizza"), foods(lunch, "بيتزا").keys)
        assertEquals(setOf("fino"), foods(breakfast, "عيش توست").keys)
        assertEquals(setOf("eggplant"), foods(breakfast, "باذنجان").keys)
    }

    @Test
    fun `a word that only describes a food is not a food`() {
        val spoken = heard(breakfast, "جبنة قريش وبيض مسلوق")

        assertEquals(setOf("cheese", "egg"), spoken.foods().keys)
        assertEquals(emptyList<String>(), spoken.other)
    }

    @Test
    fun `a fruit or a vegetable counts as its kind`() {
        assertEquals(mapOf("fruit" to 2.0, "veg" to 1.0), foods(breakfast, "تفاحة وموزة وخيار"))
    }

    @Test
    fun `leaves out what was said not to be eaten`() {
        val spoken = heard(breakfast, "فول من غير عيش وبيضة")

        assertEquals(setOf("foul", "egg"), spoken.foods().keys)
        assertEquals(emptyList<String>(), spoken.other)
    }

    @Test
    fun `leaves out only the one thing after a no`() {
        listOf("ما أكلتش عيش، فول بس", "مكلتش عيش وفول", "ماليش في العيش، فول", "مش عايز عيش بلدي عايز فول").forEach {
            val spoken = heard(breakfast, it)
            assertEquals(it, setOf("foul"), spoken.foods().keys)
            assertEquals(it, emptyList<String>(), spoken.other)
        }
        assertEquals(setOf("foul", "egg", "cheese"), foods(breakfast, "فول بدون زيت بيض وجبنة").keys)
    }

    @Test
    fun `reads teens, and parts that are written like numbers`() {
        assertEquals(mapOf("pasta" to 14.0), foods(lunch, "اربعتاشر معلقة مكرونة"))
        assertEquals(mapOf("rice" to 11.0), foods(lunch, "حداشر معلقة رز"))
        assertEquals(mapOf("baladi" to 1.0 / 3), foods(breakfast, "تلت رغيف"))
        assertEquals(mapOf("baladi" to 3.0), foods(breakfast, "تلت ارغفة"))
        assertEquals(mapOf("egg" to 3.0), foods(breakfast, "تلت بيضات"))
    }

    @Test
    fun `adds up a food that is said again`() {
        assertEquals(mapOf("egg" to 2.0), foods(breakfast, "بيضة وكمان بيضة"))
        assertEquals(2.0, foods(breakfast, "رغيف عيش بالفول ورغيف عيش بالجبنة")["baladi"])
        assertEquals(mapOf("foul" to 3.0), foods(breakfast, "فول وفول"))

        val apple = heard(breakfast, "تفاحة").picks
        assertEquals(mapOf("veg" to mapOf("fruit" to 2.0)), heard(breakfast, "موزة").addedTo(apple))
    }

    @Test
    fun `small talk and parts of a chicken are no food off the plan`() {
        val spoken = heard(breakfast, "أنا هفطر ساندوتش فول وبيض وبس والله")
        assertEquals(setOf("foul", "egg"), spoken.foods().keys)
        assertEquals(emptyList<String>(), spoken.other)
        assertEquals(emptyList<String>(), heard(lunch, "ورك فرخة").other)
    }

    @Test
    fun `a dish of two foods is one food`() {
        assertEquals(setOf("pane"), foods(lunch, "فراخ بانيه").keys)
        assertEquals(setOf("liver"), foods(lunch, "كبدة فراخ").keys)
        val pudding = heard(lunch, "رز بلبن")
        assertTrue(pudding.picks.isEmpty())
        assertEquals(listOf("رز بلبن"), pudding.other)
    }

    @Test
    fun `keeps the amount of a food off the plan`() {
        assertEquals(listOf("3 طعمية", "كوباية شاي بلبن"), heard(breakfast, "فول و3 طعمية وكوباية شاي بلبن").other)
    }

    @Test
    fun `picks the way to eat the meal that has most of the foods`() {
        assertEquals("bread", heard(dinner, "عيش وجبنة").variant.id)
        assertEquals("milk", heard(dinner, "لبن وسوداني").variant.id)
        assertEquals("light", heard(dinner, "فشار").variant.id)
        assertEquals("yogurt", heard(dinner, "زبادي وخيار").variant.id)
    }

    @Test
    fun `takes the guess of the phone that names most foods`() {
        val spoken = heard(breakfast, "قول وبيض", "فول وبيض")

        assertEquals("فول وبيض", spoken.said)
        assertEquals(setOf("foul", "egg"), spoken.foods().keys)
    }

    @Test
    fun `nothing said is no meal`() {
        assertEquals(null, readSpokenMeal(emptyList(), breakfast.variants))
        assertEquals(null, readSpokenMeal(listOf("  "), breakfast.variants))
        val spoken = heard(breakfast, "عايز أفطر")
        assertTrue(spoken.picks.isEmpty() && spoken.other.isEmpty())
    }

    @Test
    fun `every food of the plan is found by its own name`() {
        defaultPlan.meals.flatMap { it.variants }.forEach { variant ->
            variant.slots.flatMap { it.options }.forEach { food ->
                val said = food.name.substringAfter(": ").substringBefore(" أو ").substringBefore(" و")
                val found = readSpokenMeal(listOf(said), listOf(variant))!!.foods().keys
                val names = variant.slots.flatMap { it.options }.filter { it.id in found }.map { it.name }
                assertTrue("$said gave $names", names.size == 1 && said in names.single())
            }
        }
    }

    @Test
    fun `reads English for both plans`() {
        val starter = starterPlan(Language.ENGLISH).meals[0]
        assertEquals(mapOf("bread" to 1.0, "eggs" to 2.0), foods(starter, "I want two eggs and a loaf of bread"))
        assertEquals(mapOf("egg" to 2.0, "foul" to 4.0), foods(breakfast, "2 eggs with four spoons of foul"))
    }

    @Test
    fun `what was heard makes a log that can be saved`() {
        val spoken = heard(breakfast, "رغيفين عيش وفول وبيض وجبنة وتفاحة")
        val log = mealLog(breakfast, spoken.variant, spoken.picks, "2026-12-26T09:00", "", false)

        assertTrue(log.complete)
    }

    @Test
    fun `reads the foods of a snack with their counts`() {
        assertEquals(
            mapOf("تفاحة" to 2, "كوباية لبن" to 1, "بسكوت" to 3, "مانجا" to 1),
            readSpokenFoods("تفاحتين وكوباية لبن و3 بسكوت ومانجا", emptyList()),
        )
        assertEquals(mapOf("بسكوت شوفان" to 1), readSpokenFoods("أكلت بسكوت شوفان", listOf("بسكوت شوفان")))
        assertEquals(mapOf("نص تفاحة" to 1), readSpokenFoods("نص تفاحة", emptyList()))
    }

    @Test
    fun `a food off the plan is ready to be put in the plan with its amount`() {
        val spoken = heard(breakfast, "فول و3 طعمية وكوباية شاي بلبن وبسبوسة")

        assertEquals(
            listOf(
                OffPlanFood("3 طعمية", "طعمية", "3"),
                OffPlanFood("كوباية شاي بلبن", "شاي بلبن", "1 كوباية"),
                OffPlanFood("بسبوسة", "بسبوسة", "1"),
            ),
            spoken.offPlan,
        )
    }

    @Test
    fun `two of a unit in one word are written as the number and the unit`() {
        val food = heard(breakfast, "معلقتين بسبوسة").offPlan.single()

        assertEquals("بسبوسة", food.name)
        assertEquals("2 معلقة", food.amount)
    }
}
