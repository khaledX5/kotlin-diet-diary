package io.github.khaledx5.kalteh.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.SentPlan
import io.github.khaledx5.kalteh.domain.addedByHand
import io.github.khaledx5.kalteh.domain.newPlanPrompt
import io.github.khaledx5.kalteh.domain.parseNewPlan
import io.github.khaledx5.kalteh.domain.parsePlan
import io.github.khaledx5.kalteh.domain.planChanges
import io.github.khaledx5.kalteh.domain.planFileText
import io.github.khaledx5.kalteh.domain.replaced
import io.github.khaledx5.kalteh.domain.ruleLines
import io.github.khaledx5.kalteh.domain.sampleDay
import io.github.khaledx5.kalteh.domain.updatePrompt
import io.github.khaledx5.kalteh.domain.withAddedByHand
import java.time.LocalDate

private const val NO_WAY = -1
private const val FROM_PHOTO = 0
private const val FROM_FILE = 1
private const val WRITTEN = 2

const val PLAN_FILE = "diet-plan.json"
const val JSON_MIME = "application/json"

/** Where a food sits in the plan. */
data class FoodPlace(val meal: Int, val variant: Int, val slot: Int, val food: Int)

/** A plan that waits for the user's yes: a whole other one, or [isChange] of the one in use. */
data class Offer(val plan: Plan, val isChange: Boolean)

fun Plan.withFood(at: FoodPlace, food: Food) = copy(
    meals = meals.replaced(at.meal) { meal ->
        meal.copy(
            variants = meal.variants.replaced(at.variant) { variant ->
                variant.copy(
                    slots = variant.slots.replaced(at.slot) { slot ->
                        slot.copy(options = slot.options.replaced(at.food) { food })
                    },
                )
            },
        )
    },
)

@Composable
fun PlanScreen(
    model: AppViewModel,
    diary: Diary,
    today: LocalDate,
    onMedicine: (String) -> Unit,
    onPlanMeal: (String) -> Unit,
) {
    val texts = LocalTexts.current
    var offer by remember { mutableStateOf<Offer?>(null) }
    val use = { plan: Plan ->
        model.usePlan(plan, today)
        offer = null
        model.tell(texts.planUpdated)
    }
    offer?.takeIf { !it.isChange }?.let {
        val replaces = texts.replacesPlan.takeIf { diary.plan.meals.isNotEmpty() }
        val kept = diary.plan.addedByHand(texts)
        PlanPreview(it.plan, texts.checkPlanHint, replaces, { offer = null }, kept) { use(it.plan) }
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (diary.settings.tracking.medicine) MedicineList(diary.medicines, onMedicine)
        if (diary.settings.tracking.food) {
            FoodPlan(model, diary, today, onPlanMeal) {
                offer = it.copy(plan = it.plan.withAddedByHand(diary.plan))
            }
        }
    }
    offer?.takeIf { it.isChange }?.let { (plan) ->
        ChangesDialog(planChanges(diary.plan, plan, texts), { offer = null }) { use(plan) }
    }
}

