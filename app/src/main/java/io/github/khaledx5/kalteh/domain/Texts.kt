package io.github.khaledx5.kalteh.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

private val arabicDays = mapOf(
    DayOfWeek.SATURDAY to "السبت",
    DayOfWeek.SUNDAY to "الأحد",
    DayOfWeek.MONDAY to "الاتنين",
    DayOfWeek.TUESDAY to "التلات",
    DayOfWeek.WEDNESDAY to "الأربع",
    DayOfWeek.THURSDAY to "الخميس",
    DayOfWeek.FRIDAY to "الجمعة",
)

private const val MINUTES_IN_HOUR = 60

/** Every sentence of the app in both languages, side by side, so none can be left without its pair. */
class Texts(val language: Language) {
    private val isArabic = language == Language.ARABIC
    val locale: Locale = if (isArabic) Locale.forLanguageTag("ar-EG-u-nu-latn") else Locale.ENGLISH
    private val dayFormat = DateTimeFormatter.ofPattern("EEEE d/M", locale)
    private val dayNameFormat = DateTimeFormatter.ofPattern("EEEE", locale)
    private val dayAndMonthFormat = DateTimeFormatter.ofPattern("d MMMM", locale)
    private val clockFormat = DateTimeFormatter.ofPattern("h:mm a", locale)
    private val shortClockFormat = DateTimeFormatter.ofPattern("h:mm", locale)

    internal fun t(arabic: String, english: String) = if (isArabic) arabic else english

    // Shared
    val comma = t("، ", ", ")
    val appName = t("كلت إيه؟", "What did you eat?")
    val loading = t("طبقك بيتجهّز", "Getting your plate ready")
    val cancel = t("إلغاء", "Cancel")
    val confirm = t("تأكيد", "Confirm")
    val ok = t("تمام", "OK")
    val save = t("احفظ", "Save")
    val log = t("سجّل", "Log")
    val edit = t("عدّل", "Edit")
    val delete = t("امسح", "Delete")
    val back = t("رجوع", "Back")
    val open = t("افتح", "Open")
    val tabToday = t("اليوم", "Today")
    val tabReport = t("التقرير", "Report")
    val tabAnalysis = t("التحليل", "Analysis")
    val tabPlan = t("النظام", "Plan")
    val tabSettings = t("الإعدادات", "Settings")

    /** Words of the built-in plan have a translation; what the user typed stays as it is. */
    fun plan(word: String) = if (isArabic) word else englishPlanWords[word] ?: word

    fun day(date: LocalDate): String = date.format(dayFormat)

    fun dayName(date: LocalDate): String = date.format(dayNameFormat)

    fun dayAndMonth(date: LocalDate): String = date.format(dayAndMonthFormat)

    fun time(time: String): String = LocalDateTime.parse(time).format(clockFormat)

    fun clock(time: LocalTime): String = time.format(clockFormat)

    fun mealTime(meal: Meal): String {
        val start = LocalTime.parse(meal.start)
        val end = LocalTime.parse(meal.end)
        val sameHalf = (start.hour < 12) == (end.hour < 12)
        return when {
            start == end -> clock(start)
            sameHalf -> "${start.format(shortClockFormat)} - ${clock(end)}"
            else -> "${clock(start)} - ${clock(end)}"
        }
    }

    fun weekDay(day: DayOfWeek): String =
        if (isArabic) arabicDays.getValue(day) else day.getDisplayName(TextStyle.FULL, locale)

    fun food(food: EatenFood): String {
        val amount = if (food.eaten == null) plan(food.amount) else amount(measure(food.amount), food.eaten)
        val times = if (food.eaten == null && food.count > 1) " ×${food.count}" else ""
        return plan(food.name) + (if (amount.isBlank()) "" else " ($amount)") + times
    }

    /** [number] in the unit of a planned amount: "3 loaves", "half a loaf", "1.5 × small bowl". */
    fun amount(planned: Measure, number: Double): String {
        val unit = plan(planned.unit)
        val isWords = unit.firstOrNull()?.isDigit() != true
        return when {
            !planned.isNumbered && number == 1.0 -> unit
            isArabic && isWords && number in arabicParts -> "${arabicParts[number]} $unit".trim()
            planned.isNumbered -> "${number(number)} $unit".trim()
            else -> "${number(number)} × $unit"
        }
    }

    fun planned(food: Food) = t("المفروض: ", "Planned: ") + plan(food.amount)

    fun foods(log: MealLog) = log.foods.joinToString(comma, transform = ::food)

    fun note(note: SlotNote) = "${plan(note.slotName).ifBlank { t("تعليق", "Comment") }}: ${note.text}"

    fun missing(log: MealLog) = log.missing.joinToString(comma) { name ->
        plan(name) + log.left[name]?.let { t(" (فاضل $it)", " ($it left)") }.orEmpty()
    }

    fun over(log: MealLog) = log.over.joinToString(comma, transform = ::plan)

    fun extra(kind: ExtraKind) = when (kind) {
        ExtraKind.SUPERMARKET -> t("سوبر ماركت", "Snack from a shop")
        ExtraKind.SUGAR -> t("معلقة سكر أو عسل", "Spoon of sugar or honey")
        ExtraKind.OTHER -> t("حاجة بره النظام", "Off the plan")
    }

