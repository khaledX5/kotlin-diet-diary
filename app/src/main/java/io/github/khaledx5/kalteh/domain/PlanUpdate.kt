package io.github.khaledx5.kalteh.domain

import java.time.LocalTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val planJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

/** Shared with the photo of the new sheet, to an app that can read pictures and answer in JSON. */
fun updatePrompt(plan: Plan): String = """
الصورة دي ورقة نظام غذائي جديدة من الدكتورة. تحت النظام الحالي بصيغة JSON.
حدّثه حسب الصورة، ورجّع JSON كامل بنفس الشكل بالظبط، من غير أي كلام تاني.
- سيب كل id زي ما هو، ولو فيه صنف جديد اعمله id جديد بالإنجليزي.
- امسح الصنف اللي مش موجود في الورقة، وماتضيفش حاجة من عندك.
- start وend معاد الوجبة من وإلى بنظام 24 ساعة، زي 14:30.
- need هو المطلوب من الجزء ده، وpoints هي قيمة الصنف منه.
- أي كلمة أو رقم مش واضح في الصورة خلّي الصنف بتاعه pending = true.

""".trimIndent() + planJson.encodeToString(Plan.serializer(), plan)

/** Reads the pasted answer. The failure message is shown to the user as it is. */
fun parsePlan(answer: String, texts: Texts): Result<Plan> {
    val from = answer.indexOf('{')
    val to = answer.lastIndexOf('}')
    if (from < 0 || to < from) return failure(texts.noPlanInAnswer)
    val plan = try {
        planJson.decodeFromString(Plan.serializer(), answer.substring(from, to + 1))
    } catch (_: SerializationException) {
        return failure(texts.brokenAnswer)
    } catch (_: IllegalArgumentException) {
        return failure(texts.brokenAnswer)
    }
    return problem(plan, texts)?.let(::failure) ?: Result.success(plan)
}

private fun failure(message: String) = Result.failure<Plan>(IllegalArgumentException(message))

private fun unique(ids: List<String>) = ids.isNotEmpty() && ids.none(String::isBlank) && ids.toSet().size == ids.size

private fun isTime(text: String) = try {
    LocalTime.parse(text)
    true
} catch (_: DateTimeParseException) {
    false
}

private fun problem(plan: Plan, texts: Texts): String? {
    val variants = plan.meals.flatMap { it.variants }
    val slots = variants.flatMap { it.slots }
    val foods = slots.flatMap { it.options }
    val rules = plan.rules
    return when {
        !unique(plan.meals.map { it.id }) || plan.meals.any { m -> !unique(m.variants.map { it.id }) } ||
            variants.any { v -> !unique(v.slots.map { it.id }) } || slots.any { s -> !unique(s.options.map { it.id }) }
        -> texts.emptyPart

        foods.any { it.name.isBlank() || it.points < 1 } || slots.any { it.need < 1 || it.name.isBlank() }
        -> texts.badFood

        plan.meals.any { !isTime(it.start) || !isTime(it.end) } ||
            rules.waterLiters !in 0.5..6.0 || rules.minHoursBetweenMeals !in 0..12 -> texts.badRules

        else -> null
    }
}

private fun lines(plan: Plan, texts: Texts): Map<String, String> = buildMap {
    plan.meals.forEach { meal ->
        val mealName = texts.plan(meal.name)
        put(meal.id, "$mealName: ${meal.start} - ${meal.end}")
        meal.variants.forEach { variant ->
            variant.slots.forEach { slot ->
                val key = "${meal.id}/${variant.id}/${slot.id}"
                put(key, mealName + texts.comma + texts.slotNeed(slot))
                slot.options.forEach {
                    val worth = if (it.points > 1) texts.worth(it.points) else ""
                    val waits = if (it.pending) texts.waitsTag else ""
                    val food = "${texts.plan(it.name)}: ${texts.plan(it.amount)}"
                    put("$key/${it.id}", mealName + texts.comma + food + worth + waits)
                }
            }
        }
    }
    val rules = plan.rules
    put("water", "${texts.waterRule}: ${texts.litersText(rules.waterLiters)}")
    put("gap", "${texts.gapRule}: ${texts.hours(rules.minHoursBetweenMeals)}")
    put("ready", texts.count(texts.readyRule, rules.readyMealsPerWeek))
    put("market", texts.count(texts.marketRule, rules.supermarketPerDay))
    put("sugar", texts.count(texts.sugarRule, rules.sugarSpoonsPerDay))
}

/** Every difference in words, so the user approves the change before it is used. */
fun planChanges(old: Plan, new: Plan, texts: Texts): List<String> {
    val before = lines(old, texts)
    val after = lines(new, texts)
    return (before.keys + after.keys).mapNotNull { key ->
        val a = before[key]
        val b = after[key]
        when {
            a == b -> null
            a == null -> "➕ $b"
            b == null -> "➖ $a"
            else -> "✏️ " + texts.change(a, b)
        }
    }
}
