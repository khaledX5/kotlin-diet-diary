package io.github.khaledx5.kalteh.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val MINUTES_IN_HOUR = 60
private const val MINUTES_IN_DAY = 24 * MINUTES_IN_HOUR
private const val DAYS_IN_WEEK = 7L
private const val WEIGHT = "WEIGHT"
private const val DATE = "DATE"
val weightRange = 30.0..300.0

/** One stretch of sleep that ended on its diary day. */
@Serializable
data class Sleep(val from: String = "00:00", val to: String = "08:00") {
    val minutes: Int
        get() = LocalTime.parse(from).let { start ->
            val end = LocalTime.parse(to)
            Math.floorMod(
                (end.hour - start.hour) * MINUTES_IN_HOUR + end.minute - start.minute,
                MINUTES_IN_DAY,
            )
        }
}

/** The usual hours are most likely those of the last logged night. */
fun Diary.lastSleep(date: LocalDate): Sleep =
    days.filterKeys { LocalDate.parse(it) < date }.filterValues { it.sleep.isNotEmpty() }
        .maxByOrNull { it.key }?.value?.sleep?.first() ?: Sleep()

enum class WeighEvery { DAY, WEEK }

fun Diary.weightIsDue(date: LocalDate): Boolean {
    val days = if (settings.weighEvery == WeighEvery.DAY) 1L else DAYS_IN_WEEK
    return (0L until days).none { day(date.minusDays(it)).weight != null }
}

/** What a body scale prints beside the weight, with the values that can be true. */
enum class BodyValue(val range: ClosedFloatingPointRange<Double>, val step: Double, val start: Double) {
    BMI(10.0..80.0, 0.1, 25.0),
    FAT_PERCENT(2.0..75.0, 0.1, 25.0),
    BELLY_FAT(1.0..60.0, 1.0, 8.0),
    WATER_PERCENT(20.0..80.0, 0.1, 50.0),
    MUSCLE_KG(10.0..150.0, 0.1, 50.0),
    BONE_KG(0.5..10.0, 0.1, 3.0),
    DAILY_CALORIES(500.0..6000.0, 10.0, 1800.0),
}

data class BodyTest(val date: LocalDate?, val weight: Double?, val values: Map<BodyValue, Double>)

/** A test opened on one day and saved on another moves there, beside what that day already has. */
fun Diary.withBodyTest(openedOn: LocalDate, test: BodyTest): Diary {
    val date = test.date ?: openedOn
    val rest = if (date == openedOn) this else withDay(openedOn) { it.copy(body = emptyMap()) }
    return rest.withDay(date) {
        val before = if (date == openedOn) emptyMap() else it.body
        it.copy(weight = test.weight ?: it.weight, body = before + test.values)
    }
}

/** Goes with the photo to an app that can read pictures; the scale's paper is often in Arabic. */
val bodyPrompt = """
    الصورة دي نتيجة جهاز قياس الجسم أو ميزان. اقرا الأرقام ورجّع JSON بس، من غير أي كلام تاني، بالشكل ده:
    {"$DATE": "2026-01-31", "$WEIGHT": 0, "BMI": 0, "FAT_PERCENT": 0, "BELLY_FAT": 0, "WATER_PERCENT": 0, "MUSCLE_KG": 0, "BONE_KG": 0, "DAILY_CALORIES": 0}
    - $WEIGHT الوزن الحالي بالكيلو، مش الوزن المثالي.
    - BMI مؤشر كتلة الجسم، وBELLY_FAT دهون منطقة البطن.
    - DAILY_CALORIES الطاقة اللي الجسم بيستهلكها في اليوم من غير رياضة، مش الرقم المثالي ولا المقترح.
    - خد الرقم المقاس نفسه، مش المدى الطبيعي اللي بين قوسين.
    - أي قيمة مش موجودة أو مش واضحة خلّيها null، وماتخمّنش.
""".trimIndent()

/** Values that cannot be true are left out; null when nothing usable is there. */
fun parseBodyTest(answer: String): BodyTest? {
    val from = answer.indexOf('{')
    val to = answer.lastIndexOf('}')
    if (from < 0 || to < from) return null
    val fields = try {
        Json.parseToJsonElement(answer.substring(from, to + 1)) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: return null
    val text = { key: String -> (fields[key] as? JsonPrimitive)?.contentOrNull }
    val number = { key: String, range: ClosedFloatingPointRange<Double> ->
        text(key)?.let(::typedNumber)?.takeIf(range::contains)
    }
    val date = try {
        text(DATE)?.let(LocalDate::parse)
    } catch (_: DateTimeParseException) {
        null
    }
    val values = BodyValue.entries.mapNotNull { value -> number(value.name, value.range)?.let { value to it } }.toMap()
    val weight = number(WEIGHT, weightRange)
    return BodyTest(date, weight, values).takeIf { weight != null || values.isNotEmpty() }
}