    // Today
    val today = t("النهارده", "Today")
    val dayBefore = t("اللي قبله", "Previous")
    val dayAfter = t("اللي بعده", "Next")
    val mealComplete = t("الوجبة كاملة", "Meal complete")
    val glassOfWater = t("كوباية (ربع لتر)", "Glass (0.25 L)")
    val otherThings = t("حاجات تانية", "Other things")
    val whatWasIt = t("أكلت أو شربت إيه؟", "What did you eat or drink?")
    val weightAndNotes = t("الوزن والملاحظات", "Weight and notes")
    val weightLabel = t("الوزن بالكيلو", "Weight in kg")
    val noteLabel = t("ملاحظة للمدرّب", "Note for the coach")
    val logged = t("اتسجّل", "Logged")
    val plateComplete = t("كامل", "complete")
    val plateIncomplete = t("ناقص أو زيادة", "something is missing or over")

    fun plateEmpty(meal: Meal) = t("لسه ما اتسجلش، معاده ${mealTime(meal)}", "not logged yet, due ${mealTime(meal)}")

    fun next(meal: Meal) = t("الجاي: ${meal.name}", "Next: ${plan(meal.name)}")

    fun due(meal: Meal) = t("معاده ${mealTime(meal)}", "Due ${mealTime(meal)}")

    fun eatenAt(log: MealLog) = t("أكلتها ${time(log.time)}", "Eaten at ${time(log.time)}")

    fun missingLine(log: MealLog) = t("ناقص: ", "Missing: ") + missing(log)

    fun overLine(log: MealLog) = t("زيادة في: ", "Too much of: ") + over(log)

    fun offPlanLine(what: String) = t("بره النظام: $what", "Off the plan: $what")

    fun water(cups: Int, goal: Double) =
        t("المياه: ${liters(cups)} من ${number(goal)} لتر", "Water: ${liters(cups)} of ${number(goal)} L")

    // Rules
    fun gapTooShort(before: MealLog, after: MealLog, hours: Int) = t(
        "بين ${before.mealName} و${after.mealName} أقل من ${hours(hours)}",
        "Less than ${hours(hours)} between ${plan(before.mealName)} and ${plan(after.mealName)}",
    )

    val checkupTomorrow = t(
        "بكرة المتابعة: النهارده من غير سوبر ماركت",
        "Follow-up tomorrow: no shop snacks today",
    )

    fun marketLimit(limit: Int) = t("السوبر ماركت $limit بس في اليوم", "Only $limit shop snack a day")

    fun sugarLimit(limit: Int) = t("السكر والعسل $limit م.ص بس في اليوم", "Only $limit tsp of sugar or honey a day")

    fun readyLimit(count: Int, limit: Int) =
        t("الجاهز والمقلي وصل $count من $limit الأسبوع ده", "Fast or fried food: $count of $limit this week")

    fun hours(count: Int) = if (isArabic) {
        arabicHours(count)
    } else if (count == 1) {
        "1 hour"
    } else {
        "$count hours"
    }

    private fun arabicHours(count: Int) = when (count) {
        1 -> "ساعة"
        2 -> "ساعتين"
        in 3..10 -> "$count ساعات"
        else -> "$count ساعة"
    }

    // Logging a meal
    val suggest = t("اقترح عليّا", "Suggest a meal")
    val suggestAgain = t("اقتراح تاني", "Another suggestion")
    val details = t("تفاصيل", "Details")

    /** The language the speech app listens for. */
    val speechLanguage = t("ar-EG", "en-US")
    val sayMeal = t("قول أكلت إيه", "Say what you ate")
    val sayMore = t("قول حاجة كمان", "Say something more")
    val speechExample = t("زي: فول وطعمية وبيضتين", "Such as: two eggs, bread and cheese")
    val checkHeard = t("راجع الأصناف والكميات، وبعدها احفظ.", "Check the foods and amounts, then save.")
    val heardNoFood = t("ملقتش أكل في الكلام ده. جرّب تاني.", "No food was found in that. Try again.")
    val noSpeechApp = t(
        "مفيش تطبيق على الموبايل بيحوّل الصوت لكلام. نزّل تطبيق Google وجرّب تاني.",
        "This phone has no app that turns speech into text. Install the Google app and try again.",
    )

    fun heard(said: String) = t("سمعت: \"$said\"", "Heard: \"$said\"")

    val heardOffPlan = t(
        "دول مش في خطة الوجبة دي. دوس على الصنف عشان تضيفه للخطة، أو تكتبه في تفاصيل اللي أكلته بره النظام:",
        "These are not in the plan of this meal. Tap one to add it to the plan, or to write it as eaten off the plan:",
    )
    val offPlanLeft = t(
        "اللي مش هتختار له حاجة هيتكتب في بره النظام لما تحفظ.",
        "What you leave is written as off the plan when you save.",
    )

