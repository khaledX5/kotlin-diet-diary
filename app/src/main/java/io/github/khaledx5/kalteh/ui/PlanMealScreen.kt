package io.github.khaledx5.kalteh.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.khaledx5.kalteh.R
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Meal
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Slot
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.domain.replaced
import io.github.khaledx5.kalteh.domain.typedFoods
import io.github.khaledx5.kalteh.domain.withMeal
import io.github.khaledx5.kalteh.domain.withoutMeal
import java.time.LocalTime
import kotlinx.serialization.json.Json

private const val NEW_START = "09:00"
private const val NEW_END = "09:30"
private const val NEW_AMOUNT = "1"
private const val MANY_FOODS_LINES = 5
private val needRange = 1..20

/** A meal takes long to type, so turning the phone must not lose it. */
private val mealSaver = Saver<Meal, String>(
    { Json.encodeToString(Meal.serializer(), it) },
    { Json.decodeFromString(Meal.serializer(), it) },
)

/** The food that is open in its dialog: [food] is null for a new one. */
private data class OpenFood(val slot: Int, val food: Food?)

private fun newVariant(name: String) = Variant(newId(), name, listOf(newSlot()))

private fun newSlot() = Slot(newId(), "", 1, emptyList())

private fun Slot.withFood(food: Food) = copy(
    options = if (options.any { it.id == food.id }) {
        options.map { if (it.id == food.id) food else it }
    } else {
        options + food
    },
)

private val Meal.isFinished
    get() = name.isNotBlank() && variants.all { variant ->
        variant.name.isNotBlank() && variant.slots.isNotEmpty() &&
            variant.slots.all { it.name.isNotBlank() && it.options.isNotEmpty() }
    }

private fun Meal.trimmed() = copy(
    name = name.trim(),
    variants = variants.map { v ->
        v.copy(name = v.name.trim(), slots = v.slots.map { it.copy(name = it.name.trim()) })
    },
)

