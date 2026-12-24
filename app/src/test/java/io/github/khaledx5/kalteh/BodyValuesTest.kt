package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.BodyTest
import io.github.khaledx5.kalteh.domain.BodyValue
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.Sleep
import io.github.khaledx5.kalteh.domain.WeighEvery
import io.github.khaledx5.kalteh.domain.lastSleep
import io.github.khaledx5.kalteh.domain.parseBodyTest
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.domain.weightIsDue
import io.github.khaledx5.kalteh.domain.withBodyTest
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyValuesTest {
    private val date = LocalDate.of(2026, 12, 24)

    @Test
    fun `sleep may pass midnight`() {
        assertEquals(
            listOf(450, 480, 60),
            listOf(Sleep("23:30", "07:00"), Sleep(), Sleep("16:00", "17:00")).map {
                it.minutes
            },
        )
    }

    @Test
    fun `a new night starts from the last logged one`() {
        val night = Sleep("02:00", "10:00")
        val diary = Diary().withDay(date.minusDays(2)) { it.copy(sleep = listOf(night, Sleep("16:00", "17:00"))) }
        assertEquals(night, diary.lastSleep(date))
        assertEquals(Sleep(), diary.lastSleep(date.minusDays(2)))
    }

    @Test
    fun `the weight is due once a week or every day`() {
        val weekly = Diary().withDay(date) { it.copy(weight = 80.0) }
        assertFalse(weekly.weightIsDue(date.plusDays(6)))
        assertTrue(weekly.weightIsDue(date.plusDays(7)))
        val daily = weekly.copy(settings = Settings(weighEvery = WeighEvery.DAY))
        assertFalse(daily.weightIsDue(date))
        assertTrue(daily.weightIsDue(date.plusDays(1)))
    }

    @Test
    fun `an answer around the numbers is read and impossible values are left out`() {
        val answer = """Here: ```json
            {"DATE": "2026-12-20", "WEIGHT": 80.5, "BMI": "26,1", "FAT_PERCENT": 900, "BONE_KG": null, "NEW": [1]}
            ```"""
        val test = parseBodyTest(answer)!!
        assertEquals(LocalDate.of(2026, 12, 20), test.date)
        assertEquals(80.5, test.weight!!, 0.0)
        assertEquals(mapOf(BodyValue.BMI to 26.1), test.values)
    }

    @Test
    fun `an answer without numbers is refused`() {
        listOf("", "no", "{", "{}", "{oops}", """{"WEIGHT": null, "DATE": "x"}""").forEach {
            assertNull(it, parseBodyTest(it))
        }
    }

    @Test
    fun `a body test without a weight keeps the weight of the day`() {
        val values = mapOf(BodyValue.MUSCLE_KG to 55.0)
        val diary = Diary().withDay(date) { it.copy(weight = 80.0) }.withBodyTest(date, BodyTest(null, null, values))
        assertEquals(80.0, diary.day(date).weight!!, 0.0)
        val again = Json.decodeFromString(Diary.serializer(), Json.encodeToString(Diary.serializer(), diary))
        assertEquals(values, again.day(date).body)
        assertTrue(diary.texts.weightBefore(81.0, 80.0).contains("نزلت 1"))
    }

    @Test
    fun `a test saved on another day moves there`() {
        val before = date.minusDays(2)
        val diary = Diary().withDay(date) { it.copy(body = mapOf(BodyValue.BMI to 26.0)) }
            .withDay(before) { it.copy(weight = 81.0, body = mapOf(BodyValue.BONE_KG to 3.0)) }
            .withBodyTest(date, BodyTest(before, null, mapOf(BodyValue.BMI to 26.0)))
        assertTrue(diary.day(date).body.isEmpty())
        assertEquals(mapOf(BodyValue.BONE_KG to 3.0, BodyValue.BMI to 26.0), diary.day(before).body)
        assertEquals(81.0, diary.day(before).weight!!, 0.0)
    }
}
