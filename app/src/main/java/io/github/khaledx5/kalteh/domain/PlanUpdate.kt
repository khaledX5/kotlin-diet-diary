package io.github.khaledx5.kalteh.domain

import java.time.LocalTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val MAX_POINTS = 50
private const val MAX_RULE = 50
private const val MAX_MEALS = 12
private const val MAX_FOODS = 600
private const val MAX_NOTES = 50
private const val MAX_WORDS = 400

internal val planJson = Json {
    ignoreUnknownKeys = true
    // A picture the app does not know is drawn by the name instead.
    coerceInputValues = true
    encodeDefaults = true
    explicitNulls = false
    prettyPrint = true
}

/** Leaves out what has its usual value, for links and for days that are sent. */
internal val shortJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

private val answerRules = """
- start وend معاد الوجبة من وإلى بنظام 24 ساعة، زي 14:30.
- need هو المطلوب من الجزء ده، وpoints هي قيمة الصنف منه.
- art أقرب رسمة للصنف من دول بس: ${FoodArt.entries.joinToString()}. لو مفيش حاجة قريبة، ماتكتبهاش.
- notes النصايح المكتوبة في الورقة ومالهاش مكان تاني، كل نصيحة لوحدها.
- أي كلمة أو رقم مش واضح في الصورة خلّي الصنف بتاعه pending = true.
""".trim()

/** Shared with the photo of the new sheet, to an app that can read pictures and answer in JSON. */
fun updatePrompt(plan: Plan): String = """
الصورة دي ورقة نظام غذائي جديدة. تحت النظام الحالي بصيغة JSON.
حدّثه حسب الصورة، ورجّع JSON كامل بنفس الشكل بالظبط، من غير أي كلام تاني.
- سيب كل id زي ما هو، ولو فيه صنف جديد اعمله id جديد بالإنجليزي.
- امسح الصنف اللي مش موجود في الورقة، وماتضيفش حاجة من عندك.
$answerRules

""".trimStart() + planJson.encodeToString(Plan.serializer(), plan.imported())

private val examplePlan = Plan(
    listOf(
        Meal(
            "breakfast",
            "الفطار",
            "09:00",
            "10:00",
            listOf(
                Variant(
                    "main",
                    "الفطار",
                    listOf(
                        Slot("bread", "العيش", 1, listOf(Food("baladi", "عيش بلدي", "نص رغيف", art = FoodArt.BREAD))),
                        Slot(
                            "protein",
                            "البروتين",
                            1,
                            listOf(
                                Food("eggs", "بيض مسلوق", "2", art = FoodArt.EGG),
                                Food("cottage", "جبنة قريش", "4 م.ك", art = FoodArt.CHEESE),
                            ),
                        ),
                    ),
                ),
            ),
        ),
        Meal(
            "lunch",
            "الغدا",
            "15:00",
            "16:00",
            listOf(
                Variant(
                    "saturday",
                    "السبت",
                    listOf(Slot("protein", "البروتين", 1, listOf(Food("fish", "سمك مشوي", "1", art = FoodArt.FISH)))),
                ),
                Variant(
                    "sunday",
                    "الأحد",
                    listOf(
                        Slot("protein", "البروتين", 1, listOf(Food("meat", "لحمة", "120 جم", art = FoodArt.CHICKEN))),
                    ),
                ),
            ),
        ),
    ),
    notes = listOf("امشي نص ساعة كل يوم"),
)

/** For a sheet of any doctor in any shape: it shows the wanted form by an example, not by the user's own plan. */
fun newPlanPrompt(): String = """
الصورة دي خطة أكل. ممكن تكون ورقة مطبوعة أو جدول أو مكتوبة بخط الإيد.
اقراها كلها، وخد منها المفيد للمتابعة، ورجّعه JSON بنفس شكل المثال اللي تحت، من غير أي كلام تاني.
المثال للشكل بس: ماتاخدش منه أي أكل أو رقم أو نصيحة، وماتضيفش حاجة من عندك.
- meals الوجبات. كل وجبة فيها variants، وكل variant أجزاء اسمها slots، وكل slot فيه الأصناف اللي ينفع نختار منها.
- الأصناف اللي بينها "أو" بدايل في نفس الـ slot. الأصناف اللي بتتاكل مع بعض، كل واحد في slot لوحده.
- لو فيه مجموعتين كل واحدة بعنوانها، ومش مكتوب بينهم "أو"، كل مجموعة slot لوحدها، وماتدمجهمش في اختيار واحد.
- لو الكمية مكتوبة على عنوان مجموعة، اكتبها مع كل صنف فيها. لو علاقتها بالأرقام مش واضحة، خلّيهم pending = true.
- لو الوجبة ليها كذا اختيار كامل، أو بتختلف من يوم ليوم، كل اختيار أو يوم variant باسمه. غير كده variant واحد.
- كل id بالإنجليزي ومايتكررش في نفس المكان. الأسماء والكميات بلغة الورقة.
- لو المعاد مش مكتوب، اكتب معاد معتاد للوجبة. لو قاعدة في rules مش مكتوبة، سيب رقمها زي المثال.
- لو الصورة مش خطة أكل، رجّع: {"meals": []}
$answerRules

""".trimStart() + planJson.encodeToString(Plan.serializer(), examplePlan)