/** One meal of the plan, written or changed by hand. Nothing is kept before it is saved. */
@Composable
fun PlanMealScreen(plan: Plan, id: String, onPlan: ((Plan) -> Plan) -> Unit, onDone: () -> Unit) {
    val texts = LocalTexts.current
    val saved = plan.meals.find { it.id == id }
    var meal by rememberSaveable(stateSaver = mealSaver) {
        mutableStateOf(
            saved ?: Meal(id, "", NEW_START, NEW_END, listOf(newVariant(texts.variantNumber(1))), byHand = true),
        )
    }
    var shown by rememberSaveable { mutableIntStateOf(0) }
    var openFood by remember { mutableStateOf<OpenFood?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val variant = meal.variants[shown]
    val changeVariant = { edit: (Variant) -> Variant ->
        meal = meal.copy(variants = meal.variants.replaced(shown, edit))
    }
    val changeSlot = { index: Int, edit: (Slot) -> Slot ->
        changeVariant { it.copy(slots = it.slots.replaced(index, edit)) }
    }
    FormScreen(
        if (saved == null) texts.newPlanMeal else texts.plan(saved.name),
        onDone,
        meal.isFinished,
        {
            onPlan { it.withMeal(meal.trimmed()) }
            onDone()
        },
        texts.deletePlanMeal.takeIf { saved != null },
        { deleting = true },
        art = titleArt(variant),
    ) {
        MealHead(meal) { meal = it }
        VariantPicker(meal, shown, { shown = it }, { changeVariant { v -> v.copy(name = it) } }, {
            meal = meal.copy(variants = meal.variants + newVariant(texts.variantNumber(meal.variants.size + 1)))
            shown = meal.variants.lastIndex
        }) {
            val left = meal.variants - variant
            shown = 0
            meal = meal.copy(variants = left)
        }
        Text(texts.slotHint, color = MaterialTheme.colorScheme.onSurfaceVariant)
        variant.slots.forEachIndexed { i, slot ->
            SlotEditor(slot, { changed -> changeSlot(i) { changed } }, { openFood = OpenFood(i, it) }) {
                changeVariant { it.copy(slots = it.slots - slot) }
            }
        }
        SoftButton(
            { changeVariant { it.copy(slots = it.slots + newSlot()) } },
            Modifier.fillMaxWidth(),
            icon = R.drawable.ic_add,
        ) { Text(texts.addSlot) }
    }
    openFood?.let { (slot, food) ->
        val delete = {
            changeSlot(slot) { it.copy(options = it.options.filterNot { old -> old.id == food?.id }) }
            openFood = null
        }
        FoodDialog(
            food ?: Food(newId(), "", NEW_AMOUNT, byHand = true),
            { openFood = null },
            delete.takeIf {
                food !=
                    null
            },
        ) {
            changeSlot(slot) { old -> old.withFood(it) }
            openFood = null
        }
    }
    if (deleting) {
        DeleteMealDialog({ deleting = false }) {
            onPlan { it.withoutMeal(id) }
            onDone()
        }
    }
}

@Composable
private fun MealHead(meal: Meal, onMeal: (Meal) -> Unit) {
    val texts = LocalTexts.current
    Section(texts.mealName) {
        OutlinedTextField(meal.name, { onMeal(meal.copy(name = it)) }, Modifier.fillMaxWidth(), singleLine = true)
        Choices(texts.usualMeals, texts.usualMeals.indexOf(meal.name)) {
            onMeal(meal.copy(name = texts.usualMeals[it]))
        }
        TimeStepper(texts.mealFrom, LocalTime.parse(meal.start)) { onMeal(meal.copy(start = it.toString())) }
        TimeStepper(texts.mealTo, LocalTime.parse(meal.end)) { onMeal(meal.copy(end = it.toString())) }
    }
}

@Composable
private fun VariantPicker(
    meal: Meal,
    shown: Int,
    onShow: (Int) -> Unit,
    onName: (String) -> Unit,
    onAdd: () -> Unit,
    onDelete: () -> Unit,
) {
    val texts = LocalTexts.current
    if (meal.variants.size > 1) {
        Choices(meal.variants.map { texts.plan(it.name) }, shown, onShow)
        OutlinedTextField(
            meal.variants[shown].name,
            onName,
            Modifier.fillMaxWidth(),
            label = { Text(texts.variantName) },
            singleLine = true,
        )
        QuietButton(onDelete, isDanger = true) { Text(texts.deleteVariant) }
    }
    LineButton(onAdd, Modifier.fillMaxWidth(), icon = R.drawable.ic_add) { Text(texts.addVariant) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotEditor(slot: Slot, onSlot: (Slot) -> Unit, onFood: (Food?) -> Unit, onDelete: () -> Unit) {
    val texts = LocalTexts.current
    var typingMany by remember { mutableStateOf(false) }
    if (typingMany) {
        ManyFoodsDialog({ typingMany = false }) {
            onSlot(slot.copy(options = slot.options + it))
            typingMany = false
        }
    }
    Section(null) {
        OutlinedTextField(
            slot.name,
            { onSlot(slot.copy(name = it)) },
            Modifier.fillMaxWidth(),
            label = { Text(texts.slotName) },
            singleLine = true,
        )
        CountStepper(texts.slotNeeded, slot.need, needRange) { onSlot(slot.copy(need = it)) }
        slot.options.forEach { FoodRow(it) { onFood(it) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LineButton({ onFood(null) }, icon = R.drawable.ic_add) { Text(texts.addFood) }
            QuietButton(onDelete, isDanger = true) { Text(texts.deleteSlot) }
            QuietButton({ typingMany = true }, icon = R.drawable.ic_add) { Text(texts.doctor.manyFoods) }
        }
    }
}

@Composable
private fun ManyFoodsDialog(onClose: () -> Unit, onFoods: (List<Food>) -> Unit) {
    val texts = LocalTexts.current
    var typed by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.doctor.manyFoods) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(texts.doctor.manyFoodsHint)
                OutlinedTextField(typed, { typed = it }, Modifier.fillMaxWidth(), minLines = MANY_FOODS_LINES)
            }
        },
        confirmButton = {
            MainButton({
                onFoods(typedFoods(typed, ::newId).map { it.copy(byHand = true) })
            }, enabled = typed.isNotBlank()) { Text(texts.doctor.add) }
        },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}

@Composable
fun FoodRow(food: Food, onOpen: (() -> Unit)?) {
    val texts = LocalTexts.current
    Row(
        Modifier.fillMaxWidth()
            .then(if (onOpen == null) Modifier else Modifier.clickable(onClickLabel = texts.edit, onClick = onOpen))
            .padding(vertical = 8.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Text(texts.plan(food.name), Modifier.weight(1f))
        Text(
            texts.plan(food.amount) + if (food.pending) texts.waiting else "",
            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.small)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
        )
        if (onOpen != null) {
            Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(18.dp), MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
private fun DeleteMealDialog(onClose: () -> Unit, onDelete: () -> Unit) {
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.deletePlanMeal) },
        text = { Text(texts.deletePlanMealHint) },
        confirmButton = { MainButton(onDelete) { Text(texts.delete) } },
        dismissButton = { QuietButton(onClose) { Text(texts.cancel) } },
    )
}
