package io.github.khaledx5.kalteh.data

import java.io.IOException

/** The one file of a user in their own cloud. */
interface Cloud {
    data class User(val email: String, val name: String)

    /** [version] changes with every write, whichever phone writes. */
    data class Copy(val id: String, val version: String)

    @Throws(IOException::class)
    fun user(): User

    @Throws(IOException::class)
    fun find(): Copy?

    @Throws(IOException::class)
    fun read(copy: Copy): String

    /** Replaces [old], or makes the first copy. */
    @Throws(IOException::class)
    fun write(old: Copy?, text: String): Copy

    @Throws(IOException::class)
    fun delete(copy: Copy)
}

/** The permission ran out or was taken back. */
class AccessEnded : IOException("Google no longer accepts the access token")
