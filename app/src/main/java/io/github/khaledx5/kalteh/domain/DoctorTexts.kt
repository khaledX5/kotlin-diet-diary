package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The words of the doctor's side, and of what passes between it and the one who follows the plan. */
class DoctorTexts(private val texts: Texts) {
    private val fullDate = DateTimeFormatter.ofPattern("d/M/yyyy", texts.locale)

    private fun t(arabic: String, english: String) = texts.t(arabic, english)

    fun date(date: LocalDate): String = date.format(fullDate)

    private fun date(text: String) = date(LocalDate.parse(text))

    private fun days(count: Int) = when {
        texts.language == Language.ENGLISH -> if (count == 1) "1 day" else "$count days"
        count == 1 -> "يوم"
        count == 2 -> "يومين"
        count in 3..10 -> "$count أيام"
        else -> "$count يوم"
    }

    fun months(count: Int) = when {
        texts.language == Language.ENGLISH -> if (count == 1) "1 month" else "$count months"
        count == 1 -> "شهر"
        count == 2 -> "شهرين"
        count in 3..10 -> "$count شهور"
        else -> "$count شهر"
    }

    // Who uses the phone
    val whoAreYou = t("هتستخدم التطبيق إزاي؟", "How will you use the app?")
    val chosenOnce = t("بتختار مرة واحدة، ومش بيتغيّر بعد كده.", "You choose once, and it does not change later.")
    val goOn = t("كمّل", "Continue")

    fun role(role: Role) = when (role) {
        Role.FOLLOWER -> t("مهتم بصحتي", "I follow my health")
        Role.DOCTOR -> t("مدرّب تغذية", "Nutrition coach")
    }

    fun roleHint(role: Role, medicines: Boolean) = when (role) {
        Role.FOLLOWER -> if (medicines) {
            t("أسجّل أكلي وأدويتي، وأفتح خطة المدرّب.", "Log food and medicines, and open the coach's plan.")
        } else {
            t("أسجّل أكلي، وأفتح خطة المدرّب.", "Log food, and open the coach's plan.")
        }

        Role.DOCTOR -> t("أعمل خطط، وأبعتها، وأتابع نتيجتها.", "Make plans, send them and follow their results.")
    }

    // Clients
    val tabClients = t("المهتمين", "Clients")
    val clients = t("المهتمين بصحتهم", "Your clients")
    val addClient = t("مهتم بصحته جديد", "New client")
    val newClient = t("مهتم بصحته جديد", "New client")
    val editClient = t("عدّل البيانات", "Edit the details")
    val clientName = t("اسم المهتم بصحته", "Client's name")
    val findClient = t("دوّر بالاسم", "Search by name")
    val noClients = t(
        "ضيف أول مهتم بصحته، واعمله خطته، وابعتهاله لينك.",
        "Add your first client, make a plan and send it as a link.",
    )
    val nobodyFound = t("مفيش حد بالاسم ده.", "Nobody has this name.")
    val starts = t("بداية الاهتمام", "Starts")
    val ends = t("نهاية الاهتمام", "Ends")
    val length = t("أو اختار المدة", "Or pick the length")
    val wrongDates = t("النهاية لازم تبقى بعد البداية.", "The end has to come after the start.")
    val deleteClient = t("امسح المهتم بصحته", "Delete this client")
    val deleteClientHint = t(
        "هتتمسح خطته ومتابعته من الموبايل ده، ومش هترجع. الخطة اللي عنده هتفضل عنده.",
        "The plan and the follow-up are deleted from this phone for good. The client keeps their own copy of the plan.",
    )
    val renew = t("تجديد الاشتراك", "Renew")
    val renewFor = t("يتجدد لمدة", "Renew for")

    fun period(client: Client) =
        t("من ${date(client.start)} لحد ${date(client.end)}", "${date(client.start)} to ${date(client.end)}")

    fun newEnd(date: LocalDate) = t("هينتهي يوم ${date(date)}", "It will end on ${date(date)}")

    fun subscription(client: Client, today: LocalDate): String {
        val left = client.daysLeft(today)
        return when (client.subscription(today)) {
            Subscription.NOT_STARTED -> t("لسه ما بدأش", "Not started yet")
            Subscription.ACTIVE -> t("الاشتراك شغال، فاضل ${days(left)}", "Active, ${days(left)} left")
            Subscription.ENDS_SOON -> t("قرب يخلص، فاضل ${days(left)}", "Ends soon, ${days(left)} left")
            Subscription.ENDED -> t("الاشتراك خلص", "Subscription ended")
        }
    }

