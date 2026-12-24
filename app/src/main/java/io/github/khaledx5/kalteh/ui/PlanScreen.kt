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
import io.github.khaledx5.kalteh.domain.updatePrompt
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val weekDays = listOf(
    DayOfWeek.SATURDAY to "السبت",
    DayOfWeek.SUNDAY to "الأحد",
    DayOfWeek.MONDAY to "الاتنين",
    DayOfWeek.TUESDAY to "التلات",
    DayOfWeek.WEDNESDAY to "الأربع",
    DayOfWeek.THURSDAY to "الخميس",
    DayOfWeek.FRIDAY to "الجمعة",
)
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
fun PlanScreen(model: AppViewModel, diary: Diary, today: LocalDate) {
    var offered by remember { mutableStateOf<Plan?>(null) }
    var editing by remember { mutableStateOf<Pair<FoodPlace, Food>?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("نظام الدكتورة", style = MaterialTheme.typography.headlineMedium)
        Section("يوم المتابعة") {
            Text("الأسبوع في التقرير بيبدأ منه، واليوم اللي قبله من غير سوبر ماركت.")
            Choices(weekDays.map { it.second }, weekDays.indexOfFirst { it.first == diary.checkupDay }) { i ->
                model.change { it.copy(checkupDay = weekDays[i].first) }
            }
        }
        UpdateSection(model, diary) { offered = it }
        diary.previousPlan?.let { old ->
            Section(null) {
                Text("آخر تعديل للنظام: ${diary.planDate}")
                TextButton({ offered = old }) { Text("رجّع النظام اللي قبله") }
            }
        }
        Text("دوس على أي صنف عشان تعدّله", color = MaterialTheme.colorScheme.onSurfaceVariant)
        PlanList(diary.plan) { place, food -> editing = place to food }
    }
    offered?.let { plan ->
        ChangesDialog(planChanges(diary.plan, plan), { offered = null }) {
            model.usePlan(plan, today)
            offered = null
            model.tell("النظام اتحدّث")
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
    val context = LocalContext.current
    val stamp by model.photo.collectAsStateWithLifecycle()
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(model::keepPhoto) }
    val photo by produceState<Bitmap?>(null, stamp) {
        value = if (stamp == null) null else withContext(Dispatchers.IO) { decode(model.photoFile) }
    }
    Section("الدكتورة عدّلت النظام؟") {
        Text("1. اختار صورة الورقة الجديدة.")
        FilledTonalButton({ pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(if (photo == null) "اختار الصورة" else "غيّر الصورة")
        }
        photo?.let {
            Image(
                it.asImageBitmap(),
                "ورقة الدكتورة",
                Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentScale = ContentScale.Fit,
            )
        }
        Text("2. ابعتها لتطبيق بيقرا الصور. لو الطلب ماوصلش مع الصورة، الصقه هناك لأنه منسوخ.")
        FilledTonalButton({ sendPhoto(context, model.photoFile, updatePrompt(diary.plan)) }, enabled = photo != null) {
            Text("ابعت الصورة والطلب")
        }
        Text("3. انسخ رده كله، وارجع هنا. هتشوف التعديلات قبل ما تتطبق.")
        Button({
            parsePlan(clipboardText(context)).fold(
                {
                    if (planChanges(
                            diary.plan,
                            it,
                        ).isEmpty()
                    ) {
                        model.tell("مفيش أي تغيير عن النظام الحالي.")
                    } else {
                        onPlan(it)
                    }
                },
                { model.tell(it.message) },
            )
        }) { Text("الصق الرد وحدّث النظام") }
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

private fun sendPhoto(context: Context, photo: File, prompt: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("الطلب", prompt))
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", photo)
    val send = Intent(Intent.ACTION_SEND).setType("image/*")
        .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, prompt)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(send, "ابعت الصورة"))
}

@Composable
private fun PlanList(plan: Plan, onFood: (FoodPlace, Food) -> Unit) {
    plan.meals.forEachIndexed { m, meal ->
        Section("${meal.name}: ${meal.time}") {
            meal.variants.forEachIndexed { v, variant ->
                if (meal.variants.size > 1) Text(variant.name, style = MaterialTheme.typography.titleSmall)
                variant.slots.forEachIndexed { s, slot ->
                    Text("${slot.name} (المطلوب ${slot.need})", color = MaterialTheme.colorScheme.secondary)
                    slot.options.forEachIndexed { f, food ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                onFood(FoodPlace(m, v, s, f), food)
                            }.padding(vertical = 8.dp),
                            Arrangement.SpaceBetween,
                            Alignment.CenterVertically,
                        ) {
                            Text(food.name, Modifier.weight(1f))
                            Text(food.amount + if (food.pending) " • مستني" else "")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangesDialog(changes: List<String>, onClose: () -> Unit, onUse: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("راجع التعديلات على الورقة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                changes.forEach { Text(it) }
            }
        },
        confirmButton = { Button(onUse) { Text("طبّق") } },
        dismissButton = { TextButton(onClose) { Text("إلغاء") } },
    )
}

@Composable
private fun FoodDialog(food: Food, onClose: () -> Unit, onSave: (Food) -> Unit) {
    var name by remember { mutableStateOf(food.name) }
    var amount by remember { mutableStateOf(food.amount) }
    var pending by remember { mutableStateOf(food.pending) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("تعديل الصنف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("الصنف") })
                OutlinedTextField(amount, { amount = it }, label = { Text("الكمية") })
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("مستني تأكيد الدكتورة")
                    Switch(pending, { pending = it })
                }
            }
        },
        confirmButton = {
            Button(
                { onSave(food.copy(name = name.trim(), amount = amount.trim(), pending = pending)) },
                enabled = name.isNotBlank() && amount.isNotBlank(),
            ) { Text("احفظ") }
        },
        dismissButton = { TextButton(onClose) { Text("إلغاء") } },
    )
}
