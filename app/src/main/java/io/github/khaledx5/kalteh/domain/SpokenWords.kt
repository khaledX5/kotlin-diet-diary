package io.github.khaledx5.kalteh.domain

private const val SHORTEST_STEM = 3
private const val LONG_WORD = 5
private const val HALF = 0.5
private const val QUARTER = 0.25

/** [one] is how a plan writes it, for a word that said two of it at once. */
internal enum class SpokenUnit(val one: String) {
    LOAF("رغيف"),
    SPOON("معلقة"),
    PIECE("قطعة"),
    SLICE("شريحة"),
    BOWL("بولة"),
    CUP("كوباية"),
    BOX("علبة"),
    HANDFUL("حفنة"),
    GRAM("جرام"),
}

/** Units that are one of the food itself, so "2 bread" can only mean two loaves. */
internal val wholeUnits = setOf(SpokenUnit.LOAF, SpokenUnit.PIECE, SpokenUnit.SLICE, SpokenUnit.BOX)

/** One word of a sentence. [startsNew] is an "and" or a comma before it. */
internal data class SpokenWord(
    val text: String,
    val startsNew: Boolean,
    /** Half of another one, as in "a loaf and a half". */
    val plus: Double = 0.0,
    /** "تلت" is a third before one thing, and three before many. */
    val isPart: Boolean = false,
) {
    private val plain = plain(text)
    private val withoutThe = plain.withoutPrefix("ال")
    private val stems = setOf(stem(plain), stem(withoutThe))

    /** The same word after "with": "بالطحينة" is "طحينة". */
    private val looseStems = listOf("بال", "ب", "لل").map { stem(plain.withoutPrefix(it)) }.toSet()
    val stem = stem(withoutThe)
    val isDual = isDual(withoutThe)
    val number: Double? = when {
        isPart -> parts[plain]
        else -> plain.toDoubleOrNull()?.takeIf { it > 0 } ?: numbers[plain] ?: numbers[plain.removeSuffix("ه")]
    }
    val unit: SpokenUnit? = units[stem]
    val isFiller = plain in fillers || withoutThe in fillers
    val isNo = plain in noWords || notEaten.matches(plain)
    val mayBePart = plain in parts
    val isOneThing = plain in oneOfUnits || (unit == null && number == null && plain.endsWith('ه'))
    val isWithMilk = plain == "بلبن"
    val describes = stem in describing

    fun means(known: String, loosely: Boolean) = known in stems || (loosely && known in looseStems)

    fun isOneOf(known: Set<String>) = stems.any(known::contains)
}

private fun words(text: String) = text.split(' ').toSet()

private fun stems(text: String) = words(text).map { stem(plain(it)) }.toSet()

/** One spelling for letters that are written, or heard, in more than one way. */
private fun plain(word: String): String = word.lowercase().map {
    when (it) {
        'أ', 'إ', 'آ' -> 'ا'
        'ة' -> 'ه'
        'ى', 'ئ' -> 'ي'
        'ؤ' -> 'و'
        'ث' -> 'ت'
        'ذ' -> 'د'
        else -> it
    }
}.filterNot { it == 'ء' || it == 'ـ' || it in '\u064B'..'\u0652' }.joinToString("")

private fun String.withoutPrefix(prefix: String) =
    if (startsWith(prefix) && length - prefix.length >= 2) removePrefix(prefix) else this

private fun String.without(suffix: String, shortest: Int = SHORTEST_STEM) =
    if (endsWith(suffix) && length - suffix.length >= shortest) removeSuffix(suffix) else null

/** They end like "two of", and are not. */
private val notDual = words("سردين طحين عجين بروتين جيلاتين مارجرين عشرين تلاتين")

private fun withoutDual(word: String) = if (word in notDual) null else word.without("تين") ?: word.without("ين")

private fun isDual(plain: String) = withoutDual(plain) != null

/** The part that "بيضة", "بيضات" and "بيضتين" share. */
private fun stem(plain: String): String {
    val stem = withoutDual(plain)
        ?: plain.without("ات")
        ?: plain.without("ه", 2)
        ?: plain.without("ا").takeIf { plain.length >= LONG_WORD }
        ?: plain.without("s")
        ?: plain
    return otherNames[stem] ?: stem
}