    fun notInPlan(food: String) = t("\"$food\" مش في خطتك", "\"$food\" is not in your plan")
    val toPlan = t("ضيفه للخطة", "Add to the plan")
    val toDetails = t("بره النظام", "Off the plan")
    val toPlanHint = t(
        "لو حابب، ضيفه وهيتحفظ في خطة الوجبة دي، وهتلاقيه كل مرة.",
        "If you like, add it: it stays in the plan of this meal, and is there every time.",
    )
    val toDetailsHint = t(
        "هيتكتب في التفاصيل تحت للمرة دي بس، والخطة مش هتتغيّر.",
        "It is written in the details below, only this time. The plan does not change.",
    )
    val whichSlot = t("تحت أي جزء؟", "Under which part?")
    val addToPlan = t("ضيف واحفظ", "Add and save")
    val writeIt = t("اكتبه في التفاصيل", "Write it in the details")
    val didNotEat = t("ما أكلتوش، شيله", "I did not eat it, remove it")

    fun addedToPlan(food: String) = t("\"$food\" اتضاف لخطتك", "\"$food\" is in your plan now")

    fun wroteInDetails(food: String) = t("\"$food\" اتكتب في التفاصيل", "\"$food\" is written in the details")
    val slotNote = t("اكتب تعليق (لو حابب)", "Add a comment (optional)")
    val usualNotes = t("كتبتها قبل كده:", "You wrote before:")
    val ateOffPlan = t("أكلت حاجة بره النظام؟", "Did you eat anything off the plan?")
    val readyFood = t("أكل جاهز أو مقلي", "Fast or fried food")
    val deleteMeal = t("امسح تسجيل الوجبة", "Delete this meal log")
    val deleteMealHint = t(
        "كل اللي سجلته في الوجبة دي هيتمسح، ومش هينفع يرجع.",
        "All that you logged in this meal goes, and it cannot come back.",
    )

    fun deleteMealTitle(log: MealLog) =
        t("تمسح تسجيل \"${plan(log.mealName)}\"؟", "Delete the log of \"${plan(log.mealName)}\"?")

    fun saveMealTitle(log: MealLog) = t("هتحفظ ${plan(log.mealName)}؟", "Save ${plan(log.mealName)}?")
    val saveMeal = t("احفظ الوجبة", "Save meal")
    val whenEaten = t("أكلت الساعة كام؟", "When did you eat?")
    val tooMuch = t("زيادة عن المطلوب", "More than needed")
    val done = t("تمام", "Done")
    val lessThanPlanned = t("أقل من المطلوب", "Less than planned")
    val pickOne = t("اختار واحد", "Pick one")
    val waitsForDoctor = t(" • مستني المدرّب", " • waits for the coach")

    fun pickOneOrFill(left: Int) = t("اختار واحد، أو كمّل $left", "Pick one, or fill $left")

    fun leftOf(left: Int, need: Int) = t("فاضل $left من $need", "$left of $need left")

    // Meals beside the plan
    val snack = t("سناكس", "Snack")
    val mealIdeas = listOf(t("سحور", "Late meal"), t("قبل التمرين", "Before training"))
    val ownMeals = t("السناكس ووجبات تانية", "Snacks and other meals")
    val addMeal = t("ضيف وجبة", "Add a meal")
    val mealName = t("اسم الوجبة", "Meal name")
    val foodExample = t("صنف، زي تفاحة", "A food, such as an apple")

    // Sleep, weight and body tests
    val sleep = t("النوم", "Sleep")
    val sleepCount = t("نمت كام مرة", "Times you slept")
    val sleptAt = t("نمت الساعة", "Fell asleep at")
    val wokeAt = t("صحيت الساعة", "Woke up at")
    val saveWeight = t("حفظ الوزن", "Save the weight")
    val changeWeight = t("تغيير الوزن", "Change the weight")
    val removeWeight = t("إزالة الوزن", "Remove the weight")
    val weightDue = t("معاد الوزن", "Time to weigh yourself")
    val bellyTitle = t("محيط البطن", "Around the belly")
    val bellyHint = t(
        "لف المازورة مكان الخط الأحمر في الصورة، من غير ما تشد.",
        "Put the tape where the red line is in the picture, without pulling it tight.",
    )
    val measureBelly = t("قيس محيط البطن", "Measure around the belly")
    val saveBelly = t("احفظ المقاسات", "Save the measures")
    val changeBelly = t("عدّل المقاسات", "Edit the measures")
    val removeBelly = t("امسح المقاسات", "Remove the measures")
    val centimeters = t("سم", "cm")

    fun bellyLine(line: BellyLine) = when (line) {
        BellyLine.ABOVE -> t("محيط أعلى السرة", "Above the navel")
        BellyLine.NAVEL -> t("محيط السرة", "At the navel")
        BellyLine.BELOW -> t("محيط أسفل السرة", "Below the navel")
    }

    fun belly(line: BellyLine, cm: Double) = "${bellyLine(line)}: ${number(cm)} $centimeters"

    fun bellyLines(values: Map<BellyLine, Double>) =
        BellyLine.entries.mapNotNull { line -> values[line]?.let { belly(line, it) } }

    /** The last measure, and how far [now] is from it once there is one. */
    fun bellyBefore(last: Double, now: Double?): String {
        val before = t("آخر مرة: ${number(last)} سم", "Last time: ${number(last)} cm")
        return listOfNotNull(before, now?.let { bellyMoved(it - last) }).joinToString(comma)
    }

    private fun bellyMoved(change: Double): String? {
        val by = number(abs(change))
        return when {
            by == "0" -> null
            change < 0 -> t("نزل $by سم", "$by cm less")
            else -> t("زاد $by سم", "$by cm more")
        }
    }

