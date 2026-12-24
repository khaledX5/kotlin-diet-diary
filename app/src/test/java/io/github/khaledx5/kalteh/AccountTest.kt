package io.github.khaledx5.kalteh

import com.sun.net.httpserver.HttpServer
import io.github.khaledx5.kalteh.data.AccessEnded
import io.github.khaledx5.kalteh.data.AccountSync
import io.github.khaledx5.kalteh.data.Cloud
import io.github.khaledx5.kalteh.data.DriveCloud
import io.github.khaledx5.kalteh.data.Loaded
import io.github.khaledx5.kalteh.data.Repository
import io.github.khaledx5.kalteh.domain.Account
import io.github.khaledx5.kalteh.domain.Backup
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.Role
import io.github.khaledx5.kalteh.domain.SyncProblem
import io.github.khaledx5.kalteh.domain.backupText
import io.github.khaledx5.kalteh.domain.migrated
import io.github.khaledx5.kalteh.domain.newDiary
import io.github.khaledx5.kalteh.domain.readBackup
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeCloud : Cloud {
    var text: String? = null
    var version = 0
    var failure: IOException? = null

    private fun check() = failure?.let { throw it }

    override fun user() = Cloud.User("mona@example.com", "Mona").also { check() }

    override fun find() = text?.let { Cloud.Copy("file", "v$version") }.also { check() }

    override fun read(copy: Cloud.Copy) = text.orEmpty()

    override fun write(old: Cloud.Copy?, text: String): Cloud.Copy {
        check()
        this.text = text
        version++
        return Cloud.Copy("file", "v$version")
    }

    override fun delete(copy: Cloud.Copy) {
        check()
        text = null
    }
}

private class Phone(cloud: Cloud?, diary: Diary) {
    val accounts = Repository(Loaded(Account()), {})
    val diaries = Repository(Loaded(diary), { if (diskIsFull) throw IOException() })
    var diskIsFull = false
    val practices = Repository(Loaded(Practice()), {})
    val sync = AccountSync(accounts, diaries, practices, { cloud }, { LocalDateTime.of(2026, 12, 25, 10, 0) })

    fun weigh(kilos: Double) = diaries.change { it.withDay(LocalDate.of(2026, 12, 25)) { DayLog(weight = kilos) } }

    val weight get() = diaries.state.value.day(LocalDate.of(2026, 12, 25)).weight
}

class AccountTest {
    private val cloud = FakeCloud()
    private val used = Diary().migrated()

    @Test
    fun `a backup comes back whole, and its digest ignores the time`() {
        val practice = Practice("د. سارة", listOf(Client("id-1", "منى", "2026-12-01", "2026-12-31")))
        val backup = Backup(used, practice, "2026-12-25T10:00")
        assertEquals(backup, readBackup(backupText(backup)))
        assertEquals(backup.digest(), backup.copy(savedAt = "later").digest())
        assertNotEquals(backup.digest(), backup.copy(practice = Practice()).digest())
    }

    @Test
    fun `a file that is cut, foreign or newer is no backup`() {
        val good = backupText(Backup(used))
        listOf(
            good.dropLast(9),
            "{}",
            "",
            good.replace("kalt-eh-backup", "x"),
            good.replace("\"version\":1", "\"version\":2"),
        )
            .forEach { assertNull(it.take(40), readBackup(it)) }
    }

    @Test
    fun `an account saves the phone, and a new phone gets it all back`() = runBlocking {
        val old = Phone(cloud, used)
        old.weigh(82.0).join()
        old.sync.signIn(cloud)
        assertEquals("mona@example.com", old.accounts.state.value.email)

        val new = Phone(cloud, newDiary())
        new.sync.signIn(cloud)
        assertEquals(82.0, new.weight!!, 0.0)
        assertEquals("the choice of the first opening comes too", Role.FOLLOWER, new.diaries.state.value.settings.role)
        assertNull(new.sync.state.value.choice)
    }

    @Test
    fun `a new user with no copy is asked who they are before anything is saved`() = runBlocking {
        val phone = Phone(cloud, newDiary())
        phone.sync.signIn(cloud)
        phone.sync.save()
        assertTrue(phone.accounts.state.value.signedIn)
        assertNull(cloud.text)
        phone.diaries.change { it.copy(settings = it.settings.copy(role = Role.DOCTOR)) }.join()
        phone.sync.save()
        assertEquals(Role.DOCTOR, readBackup(cloud.text!!)!!.diary.settings.role)
    }

