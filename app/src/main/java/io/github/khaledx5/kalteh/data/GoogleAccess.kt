package io.github.khaledx5.kalteh.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val GOOGLE_ACCOUNT = "com.google"

/** Only the app's own hidden folder. No other file on the user's Drive can be seen with it. */
private const val APP_FOLDER = "https://www.googleapis.com/auth/drive.appdata"

/** Asks Google Play services for access to the user's Drive folder. The app never sees a password. */
class GoogleAccess(context: Context) {
    private val client = Identity.getAuthorizationClient(context)
    private val request get() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(APP_FOLDER)))

    /** Lets the user pick an account. The result usually holds a screen of Google's to show first. */
    @Throws(IOException::class)
    suspend fun ask(): AuthorizationResult = google {
        client.authorize(request.setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT).build()).await()
    }

    /** What the user answered on Google's screen, or null when they went back or refused. */
    fun answer(data: Intent?): Cloud? = try {
        data?.let { cloud(client.getAuthorizationResultFromIntent(it)) }
    } catch (_: ApiException) {
        null
    }

    fun cloud(result: AuthorizationResult): Cloud? =
        result.accessToken?.takeIf { APP_FOLDER in result.grantedScopes }?.let(::DriveCloud)

    /** The cloud of an account that allowed it before, or null when it has to be asked again. */
    @Throws(IOException::class)
    suspend fun open(email: String): Cloud? = google {
        val silent = request.setAccount(Account(email, GOOGLE_ACCOUNT)).build()
        val token = client.authorize(silent).await().takeUnless { it.hasResolution() }?.accessToken
        // Google keeps old tokens on the phone, even one that was taken back. A new one costs one short call.
        token?.let { client.clearToken(ClearTokenRequest.builder().setToken(it).build()).await() }
        cloud(client.authorize(silent).await()) ?: nobodyIfOnline()
    }

    /** Without internet Play services also ask for a new sign-in, so only Google itself can tell the two apart. */
    private suspend fun nobodyIfOnline(): Cloud? = withContext(Dispatchers.IO) {
        try {
            DriveCloud(token = "").user()
        } catch (_: AccessEnded) {
            // Google was reached, and answered that nobody is signed in.
        }
        null
    }

    private suspend fun <T> google(task: suspend () -> T): T = try {
        task()
    } catch (e: ApiException) {
        throw IOException("Google Play services failed with ${e.statusCode}", e)
    }
}