@Composable
private fun FoodPlan(
    model: AppViewModel,
    diary: Diary,
    today: LocalDate,
    onPlanMeal: (String) -> Unit,
    onOffer: (Offer) -> Unit,
) {
    val texts = LocalTexts.current
    val hasPlan = diary.plan.meals.isNotEmpty()
    var editing by remember { mutableStateOf<Pair<FoodPlace, Food>?>(null) }
    Text(texts.doctorsPlan, style = MaterialTheme.typography.headlineMedium)
    AddPlanSection(model, diary, { onPlanMeal(newId()) }, onOffer)
    diary.doctor?.name?.takeIf { it.isNotBlank() }?.let {
        Text(texts.doctor.from(it), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    diary.previousPlan?.let { old ->
        Section(null) {
            Text(texts.lastChange(diary.planDate))
            QuietButton({
                onOffer(Offer(old, isChange = hasPlan))
            }, icon = R.drawable.ic_undo) { Text(texts.restorePlan) }
        }
    }
    if (hasPlan) {
        SharePlanSection(model)
        PlanNotes(diary.plan.notes)
        Text(texts.tapToEdit, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PlanList(diary.plan, onPlanMeal) { place, food -> editing = place to food }
        LineButton({
            onPlanMeal(newId())
        }, Modifier.fillMaxWidth(), icon = R.drawable.ic_add) { Text(texts.addPlanMeal) }
    }
    editing?.let { (place, food) ->
        FoodDialog(food, { editing = null }) { changed ->
            model.editPlan(today) { it.withFood(place, changed) }
            editing = null
        }
    }
}

@Composable
private fun AddPlanSection(model: AppViewModel, diary: Diary, onWrite: () -> Unit, onOffer: (Offer) -> Unit) {
    val texts = LocalTexts.current
    val hasPlan = diary.plan.meals.isNotEmpty()
    // Saved, because sending the photo leaves the app for a while.
    var way by rememberSaveable { mutableIntStateOf(if (hasPlan) NO_WAY else FROM_PHOTO) }
    Section(if (hasPlan) texts.changePlan else texts.addPlan) {
        if (!hasPlan) Text(texts.noPlanHint)
        Choices(texts.planWays, way) { way = if (it == way) NO_WAY else it }
        when (way) {
            FROM_PHOTO -> PlanFromPhoto(model, diary.plan, onOffer)

            FROM_FILE -> {
                val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    uri?.let { model.readFile(it) }
                }
                val context = LocalContext.current
                Text(texts.doctor.linkHint)
                MainButton({
                    model.readLink(clipboardText(context))
                }, icon = R.drawable.ic_paste) { Text(texts.doctor.pasteLink) }
                Text(texts.fileHint)
                // Chat apps save the file under all kinds of types, so none is left out here.
                SoftButton({ pick.launch(arrayOf("*/*")) }, icon = R.drawable.ic_file) { Text(texts.pickFile) }
            }

            WRITTEN -> {
                Text(texts.writeHint)
                MainButton(onWrite, icon = R.drawable.ic_add) { Text(texts.addPlanMeal) }
            }
        }
    }
}

@Composable
fun PlanFromPhoto(model: AppViewModel, current: Plan, onOffer: (Offer) -> Unit) {
    val texts = LocalTexts.current
    val hasPlan = current.meals.isNotEmpty()
    var changing by rememberSaveable { mutableStateOf(false) }
    if (hasPlan) Choices(texts.photoOf, if (changing) 1 else 0) { changing = it == 1 }
    val isChange = hasPlan && changing
    val prompt = if (isChange) updatePrompt(current) else newPlanPrompt()
    PhotoReading(model, PhotoKind.PLAN, prompt, texts.stepPhoto, texts.pasteAnswer) { answer ->
        (if (isChange) parsePlan(answer, texts) else parseNewPlan(answer, texts)).fold(
            {
                if (planChanges(current, it.withAddedByHand(current), texts).isEmpty()) {
                    model.tell(texts.noChanges)
                } else {
                    onOffer(Offer(it, isChange))
                }
            },
            { model.tell(it.message) },
        )
    }
}

@Composable
private fun SharePlanSection(model: AppViewModel) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    Section(null) {
        Text(texts.sharePlanHint)
        SoftButton({
            model.writeFile(PLAN_FILE, { planFileText(SentPlan(model.diary.value.plan)) }) {
                shareFiles(context, listOf(it), JSON_MIME, texts.sharePlan)
            }
        }, icon = R.drawable.ic_share) { Text(texts.sharePlan) }
    }
}

@Composable
fun PlanNotes(notes: List<String>) {
    if (notes.isEmpty()) return
    Section(LocalTexts.current.planNotes) { notes.forEach { Text("• $it") } }
}

@Composable
fun KeptByHand(kept: List<String>) {
    if (kept.isEmpty()) return
    Section(LocalTexts.current.keptByHand) { kept.forEach { Text("• $it") } }
}

/** Without [onMeal] and [onFood] it is only for reading. */
@Composable
fun PlanList(plan: Plan, onMeal: ((String) -> Unit)?, onFood: ((FoodPlace, Food) -> Unit)?) {
    val texts = LocalTexts.current
    plan.meals.forEachIndexed { m, meal ->
        val edit = onMeal?.let { open ->
            @Composable {
                SoftButton({ open(meal.id) }, icon = R.drawable.ic_edit) { Text(texts.edit) }
            }
        }
        Section("${texts.plan(meal.name)}: ${texts.mealTime(meal)}", sticker = edit) {
            meal.variants.forEachIndexed { v, variant ->
                if (meal.variants.size > 1) Text(texts.plan(variant.name), style = MaterialTheme.typography.titleSmall)
                variant.slots.forEachIndexed { s, slot ->
                    Text(texts.slotNeed(slot), color = MaterialTheme.colorScheme.secondary)
                    slot.options.forEachIndexed { f, food ->
                        FoodRow(food, onFood?.let { open -> { open(FoodPlace(m, v, s, f), food) } })
                    }
                }
            }
        }
    }
}

/** The whole plan as it will look, before it takes the place of another. */
@Composable
fun PlanPreview(
    plan: Plan,
    hint: String,
    replaces: String?,
    onClose: () -> Unit,
    kept: List<String> = emptyList(),
    onUse: () -> Unit,
) {
    val texts = LocalTexts.current
    val sample = remember(plan) { sampleDay(plan) }
    BackHandler(onBack = onClose)
    FormScreen(texts.checkPlan, onClose, canSave = true, onUse) {
        Text(hint)
        replaces?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
        KeptByHand(kept)
        DayPlate(plan.meals, sample, onMeal = null)
        PlanNotes(plan.notes)
        PlanList(plan, onMeal = null, onFood = null)
        Section(texts.rules) { ruleLines(plan.rules, texts).values.forEach { Text(it) } }
    }
}

@Composable
private fun ChangesDialog(changes: List<String>, onClose: () -> Unit, onUse: () -> Unit) {
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.checkChanges) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                changes.forEach { Text(it) }
            }
        },
        confirmButton = { MainButton(onUse) { Text(texts.apply) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}
