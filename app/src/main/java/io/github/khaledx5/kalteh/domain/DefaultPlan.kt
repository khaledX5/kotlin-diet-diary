package io.github.khaledx5.kalteh.domain

private fun food(id: String, name: String, amount: String, points: Int = 1) = Food(id, name, amount, points)

private val alternatives = listOf(
    food("egg", "بيض", "1"),
    food("yogurt", "زبادي", "1"),
    food("rayeb", "رايب صغير", "1"),
    food("foul", "فول", "3 م.ك"),
    food("cheese", "جبنة", "2 م.ك"),
    food("cheddar", "شيدر أو تركي", "1 شريحة"),
    food("mashed", "بطاطس مهروسة", "3 م.ك"),
    food("eggplant", "بتنجان مشوي", "3 م.ك"),
    food("honey", "عسل أو مربى", "1 م.ص"),
    food("tahini", "طحينة", "1 م.ص"),
)

private val vegOrFruit = listOf(food("veg", "خضار", "1"), food("fruit", "فاكهة", "1", points = 2))

private fun one(id: String, name: String, vararg options: Food) = Slot(id, name, 1, options.toList())

private val breakfast = Meal(
    "breakfast",
    "الفطار",
    "2:30 - 3",
    listOf(
        Variant(
            "main",
            "الفطار",
            listOf(
                one(
                    "bread",
                    "العيش",
                    food("baladi", "عيش بلدي", "2 رغيف"),
                    food("siyahi", "عيش سياحي", "3 رغيف"),
                    food("fino", "فينو صغير أو توست", "4"),
                ),
                Slot("alt", "البدائل", 3, alternatives),
                Slot("veg", "خضار أو فاكهة", 2, vegOrFruit),
            ),
        ),
    ),
)

private val lunch = Meal(
    "lunch",
    "الغدا",
    "8 - 8:30",
    listOf(
        Variant(
            "main",
            "الغدا",
            listOf(
                one(
                    "carb",
                    "النشويات",
                    food("rice", "رز عادي", "10 م.ك"),
                    food("basmati", "رز بسمتي", "12 م.ك"),
                    food("pasta", "مكرونة", "14 - 16 م.ك"),
                    food("bechamel", "مكرونة بشاميل", "قطعة قد نص كف الإيد"),
                    food("bread-small", "عيش بلدي صغير", "2 رغيف"),
                    food("bread-big", "عيش بلدي كبير", "رغيف ونص"),
                    food("koshary", "كشري مصري", "25 - 30 م.ك"),
                    food("koshary-yellow", "كشري أصفر", "16 م.ك"),
                    food("pizza", "صواني: بيتزا", "2").copy(pending = true),
                    food("roqaq", "صواني: رقاق", "2").copy(pending = true),
                    food("goulash", "صواني: جلاش", "3").copy(pending = true),
                    food("samosa", "صواني: سمبوسة", "4").copy(pending = true),
                ),
                one(
                    "protein",
                    "البروتين",
                    food("meat", "لحمة", "قطعة قد 4 صوابع"),
                    food("duck", "بط", "ربع"),
                    food("pigeon", "حمام", "1"),
                    food("kofta", "كفتة", "5 قطع وسط"),
                    food("chicken", "فراخ", "ربع"),
                    food("shawerma", "شاورما", "بولة متوسطة"),
                    food("fajita", "فاهيتا", "بولة متوسطة"),
                    food("pane", "بانيه مشوي", "3 وسط"),
                    food("liver", "كبدة", "بولة صغيرة"),
                    food("sausage", "سجق", "بولة صغيرة"),
                    food("eggs", "بيض", "1 - 2"),
                    food("fish", "سمك", "1 - 2"),
                    food("tuna", "تونة", "1"),
                ),
                one(
                    "small",
                    "بولة صغيرة",
                    food("zucchini", "كوسة", "بولة صغيرة"),
                    food("potato", "بطاطس", "بولة صغيرة"),
                    food("taro", "قلقاس", "بولة صغيرة"),
                    food("cowpea", "لوبيا", "بولة صغيرة"),
                    food("peas", "بسلة", "بولة صغيرة"),
                ),
                one(
                    "medium",
                    "بولة متوسطة",
                    food("salad", "سلطة", "بولة متوسطة"),
                    food("cut-veg", "خضار مقطع", "بولة متوسطة"),
                    food("okra", "بامية", "بولة متوسطة"),
                    food("molokhia", "ملوخية", "بولة متوسطة"),
                ),
            ),
        ),
    ),
)

private val dinner = Meal(
    "dinner",
    "العشا",
    "12 - 1",
    listOf(
        Variant(
            "bread",
            "جعان: نص رغيف",
            listOf(
                one("bread", "العيش", food("half", "عيش", "نص رغيف")),
                Slot("alt", "البدائل", 1, alternatives),
                one("veg", "الخضار", food("veg", "خضار", "1")),
            ),
        ),
        Variant(
            "yogurt",
            "جعان: زبادي",
            listOf(
                one("yogurt", "الزبادي", food("yogurt", "زبادي", "علبة")),
                Slot("veg", "خضار أو فاكهة", 2, vegOrFruit),
            ),
        ),
        Variant(
            "milk",
            "جعان: مشروب بلبن",
            listOf(
                one("milk", "اللبن", food("milk", "لبن", "نص كوب")),
                one("side", "معاه", food("fruit", "فاكهة", "1"), food("peanuts", "سوداني", "كبشة")),
            ),
        ),
        Variant(
            "light",
            "مش جعان",
            listOf(
                Slot(
                    "snack",
                    "اختيار واحد",
                    2,
                    listOf(
                        food("corn", "درة مشوي", "1", 2),
                        food("nuts", "لب ومكسرات وسوداني", "مج", 2),
                        food("fruit", "تفاحة أو موزة أو برتقالة", "1", 2),
                        food("veg", "خضار", "1", 1),
                        food("popcorn", "فشار", "بولة متوسطة", 2),
                    ),
                ),
            ),
        ),
    ),
)

val defaultPlan = Plan(listOf(breakfast, lunch, dinner))
