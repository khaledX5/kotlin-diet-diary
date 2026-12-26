package io.github.khaledx5.kalteh.ui

import android.app.Application
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.khaledx5.kalteh.data.Cloud
import io.github.khaledx5.kalteh.data.readSmallFile
import io.github.khaledx5.kalteh.data.writeSentFile
import io.github.khaledx5.kalteh.domain.BellyLine
import io.github.khaledx5.kalteh.domain.Client
import io.github.khaledx5.kalteh.domain.DayLog
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Place
import io.github.khaledx5.kalteh.domain.Plan
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.Role
import io.github.khaledx5.kalteh.domain.SentPlan
import io.github.khaledx5.kalteh.domain.SharedDays
import io.github.khaledx5.kalteh.domain.SyncProblem
import io.github.khaledx5.kalteh.domain.isSharedDays
import io.github.khaledx5.kalteh.domain.readPlanFile
import io.github.khaledx5.kalteh.domain.readPlanLink
import io.github.khaledx5.kalteh.domain.readSharedDays
import io.github.khaledx5.kalteh.domain.texts
import io.github.khaledx5.kalteh.domain.withNewPlan
import io.github.khaledx5.kalteh.domain.withPlan
import io.github.khaledx5.kalteh.domain.withSentPlan
import io.github.khaledx5.kalteh.domain.withShared
import io.github.khaledx5.kalteh.kaltEh
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Changes come in groups, so one save takes them all. */
private val SAVE_AFTER = 5.seconds

/** Something from another phone. */
sealed interface Incoming {
    data class NewPlan(val sent: SentPlan) : Incoming

    data class Days(val shared: SharedDays, val clientId: String) : Incoming
}

