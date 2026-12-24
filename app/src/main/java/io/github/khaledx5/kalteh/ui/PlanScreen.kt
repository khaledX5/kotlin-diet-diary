package io.github.khaledx5.kalteh.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.parsePlan
import io.github.khaledx5.kalteh.domain.planChanges
import io.github.khaledx5.kalteh.domain.steppedAmount
import io.github.khaledx5.kalteh.domain.updatePrompt
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PHOTO_MAX_SIDE = 1600

/** Where a food sits in the plan. */
private data class FoodPlace(val meal: Int, val variant: Int, val slot: Int, val food: Int)

private fun <T> List<T>.replaced(index: Int, change: (T) -> T) = mapIndexed { i, v -> if (i == index) change(v) else v }

private fun Plan.withFood(at: FoodPlace, food: Food) = copy(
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
fun PlanScreen(model: AppViewModel, diary: Diary, today: LocalDate, onMedicine: (String) -> Unit) {
    val texts = LocalTexts.current
    var offered by remember { mutableStateOf<Plan?>(null) }
    var editing by remember { mutableStateOf<Pair<FoodPlace, Food>?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (diary.settings.tracking.medicine) MedicineList(diary.medicines, onMedicine)
        if (!diary.settings.tracking.food) return@Column
        Text(texts.doctorsPlan, style = MaterialTheme.typography.headlineMedium)
        UpdateSection(model, diary) { offered = it }
        diary.previousPlan?.let { old ->
            Section(null) {
                Text(texts.lastChange(diary.planDate))
                TextButton({ offered = old }) { Text(texts.restorePlan) }
            }
        }
        Text(texts.tapToEdit, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PlanList(diary.plan) { place, food -> editing = place to food }
    }
    offered?.let { plan ->
        ChangesDialog(planChanges(diary.plan, plan, texts), { offered = null }) {
            model.usePlan(plan, today)
            offered = null
            model.tell(texts.planUpdated)
        }
    }
    editing?.let { (place, food) ->
        FoodDialog(food, { editing = null }) {
            model.usePlan(diary.plan.withFood(place, it), today)
            editing = null
        }
    }
}

@Composable
private fun UpdateSection(model: AppViewModel, diary: Diary, onPlan: (Plan) -> Unit) {
    val texts = LocalTexts.current
    val context = LocalContext.current
    val stamp by model.photo.collectAsStateWithLifecycle()
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(model::keepPhoto) }
    val photo by produceState<Bitmap?>(null, stamp) {
        value = if (stamp == null) null else withContext(Dispatchers.IO) { decode(model.photoFile) }
    }
    Section(texts.planChanged) {
        Text(texts.stepPhoto)
        FilledTonalButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(if (photo == null) texts.pickPhoto else texts.changePhoto)
        }
        photo?.let {
            Image(
                it.asImageBitmap(),
                texts.sheetPhoto,
                Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentScale = ContentScale.Fit,
            )
        }
        Text(texts.stepSend)
        FilledTonalButton(
            { sendPhoto(context, model.photoFile, updatePrompt(diary.plan), texts.sendPhoto) },
            enabled =
                photo != null,
        ) {
            Text(texts.sendPhoto)
        }
        Text(texts.stepPaste)
        Button({
            parsePlan(clipboardText(context), texts).fold(
                {
                    if (planChanges(diary.plan, it, texts).isEmpty()) {
                        model.tell(texts.noChanges)
                    } else {
                        onPlan(it)
                    }
                },
                { model.tell(it.message) },
            )
        }) { Text(texts.pasteAnswer) }
    }
}

private fun decode(file: File): Bitmap? = try {
    if (android.os.Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val side = maxOf(info.size.width, info.size.height)
            decoder.setTargetSampleSize((side / PHOTO_MAX_SIDE).coerceAtLeast(1))
        }
    } else {
        android.graphics.BitmapFactory.decodeFile(
            file.path,
            android.graphics.BitmapFactory.Options().apply {
                inSampleSize =
                    2
            },
        )
    }
} catch (_: IOException) {
    null
}

private fun clipboardText(context: Context): String = context.getSystemService(ClipboardManager::class.java).primaryClip
    ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()

private fun sendPhoto(context: Context, photo: File, prompt: String, title: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(title, prompt))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", photo)
    val send = Intent(Intent.ACTION_SEND).setType("image/*")
        .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, prompt)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, title))
}

@Composable
private fun PlanList(plan: Plan, onFood: (FoodPlace, Food) -> Unit) {
    val texts = LocalTexts.current
    plan.meals.forEachIndexed { m, meal ->
        Section("${texts.plan(meal.name)}: ${texts.mealTime(meal)}") {
            meal.variants.forEachIndexed { v, variant ->
                if (meal.variants.size > 1) Text(texts.plan(variant.name), style = MaterialTheme.typography.titleSmall)
                variant.slots.forEachIndexed { s, slot ->
                    Text(texts.slotNeed(slot), color = MaterialTheme.colorScheme.secondary)
                    slot.options.forEachIndexed { f, food ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                onFood(FoodPlace(m, v, s, f), food)
                            }.padding(vertical = 8.dp),
                            Arrangement.SpaceBetween,
                            Alignment.CenterVertically,
                        ) {
                            Text(texts.plan(food.name), Modifier.weight(1f))
                            Text(texts.plan(food.amount) + if (food.pending) texts.waiting else "")
                        }
                    }
                }
            }
        }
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
        confirmButton = { Button(onUse) { Text(texts.apply) } },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}

@Composable
private fun FoodDialog(food: Food, onClose: () -> Unit, onSave: (Food) -> Unit) {
    val texts = LocalTexts.current
    var name by remember { mutableStateOf(food.name) }
    var amount by remember { mutableStateOf(food.amount) }
    var pending by remember { mutableStateOf(food.pending) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(texts.editFood) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(texts.foodName) })
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val less = steppedAmount(amount, -1)
                    val more = steppedAmount(amount, 1)
                    StepButton("−", texts.less(texts.foodAmount), less != null) { less?.let { amount = it } }
                    OutlinedTextField(
                        amount,
                        { amount = it },
                        Modifier.weight(1f),
                        label = { Text(texts.foodAmount) },
                    )
                    StepButton("+", texts.more(texts.foodAmount), more != null) { more?.let { amount = it } }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(texts.waitsForAnswer)
                    Switch(pending, { pending = it })
                }
            }
        },
        confirmButton = {
            Button(
                { onSave(food.copy(name = name.trim(), amount = amount.trim(), pending = pending)) },
                enabled = name.isNotBlank() && amount.isNotBlank(),
            ) { Text(texts.save) }
        },
        dismissButton = { TextButton(onClose) { Text(texts.cancel) } },
    )
}
