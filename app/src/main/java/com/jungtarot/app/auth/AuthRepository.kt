package com.jungtarot.app.auth

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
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
 * The session is persisted encrypted and refreshed on startup so users stay signed in.
 */
class AuthRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences by lazy { encryptedPrefs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** Restores a stored session, refreshing the access token when possible. */
    suspend fun restoreSession(): AuthSession? = withContext(Dispatchers.IO) {
        val accessToken = prefs.getString(KEY_ACCESS, null) ?: return@withContext null
        val refreshToken = prefs.getString(KEY_REFRESH, null) ?: return@withContext null

        if (isTokenValid(accessToken)) {
            return@withContext AuthSession(accessToken, refreshToken, prefs.getString(KEY_EMAIL, null))
        }

        runCatching { refreshSession(refreshToken) }
            .getOrElse {
                Log.w(TAG, "No se pudo refrescar la sesión", it)
                clearSession()
                null
            }
    }

    suspend fun signInWithGoogle(activityContext: Context): AuthResult = try {
        val idToken = requestGoogleIdToken(activityContext)
        exchangeWithSupabase(idToken)
    } catch (e: GetCredentialException) {
        Log.w(TAG, "GetCredentialException: ${e::class.java.simpleName} - ${e.message}", e)
        AuthResult.Cancelled
    } catch (e: GoogleIdTokenParsingException) {
        Log.w(TAG, "GoogleIdTokenParsingException", e)
        AuthResult.Failure("No se pudo leer la cuenta de Google. Intenta de nuevo.")
    } catch (e: IOException) {
        Log.w(TAG, "IOException", e)
        AuthResult.Failure("Sin conexión. Revisa tu internet e intenta de nuevo.")
    } catch (e: Exception) {
        Log.e(TAG, "Unexpected error", e)
        AuthResult.Failure(e.message ?: "No se pudo iniciar sesión.")
    }

    fun signOut() {
        clearSession()
    }

    /** Returns a usable access token, refreshing it when it is about to expire. */
    suspend fun freshAccessToken(): String? = withContext(Dispatchers.IO) {
        val accessToken = prefs.getString(KEY_ACCESS, null) ?: return@withContext null
        if (isTokenValid(accessToken)) return@withContext accessToken

        val refreshToken = prefs.getString(KEY_REFRESH, null) ?: return@withContext null
        runCatching { refreshSession(refreshToken) }
            .getOrElse {
                Log.w(TAG, "No se pudo refrescar la sesión", it)
                clearSession()
                null
            }
            ?.accessToken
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
                Log.w(TAG, "Supabase signInWithIdToken failed: ${response.code} $payload")
                return@use AuthResult.Failure("No se pudo crear la sesión (${response.code}).")
            }
            val session = parseSession(JSONObject(payload))
            saveSession(session)
            return@use AuthResult.Success(session)
        }
    }

    private fun refreshSession(refreshToken: String): AuthSession {
        val body = JSONObject().put("refresh_token", refreshToken).toString()

        val request = Request.Builder()
            .url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=refresh_token")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("refresh failed: ${response.code}")
            val session = parseSession(JSONObject(payload))
            saveSession(session)
            return session
        }
    }

    private fun parseSession(json: JSONObject): AuthSession = AuthSession(
        accessToken = json.getString("access_token"),
        refreshToken = json.getString("refresh_token"),
        email = json.optJSONObject("user")?.optString("email")?.takeIf { it.isNotBlank() }
            ?: prefs.getString(KEY_EMAIL, null)
    )

    private fun saveSession(session: AuthSession) {
        prefs.edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putString(KEY_EMAIL, session.email)
            .apply()
    }

    private fun clearSession() {
        prefs.edit().clear().apply()
    }

    /** Reads the JWT `exp` claim without verifying the signature (the server verifies it). */
    private fun isTokenValid(token: String): Boolean {
        val exp = runCatching {
            val payload = token.split('.').getOrNull(1) ?: return false
            val decoded = android.util.Base64.decode(payload, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING)
            JSONObject(String(decoded)).getLong("exp")
        }.getOrNull() ?: return false
        // Refresh a minute early to avoid racing the expiry
        return exp * 1000 - 60_000 > System.currentTimeMillis()
    }

    private fun encryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        private const val TAG = "AuthRepository"
        private const val PREFS_NAME = "jungtarot_auth"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_EMAIL = "email"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