internal fun <T> decoded(serializer: DeserializationStrategy<T>, text: String): T? = try {
    planJson.decodeFromString(serializer, text)
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

internal fun <T> failure(message: String) = Result.failure<T>(IllegalArgumentException(message))

/** Reads the pasted answer. The failure message is shown to the user as it is. */
fun parsePlan(answer: String, texts: Texts): Result<Plan> {
    val from = answer.indexOf('{')
    val to = answer.lastIndexOf('}')
    if (from < 0 || to < from) return failure(texts.noPlanInAnswer)
    val plan = decoded(Plan.serializer(), answer.substring(from, to + 1)) ?: return failure(texts.brokenAnswer)
    return checkedPlan(plan, texts).map { it.imported() }
}

/** A plan that starts from a photo and not from the plan before it. */
fun parseNewPlan(answer: String, texts: Texts) = parsePlan(answer, texts).map { it.inOrder().withFittingGap() }

internal fun checkedPlan(plan: Plan, texts: Texts): Result<Plan> {
    val clean = plan.copy(
        meals = plan.meals.map { it.copy(start = fullTime(it.start), end = fullTime(it.end)) },
        notes = plan.notes.filter(String::isNotBlank),
    )
    return problem(clean, texts)?.let { failure(it) } ?: Result.success(clean)
}

/** "9:00" is what people write, but not what is parsed. */
private fun fullTime(time: String) = time.trim().let { if (it.indexOf(':') == 1) "0$it" else it }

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
    val names = plan.notes + plan.meals.map { it.name } + variants.map { it.name } + slots.map { it.name } +
        foods.flatMap { listOf(it.name, it.amount) }
    val counts = with(rules) { listOf(readyMealsPerWeek, supermarketPerDay, sugarSpoonsPerDay) }
    return when {
        plan.meals.isEmpty() -> texts.noPlanInAnswer

        plan.meals.size > MAX_MEALS || variants.size + slots.size + foods.size > MAX_FOODS ||
            plan.notes.size > MAX_NOTES || names.any { it.length > MAX_WORDS } -> texts.planTooBig

        plan.meals.any { it.name.isBlank() || isOwnMeal(it.id) } || !unique(plan.meals.map { it.id }) ||
            plan.meals.any { m -> !unique(m.variants.map { it.id }) } ||
            variants.any { v -> !unique(v.slots.map { it.id }) } || slots.any { s -> !unique(s.options.map { it.id }) }
        -> texts.emptyPart

        foods.any { it.name.isBlank() || it.points !in 1..MAX_POINTS } ||
            slots.any { it.need !in 1..MAX_POINTS || it.name.isBlank() }
        -> texts.badFood

        plan.meals.any { !isTime(it.start) || !isTime(it.end) } ||
            rules.waterLiters !in 0.5..6.0 || rules.minHoursBetweenMeals !in 0..12 ||
            counts.any { it !in 0..MAX_RULE } -> texts.badRules

        else -> null
    }
}

fun ruleLines(rules: Rules, texts: Texts): Map<String, String> = mapOf(
    "water" to "${texts.waterRule}: ${texts.litersText(rules.waterLiters)}",
    "gap" to "${texts.gapRule}: ${texts.hours(rules.minHoursBetweenMeals)}",
    "ready" to texts.count(texts.readyRule, rules.readyMealsPerWeek),
    "market" to texts.count(texts.marketRule, rules.supermarketPerDay),
    "sugar" to texts.count(texts.sugarRule, rules.sugarSpoonsPerDay),
)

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
    putAll(ruleLines(plan.rules, texts))
    plan.notes.forEach { put("note/$it", texts.note(it)) }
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
