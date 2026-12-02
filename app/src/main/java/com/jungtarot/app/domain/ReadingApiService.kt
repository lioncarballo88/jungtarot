package com.jungtarot.app.domain

import android.util.Log
import com.jungtarot.app.BuildConfig
import com.jungtarot.app.data.SpreadType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Calls the Jung Tarot backend (Supabase Edge Function), which holds the DeepSeek key,
 * enforces the free-reading quota and builds the prompt server-side.
 *
 * Only the spread type and card ids are sent: the client cannot inject free-form text.
 */
class ReadingApiService(
    private val client: OkHttpClient = defaultClient(),
    /** Supplies a valid access token; used to recover from an expired token (401). */
    private val tokenProvider: suspend () -> String? = { null }
) {

    suspend fun generateReading(
        spreadType: SpreadType,
        cardIds: List<String>,
        accessToken: String
    ): ReadingResult {
        return try {
            retryWithExponentialBackoff(maxRetries = 3) {
                try {
                    requestReading(spreadType, cardIds, accessToken)
                } catch (e: ApiException) {
                    // The token can expire while the app stays open: refresh once and retry.
                    if (e.status != 401) throw e
                    val refreshed = tokenProvider() ?: throw e
                    requestReading(spreadType, cardIds, refreshed)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error después de todos los reintentos", e)
            // All error messages remain in Spanish for user-facing experience
            when (e) {
                is ApiException -> when (e.status) {
                    401 -> ReadingResult.Failure("Tu sesión expiró. Vuelve a iniciar sesión para consultar el oráculo.")
                    402 -> ReadingResult.QuotaExhausted
                    else -> ReadingResult.Failure("El oráculo no pudo responder (${e.status}). Por favor, intenta de nuevo.")
                }
                // SocketTimeoutException extends IOException, so it must be matched first
                is SocketTimeoutException -> ReadingResult.Failure("El oráculo tardó demasiado en responder. Por favor, intenta de nuevo.")
                is java.util.concurrent.TimeoutException -> ReadingResult.Failure("Se agotó el tiempo esperando al oráculo. Por favor, intenta de nuevo.")
                is IOException -> ReadingResult.Failure("Conexión perdida con el oráculo. Por favor, verifica tu conexión de internet.")
                else -> ReadingResult.Failure("${e::class.java.simpleName}: ${e.message ?: "Error desconocido del oráculo"}")
            }
        }
    }

    private suspend fun requestReading(
        spreadType: SpreadType,
        cardIds: List<String>,
        accessToken: String
    ): ReadingResult {
        val body = JSONObject()
            .put("spreadType", spreadType.name)
            .put("cardIds", JSONArray(cardIds))
            .toString()

        val request = Request.Builder()
            .url(BuildConfig.BACKEND_URL)
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (response.code == 402) return@use ReadingResult.QuotaExhausted
                if (!response.isSuccessful) throw ApiException(response.code, payload.take(300))

                val text = JSONObject(payload).optString("text")
                if (text.isBlank()) throw ApiException(502, "empty response")
                ReadingResult.Success(text)
            }
        }
    }

    /**
     * Retry mechanism with exponential backoff for API calls.
     * Retries up to 3 times with increasing delays: 2s, 4s, 8s
     */
    private suspend inline fun <T> retryWithExponentialBackoff(
        maxRetries: Int = 3,
        initialDelayMs: Long = 2000,
        crossinline block: suspend () -> T
    ): T {
        var lastException: Exception? = null

        repeat(maxRetries) { attemptNumber ->
            try {
                Log.d(TAG, "Intento ${attemptNumber + 1}/$maxRetries de conexión con el backend")
                val result = block()
                Log.d(TAG, "Solicitud exitosa en intento ${attemptNumber + 1}")
                return result
            } catch (e: Exception) {
                lastException = e
                val isRetryable = e.isRetryable()

                Log.w(
                    TAG,
                    "Intento ${attemptNumber + 1}/$maxRetries falló" +
                            if (isRetryable) " (reintentable): ${e.message}" else " (no reintentable): ${e.message}",
                    e
                )

                // Only retry on specific retryable errors
                if (!isRetryable || attemptNumber == maxRetries - 1) {
                    throw e
                }

                // Calculate exponential backoff delay: 2s, 4s, 8s (2^attemptNumber)
                val delayMs = initialDelayMs * (1L shl attemptNumber)
                Log.d(TAG, "Esperando ${delayMs}ms antes del siguiente reintento...")
                delay(delayMs)
            }
        }

        // Should never reach here due to throw in catch, but for safety
        throw lastException ?: Exception("Error desconocido después de $maxRetries reintentos")
    }

    /**
     * Determines if an exception is retryable.
     * Network errors and timeouts are retryable; client errors (auth, quota, bad request) are not.
     */
    private fun Exception.isRetryable(): Boolean = when (this) {
        is IOException -> true                    // Network errors (includes SocketTimeoutException)
        is java.util.concurrent.TimeoutException -> true  // General timeout
        is ApiException -> status >= 500
        else -> false                             // Unknown errors - don't retry
    }

    companion object {
        private const val TAG = "ReadingApiService"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

sealed class ReadingResult {
    data class Success(val text: String) : ReadingResult()
    data class Failure(val message: String) : ReadingResult()
    object QuotaExhausted : ReadingResult()
}

class ApiException(val status: Int, message: String) : Exception("Backend error $status: $message")
