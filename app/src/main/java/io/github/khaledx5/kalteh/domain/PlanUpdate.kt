package io.github.khaledx5.kalteh.domain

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
- need هو المطلوب من الجزء ده، وpoints هي قيمة الصنف منه.
- أي كلمة أو رقم مش واضح في الصورة خلّي الصنف بتاعه pending = true.

""".trimIndent() + planJson.encodeToString(Plan.serializer(), plan)

/** Reads the pasted answer. The failure message is shown to the user as it is. */
fun parsePlan(answer: String): Result<Plan> {
    val from = answer.indexOf('{')
    val to = answer.lastIndexOf('}')
    if (from < 0 || to < from) return failure("الرد المنسوخ مفيهوش نظام. انسخ الرد كله وجرّب تاني.")
    val plan = try {
        planJson.decodeFromString(Plan.serializer(), answer.substring(from, to + 1))
    } catch (_: SerializationException) {
        return failure("الرد ناقص أو شكله اتغيّر. انسخه كله من أوله لآخره.")
    } catch (_: IllegalArgumentException) {
        return failure("الرد ناقص أو شكله اتغيّر. انسخه كله من أوله لآخره.")
    }
    return problem(plan)?.let(::failure) ?: Result.success(plan)
}

private fun failure(message: String) = Result.failure<Plan>(IllegalArgumentException(message))

private fun unique(ids: List<String>) = ids.isNotEmpty() && ids.none(String::isBlank) && ids.toSet().size == ids.size

private fun problem(plan: Plan): String? {
    val variants = plan.meals.flatMap { it.variants }
    val slots = variants.flatMap { it.slots }
    val foods = slots.flatMap { it.options }
    val rules = plan.rules
    return when {
        !unique(plan.meals.map { it.id }) || plan.meals.any { m -> !unique(m.variants.map { it.id }) } ||
            variants.any { v -> !unique(v.slots.map { it.id }) } || slots.any { s -> !unique(s.options.map { it.id }) }
        -> "فيه وجبة أو جزء فاضي أو متكرر في الرد."

        foods.any { it.name.isBlank() || it.points < 1 } || slots.any { it.need < 1 || it.name.isBlank() }
        -> "فيه صنف من غير اسم أو كمية غلط في الرد."

        rules.waterLiters !in 0.5..6.0 || rules.minHoursBetweenMeals !in 0..12 -> "قواعد المياه أو المواعيد مش منطقية."

        else -> null
    }
}

private fun lines(plan: Plan): Map<String, String> = buildMap {
    plan.meals.forEach { meal ->
        put(meal.id, "معاد ${meal.name}: ${meal.time}")
        meal.variants.forEach { variant ->
            variant.slots.forEach { slot ->
                val key = "${meal.id}/${variant.id}/${slot.id}"
                put(key, "${meal.name}، ${slot.name}: المطلوب ${slot.need}")
                slot.options.forEach {
                    val more =
                        (if (it.points > 1) " بقيمة ${it.points}" else "") + if (it.pending) " (مستني تأكيد)" else ""
                    put("$key/${it.id}", "${meal.name}، ${it.name}: ${it.amount}$more")
                }
            }
        }
    }
    val r = plan.rules
    put("water", "المياه: ${r.waterLiters} لتر")
    put("gap", "بين الوجبات: ${r.minHoursBetweenMeals} ساعات")
    put("ready", "الجاهز والمقلي: ${r.readyMealsPerWeek} في الأسبوع")
    put("market", "السوبر ماركت: ${r.supermarketPerDay} في اليوم")
    put("sugar", "السكر والعسل: ${r.sugarSpoonsPerDay} م.ص في اليوم")
}

/** Every difference in words, so the user approves the change before it is used. */
fun planChanges(old: Plan, new: Plan): List<String> {
    val before = lines(old)
    val after = lines(new)
    return (before.keys + after.keys).mapNotNull { key ->
        val a = before[key]
        val b = after[key]
        when {
            a == b -> null
            a == null -> "➕ $b"
            b == null -> "➖ $a"
            else -> "✏️ $a ← $b"
        }
    }
}
