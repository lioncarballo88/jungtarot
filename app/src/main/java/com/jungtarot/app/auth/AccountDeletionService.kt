package com.jungtarot.app.auth

import android.util.Log
import com.jungtarot.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class AccountDeletionResult {
    object Success : AccountDeletionResult()
    data class Failure(val message: String) : AccountDeletionResult()
}

/**
 * Asks the backend to delete the signed-in user. The Edge Function validates the JWT and
 * removes the auth user with the service role, so the client never touches other users.
 */
class AccountDeletionService(
    private val client: OkHttpClient = defaultClient()
) {

    suspend fun deleteAccount(accessToken: String): AccountDeletionResult {
        val request = Request.Builder()
            .url("${BuildConfig.SUPABASE_URL}/functions/v1/delete-account")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .post("{}".toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            withContext(Dispatchers.IO) {
                client.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> AccountDeletionResult.Success
                        response.code == 401 -> AccountDeletionResult.Failure(
                            "Tu sesión expiró. Vuelve a iniciar sesión e inténtalo de nuevo."
                        )
                        else -> AccountDeletionResult.Failure(
                            "No se pudo eliminar la cuenta (${response.code}). Inténtalo de nuevo más tarde."
                        )
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "No se pudo eliminar la cuenta", e)
            AccountDeletionResult.Failure("Sin conexión. Revisa tu internet e inténtalo de nuevo.")
        }
    }

    companion object {
        private const val TAG = "AccountDeletionService"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