    /** The last measure of some days, and how far it is from [first]. */
    fun bellyOverDays(line: BellyLine, first: Double, last: Double) =
        listOfNotNull(belly(line, last), bellyMoved(last - first)).joinToString(comma)
    val weighEveryTitle = t("بتوزن نفسك كل قد إيه؟", "How often do you weigh yourself?")
    val bodyTest = t("قياسات الجسم", "Body measurements")
    val addBodyTest = t("قياسات الجسم (من صورة أو بإيدك)", "Body measurements (photo or typed)")
    val editBodyTest = t("عدّل قياسات الجسم", "Edit the measurements")
    val deleteBodyTest = t("امسح القياسات دي", "Delete these measurements")
    val clearNumbers = t("فضّي الأرقام", "Clear the numbers")
    val fromPhoto = t("من صورة", "From a photo")
    val stepBodyPhoto = t("1. اختار صورة ورقة الجهاز أو الميزان.", "1. Pick a photo of the test paper or the scale.")
    val pasteNumbers = t("الصق الأرقام", "Paste the numbers")
    val numbers = t("الأرقام", "Numbers")
    val testDate = t("يوم القياس", "Day measured")
    val checkNumbers = t("راجع الأرقام على الورقة، وبعدها احفظ.", "Check the numbers against the paper, then save.")
    val noNumbersInAnswer = t(
        "الرد المنسوخ مفيهوش أرقام. انسخ الرد كله وجرّب تاني.",
        "There are no numbers in the copied answer. Copy all of it and try again.",
    )

    fun slept(minutes: Int) = t("النوم: ${duration(minutes)}", "Sleep: ${duration(minutes)}")

    /** The whole of it, then when each stretch began and ended. */
    fun sleepLine(sleeps: List<Sleep>): String {
        val stretches = sleeps.joinToString(comma) {
            val (from, to) = listOf(it.from, it.to).map { time -> clock(LocalTime.parse(time)) }
            t("من $from لحد $to", "$from to $to")
        }
        return slept(sleeps.sumOf { it.minutes }) + " ($stretches)"
    }

    fun weighEvery(every: WeighEvery) = when (every) {
        WeighEvery.DAY -> t("كل يوم", "Every day")
        WeighEvery.WEEK -> t("كل أسبوع", "Every week")
    }

    /** Says the change too, once there is a new weight to compare. */
    fun weightBefore(before: Double, now: Double?): String {
        val change = now?.minus(before) ?: 0.0
        val line = t("اللي قبله: ${number(before)} كجم", "The one before: ${number(before)} kg")
        return when {
            change < 0 -> line + t(" (نزلت ${number(-change)})", " (down ${number(-change)})")
            change > 0 -> line + t(" (زدت ${number(change)})", " (up ${number(change)})")
            else -> line
        }
    }

    fun body(value: BodyValue) = when (value) {
        BodyValue.BMI -> t("مؤشر كتلة الجسم", "Body mass index")
        BodyValue.FAT_PERCENT -> t("دهون الجسم %", "Body fat %")
        BodyValue.BELLY_FAT -> t("دهون البطن", "Belly fat level")
        BodyValue.WATER_PERCENT -> t("المياه في الجسم %", "Body water %")
        BodyValue.MUSCLE_KG -> t("وزن العضلات (كجم)", "Muscle (kg)")
        BodyValue.BONE_KG -> t("وزن العظام (كجم)", "Bone (kg)")
        BodyValue.DAILY_CALORIES -> t("حرق الجسم في اليوم (سعر)", "Energy the body burns a day (kcal)")
    }

    fun bodyLine(values: Map<BodyValue, Double>) =
        BodyValue.entries.filter { it in values }.joinToString("\n") { "${body(it)}: ${number(values.getValue(it))}" }

    // Analysis
    private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    private val shortDayFormat = DateTimeFormatter.ofPattern("d/M", locale)
    val month = t("الشهر", "Month")
    val weightTitle = t("الوزن", "Weight")
    val eatenTitle = t("السعرات اللي أكلتها في اليوم", "Calories eaten a day")
    val burnedTitle = t("السعرات اللي جسمك بيحرقها في اليوم", "Calories your body burns a day")
    val foodCalories = t("سعرات الأصناف", "Calories of each food")
    val needTwoWeights = t("سجّل وزنك مرتين على الأقل عشان يبان الفرق.", "Log your weight twice to see the change.")
    val noFullDays = t(
        "المتوسط بيظهر لما تسجّل كل وجبات يوم واحد على الأقل.",
        "The average appears once every meal of a day is logged.",
    )
    val tapADay = t("دوس على أي يوم عشان تشوف سعراته.", "Tap a day to see its calories.")
    val fadedDays = t(
        "الأعمدة الباهتة أيام فيها وجبات مش متسجلة، فمش داخلة في المتوسط.",
        "Faded bars are days with unlogged meals, left out of the average.",
    )
    val needBodyTest = t(
        "محتاج رقم حرق الجسم من ورقة القياس، أو نسبة الدهون مع وزنك.",
        "This needs the energy number from your scale or measurements, or your body fat with your weight.",
    )
    val activityTitle = t("حركتك في اليوم", "How active are you?")
    val onlyEstimates = t(
        "كل السعرات هنا تقديرية. كلام المدرّب هو الأساس.",
        "All calories here are estimates. Your coach's word comes first.",
    )
    val askCalories = t(
        "الأصناف دي مش معروف سعراتها. اكتب سعرات الواحدة لو عارفها.",
        "The calories of these are unknown. Enter them for one, if you know.",
    )
    val editFoods = t("عدّل سعرات الأصناف", "Edit the calories of foods")
    val hideFoods = t("اخفي الأصناف", "Hide the foods")
    val portionsHint = t(
        "محسوبة على كميات تقريبية، والفراخ والبط من غير جلد.",
        "Based on usual portions; chicken and duck without the skin.",
    )
    val backToEstimates = t("رجّع الأرقام الأصلية", "Back to the original numbers")