/** The paths are the ones that may be shared, in shared_files.xml. */
enum class PhotoKind(val path: String) { PLAN("plan/plan.jpg"), BODY("body/body.jpg") }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val diaries = app.kaltEh.diaries
    private val practices = app.kaltEh.practices
    private val accounts = app.kaltEh.accounts
    private val places = app.kaltEh.places
    private val google = app.kaltEh.google
    private val accountSync = app.kaltEh.sync
    private val _signingIn = MutableStateFlow(false)
    private val _googleScreen = MutableStateFlow<IntentSender?>(null)
    private val _incoming = MutableStateFlow<Incoming?>(null)
    private val _message = MutableStateFlow(
        diaries.state.value.texts.damagedFile.takeIf {
            diaries.wasDamaged ||
                practices.wasDamaged ||
                accounts.wasDamaged
        },
    )
    private val _photos = MutableStateFlow(
        PhotoKind.entries.filter { photoFile(it).exists() }.associateWith { photoFile(it).lastModified() },
    )
    val diary = diaries.state
    val practice = practices.state
    val account = accounts.state
    val sync = accountSync.state

    /** Where the app was left. Only read when a side opens, and written as the user moves. */
    val place get() = places.state.value

    fun keepPlace(edit: (Place) -> Place) {
        if (edit(place) != place) places.change(edit)
    }

    /** From the tap until Google's answer. */
    val signingIn = _signingIn.asStateFlow()

    /** A screen of Google's that waits to be shown. */
    val googleScreen = _googleScreen.asStateFlow()
    val message = _message.asStateFlow()

    /** Changes with every new photo, so the screen reloads it. */
    val photos = _photos.asStateFlow()

    /** What was opened from outside and waits for the user's yes. */
    val incoming = _incoming.asStateFlow()

    init {
        // Also books the reminders again if the phone dropped them.
        app.kaltEh.alarms.book(diary.value)
        listOf(diaries, practices, accounts).forEach { repository ->
            viewModelScope.launch { repository.saveFailed.collect { if (it) tell(diary.value.texts.saveFailed) } }
        }
        viewModelScope.launch {
            combine(diary, practice, account) { _, _, _ -> }.collectLatest {
                delay(SAVE_AFTER)
                // A save that started goes to its end, whatever changes meanwhile.
                withContext(NonCancellable) { accountSync.save() }
            }
        }
    }

    fun signIn() {
        if (_signingIn.value) return
        _signingIn.value = true
        viewModelScope.launch {
            try {
                val result = google.ask()
                val screen = result.pendingIntent.takeIf { result.hasResolution() }
                if (screen == null) signedIn(google.cloud(result)) else _googleScreen.value = screen.intentSender
            } catch (_: IOException) {
                _signingIn.value = false
                tell(diary.value.texts.account.problem(SyncProblem.OFFLINE))
            }
        }
    }

    fun googleScreenShown() {
        _googleScreen.value = null
    }

    fun signInAnswered(data: Intent?) = viewModelScope.launch { signedIn(google.answer(data)) }

    private suspend fun signedIn(cloud: Cloud?) {
        _signingIn.value = false
        if (cloud == null) {
            tell(diary.value.texts.account.notAllowed)
            return
        }
        accountSync.signIn(cloud)
        tellProblem()
    }

    private fun tellProblem() = sync.value.problem?.let { tell(diary.value.texts.account.problem(it)) }

    fun stayGuest() {
        accounts.change { it.copy(chosen = true) }
    }

    fun saveNow() = viewModelScope.launch {
        accountSync.save()
        if (sync.value.problem != null) {
            tellProblem()
        } else if (sync.value.choice == null) {
            tell(diary.value.texts.account.allSaved)
        }
    }

    fun choose(keepPhone: Boolean) = viewModelScope.launch {
        accountSync.choose(keepPhone)
        tellProblem()
    }

    fun putOff() = accountSync.putOff()

    fun askAgain() = accountSync.askAgain()

    fun signOut() = viewModelScope.launch { accountSync.signOut() }

    fun deleteCopy() = viewModelScope.launch {
        if (accountSync.deleteCopy()) tell(diary.value.texts.account.copyDeleted) else tellProblem()
    }

    fun photoFile(kind: PhotoKind) = File(getApplication<Application>().filesDir, kind.path)

    /** Measures that are typed and not saved, by their day. They outlive a look at another page. */
    val bellyDrafts = mutableStateMapOf<LocalDate, Map<BellyLine, Double>>()

    fun tell(text: String?) = _message.update { text }

    fun change(edit: (Diary) -> Diary) {
        diaries.change(edit)
    }

    fun changeDay(date: LocalDate, edit: (DayLog) -> DayLog) = change { it.withDay(date, edit) }

    fun usePlan(plan: Plan, today: LocalDate) = change { it.withNewPlan(plan, today) }

    /** A change by hand, which is not worth losing the plan before the last new one. */
    fun editPlan(today: LocalDate, edit: (Plan) -> Plan) = change { it.withPlan(edit(it.plan), today) }

    fun changePractice(edit: (Practice) -> Practice) {
        practices.change(edit)
    }

    fun changeClient(id: String, edit: (Client) -> Client) = changePractice { it.changeClient(id, edit) }

    fun dropIncoming() = _incoming.update { null }

    /** The user said yes to the plan that came. */
    fun useIncoming(sent: SentPlan, today: LocalDate) {
        change { it.withSentPlan(sent, today) }
        dropIncoming()
        tell(diary.value.texts.planUpdated)
    }

    /** The doctor said yes to the days that came. */
    fun addDays(clientId: String, shared: SharedDays, today: LocalDate) {
        changeClient(clientId) { it.withShared(shared, today) }
        dropIncoming()
        tell(diary.value.texts.doctor.daysAdded)
    }

    fun readLink(text: String) = readPlanLink(text, diary.value.texts).offer { Incoming.NewPlan(it) }

    /** A plan or days, whichever the file holds. [clientId] is the one whose page it was picked on. */
    fun readFile(uri: Uri, clientId: String? = null) = viewModelScope.launch {
        val texts = diary.value.texts
        val text = withContext(Dispatchers.IO) { getApplication<Application>().readSmallFile(uri) }.orEmpty()
        when {
            clientId == null && !isSharedDays(text) -> readPlanFile(text, texts).offer { Incoming.NewPlan(it) }

            diary.value.settings.role != Role.DOCTOR -> tell(texts.doctor.doctorsOnly)

            else -> {
                val read = withContext(Dispatchers.Default) { readSharedDays(text, texts, LocalDate.now()) }
                val owner = clientId ?: read.getOrNull()?.clientId
                if (read.isSuccess && practice.value.clients.none { it.id == owner }) {
                    tell(texts.doctor.unknownClient)
                } else {
                    read.offer { Incoming.Days(it, owner.orEmpty()) }
                }
            }
        }
    }

    private fun <T> Result<T>.offer(asIncoming: (T) -> Incoming) =
        fold({ value -> _incoming.update { asIncoming(value) } }, { tell(it.message) })

    /** Writes [text] where other apps may read it, and hands it over to be shared. */
    fun writeFile(name: String, text: () -> String, onFile: (File) -> Unit) = viewModelScope.launch {
        val file = withContext(Dispatchers.IO) { getApplication<Application>().writeSentFile(name, text()) }
        if (file == null) tell(diary.value.texts.shareFailed) else onFile(file)
    }

    /** One client's sheet must not show up on the page of the next. */
    fun dropPhoto(kind: PhotoKind) {
        photoFile(kind).delete()
        _photos.update { it - kind }
    }

    fun keepPhoto(kind: PhotoKind, uri: Uri) = viewModelScope.launch {
        val photoFile = photoFile(kind)
        val saved = withContext(Dispatchers.IO) {
            try {
                photoFile.parentFile?.mkdirs()
                val input = getApplication<Application>().contentResolver.openInputStream(uri)
                input?.use { from -> photoFile.outputStream().use(from::copyTo) } != null
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
        if (saved) {
            _photos.update { it + (kind to System.currentTimeMillis()) }
        } else {
            tell(diary.value.texts.photoFailed)
        }
    }
}
