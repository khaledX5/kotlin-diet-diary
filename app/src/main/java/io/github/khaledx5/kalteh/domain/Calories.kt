package io.github.khaledx5.kalteh.domain

import kotlin.math.roundToInt

const val SUGAR_FOOD = "معلقة سكر أو عسل"
const val SHOP_FOOD = "سوبر ماركت"
const val OFF_PLAN_FOOD = "حاجة بره النظام"
val calorieRange = 0..3000

private class Portion(val amount: String, val calories: Int)

private fun of(vararg portions: Pair<String, Int>) = portions.map { (amount, calories) -> Portion(amount, calories) }

/**
 * Rough calories of the amounts the plan is written in: what 100 g hold, from the USDA food tables where they have
 * the food and a common recipe where they do not, times a usual weight. A tablespoon of cooked food counts as 10 - 15 g, a small bowl as 125 g and a medium one as 200 g, stews
 * have a little oil, poultry is without its skin. The user can replace every number.
 */
private val portions = mapOf(
    "عيش بلدي" to of("2 رغيف" to 450),
    "عيش سياحي" to of("3 رغيف" to 450),
    "فينو صغير أو توست" to of("4" to 340),
    "بيض" to of("1" to 78, "1 - 2" to 117),
    "زبادي" to of("1" to 65, "علبة" to 65),
    "رايب صغير" to of("1" to 120),
    "فول" to of("3 م.ك" to 70),
    "جبنة" to of("2 م.ك" to 80),
    "شيدر أو تركي" to of("1 شريحة" to 80),
    "بطاطس مهروسة" to of("3 م.ك" to 50),
    "بتنجان مشوي" to of("3 م.ك" to 20),
    "عسل أو مربى" to of("1 م.ص" to 20),
    "طحينة" to of("1 م.ص" to 30),
    "خضار" to of("1" to 20),
    "فاكهة" to of("1" to 80),
    "رز عادي" to of("10 م.ك" to 225),
    "رز بسمتي" to of("12 م.ك" to 240),
    "مكرونة" to of("14 - 16 م.ك" to 240),
    "مكرونة بشاميل" to of("قطعة قد نص كف الإيد" to 250),
    "عيش بلدي صغير" to of("2 رغيف" to 320),
    "عيش بلدي كبير" to of("رغيف ونص" to 340),
    "كشري مصري" to of("25 - 30 م.ك" to 500),
    "كشري أصفر" to of("16 م.ك" to 320),
    "صواني: بيتزا" to of("6 لارج أو 1 وسط كاملة" to 1600),
    "صواني: رقاق" to of("6 قطع" to 780),
    "صواني: جلاش" to of("9 قطع" to 900),
    "صواني: سمبوسة" to of("12 قطعة" to 900),
    "لحمة" to of("قطعة قد 4 صوابع" to 250),
    "بط" to of("ربع" to 220),
    "حمام" to of("1" to 400),
    "كفتة" to of("5 قطع وسط" to 400),
    "فراخ" to of("ربع" to 250),
    "شاورما" to of("بولة متوسطة" to 350),
    "فاهيتا" to of("بولة متوسطة" to 300),
    "بانيه مشوي" to of("3 وسط" to 400),
    "كبدة" to of("بولة صغيرة" to 220),
    "سجق" to of("بولة صغيرة" to 375),
    "سمك" to of("1 - 2" to 290),
    "تونة" to of("1" to 240),
    "كوسة" to of("بولة صغيرة" to 75),
    "بطاطس" to of("بولة صغيرة" to 130),
    "قلقاس" to of("بولة صغيرة" to 150),
    "لوبيا" to of("بولة صغيرة" to 160),
    "بسلة" to of("بولة صغيرة" to 120),
    "سلطة" to of("بولة متوسطة" to 50),
    "خضار مقطع" to of("بولة متوسطة" to 50),
    "بامية" to of("بولة متوسطة" to 120),
    "ملوخية" to of("بولة متوسطة" to 100),
    "عيش" to of("نص رغيف" to 110),
    "لبن" to of("نص كوب" to 75),
    "سوداني" to of("كبشة" to 165),
    "درة مشوي" to of("1" to 120),
    "لب ومكسرات وسوداني" to of("مج" to 300),
    "تفاحة أو موزة أو برتقالة" to of("1" to 90),
    "فشار" to of("بولة متوسطة" to 120),
    "تفاحة" to of("1" to 95),
    "موزة" to of("1" to 105),
    "برتقالة" to of("1" to 65),
    SUGAR_FOOD to of("1" to 20),
)