    fun monthOf(date: LocalDate): String = date.format(monthFormat)

    fun daysRange(first: LocalDate, last: LocalDate) =
        "${first.format(shortDayFormat)} - ${last.format(shortDayFormat)}"

    fun calories(count: Int) = t("$count سعر", "$count kcal")

    fun aboutCalories(count: Int) = t("حوالي ${calories(count)}", "About ${calories(count)}")

    fun averageOf(days: Int, all: Int) = t(
        "متوسط الأيام اللي كل وجباتها متسجلة ($days من $all)",
        "Average of the days with every meal logged ($days of $all)",
    )

    fun averageInHours(hours: Hours) = t("المتوسط ${hoursLine(hours)}", "Average ${hoursLine(hours).lowercase()}")

    fun averageBefore(count: Int) = t("الفترة اللي قبلها: ${calories(count)}", "The period before: ${calories(count)}")

    fun tooLow(foods: Int) = t(
        "الرقم أقل من الحقيقي: فيه أصناف سعراتها مش معروفة ($foods). اكتبها تحت.",
        "The real number is higher: some foods have unknown calories ($foods). Enter them below.",
    )

    fun calorieDay(day: CalorieDay) = day(day.date) + ": " + if (day.logged) calories(day.calories) else notLogged

    fun dashedLine(burned: Int) = t(
        "الخط المتقطع: اللي جسمك بيحرقه (${calories(burned)})",
        "Dashed line: what your body burns (${calories(burned)})",
    )

    fun balance(difference: Int) = when {
        difference < 0 -> t(
            "بتاكل أقل من اللي بتحرقه بحوالي ${calories(-difference)} في اليوم.",
            "You eat about ${calories(-difference)} a day less than you burn.",
        )

        difference > 0 -> t(
            "بتاكل أكتر من اللي بتحرقه بحوالي ${calories(difference)} في اليوم.",
            "You eat about ${calories(difference)} a day more than you burn.",
        )

        else -> t("بتاكل قد اللي بتحرقه.", "You eat as much as you burn.")
    }

    fun activity(activity: Activity) = when (activity) {
        Activity.SITTING -> t("قاعد معظم الوقت", "Mostly sitting")
        Activity.LIGHT -> t("حركة خفيفة", "Light exercise")
        Activity.MEDIUM -> t("رياضة 3 - 5 أيام", "Exercise 3 - 5 days")
        Activity.HARD -> t("رياضة 6 - 7 أيام", "Exercise 6 - 7 days")
    }

    fun oneOf(food: Eaten) = plan(food.name) + if (food.amount.isBlank()) "" else " (${plan(food.amount)})"

    fun weightOn(point: WeightPoint) = t(
        "${number(point.kg)} كجم يوم ${day(point.date)}",
        "${number(point.kg)} kg on ${day(point.date)}",
    )

    fun weightMoved(change: Double) = when {
        change < 0 -> t("نزلت ${number(-change)} كجم", "Down ${number(-change)} kg")
        change > 0 -> t("زدت ${number(change)} كجم", "Up ${number(change)} kg")
        else -> t("وزنك ثابت", "No change")
    }

    fun weightFromTo(first: WeightPoint, last: WeightPoint) =
        t("من ${weightOn(first)}\nلـ ${weightOn(last)}", "From ${weightOn(first)}\nto ${weightOn(last)}")

    // Reminders
    val reminders = t("المنبهات", "Reminders")
    val everyDay = t("كل يوم", "Every day")
    val reminderTimes = t("المواعيد", "Times")
    val betweenMeals = t("منبه بين الوجبات", "Remind me between meals")
    val everyMeal = t("كل وجبة", "Every meal")
    val everyMealHint = t(
        "بيتحسب من آخر وجبة سجّلتها، ومش بيرن بعد آخر وجبة في اليوم.",
        "Counts from the last meal you logged, and stays quiet after the last meal of the day.",
    )
    val addReminder = t("ضيف منبه", "Add a reminder")
    val newReminder = t("منبه جديد", "New reminder")
    val deleteReminder = t("امسح المنبه", "Delete this reminder")
    val reminderText = t("يفكّرك بإيه؟", "What is it for?")
    val reminderSound = t("غيّر صوت المنبه", "Change the sound")
    val atFixedTime = t("في معاد ثابت", "At a fixed time")
    val afterAMeal = t("بعد وجبة", "After a meal")
    val afterWhichMeal = t("بعد أنهي وجبة؟", "After which meal?")
    val afterHowLong = t("بعدها بـ", "How long after")
    val afterMealHint = t(
        "بيتحسب من وقت ما سجّلت إنك أكلت، ومش هيرن لو سجّلت الوجبة اللي بعدها.",
        "Counts from the time you logged for that meal. It stays quiet if the next meal is already logged.",
    )
    val ringsAt = t("يرن الساعة", "Rings at")
    val remindersBlocked = t("المنبهات مش هترن: الإشعارات مقفولة.", "Reminders cannot ring: notifications are off.")
    val allowReminders = t("شغّل المنبهات", "Turn reminders on")
    val mayRingLate = t("المنبه ممكن يتأخر كام دقيقة.", "Reminders may ring some minutes late.")
    val ringOnTime = t("خلّيه يرن في معاده بالظبط", "Let them ring on time")

