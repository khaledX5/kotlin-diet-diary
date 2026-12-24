package io.github.khaledx5.kalteh.domain

/** The pictures the app can draw on the plate. Saved by name: never rename one. */
enum class FoodArt {
    BREAD,
    CARROT,
    CHEESE,
    CHICKEN,
    CORN,
    CUCUMBER,
    EGG,
    EGGPLANT,
    FISH,
    FOUL,
    GREENS,
    LEAF,
    LEMON,
    RICE,
    TOMATO,
    YOGURT,
}

private fun words(text: String) = text.split(' ').toSet()

private val artWords = listOf(
    FoodArt.EGG to words("بيض بيضة اومليت egg eggs omelette"),
    FoodArt.CHICKEN to
        words("فراخ دجاج فرخة لحمة لحم كفتة كبدة بط حمام ديك شاورما بانيه chicken meat beef turkey liver"),
    FoodArt.FISH to words("سمك سمكة تونة سلمون جمبري fish tuna salmon shrimp"),
    FoodArt.FOUL to words("فول عدس حمص لوبيا فاصوليا مكسرات لوز سوداني beans lentils chickpeas nuts almonds peanuts"),
    FoodArt.CHEESE to words("جبنة جبن قريش شيدر cheese cottage"),
    FoodArt.YOGURT to words("زبادي رايب لبن حليب yogurt yoghurt milk"),
    FoodArt.BREAD to words("عيش خبز توست رغيف فينو bread toast loaf"),
    FoodArt.RICE to words("رز ارز مكرونة شوفان كشري برغل كينوا rice pasta oats quinoa"),
    FoodArt.CORN to words("درة ذرة corn"),
    FoodArt.EGGPLANT to words("بتنجان باذنجان eggplant"),
    FoodArt.CARROT to words("جزر carrot carrots"),
    FoodArt.TOMATO to words("طماطم سلطة tomato tomatoes salad"),
    FoodArt.CUCUMBER to words("خيار كوسة خضار cucumber zucchini vegetables"),
    FoodArt.GREENS to words("ملوخية بامية سبانخ بروكلي بسلة خس molokhia okra spinach broccoli peas lettuce"),
    FoodArt.LEMON to words("فاكهة برتقال برتقالة ليمون تفاح تفاحة موز موزة fruit orange lemon apple banana"),
)

/** Guesses the picture from the name, by whole words: "رز أبيض" has no "بيض" in it. Null when no word is known. */
fun artFor(name: String): FoodArt? {
    val said = name.lowercase().replace('أ', 'ا').split(Regex("[^\\p{L}]+"))
        .flatMap { listOf(it, it.removePrefix("ال")) }.toSet()
    return artWords.firstOrNull { (_, known) -> known.any(said::contains) }?.first
}