    @Test
    fun `only changes are saved, and a guest saves nothing`() = runBlocking {
        val phone = Phone(cloud, used)
        phone.sync.save()
        assertNull(cloud.text)
        phone.sync.signIn(cloud)
        phone.sync.save()
        assertEquals(1, cloud.version)
        phone.weigh(80.0).join()
        phone.sync.save()
        assertEquals(2, cloud.version)
    }

    @Test
    fun `data on both sides waits for the user`() = runBlocking {
        cloud.write(null, backupText(Backup(used.withDay(LocalDate.of(2026, 12, 25)) { DayLog(weight = 90.0) })))
        val phone = Phone(cloud, used)
        phone.weigh(80.0).join()
        phone.sync.signIn(cloud)
        assertNotNull(phone.sync.state.value.choice)
        assertFalse(phone.accounts.state.value.signedIn)
        assertEquals(80.0, phone.weight!!, 0.0)
        assertEquals(1, cloud.version)

        phone.sync.putOff()
        assertNull("no account, no question", phone.sync.state.value.choice)

        phone.sync.signIn(cloud)
        phone.sync.choose(keepPhone = false)
        assertEquals(90.0, phone.weight!!, 0.0)
        assertTrue(phone.accounts.state.value.signedIn)
    }

    @Test
    fun `a second phone never writes over the first one's newer copy`() = runBlocking {
        val first = Phone(cloud, used)
        first.sync.signIn(cloud)
        val second = Phone(cloud, newDiary())
        second.sync.signIn(cloud)
        second.weigh(70.0).join()
        second.sync.save()

        first.weigh(80.0).join()
        first.sync.save()
        assertEquals(70.0, readBackup(cloud.text!!)!!.diary.day(LocalDate.of(2026, 12, 25)).weight!!, 0.0)
        first.sync.putOff()
        first.sync.save()
        assertFalse("still waits", first.sync.state.value.choice!!.asking)
        assertEquals(2, cloud.version)

        first.sync.choose(keepPhone = true)
        assertEquals(80.0, readBackup(cloud.text!!)!!.diary.day(LocalDate.of(2026, 12, 25)).weight!!, 0.0)
        assertNull(first.sync.state.value.choice)
    }

    @Test
    fun `an old question cannot remove a copy that came after it`() = runBlocking {
        for (keepPhone in listOf(true, false)) {
            val drive = FakeCloud()
            drive.write(null, weighed(90.0))
            val phone = Phone(drive, used)
            phone.weigh(80.0).join()
            phone.sync.signIn(drive)
            drive.write(null, weighed(95.0))
            phone.sync.choose(keepPhone)
            assertEquals(weighed(95.0), drive.text)
            assertEquals(80.0, phone.weight!!, 0.0)
            assertEquals("asks again, about the new one", "v2", phone.sync.state.value.choice!!.copy.version)
        }
    }

    @Test
    fun `allowing access again saves the days logged meanwhile without a question`() = runBlocking {
        val phone = Phone(cloud, used)
        phone.sync.signIn(cloud)
        phone.weigh(80.0).join()
        phone.sync.signIn(cloud)
        assertNull(phone.sync.state.value.choice)
        assertEquals(80.0, readBackup(cloud.text!!)!!.diary.day(LocalDate.of(2026, 12, 25)).weight!!, 0.0)
    }

    @Test
    fun `a copy deleted from one phone does not come back from another`() = runBlocking {
        val first = Phone(cloud, used)
        first.sync.signIn(cloud)
        val second = Phone(cloud, newDiary())
        second.sync.signIn(cloud)
        first.sync.deleteCopy()
        second.weigh(70.0).join()
        second.sync.save()
        assertNull(cloud.text)
        assertFalse(second.accounts.state.value.signedIn)
        assertEquals(SyncProblem.COPY_GONE, second.sync.state.value.problem)
        assertEquals(70.0, second.weight!!, 0.0)
    }

    @Test
    fun `a restore that does not fit on the phone is not linked`() = runBlocking {
        cloud.write(null, weighed(90.0))
        val phone = Phone(cloud, newDiary())
        phone.diskIsFull = true
        phone.sync.signIn(cloud)
        assertFalse(phone.accounts.state.value.signedIn)
        assertEquals(weighed(90.0), cloud.text)
    }

    private fun weighed(kilos: Double) =
        backupText(Backup(used.withDay(LocalDate.of(2026, 12, 25)) { DayLog(weight = kilos) }))