    // The plan of a client
    val plan = t("الخطة", "Plan")
    val followUp = t("المتابعة", "Follow-up")
    val startFrom = t("ابدأ الخطة من", "Start the plan from")
    val startOver = t("ابدأ من خطة تانية", "Start over from another plan")
    val ways = listOf(
        t("خطة جاهزة", "A ready plan"),
        t("خطة حد تاني", "Another client's plan"),
        t("صورة", "A photo"),
        t("أكتبها", "Write it"),
    )
    val starter = t("يوم عادي: 3 وجبات", "A usual day: 3 meals")
    val starterHint = t(
        "كميات اليوم العادي مثال للشكل بس. راجعها كلها قبل ما تبعت.",
        "The amounts of the usual day only show the form. Check all of them before you send it.",
    )
    val noOtherPlans = t("مفيش خطط عند حد تاني لسه.", "No other client has a plan yet.")
    val replacesClientPlan = t("هتحل محل خطته الحالية هنا.", "It replaces the plan written here.")
    val checkPlanHint = t("راجع كل صنف وكمية قبل ما تحفظ.", "Check every food and amount before you save.")
    val adviceHint = t("كل نصيحة في سطر", "One line for each advice")
    val saveAsReady = t("احفظها كخطة جاهزة", "Save as a ready plan")
    val savedAsReady = t("اتحفظت في الخطط الجاهزة", "Saved with the ready plans")
    val sendTitle = t("ابعت الخطة", "Send the plan")
    val sendLink = t("ابعت لينك", "Send a link")
    val sendFile = t("ابعت كملف", "Send as a file")
    val sendHint = t(
        "اختار واتساب أو الإيميل. اللينك فيه الخطة نفسها، فأي حد معاه اللينك يقدر يشوفها.",
        "Pick WhatsApp or email. The link holds the plan itself, so anyone who has it can see the plan.",
    )
    val unsent = t("فيه تعديلات لسه ما اتعملهاش لينك", "Has changes without a link yet")
    val noPlan = t("لسه من غير خطة", "No plan yet")
    val changesSince = t("اللي اتغيّر بعد آخر لينك", "Changed since the last link")

    fun lastSent(date: String) = t("آخر لينك أو ملف: ${date(date)}", "Last link or file: ${date(date)}")

    fun planOf(client: String) = t("خطة $client", "Plan of $client")

    fun message(client: String, doctor: String, link: String): String {
        val from = if (doctor.isBlank()) "" else t(" من $doctor", " from $doctor")
        return t(
            "أهلاً $client، دي خطتك$from. دوس على اللينك وافتحه بتطبيق ${texts.appName}\n\n$link",
            "Hello $client, this is your plan$from. Tap the link and open it with ${texts.appName}\n\n$link",
        )
    }

    // Ready plans
    val tabReady = t("خطط جاهزة", "Ready plans")
    val readyHint = t(
        "اعمل الخطة مرة واحدة، وابدأ منها لأي حد. تعديلها هنا مابيغيّرش خطط اتعملت منها.",
        "Make a plan once and start from it for anyone. Changing it here leaves the plans made from it alone.",
    )
    val addReady = t("خطة جاهزة جديدة", "New ready plan")
    val readyName = t("اسم الخطة", "Name of the plan")
    val deleteReady = t("امسح الخطة الجاهزة", "Delete this ready plan")
    val deleteReadyHint = t("الخطط اللي اتعملت منها هتفضل زي ما هي.", "Plans that were made from it stay.")

    fun meals(count: Int) = t("عدد الوجبات: $count", "Meals: $count")

    // Writing foods faster
    val manyFoods = t("كذا صنف مرة واحدة", "Many foods at once")
    val manyFoodsHint = t("كل صنف في سطر، زي:\nعيش بلدي: نص رغيف", "One food a line, such as:\nBread: half a loaf")
    val add = t("ضيف", "Add")

    // Settings
    val doctorName = t("اسمك زي ما هيظهر مع الخطة", "Your name as it appears with the plan")
    val doctorNameHint = t("زي: كابتن سارة، مدرّبة تغذية", "Such as: Sara, nutrition coach")

    // The plan arrives
    val planArrived = t("وصلتك خطة جديدة", "A new plan for you")
    val whatChanged = t("إيه اللي اتغيّر؟", "What changed?")
    val allNew = t("دي خطة جديدة بالكامل.", "This is a whole new plan.")
    val samePlan = t("دي نفس خطتك الحالية.", "This is the plan you already have.")
    val usePlan = t("استخدم الخطة", "Use the plan")
    val dropPlan = t("إلغاء الخطة", "Cancel")
    val logsStay = t(
        "تسجيلاتك القديمة هتفضل زي ما هي، وتقدر ترجّع خطتك اللي قبلها.",
        "What you logged stays, and you can bring your last plan back.",
    )
    val doctorLooks = t("كده هتظهر عند المهتم بصحته.", "This is what the client will see.")
    val linkHint = t(
        "دوس على اللينك اللي وصلك، أو انسخ الرسالة كلها والصقها هنا.",
        "Tap the link you were sent, or copy the whole message and paste it here.",
    )
    val pasteLink = t("الصق اللينك", "Paste the link")

    fun from(doctor: String) = t("من: $doctor", "From: $doctor")

