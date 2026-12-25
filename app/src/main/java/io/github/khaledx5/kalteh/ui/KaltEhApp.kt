package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.BuildConfig
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Role
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.diaryDate
import io.github.khaledx5.kalteh.domain.isOwnMeal
import java.time.LocalDate
import java.time.LocalDateTime

private const val PLAN_TAB = 3
val STICKER_SIZE = 46.dp

private val tabs =
    listOf(
        R.drawable.ic_home to Texts::tabToday,
        R.drawable.ic_list to Texts::tabReport,
        R.drawable.ic_chart to Texts::tabAnalysis,
        R.drawable.ic_plan to Texts::tabPlan,
        R.drawable.ic_settings to Texts::tabSettings,
    )

@Composable
fun KaltEhApp(model: AppViewModel) {
    var loading by rememberSaveable { mutableStateOf(true) }
    Crossfade(loading, label = "loading") { if (it) LoadingScreen { loading = false } else Sides(model) }
}

/** The doctor and the one who follows a plan see two different apps. A new user signs in or not, then picks one. */
@Composable
private fun Sides(model: AppViewModel) {
    val diary by model.diary.collectAsStateWithLifecycle()
    val incoming by model.incoming.collectAsStateWithLifecycle()
    val account by model.account.collectAsStateWithLifecycle()
    GoogleScreen(model)
    TwoCopiesDialog(model)
    // The store build has one side, so there is no question about it. A coach's backup keeps its role for the full app.
    val onlyFollows = !BuildConfig.FULL && diary.settings.role == null && account.chosen
    LaunchedEffect(onlyFollows) {
        if (onlyFollows) model.change { it.copy(settings = it.settings.copy(role = Role.FOLLOWER)) }
    }
    when {
        BuildConfig.FULL && diary.settings.role == Role.DOCTOR -> DoctorApp(model)

        // Whoever opens a plan that was sent follows it, so there is nothing to ask.
        diary.settings.role == null && incoming == null ->
            when {
                !account.chosen -> SignInScreen(model)
                BuildConfig.FULL -> RoleScreen(model)
                else -> MainScreens(model)
            }

        else -> MainScreens(model)
    }
}

/** Shows each message of the app once, above whatever screen is open. */
@Composable
fun rememberMessages(model: AppViewModel): SnackbarHostState {
    val message by model.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snack.showSnackbar(it)
            model.tell(null)
        }
    }
    return snack
}

@Composable
fun TabBar(tabs: List<Pair<Int, String>>, shown: Int, onTab: (Int) -> Unit) =
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        tabs.forEachIndexed { i, (icon, label) ->
            NavigationBarItem(shown == i, { onTab(i) }, { Icon(painterResource(icon), null) }, label = { Text(label) })
        }
    }

@Composable
private fun MainScreens(model: AppViewModel) {
    val texts = LocalTexts.current
    val diary by model.diary.collectAsStateWithLifecycle()
    val incoming by model.incoming.collectAsStateWithLifecycle()
    val arrived = incoming as? Incoming.NewPlan
    var today by remember { mutableStateOf(diaryDate(LocalDateTime.now())) }
    var dateText by rememberSaveable { mutableStateOf(today.toString()) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var mealId by rememberSaveable { mutableStateOf<String?>(null) }
    var planMealId by rememberSaveable { mutableStateOf<String?>(null) }
    var medicineId by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderId by rememberSaveable { mutableStateOf<String?>(null) }
    var bodyOpen by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.parse(dateText)
    val snack = rememberMessages(model)
    val todayScroll = rememberScrollState()
    val pages = rememberSaveableStateHolder()

    // The app can stay open for days: follow the new day unless an older one was picked on purpose.
    LifecycleResumeEffect(Unit) {
        val now = diaryDate(LocalDateTime.now())
        if (now != today) {
            if (dateText == today.toString()) dateText = now.toString()
            today = now
        }
        onPauseOrDispose { }
    }
    val close = {
        mealId = null
        planMealId = null
        medicineId = null
        reminderId = null
        bodyOpen = false
    }

    val meal = diary.plan.meals.find { it.id == mealId }
    val ownMeal = mealId?.takeIf(::isOwnMeal)
    val planMeal = planMealId
    val medicine = medicineId
    val reminder = reminderId
    val pageOpen = arrived != null ||
        meal != null || ownMeal != null || planMeal != null || medicine != null || reminder != null || bodyOpen
    BackHandler(pageOpen || tab != 0) { if (pageOpen) close() else tab = 0 }
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (!pageOpen) {
                TabBar(tabs.map { (icon, label) -> icon to label(texts) }, tab) { tab = it }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            if (arrived != null) {
                IncomingPlanScreen(diary.plan, arrived.sent, model::dropIncoming) {
                    model.useIncoming(arrived.sent, today)
                    close()
                }
                return@Box
            }
            // What is being typed on the open page is kept while a plan that arrived is looked at.
            pages.SaveableStateProvider("pages") {
                when {
                    meal != null -> MealScreen(model, diary, date, meal, close)

                    ownMeal != null -> OwnMealScreen(model, diary, date, ownMeal, close)

                    planMeal != null -> PlanMealScreen(diary.plan, planMeal, { model.editPlan(today, it) }, close)

                    medicine != null -> MedicineScreen(model, diary, medicine, date, close)

                    reminder != null -> ReminderScreen(model, diary, reminder, close)

                    bodyOpen -> BodyScreen(model, diary, date, today, close)

                    tab == 0 -> TodayScreen(
                        model,
                        diary,
                        date,
                        today,
                        { dateText = it.toString() },
                        { mealId = it },
                        { medicineId = it },
                        { bodyOpen = true },
                        { tab = PLAN_TAB },
                        todayScroll,
                    )

                    tab == 1 -> ReportScreen(diary, date, today, { dateText = it.toString() }, model)

                    tab == 2 -> AnalysisScreen(diary, today, model::change) { bodyOpen = true }

                    tab == PLAN_TAB -> PlanScreen(model, diary, today, { medicineId = it }) { planMealId = it }

                    else -> SettingsScreen(diary, model::change, { reminderId = it }) { AccountSection(model) }
                }
            }
        }
    }
}

@Composable
fun Section(
    title: String?,
    modifier: Modifier = Modifier,
    sticker: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null || sticker != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    title?.let { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium) }
                    sticker?.invoke()
                }
            }
            content()
        }
    }
}