    fun sinceMeal(minutes: Int, meal: String) =
        t("عدّى ${duration(minutes)} على $meal", "${duration(minutes)} since ${plan(meal)}")

    fun duration(minutes: Int): String {
        val hours = (minutes / MINUTES_IN_HOUR).takeIf { it > 0 }?.let(::hours)
        val rest = (minutes % MINUTES_IN_HOUR).takeIf { it > 0 || hours == null }?.let { t("$it دقيقة", "$it min") }
        return listOfNotNull(hours, rest).joinToString(t(" و", " "))
    }

    val reminderWithoutMeal = t(
        "وجبته مش في الخطة، فمش هيرن. افتحه واختار وجبة.",
        "Its meal is not in the plan, so it will not ring. Open it and pick a meal.",
    )

    fun reminderTime(reminder: Reminder, plan: Plan): String {
        if (reminder.afterMeal == EVERY_MEAL) {
            return t("بعد كل وجبة بـ${duration(reminder.minutes)}", "${duration(reminder.minutes)} after every meal")
        }
        val meal = plan.meals.find { it.id == reminder.afterMeal }?.name
        if (meal == null && reminder.afterMeal != null) return reminderWithoutMeal
        if (meal !=
            null
        ) {
            return t(
                "بعد $meal بـ${duration(reminder.minutes)}",
                "${duration(reminder.minutes)} after ${plan(meal)}",
            )
        }
        val days = reminder.days.sorted().joinToString(comma, transform = ::weekDay).ifEmpty { everyDay }
        return clock(LocalTime.parse(reminder.time)) + comma + days
    }

    // Report
    val thisDay = t("اليوم ده", "This day")
    val week = t("الأسبوع", "Week")
    val weekBefore = t("الأسبوع اللي قبله", "Week before")
    val chosenDays = t("أيام أختارها", "Chosen days")
    val wholeDay = t("اليوم كله", "Whole day")
    val someHours = t("ساعات معينة", "Some hours")
    val shareReport = t("ابعت التقرير للمدرّب", "Send the report to the coach")
    val asPicture = t("صورة", "Picture")
    val asPdf = "PDF"
    val copyText = t("انسخ الكلام", "Copy text")
    val copied = t("اتنسخ ✓", "Copied ✓")
    val reportFailed = t("التقرير ما اتعملش. جرّب تاني.", "The report could not be made. Try again.")
    val dayTitle = t("تقرير اليوم", "Day report")
    val nothingLogged = t("مفيش حاجة متسجلة في الأيام دي", "Nothing was logged on these days")
    val notLogged = t("مش متسجل", "not logged")
    val readyTag = t("جاهز أو مقلي", "Fast or fried food")

    fun waterTotal(cups: Int) = t("المياه: ${liters(cups)} لتر", "Water: ${liters(cups)} L")

    fun weight(kg: Double) = t("الوزن: $kg كجم", "Weight: $kg kg")

    fun lastWeight(kg: Double) = t("آخر وزن مسجل: $kg كجم", "Last logged weight: $kg kg")

    fun note(text: String) = t("ملاحظة: $text", "Note: $text")

    fun rangeTitle(first: LocalDate, last: LocalDate): String {
        val days = listOf(first, last).distinct().joinToString(" - ", transform = ::day)
        return t("تقرير $days", "Report: $days")
    }

    fun hoursLine(hours: Hours) =
        t("من ${clock(hours.from)} لحد ${clock(hours.to)}", "From ${clock(hours.from)} to ${clock(hours.to)}")

    fun completeMeals(count: Int, all: Int) = t("وجبات كاملة: $count من $all", "Complete meals: $count of $all")

    fun loggedMeals(count: Int) = t("وجبات متسجلة: $count", "Logged meals: $count")

    fun count(name: String, count: Int) = "$name: $count"

