package io.github.khaledx5.kalteh.domain

import kotlinx.serialization.Serializable

/** Who the data on this phone belongs to. A guest has no [email], and nothing of theirs leaves the phone. */
@Serializable
data class Account(
    /** False until a new user picks between a guest and an account. */
    val chosen: Boolean = false,
    val email: String = "",
    val name: String = "",
    val savedAt: String = "",
    /** [Backup.digest] of what was saved last, to tell if anything changed since. */
    val savedDigest: String = "",
    /** The copy on Drive that this phone wrote or read last. Another one there came from another phone. */
    val cloudVersion: String = "",
) {
    val signedIn get() = email.isNotEmpty()
}

/** Why the last save or sign-in did not work. */
enum class SyncProblem {
    /** No internet, or Google did not answer. */
    OFFLINE,

    /** The user has to allow it again. */
    NO_ACCESS,

    /** The copy on Drive is damaged or from a newer version of the app. It is left as it is. */
    UNREADABLE,

    /** The copy was deleted, so the phone signed out instead of making it again. */
    COPY_GONE,
}
