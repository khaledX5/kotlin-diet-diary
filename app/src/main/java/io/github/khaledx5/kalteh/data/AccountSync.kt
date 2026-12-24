package io.github.khaledx5.kalteh.data

import io.github.khaledx5.kalteh.domain.Account
import io.github.khaledx5.kalteh.domain.Backup
import io.github.khaledx5.kalteh.domain.Diary
import io.github.khaledx5.kalteh.domain.Practice
import io.github.khaledx5.kalteh.domain.SyncProblem
import io.github.khaledx5.kalteh.domain.backupText
import io.github.khaledx5.kalteh.domain.readBackup
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Two different copies, and only the user knows which one to keep. */
data class SyncChoice(
    val user: Cloud.User,
    val copy: Cloud.Copy,
    val backup: Backup,
    /** False when the user put the question off. Nothing is saved until it is answered. */
    val asking: Boolean = true,
)

data class SyncState(val busy: Boolean = false, val problem: SyncProblem? = null, val choice: SyncChoice? = null)

/**
 * Keeps a copy of this phone's data in the user's own cloud. It never writes over a copy that this phone has not seen,
 * and never replaces what is on the phone without asking, unless the phone is still new.
 */
class AccountSync(
    private val accounts: Repository<Account>,
    private val diaries: Repository<Diary>,
    private val practices: Repository<Practice>,
    /** Opens the cloud of an email without asking the user, or null when they have to be asked. */
    private val open: suspend (String) -> Cloud?,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) {
    private val lock = Mutex()
    private val _state = MutableStateFlow(SyncState())
    val state = _state.asStateFlow()

    private val isNewPhone get() = diaries.state.value.settings.role == null

    private fun onPhone() = Backup(diaries.state.value, practices.state.value)

    /** The user has just allowed [cloud]. */
    suspend fun signIn(cloud: Cloud) = work {
        val user = cloud.user()
        val copy = cloud.find()
        val account = accounts.state.value
        when {
            copy == null -> {
                link(user)
                if (!isNewPhone) upload(cloud, null)
            }

            // Only the permission had run out: this phone knows that copy, and may have newer data.
            user.email == account.email && copy.version == account.cloudVersion -> upload(cloud, copy)

            else -> meet(cloud, user, copy)
        }
    }

    /** Saves if something changed. */
    suspend fun save() {
        val changed = withContext(Dispatchers.Default) {
            val account = accounts.state.value
            account.signedIn && !isNewPhone && _state.value.choice == null && onPhone().digest() != account.savedDigest
        }
        if (changed) {
            work {
                val account = accounts.state.value
                if (!account.signedIn || _state.value.choice != null) return@work
                val cloud = open(account.email) ?: throw AccessEnded()
                val copy = cloud.find()
                when {
                    // Deleted on purpose, from another phone or on Drive itself, so it must not come back.
                    copy == null && account.cloudVersion.isNotEmpty() -> {
                        leave()
                        _state.update { it.copy(problem = SyncProblem.COPY_GONE) }
                    }

                    copy == null || copy.version == account.cloudVersion -> upload(cloud, copy)

                    else -> meet(cloud, Cloud.User(account.email, account.name), copy)
                }
            }
        }
    }

    /** The answer to [SyncState.choice]. The other copy is lost. */
    suspend fun choose(keepPhone: Boolean) = work {
        val choice = _state.value.choice ?: return@work
        val cloud = open(choice.user.email) ?: throw AccessEnded()
        val copy = cloud.find()
        if (copy != null && copy.version != choice.copy.version) {
            // The question was about a copy that another phone has replaced since.
            _state.update { it.copy(choice = null) }
            meet(cloud, choice.user, copy)
            return@work
        }
        if (!keepPhone) restore(choice.user, choice.copy, choice.backup)
        if (keepPhone || copy == null) {
            link(choice.user)
            upload(cloud, copy)
        }
        _state.update { it.copy(choice = null) }
    }

    /** An account that is not linked yet stays that way; a linked one waits for the answer. */
    fun putOff() = _state.update { state ->
        state.copy(choice = state.choice?.copy(asking = false)?.takeIf { accounts.state.value.signedIn })
    }

    fun askAgain() = _state.update { it.copy(choice = it.choice?.copy(asking = true)) }

    /** The data stays on the phone, and the copy stays on Drive. */
    suspend fun signOut() = lock.withLock {
        leave()
        _state.update { SyncState() }
    }

    /** Also signs out, or the next change would make a new copy. True when nothing is left on Drive. */
    suspend fun deleteCopy(): Boolean {
        work {
            val cloud = open(accounts.state.value.email) ?: throw AccessEnded()
            generateSequence { cloud.find() }.take(MAX_COPIES).forEach(cloud::delete)
            leave()
            _state.update { it.copy(choice = null) }
        }
        return _state.value.problem == null
    }

    /** This phone and the cloud have different histories. */
    private suspend fun meet(cloud: Cloud, user: Cloud.User, copy: Cloud.Copy) {
        val backup = readBackup(cloud.read(copy))
        when {
            backup == null -> _state.update { it.copy(problem = SyncProblem.UNREADABLE) }
            isNewPhone -> restore(user, copy, backup)
            backup.digest() == onPhone().digest() -> link(user, copy, backup)
            else -> _state.update { it.copy(choice = SyncChoice(user, copy, backup)) }
        }
    }

    /** Links only when all of it is on the disk, or old data could be saved over the good copy later. */
    private suspend fun restore(user: Cloud.User, copy: Cloud.Copy, backup: Backup) = withContext(NonCancellable) {
        practices.change { backup.practice }.join()
        diaries.change { backup.diary }.join()
        if (practices.saveFailed.value || diaries.saveFailed.value) throw IOException("The phone could not save it")
        link(user, copy, backup)
    }

    private suspend fun leave() = accounts.change { Account(chosen = true) }.join()

    private suspend fun link(user: Cloud.User, copy: Cloud.Copy? = null, backup: Backup? = null) {
        val saved = backup?.savedAt.orEmpty()
        val account = Account(true, user.email, user.name, saved, backup?.digest().orEmpty(), copy?.version.orEmpty())
        accounts.change { account }.join()
    }

    private suspend fun upload(cloud: Cloud, old: Cloud.Copy?) {
        val backup = onPhone().copy(savedAt = now().toString())
        val copy = cloud.write(old, backupText(backup))
        val digest = backup.digest()
        accounts.change { it.copy(savedAt = backup.savedAt, savedDigest = digest, cloudVersion = copy.version) }.join()
    }

    private suspend fun work(task: suspend () -> Unit) = lock.withLock {
        _state.update { it.copy(busy = true, problem = null) }
        val problem = try {
            withContext(Dispatchers.IO) { task() }
            null
        } catch (_: AccessEnded) {
            SyncProblem.NO_ACCESS
        } catch (_: IOException) {
            SyncProblem.OFFLINE
        } finally {
            _state.update { it.copy(busy = false) }
        }
        if (problem != null) _state.update { it.copy(problem = problem) }
    }
}

/** There is one copy; more can only come from two phones that made their first one together. */
private const val MAX_COPIES = 5
