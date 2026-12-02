package com.jungtarot.app.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.jungtarot.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AuthSession(val accessToken: String, val refreshToken: String, val email: String?)

sealed class AuthResult {
    data class Success(val session: AuthSession) : AuthResult()
    data class Failure(val message: String) : AuthResult()
    object Cancelled : AuthResult()
}

/**
 * Google Sign-In via Credential Manager, exchanged for a Supabase session with signInWithIdToken.
 * The Supabase access token is then sent to the backend, which validates it.
 */
class AuthRepository(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun signInWithGoogle(activityContext: Context): AuthResult = try {
        val idToken = requestGoogleIdToken(activityContext)
        exchangeWithSupabase(idToken)
    } catch (e: GetCredentialException) {
        android.util.Log.w(TAG, "GetCredentialException: ${e::class.java.simpleName} - ${e.message}", e)
        AuthResult.Cancelled
    } catch (e: GoogleIdTokenParsingException) {
        android.util.Log.w(TAG, "GoogleIdTokenParsingException", e)
        AuthResult.Failure("No se pudo leer la cuenta de Google. Intenta de nuevo.")
    } catch (e: IOException) {
        android.util.Log.w(TAG, "IOException", e)
        AuthResult.Failure("Sin conexión. Revisa tu internet e intenta de nuevo.")
    } catch (e: Exception) {
        android.util.Log.e(TAG, "Unexpected error", e)
        AuthResult.Failure(e.message ?: "No se pudo iniciar sesión.")
    }

    private suspend fun requestGoogleIdToken(activityContext: Context): String {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = CredentialManager.create(activityContext).getCredential(activityContext, request)
        val credential = result.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw IllegalStateException("Credencial de Google inesperada")
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    private suspend fun exchangeWithSupabase(idToken: String): AuthResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("provider", "google")
            .put("id_token", idToken)
            .toString()

        val request = Request.Builder()
            .url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=id_token")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@use AuthResult.Failure("No se pudo crear la sesión (${response.code}).")
            }
            val json = JSONObject(payload)
            AuthResult.Success(
                AuthSession(
                    accessToken = json.getString("access_token"),
                    refreshToken = json.getString("refresh_token"),
                    email = json.optJSONObject("user")?.optString("email")?.takeIf { it.isNotBlank() }
                )
            )
        }
    }

    companion object {
        private const val TAG = "AuthRepository"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
