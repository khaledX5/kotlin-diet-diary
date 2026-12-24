package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.APP_LINK
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.DoctorRef
import io.github.khaledx5.kalteh.domain.DoseLog
import io.github.khaledx5.kalteh.domain.DoseUnit
import io.github.khaledx5.kalteh.domain.Language
import io.github.khaledx5.kalteh.domain.MealLog
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.Role
import io.github.khaledx5.kalteh.domain.Rules
import io.github.khaledx5.kalteh.domain.SentPlan
import io.github.khaledx5.kalteh.domain.Settings
import io.github.khaledx5.kalteh.domain.SharedDays
import io.github.khaledx5.kalteh.domain.Subscription
import io.github.khaledx5.kalteh.domain.Texts
import io.github.khaledx5.kalteh.domain.Tracking
import io.github.khaledx5.kalteh.domain.checkedPlan
import io.github.khaledx5.kalteh.domain.daysLeft
import io.github.khaledx5.kalteh.domain.defaultPlan
import io.github.khaledx5.kalteh.domain.diary
import io.github.khaledx5.kalteh.domain.estimatedCalories
import io.github.khaledx5.kalteh.domain.hasUnsentChanges
import io.github.khaledx5.kalteh.domain.newDiary
import io.github.khaledx5.kalteh.domain.planLink
import io.github.khaledx5.kalteh.domain.planResults
import io.github.khaledx5.kalteh.domain.readPlanLink
import io.github.khaledx5.kalteh.domain.readSharedDays
import io.github.khaledx5.kalteh.domain.renewedEnd
import io.github.khaledx5.kalteh.domain.report
import io.github.khaledx5.kalteh.domain.sentPlan
import io.github.khaledx5.kalteh.domain.sharedDays
import io.github.khaledx5.kalteh.domain.sharedDaysText
import io.github.khaledx5.kalteh.domain.starterPlan
import io.github.khaledx5.kalteh.domain.subscription
import io.github.khaledx5.kalteh.domain.typedFoods
import io.github.khaledx5.kalteh.domain.withSentPlan
import io.github.khaledx5.kalteh.domain.withShared
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DoctorTest {
    private val texts = Texts.of(Language.ARABIC)
    private val today = LocalDate.of(2026, 12, 24)
    private val now = today.atTime(12, 0)
    private val plan = starterPlan(Language.ARABIC)
    private val mona = Client("id-1", "منى", "2026-12-01", "2026-12-31", plan)

    private fun log(weight: Double? = null, meals: List<String> = emptyList()) = DayLog(
        weight = weight,
        meals = meals.associateWith { MealLog(it, "main", "2026-12-24T09:00") },
    )

    @Test
    fun `a link brings the whole plan and who sent it to whom`() {
        val sent = mona.copy(plan = defaultPlan).sentPlan("د. سارة", today)
        val link = planLink(sent)
        assertTrue("short enough for any chat: ${link.length}", link.length < 4000)
        assertEquals(sent, readPlanLink(texts.doctor.message("منى", "د. سارة", link), texts).getOrThrow())
        assertEquals(sent, readPlanLink(APP_LINK + link.substringAfter('#'), texts).getOrThrow())
    }

    @Test
    fun `a cut, foreign or missing link says what is wrong`() {
        val link = planLink(SentPlan(plan))
        assertEquals(texts.cutLink, readPlanLink(link.dropLast(30), texts).exceptionOrNull()?.message)
        assertEquals(texts.cutLink, readPlanLink(link.substringBefore('#') + "#AAAA", texts).exceptionOrNull()?.message)
        listOf("", "hello", "https://example.com/#abc").forEach {
            assertEquals(texts.noLink, readPlanLink(it, texts).exceptionOrNull()?.message)
        }
    }

    @Test
    fun `the starting plan passes the same check as any other`() {
        Language.entries.forEach { assertTrue(checkedPlan(starterPlan(it), Texts.of(it)).isSuccess) }
        plan.meals.flatMap { it.variants }.flatMap { it.slots }.flatMap { it.options }.forEach {
            assertTrue("calories of ${it.name}", estimatedCalories(it.name, it.amount) != null)
        }
    }

    @Test
    fun `the subscription is known by its dates and its last day still counts`() {
        fun until(end: String) = mona.copy(end = end)
        assertEquals(Subscription.ACTIVE, until("2026-12-31").subscription(today))
        assertEquals(Subscription.ENDS_SOON, until("2026-12-30").subscription(today))
        assertEquals(Subscription.ENDS_SOON, until("2026-12-24").subscription(today))
        assertEquals(1, until("2026-12-24").daysLeft(today))
        assertEquals(Subscription.ENDED, until("2026-12-23").subscription(today))
        assertEquals(Subscription.NOT_STARTED, mona.copy(start = "2026-12-25").subscription(today))
    }

    @Test
    fun `renewing goes on from the end, or from today once it ended`() {
        assertEquals(LocalDate.of(2027, 1, 31), mona.renewedEnd(1, today))
        assertEquals(LocalDate.of(2027, 2, 23), mona.copy(end = "2026-11-30").renewedEnd(2, today))
    }

    @Test
    fun `a changed plan waits for a new link, and one day keeps one version`() {
        assertTrue(mona.hasUnsentChanges)
        val sent = mona.withSentPlan(today)
        assertFalse(sent.hasUnsentChanges)
        assertEquals(sent, sent.withSentPlan(today.plusDays(1)))
        val changed = sent.copy(plan = plan.copy(rules = Rules(waterLiters = 3.0)))
        assertTrue(changed.hasUnsentChanges)
        assertEquals(1, changed.withSentPlan(today).sent.size)
        assertEquals(2, changed.withSentPlan(today.plusDays(1)).sent.size)
    }

    @Test
    fun `the days go back to the doctor without medicines, under the right client`() {
        val dose = DoseLog("m", "دوا", 1.0, DoseUnit.TABLET, "2026-12-23T09:00")
        val mine = newDiary().withSentPlan(mona.sentPlan("د. سارة", today), today)
            .withDay(today.minusDays(2)) { log(80.0, listOf("breakfast")).copy(doses = mapOf("d" to dose)) }
            .withDay(today) { log(79.0) }
        assertEquals(DoctorRef("د. سارة", "منى", "id-1"), mine.doctor)
        assertEquals(Role.FOLLOWER, mine.settings.role)
        val text = sharedDaysText(mine.sharedDays(today.minusDays(6), today, today, now)!!)
        assertFalse("دوا" in text)
        val shared = readSharedDays(text, texts, today).getOrThrow()
        assertEquals("id-1" to "منى", shared.clientId to shared.client)
        assertEquals("from the first logged day, with the empty one between", 3, shared.days.size)
        val followed = mona.withShared(shared, today)
        assertEquals(79.0, followed.days.getValue("2026-12-24").weight!!, 0.0)
        assertTrue(report(followed.diary(Language.ARABIC), today.minusDays(6), today, today).days.isNotEmpty())
    }

    @Test
    fun `an older file fills gaps and never takes the place of newer days`() {
        val old =
            SharedDays(
                plan = defaultPlan,
                days = mapOf("2026-12-20" to log(82.0), "2026-12-21" to log()),
                madeAt = "2026-12-21T09:00",
            )
        val new = SharedDays(plan = plan, days = mapOf("2026-12-21" to log(81.0)), madeAt = "2026-12-22T09:00")
        val both = mona.withShared(new, today).withShared(old, today)
        assertEquals(listOf(82.0, 81.0), both.days.values.map { it.weight })
        assertEquals(plan, both.followed)
        assertEquals(both.days, mona.withShared(old, today).withShared(new, today).days)
    }

    @Test
    fun `opening the same link twice keeps the plan before it, and food is followed from then on`() {
        val mine = Diary(settings = Settings(tracking = Tracking.MEDICINE))
        val sent = mona.sentPlan("", today)
        val twice = mine.withSentPlan(sent, today).withSentPlan(sent, today)
        assertEquals(defaultPlan, twice.previousPlan)
        assertEquals(Tracking.BOTH, twice.settings.tracking)
    }

    @Test
    fun `nothing logged is nothing to send`() {
        assertNull(newDiary().sharedDays(today.minusDays(6), today, today, now))
        val old = newDiary().withDay(today.minusDays(30)) { log(80.0) }
        assertNull(old.sharedDays(today.minusDays(6), today, today, now))
    }

    @Test
    fun `days that would break the app are refused`() {
        val good =
            sharedDaysText(
                Diary().withDay(today) {
                    log(80.0, listOf("breakfast"))
                }.sharedDays(today, today, today, now)!!,
            )
        assertTrue(readSharedDays(good, texts, today).isSuccess)
        listOf(
            good.replace("\"2026-12-24\"", "\"yesterday\""),
            good.replace("\"2026-12-24\"", "\"0001-01-01\""),
            good.replace("\"2026-12-24\"", "\"2090-01-01\""),
            good.replace("2026-12-24T09:00", "nine"),
            good.replace("80.0", "-5"),
            good.dropLast(9),
            "{}",
            "",
        ).forEach {
            assertNotEquals(good, it)
            assertEquals(texts.doctor.notDaysFile, readSharedDays(it, texts, today).exceptionOrNull()?.message)
        }
    }

    @Test
    fun `each version of the plan has its own result`() {
        val changed = plan.copy(rules = Rules(waterLiters = 3.0))
        val client = mona.withSentPlan(LocalDate.of(2026, 12, 1)).copy(plan = changed)
            .withSentPlan(LocalDate.of(2026, 12, 11))
            .copy(
                days = mapOf(
                    "2026-12-01" to log(90.0, listOf("breakfast", "lunch", "dinner")),
                    "2026-12-10" to log(88.5, listOf("breakfast")),
                    "2026-12-20" to log(89.0),
                ),
            )
        val (first, second) = client.planResults(today)
        assertEquals(-1.5, first.analysis.weightChange!!, 0.001)
        assertEquals(4 to 6, first.completeMeals to first.plannedMeals)
        assertEquals(LocalDate.of(2026, 12, 10), first.to)
        assertEquals(0.5, second.analysis.weightChange!!, 0.001)
        assertEquals(LocalDate.of(2026, 12, 20), second.to)
        assertTrue(mona.planResults(today).isEmpty())
    }

    @Test
    fun `many foods are read from one text`() {
        var id = 0
        val foods = typedFoods("عيش بلدي: نص رغيف\n\n بيض - 2 \nخيار", { "f${id++}" })
        assertEquals(listOf("عيش بلدي" to "نص رغيف", "بيض" to "2", "خيار" to "1"), foods.map { it.name to it.amount })
        assertEquals(3, foods.map { it.id }.toSet().size)
    }

    @Test
    fun `a new install asks who uses it, an older diary does not`() {
        val json = Json { ignoreUnknownKeys = true }
        assertNull(newDiary().settings.role)
        val saved = json.encodeToString(Diary.serializer(), newDiary())
        assertNull("still asks after a restart", json.decodeFromString(Diary.serializer(), saved).settings.role)
        assertEquals(Role.FOLLOWER, json.decodeFromString(Diary.serializer(), "{}").settings.role)
    }

    @Test
    fun `clients are added, changed and removed`() {
        val practice = Practice().withClient(mona).changeClient("id-1") { it.copy(name = "منى علي") }
        assertEquals("منى علي", practice.clients.single().name)
        assertTrue(practice.withoutClient("id-1").clients.isEmpty())
        val json = Json { ignoreUnknownKeys = true }
        assertEquals(practice, json.decodeFromString<Practice>(json.encodeToString(Practice.serializer(), practice)))
    }
}