    fun to(client: String, date: String) = listOfNotNull(
        client.takeIf { it.isNotBlank() }?.let { t("لـ: $it", "To: $it") },
        date.takeIf { it.isNotBlank() }?.let { t("بتاريخ ${date(it)}", "on ${date(it)}") },
    ).joinToString(texts.comma)

    // The days go back
    val sendDays = t("ابعت بياناتي للمدرّب", "Send my days to the coach")

    fun sendDaysHint(medicines: Boolean) = t(
        "ملف بيفتح عند المدرّب في التطبيق. فيه الأكل والمياه والوزن وقياسات الجسم والملاحظات، من غير " +
            if (medicines) "الأدوية والنوم." else "النوم.",
        "A file that opens in the coach's app. It holds food, water, weight, body tests and notes, but no " +
            if (medicines) "medicines or sleep." else "sleep.",
    )

    val tooManyDays = t(
        "الفترة أو الملاحظات أكبر من اللي بيتبعت. اختار أيام أقل.",
        "The period or the notes are too long to send. Pick fewer days.",
    )
    val importDays = t("استلم بيانات المتابعة (import)", "Import the follow-up file")
    val importHint = t(
        "اطلب منه يبعت من \"التقرير\": \"ابعت بياناتي للمدرّب\"، واختار الملف هنا.",
        "Ask for \"Send my days to the coach\" from the report, then pick the file here.",
    )
    val checkDays = t("راجع قبل ما تضيف", "Check before you add")
    val daysAdded = t("البيانات اتضافت", "The days were added")
    val doctorsOnly = t(
        "ده ملف متابعة، بيفتح عند المدرّب بس.",
        "This is a follow-up file. Only a coach can open it.",
    )
    val unknownClient = t(
        "مش معروف الملف ده بتاع مين. افتح صفحة صاحبه واستلمه من هناك.",
        "It is not known whose file this is. Open that client's page and import it there.",
    )
    val notDaysFile =
        t("الملف ده مش بيانات متابعة من التطبيق، أو ناقص.", "This is no follow-up file of this app, or it is cut.")
    val newerDaysFile = t(
        "البيانات دي من نسخة أحدث. حدّث التطبيق وافتحها تاني.",
        "These days are from a newer version. Update the app and open them again.",
    )

    fun imported(date: String) = t("آخر استلام: ${date(date)}", "Last import: ${date(date)}")

    fun daysFor(client: String) = t("هتتضاف لـ: $client", "Added to: $client")

    fun daysIn(from: LocalDate, to: LocalDate, count: Int) =
        t("من ${date(from)} لحد ${date(to)} (${days(count)})", "${date(from)} to ${date(to)} (${days(count)})")

    fun otherName(name: String) =
        t("انتبه: الملف باسم $name، مش باسمه.", "Careful: the file is from $name, not from this client.")

    val noName = t("الملف من غير اسم. اتأكد إنه بتاعه.", "The file has no name. Make sure it is from this client.")

    // Results
    val weight = t("الوزن من أول المتابعة", "Weight since the start")
    val oneWeightOnly = t("محتاجين وزنين على الأقل عشان يبان الفرق.", "Two weights are needed to see the change.")
    val planResults = t("نتيجة كل خطة", "Result of each plan")
    val planResultsHint = t(
        "محسوبة من يوم عمل اللينك، ومن الأيام اللي استلمتها بس.",
        "Counted from the day the link was made, and only from imported days.",
    )
    val eaten = t("السعرات التقديرية في اليوم", "Estimated calories a day")
    val noAverage = t("مفيش يوم كل وجباته متسجلة.", "No day has every meal logged.")

    /** An average without them would look far too low, so it is not shown at all. */
    fun unknownFoods(count: Int) = t(
        "المتوسط مش ظاهر: فيه أصناف سعراتها مش معروفة ($count). اكتبها تحت.",
        "No average: some foods have unknown calories ($count). Enter them below.",
    )

    fun weightMoved(change: Double?) = when {
        change == null -> t("الوزن: مفيش وزنين للمقارنة", "Weight: no two weights to compare")
        change < 0 -> t("الوزن نزل ${Texts.number(-change)} كجم", "Weight down ${Texts.number(-change)} kg")
        change > 0 -> t("الوزن زاد ${Texts.number(change)} كجم", "Weight up ${Texts.number(change)} kg")
        else -> t("الوزن ثابت", "Weight unchanged")
    }

    fun kept(result: PlanResult): String {
        val share = if (result.plannedMeals == 0) 0 else result.completeMeals * 100 / result.plannedMeals
        return texts.completeMeals(result.completeMeals, result.plannedMeals) + " ($share%)"
    }

    fun average(calories: Int) = t("متوسط السعرات: ${texts.calories(calories)}", "Average: ${texts.calories(calories)}")

    fun resultDays(result: PlanResult) = daysIn(result.from, result.to, result.days)
}