    // Plan
    val doctorsPlan = t("خطتك", "Your plan")
    val addPlan = t("ضيف خطتك", "Add your plan")
    val changePlan = t("غيّر الخطة", "Change the plan")
    val noPlanYet = t("لسه مفيش خطة أكل", "No food plan yet")
    val noPlanHint = t(
        "صوّر ورقة الخطة، أو افتح لينك أو ملف خطة اتبعتلك، أو اكتبها بنفسك.",
        "Take a photo of the plan's sheet, open a plan link or file you were sent, or write it yourself.",
    )
    val planWays = listOf(t("من صورة", "From a photo"), t("لينك أو ملف", "Link or file"), t("أكتبها", "Write it"))
    val photoOf = listOf(t("خطة جديدة", "A new plan"), t("تعديل على خطتي", "Changes to my plan"))
    val fileHint = t(
        "اختار ملف الخطة اللي وصلك من التطبيق ده. هتراجعها قبل ما تتحفظ.",
        "Pick a plan file that was sent from this app. You will check it before it is saved.",
    )
    val pickFile = t("اختار الملف", "Pick the file")
    val writeHint = t("ضيف وجبة، وجواها الأصناف والكميات.", "Add a meal, then its foods and amounts.")
    val sharePlan = t("ابعت الخطة كملف", "Send the plan as a file")
    val sharePlanHint = t(
        "اللي يوصله الملف يفتحه من التطبيق، من \"لينك أو ملف\". الملف فيه الخطة بس، من غير تسجيلاتك.",
        "Whoever gets it opens it in this app with \"Link or file\". It holds the plan only, none of your logs.",
    )
    val shareFailed = t("ملف الخطة ما اتعملش. جرّب تاني.", "The plan file could not be made. Try again.")
    val checkPlan = t("راجع الخطة", "Check the plan")
    val checkPlanHint = t(
        "دي خطتك على الطبق. راجع كل صنف وكمية على الأصل قبل ما تحفظ.",
        "This is your plan on the plate. Check every food and amount against the original before you save.",
    )
    val replacesPlan =
        t("هتحل محل الخطة اللي عندك، وتقدر ترجّعها بعدين.", "It replaces your plan. You can bring that back.")
    val keptByHand = t("اللي ضفته بإيدك هيفضل", "What you added yourself stays")
    val planNotes = t("نصايح الخطة", "Advice of the plan")
    val addPlanMeal = t("ضيف وجبة للخطة", "Add a meal to the plan")
    val newPlanMeal = t("وجبة جديدة", "New meal")
    val usualMeals = listOf(
        t("الفطار", "Breakfast"),
        t("سناك", "Snack"),
        t("الغدا", "Lunch"),
        t("العشا", "Dinner"),
    )
    val deletePlanMeal = t("امسح الوجبة من الخطة", "Delete this meal from the plan")
    val deletePlanMealHint = t("تسجيلات الأيام اللي فاتت هتفضل موجودة.", "What you logged before stays.")
    val slotName = t("اسم الجزء، زي البروتين", "Part name, such as protein")
    val slotNeeded = t("المطلوب منه", "How many are needed")
    val addSlot = t("ضيف جزء للوجبة", "Add a part to the meal")
    val slotHint = t(
        "كل جزء فيه البدايل اللي بتختار منها، زي: فراخ أو سمك.",
        "Each part holds the foods you choose between, such as chicken or fish.",
    )
    val deleteSlot = t("امسح الجزء", "Delete the part")
    val addFood = t("ضيف صنف", "Add a food")
    val foodWorth = t("بيتحسب بكام", "Counts as")
    val addVariant = t("اختيار تاني للوجبة", "Another choice for the meal")
    val variantName = t("اسم الاختيار", "Name of the choice")
    val deleteVariant = t("امسح الاختيار ده", "Delete this choice")
    val stepPhoto = t("1. اختار صورة الخطة.", "1. Pick a photo of the plan.")
    val pickPhoto = t("اختار الصورة", "Pick the photo")
    val changePhoto = t("غيّر الصورة", "Change the photo")
    val pickedPhoto = t("الصورة اللي اخترتها", "The photo you picked")
    val stepSend = t(
        "2. ابعتها لتطبيق بيقرا الصور. لو الطلب ماوصلش مع الصورة، الصقه هناك لأنه منسوخ.",
        "2. Send it to an app that reads photos. The request is copied too: paste it there if it did not arrive.",
    )
    val sendPhoto = t("ابعت الصورة والطلب", "Send the photo and the request")
    val stepPaste = t(
        "3. انسخ رده كله، وارجع هنا. هتراجعه قبل ما يتحفظ.",
        "3. Copy the whole answer and come back. You will check it before it is saved.",
    )
    val pasteAnswer = t("الصق الرد وراجع الخطة", "Paste the answer and check it")
    val noChanges = t("مفيش أي تغيير عن النظام الحالي.", "Nothing differs from the current plan.")
    val outsidePlan = t("مش في الخطة الحالية", "Not in the current plan")
    val planUpdated = t("النظام اتحدّث", "The plan is updated")
    val restorePlan = t("رجّع النظام اللي قبله", "Bring back the plan before it")
    val tapToEdit = t("دوس على أي صنف عشان تعدّله", "Tap any food to edit it")
    val waiting = t(" • مستني", " • waiting")
    val checkChanges = t("راجع التعديلات على الورقة", "Check the changes against the sheet")
    val apply = t("طبّق", "Apply")
    val editFood = t("تعديل الصنف", "Edit food")
    val foodName = t("الصنف", "Food")
    val foodAmount = t("الكمية", "Amount")
    val waitsForAnswer = t("مستني تأكيد المدرّب", "Waits for the coach's answer")
    val waitsTag = t(" (مستني تأكيد)", " (waits for an answer)")

    fun variantNumber(number: Int) = t("اختيار $number", "Choice $number")

    fun lastChange(date: String?) = t("آخر تعديل للنظام: ", "Last change: ") + date.orEmpty()

