package io.github.khaledx5.kalteh.domain

/**
 * The shape of a usual day to change instead of an empty page. Its amounts are examples and no advice. The Arabic foods
 * have the names whose calories the app can estimate.
 */
fun starterPlan(language: Language): Plan {
    val t = { arabic: String, english: String -> if (language == Language.ARABIC) arabic else english }
    val slot = { id: String, name: String, foods: List<Food> -> Slot(id, name, 1, foods) }
    val meal = { id: String, name: String, start: String, end: String, slots: List<Slot> ->
        Meal(id, name, start, end, listOf(Variant("main", name, slots)))
    }
    val bread = Food("bread", t("عيش بلدي", "Baladi bread"), t("1 رغيف", "1 loaf"), art = FoodArt.BREAD)
    val salad = slot(
        "vegetables",
        t("الخضار", "Vegetables"),
        listOf(Food("salad", t("خضار", "Vegetables"), "1", art = FoodArt.GREENS)),
    )
    val yogurt = Food("yogurt", t("زبادي", "Yogurt"), t("علبة", "1 cup"), art = FoodArt.YOGURT)
    return Plan(
        listOf(
            meal(
                "breakfast",
                t("الفطار", "Breakfast"),
                "09:00",
                "10:00",
                listOf(
                    slot("bread", t("العيش", "Bread"), listOf(bread)),
                    slot(
                        "protein",
                        t("البروتين", "Protein"),
                        listOf(
                            Food("eggs", t("بيض", "Eggs"), "1", art = FoodArt.EGG),
                            Food(
                                "cheese",
                                t("جبنة", "Cheese"),
                                t("4 م.ك", "4 tbsp"),
                                art = FoodArt.CHEESE,
                            ),
                        ),
                    ),
                    salad,
                ),
            ),
            meal(
                "lunch",
                t("الغدا", "Lunch"),
                "15:00",
                "16:00",
                listOf(
                    slot(
                        "carbs",
                        t("النشويات", "Carbs"),
                        listOf(Food("rice", t("رز عادي", "Rice"), t("6 م.ك", "6 tbsp"), art = FoodArt.RICE), bread),
                    ),
                    slot(
                        "protein",
                        t("البروتين", "Protein"),
                        listOf(
                            Food(
                                "chicken",
                                t("فراخ", "Chicken"),
                                t("ربع", "a quarter"),
                                art = FoodArt.CHICKEN,
                            ),
                            Food("fish", t("سمك", "Fish"), "1 - 2", art = FoodArt.FISH),
                        ),
                    ),
                    salad,
                ),
            ),
            meal(
                "dinner",
                t("العشا", "Dinner"),
                "21:00",
                "22:00",
                listOf(slot("light", t("خفيف", "Light"), listOf(yogurt)), salad),
            ),
        ),
    )
}