/** Other names of a food, as stems. */
private val otherNames = mapOf(
    "ارز" to "رز", "دجاج" to "فراخ", "فرخ" to "فراخ", "بادنجان" to "بتنجان", "بدنجان" to "بتنجان",
    "خبز" to "عيش", "حليب" to "لبن", "سمبوسك" to "سمبوس", "معكرون" to "مكرون", "مقرون" to "مكرون",
    "خضرو" to "خضار", "خضر" to "خضار", "فواك" to "فاكه", "مرب" to "مربي", "تن" to "تون", "كوفت" to "كفت",
    "meat" to "beef", "bean" to "foul", "fava" to "foul", "potatoe" to "potato", "tomatoe" to "tomato",
)

private val numbers = mapOf(
    "نص" to HALF, "نصف" to HALF, "ربع" to QUARTER, "واحد" to 1.0, "اتنين" to 2.0, "تلات" to 3.0, "تلت" to 3.0,
    "اربع" to 4.0, "خمس" to 5.0, "ست" to 6.0, "سبع" to 7.0, "تمن" to 8.0, "تمان" to 8.0, "تماني" to 8.0,
    "تسع" to 9.0, "عشر" to 10.0, "اتناشر" to 12.0, "خمستاشر" to 15.0, "عشرين" to 20.0,
    "حداشر" to 11.0, "تلتاشر" to 13.0, "تلاتاشر" to 13.0, "اربعتاشر" to 14.0, "ستاشر" to 16.0, "سبعتاشر" to 17.0,
    "تمنتاشر" to 18.0, "تسعتاشر" to 19.0, "تلاتين" to 30.0, "اربعين" to 40.0, "خمسين" to 50.0,
    "half" to HALF, "quarter" to QUARTER, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0,
    "six" to 6.0, "seven" to 7.0, "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "twelve" to 12.0,
)

private val parts = mapOf("تلت" to 1.0 / 3, "تمن" to 1.0 / 8)
private val oneOfUnits = words("رغيف معلقه ملعقه قطعه حته شريحه بوله طبق علبه كوب كوبايه كبشه")

private val units = listOf(
    SpokenUnit.LOAF to stems("رغيف ارغفة loaf loaves"),
    SpokenUnit.SPOON to stems("معلقة معالق ملعقة ملاعق spoon spoonful tablespoon teaspoon tbsp tsp"),
    SpokenUnit.PIECE to stems("قطعة قطع حتة حتت قرص اقراص حبة حباية piece"),
    SpokenUnit.SLICE to stems("شريحة شرايح slice"),
    SpokenUnit.BOWL to stems("بولة طبق اطباق صحن سلطانية bowl plate dish"),
    SpokenUnit.CUP to stems("كوب كوباية كباية اكواب مج cup glass mug"),
    SpokenUnit.BOX to stems("علبة علب box"),
    SpokenUnit.HANDFUL to stems("كبشة handful"),
    SpokenUnit.GRAM to stems("جرام جم gram g"),
).flatMap { (unit, names) -> names.map { it to unit } }.toMap()

private val fillers = words(
    "عايز عايزه عاوز عاوزه نفسي محتاج اقول انا كنت ها افطر هفطر فطرت اتغدي هتغدي اتغديت اتعشي هتعشي اتعشيت " +
        "اكل هاكل حاكل اكلت كلت اشرب هشرب شربت خدت اخدت النهارده امبارح الصبح في علي من معاه معاها كمان كده " +
        "بس الله والله خلاص تمام ما ورك صدر دبوس ساندوتش سندوتش ساندوتشين سندوتشين ساندوتشات سندوتشات " +
        "وهكذا هكذا يعني شويه لو بعدين بعدها برضه طبعا يا ال ه فطار غدا عشا سناكس وجبه " +
        "i want to eat ate had have would like for my a an of some the today also then breakfast lunch dinner snack",
)
private val noWords = words("غير بدون مش بلاش ماليش مليش without no not")

/** "مكلتش", "ما أكلتش", "مشربتش". */
private val notEaten = Regex("""(?:ما?)?ا?(?:كلت|شربت|فطرت|خدت|حطيت|حبيت)ش""")

/** How a food is made or looks: alone it names none. */
private val describing = stems(
    "مشوي مشويه مسلوق مقلي محمر مهروس مطبوخ مقطع مشكل ساده قريش رومي ابيض بيضا احمر اصفر اسمر بلدي مصري عادي " +
        "صغير كبير وسط متوسط كامل سخن بارد لايت " +
        "grilled boiled fried mashed cooked small large big medium white brown yellow fresh plain cut egyptian",
)