    fun slotNeed(slot: Slot) = t("${slot.name} (المطلوب ${slot.need})", "${plan(slot.name)} (needs ${slot.need})")

    /** The arrow follows the reading direction. */
    fun change(before: String, after: String) = t("$before ← $after", "$before → $after")

    fun worth(points: Int) = t(" بقيمة $points", " worth $points")

    // Settings
    val look = t("المظهر", "Look")
    val languageTitle = t("اللغة", "Language")
    val mealTimes = t("مواعيد الوجبات", "Meal times")
    val mealFrom = t("من", "From")
    val mealTo = t("لحد", "To")
    val rules = t("قواعد النظام", "Plan rules")
    val gapRule = t("أقل فرق بين الوجبات", "Shortest gap between meals")
    val waterRule = t("المياه في اليوم", "Water a day")
    val readyRule = t("الجاهز والمقلي في الأسبوع", "Fast or fried food a week")
    val marketRule = t("السوبر ماركت في اليوم", "Shop snacks a day")
    val sugarRule = t("معالق السكر والعسل في اليوم", "Spoons of sugar or honey a day")
    val checkupDay = t("يوم المتابعة", "Follow-up day")
    val checkupHint = t(
        "الأسبوع في التقرير بيبدأ منه، واليوم اللي قبله من غير سوبر ماركت.",
        "The report week starts on it, and the day before has no shop snacks.",
    )

    fun theme(mode: ThemeMode) = when (mode) {
        ThemeMode.SYSTEM -> t("زي الموبايل", "Same as phone")
        ThemeMode.LIGHT -> t("نهاري", "Light")
        ThemeMode.DARK -> t("مسائي", "Dark")
    }

    fun litersText(amount: Double) = t("${number(amount)} لتر", "${number(amount)} L")

    fun more(name: String) = t("زوّد $name", "More: $name")

    fun less(name: String) = t("قلّل $name", "Less: $name")

    // About the app
    val about = t("عن التطبيق", "About the app")
    val healthNotice = t(
        "التطبيق للمتابعة بس. مش جهاز طبي، ومش بيشخّص ولا بيعالج ولا بيمنع أي مرض. ارجع لمتخصص قبل أي قرار يخص صحتك.",
        "This app only keeps track. It is not a medical device and does not diagnose, treat, cure, or prevent any " +
            "medical condition. Ask a qualified professional before any decision about your health.",
    )
    val privacyPolicy = t("سياسة الخصوصية", "Privacy policy")
    val noBrowser = t("مفيش متصفح يفتح الصفحة.", "There is no browser to open the page.")

    // Problems
    val damagedFile = t(
        "ملف التسجيل كان تالف، فبدأت واحد جديد واحتفظت بالقديم.",
        "The diary file was damaged, so a new one was started and the old one was kept.",
    )
    val saveFailed = t(
        "الحفظ مانفعش. اتأكد إن فيه مساحة على الموبايل.",
        "Saving failed. Check that the phone has free space.",
    )
    val photoFailed = t("الصورة ماتفتحتش. جرّب صورة تانية.", "The photo did not open. Try another one.")
    val noPlanInAnswer = t(
        "الرد المنسوخ مفيهوش نظام. انسخ الرد كله وجرّب تاني.",
        "There is no plan in the copied answer. Copy all of it and try again.",
    )
    val brokenAnswer = t(
        "الرد ناقص أو شكله اتغيّر. انسخه كله من أوله لآخره.",
        "The answer is cut or changed. Copy it from start to end.",
    )
    val emptyPart = t("فيه وجبة أو جزء فاضي أو متكرر في الخطة.", "A meal or a part of the plan is empty or repeated.")
    val badFood = t("فيه صنف من غير اسم أو رقمه غلط في الخطة.", "A food of the plan has no name or a wrong number.")
    val planTooBig = t("الخطة دي أكبر من اللي التطبيق بيعرضه.", "This plan is bigger than the app can show.")
    val notPlanFile = t("الملف ده مش خطة من التطبيق، أو ناقص.", "This is not a plan file of this app, or it is cut.")
    val newerPlanFile = t(
        "الخطة دي من نسخة أحدث. حدّث التطبيق وافتحها تاني.",
        "This plan is from a newer version. Update the app and open it again.",
    )
    val badRules = t("قواعد المياه أو المواعيد مش منطقية.", "The water or time rules do not make sense.")

    val noLink =
        t(
            "مفيش لينك خطة في الكلام المنسوخ. انسخ الرسالة كلها وجرّب تاني.",
            "There is no plan link in the copied text. Copy the whole message and try again.",
        )
    val cutLink =
        t(
            "اللينك ناقص. انسخه كله، أو اطلب الخطة كملف.",
            "The link is cut. Copy all of it, or ask for the plan as a file.",
        )

    /** The words of the doctor's side. */
    val doctor = DoctorTexts(this)
    val account = AccountTexts(this)

    companion object {
        private val all = Language.entries.associateWith(::Texts)

        fun of(language: Language): Texts = all.getValue(language)

        fun liters(cups: Int): String = number(cups * CUP_LITERS)

        private val arabicParts = mapOf(0.25 to "ربع", 0.5 to "نص")

        fun number(value: Double): String = String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}