    @Test
    fun `without internet or access the phone keeps its data and says why`() = runBlocking {
        val phone = Phone(cloud, used)
        phone.sync.signIn(cloud)
        phone.weigh(80.0).join()
        cloud.failure = IOException()
        phone.sync.save()
        assertEquals(SyncProblem.OFFLINE, phone.sync.state.value.problem)
        assertFalse(phone.sync.deleteCopy())
        assertTrue(phone.accounts.state.value.signedIn)
        cloud.failure = AccessEnded()
        phone.sync.save()
        assertEquals(SyncProblem.NO_ACCESS, phone.sync.state.value.problem)
        cloud.failure = null
        phone.sync.save()
        assertNull(phone.sync.state.value.problem)
        assertEquals(2, cloud.version)
    }

    @Test
    fun `a copy that cannot be read is left alone`() = runBlocking {
        cloud.write(null, "damaged")
        val phone = Phone(cloud, used)
        phone.sync.signIn(cloud)
        assertEquals(SyncProblem.UNREADABLE, phone.sync.state.value.problem)
        assertFalse(phone.accounts.state.value.signedIn)
        assertEquals("damaged", cloud.text)
    }

    @Test
    fun `signing out keeps the copy, deleting removes it, and the phone keeps its data`() = runBlocking {
        val phone = Phone(cloud, used)
        phone.weigh(80.0).join()
        phone.sync.signIn(cloud)
        phone.sync.signOut()
        assertNotNull(cloud.text)
        phone.sync.signIn(cloud)
        assertNull("the same data needs no question", phone.sync.state.value.choice)
        assertTrue(phone.sync.deleteCopy())
        assertNull(cloud.text)
        assertEquals(Account(chosen = true), phone.accounts.state.value)
        assertEquals(80.0, phone.weight!!, 0.0)
    }

    @Test
    fun `no internet is not mistaken for a lost sign-in`() {
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { it.sendResponseHeaders(401, -1) }
        server.start()
        val drive = DriveCloud("", "http://127.0.0.1:${server.address.port}")
        try {
            assertTrue(runCatching { drive.user() }.exceptionOrNull() is AccessEnded)
        } finally {
            server.stop(0)
        }
        val offline = runCatching { drive.user() }.exceptionOrNull()
        assertTrue(offline is IOException && offline !is AccessEnded)
    }

    @Test
    fun `Drive is asked in its own words`() {
        val asked = mutableListOf<String>()
        var code = 200
        var wrongShape = false
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.readBytes().decodeToString()
            val method = exchange.requestHeaders.getFirst("X-HTTP-Method-Override") ?: exchange.requestMethod
            assertEquals("Bearer secret", exchange.requestHeaders.getFirst("Authorization"))
            asked += "$method ${exchange.requestURI.path}"
            val answer = when {
                wrongShape -> """{"files":{},"user":[]}"""

                exchange.requestURI.path.endsWith("/about") ->
                    """{"user":{"displayName":"منى","emailAddress":"mona@example.com"}}"""

                exchange.requestURI.query.orEmpty().contains("alt=media") -> "saved منى"

                method == "GET" -> """{"files":[{"id":"f1","modifiedTime":"t1"}]}"""

                method == "DELETE" -> ""

                else -> """{"id":"f1","modifiedTime":"${if ("منى" in body) "t2" else "lost"}"}"""
            }.encodeToByteArray()
            exchange.sendResponseHeaders(
                if (method ==
                    "DELETE"
                ) {
                    204
                } else {
                    code
                },
                if (answer.isEmpty()) -1 else answer.size.toLong(),
            )
            exchange.responseBody.use { it.write(answer) }
        }
        server.start()
        try {
            val drive = DriveCloud("secret", "http://127.0.0.1:${server.address.port}")
            assertEquals(Cloud.User("mona@example.com", "منى"), drive.user())
            val copy = drive.find()!!
            assertEquals(Cloud.Copy("f1", "t1"), copy)
            assertEquals("saved منى", drive.read(copy))
            assertEquals("t2", drive.write(null, "منى").version)
            assertEquals("t2", drive.write(copy, "منى").version)
            drive.delete(copy)
            assertEquals(
                listOf(
                    "GET /drive/v3/about",
                    "GET /drive/v3/files",
                    "GET /drive/v3/files/f1",
                    "POST /upload/drive/v3/files",
                    "PATCH /upload/drive/v3/files/f1",
                    "DELETE /drive/v3/files/f1",
                ),
                asked,
            )
            wrongShape = true
            assertThrows(IOException::class.java) { drive.find() }
            assertThrows(IOException::class.java) { drive.user() }
            wrongShape = false
            code = 401
            assertThrows(AccessEnded::class.java) { drive.find() }
            code = 500
            assertThrows(IOException::class.java) { drive.find() }
        } finally {
            server.stop(0)
        }
    }
}