/** Foods with calories that are known for one of them. "Fruit" and "vegetables" would hide which one it was. */
internal val countedFoods =
    portions.filterValues { known -> known.any { it.amount == "1" } }.keys.filterNot { " أو " in it } -
        setOf("فاكهة", "خضار")

/** The same foods for a plan that is written in English. */
private val englishPortions = portions.mapNotNull { (name, known) ->
    englishPlanWords[name]?.let { english ->
        english.lowercase() to known.map { Portion(englishPlanWords[it.amount] ?: it.amount, it.calories) }
    }
}.toMap()

private val englishUnits = mapOf("loaves" to "loaf", "slices" to "slice", "pieces" to "piece", "cups" to "cup")

private val measured = Regex("""^(\d+(?:\.\d+)?)(?:\s*-\s*(\d+(?:\.\d+)?))?\s*(\D*)$""")

/** "14 - 16 spoons" is 15 of "spoons"; null for an amount without a number, such as "a quarter". */
private fun size(amount: String): Pair<Double, String>? {
    val (from, to, unit) = measured.find(amount.trim())?.destructured ?: return null
    val first = from.toDouble()
    return (first + (to.toDoubleOrNull() ?: first)) / 2 to unit.trim().lowercase().let { englishUnits[it] ?: it }
}

/** The built-in estimate, moved with the number when the doctor changes "10 spoons" to "8 spoons". */
fun estimatedCalories(name: String, amount: String): Int? {
    val known = portions[name] ?: englishPortions[name.trim().lowercase()] ?: return null
    // What the user types beside the plan has a count but no amount.
    val wanted = amount.ifBlank { "1" }
    known.find { it.amount.equals(wanted, ignoreCase = true) }?.let { return it.calories }
    val (number, unit) = size(wanted) ?: return null
    return known.firstNotNullOfOrNull { portion ->
        size(portion.amount)?.takeIf { it.second == unit }?.let { (portion.calories * number / it.first).roundToInt() }
    }
}

/** One thing that was eaten or drunk, whatever part of the diary it was logged in. */
data class Eaten(val name: String, val amount: String, val portions: Double, val time: String) {
    val key get() = if (amount.isBlank()) name else "$name ($amount)"
}

fun DayLog.eaten(): List<Eaten> {
    val foods = meals.values.flatMap { log ->
        log.foods.map { Eaten(it.name, it.amount, it.portions, log.time) } +
            listOf(log.other.trim()).filter { it.isNotEmpty() }.map { Eaten(it, "", 1.0, log.time) }
    }
    return foods + extras.map { extra ->
        val name = when (extra.kind) {
            ExtraKind.SUGAR -> SUGAR_FOOD
            ExtraKind.SUPERMARKET -> extra.text.ifBlank { SHOP_FOOD }
            ExtraKind.OTHER -> extra.text.ifBlank { OFF_PLAN_FOOD }
        }
        Eaten(name, "", 1.0, extra.time)
    }
}

/** Calories of one of [food]: the user's own number first. Null when nobody knows. */
fun Diary.caloriesOfOne(food: Eaten): Int? = calories[food.key] ?: estimatedCalories(food.name, food.amount)

fun Diary.withCalories(food: Eaten, each: Int) = copy(calories = calories + (food.key to each.coerceIn(calorieRange)))

/** Forgets the user's numbers for [foods] that have a built-in one to go back to. */
fun Diary.withEstimates(foods: List<Eaten>) =
    copy(calories = calories - foods.filter { estimatedCalories(it.name, it.amount) != null }.map { it.key }.toSet())
