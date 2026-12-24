package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.diaryDate
import io.github.khaledx5.kalteh.domain.isOwnMeal
import java.time.LocalDate
import java.time.LocalDateTime

private const val PLAN_TAB = 3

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
    Crossfade(loading, label = "loading") { if (it) LoadingScreen { loading = false } else MainScreens(model) }
}

@Composable
private fun MainScreens(model: AppViewModel) {
    val texts = LocalTexts.current
    val diary by model.diary.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(diaryDate(LocalDateTime.now())) }
    var dateText by rememberSaveable { mutableStateOf(today.toString()) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var mealId by rememberSaveable { mutableStateOf<String?>(null) }
    var planMealId by rememberSaveable { mutableStateOf<String?>(null) }
    var medicineId by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderId by rememberSaveable { mutableStateOf<String?>(null) }
    var bodyOpen by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.parse(dateText)
    val snack = remember { SnackbarHostState() }
    val todayScroll = rememberScrollState()

    // The app can stay open for days: follow the new day unless an older one was picked on purpose.
    LifecycleResumeEffect(Unit) {
        val now = diaryDate(LocalDateTime.now())
        if (now != today) {
            if (dateText == today.toString()) dateText = now.toString()
            today = now
        }
        onPauseOrDispose { }
    }
    LaunchedEffect(message) {
        message?.let {
            snack.showSnackbar(it)
            model.tell(null)
        }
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
    val pageOpen =
        meal != null || ownMeal != null || planMeal != null || medicine != null || reminder != null || bodyOpen
    BackHandler(pageOpen || tab != 0) { if (pageOpen) close() else tab = 0 }
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (!pageOpen) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    tabs.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(tab == i, {
                            tab = i
                        }, { Icon(painterResource(icon), null) }, label = { Text(label(texts)) })
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when {
                meal != null -> MealScreen(model, diary, date, meal, close)

                ownMeal != null -> OwnMealScreen(model, diary, date, ownMeal, close)

                planMeal != null -> PlanMealScreen(model, diary, planMeal, today, close)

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

                tab == 1 -> ReportScreen(diary, date, today, { dateText = it.toString() }, model::tell)

                tab == 2 -> AnalysisScreen(diary, today, model::change) { bodyOpen = true }

                tab == PLAN_TAB -> PlanScreen(model, diary, today, { medicineId = it }) { planMealId = it }

                else -> SettingsScreen(diary, model::change) { reminderId = it }
            }
        }
    }
}

@Composable
fun Section(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            content()
        }
    }
}