/** Fruits and vegetables that a plan seldom names one by one. */
internal val foodKinds = listOf(
    stems("فاكهة fruit") to stems(
        "تفاح موز برتقال مانجا مانجو عنب فراولة بطيخ شمام خوخ مشمش كمثرى جوافة رمان يوسفي كيوي اناناس برقوق بلح " +
            "apple banana orange mango grapes strawberries watermelon peach pear kiwi pineapple",
    ),
    stems("خضار vegetables") to stems(
        "خيار طماطم قوطة خس جزر فلفل جرجير cucumber tomato tomatoes lettuce carrot pepper",
    ),
)

private val breadStem = stem(plain("عيش"))
private val breadKinds = stems("فينو توست fino toast")

/** "عيش توست" is one food, and is named by its second word. */
internal fun isBreadBefore(word: SpokenWord, next: SpokenWord?) =
    word.stem == breadStem && next?.isOneOf(breadKinds) == true

private val riceStem = stem(plain("رز"))
private val meats = stems("فراخ لحمة chicken beef")
private val meatDishes = stems("بانيه شاورما فاهيتا كبدة كفتة سجق pane shawarma fajita liver kofta sausage")

/** "فراخ بانيه" and "كبدة فراخ" are one food, which the dish names. */
internal fun isMeatOf(word: SpokenWord, before: SpokenWord?, next: SpokenWord?) =
    word.isOneOf(meats) && listOfNotNull(before, next).any { it.isOneOf(meatDishes) }

/** Rice pudding is no rice. */
internal fun isRicePudding(word: SpokenWord, next: SpokenWord?) = word.stem == riceStem && next?.isWithMilk == true

private val spoonShort = Regex("""م\s*\.\s*[كص]\.?""")
private val digitsBesideLetters = Regex("""(?<=\d)(?=\p{L})|(?<=\p{L})(?=\d)""")
private val pause = Regex("""[،,؛;:+&\n]|\.(?!\d)""")
private val notInWords = Regex("""[^\p{L}\p{M}\d.،]+""")
private const val PAUSE = "،"

/** Here the first letter is no "and". */
private val startWithWaw = words("ورق ورك وسط وجبه واحد واحده وزه وافل ويفر")
private val joiningWords = words("و مع and with plus") + PAUSE

/** The words of [text] that may name a food, a number or a unit. */
internal fun spokenWords(text: String): List<SpokenWord> {
    val spaced = westernDigits(text).replace(spoonShort, " معلقة ").replace(digitsBesideLetters, " ")
        .replace(pause, " $PAUSE ").replace(notInWords, " ")
    var startsNew = true
    val words = spaced.split(' ').filter { it.isNotBlank() }.mapNotNull { said ->
        if (plain(said) in joiningWords) {
            startsNew = true
            return@mapNotNull null
        }
        val hasAnd = said.length > 2 && said.startsWith('و') && plain(said) !in startWithWaw
        val word = SpokenWord(if (hasAnd) said.drop(1) else said, startsNew || hasAnd)
        // A word that says nothing still carries the "and" before it to the next one.
        startsNew = word.isFiller && word.startsNew
        word.takeIf { !it.isFiller }
    }
    return withHalves(withParts(words))
}

private fun withParts(words: List<SpokenWord>) = words.mapIndexed { i, word ->
    val next = words.getOrNull(i + 1)?.takeIf { !it.startsNew }
    if (word.mayBePart && next?.isOneThing == true) word.copy(isPart = true) else word
}

/** "A loaf and a half" is one amount; "bread and half a chicken" is two foods. */
private fun withHalves(words: List<SpokenWord>): List<SpokenWord> = words.foldIndexed(emptyList()) { i, done, word ->
    val part = word.number?.takeIf { it < 1 && word.startsNew }
    val before = done.lastOrNull()
    val endsHere = words.getOrNull(i + 1)?.startsNew ?: true
    val isAmount = before != null && (before.unit != null || (before.number ?: 0.0) >= 1)
    if (part != null && before != null && (isAmount || endsHere)) {
        done.dropLast(1) + before.copy(plus = part)
    } else {
        done + word
    }
}
