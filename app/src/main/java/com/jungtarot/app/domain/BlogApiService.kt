package com.jungtarot.app.domain

import android.util.Log
import com.jungtarot.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Reads published articles from PostgREST. The table is public read-only, so the anon
 * key is enough; the user token is attached when available.
 */
class BlogApiService(private val client: OkHttpClient = defaultClient()) {

    suspend fun fetchArticles(token: String?): Result<List<Article>> =
        request(SELECT + "&published=eq.true&order=published_at.asc", token)

    suspend fun fetchArticle(slug: String, token: String?): Result<Article> =
        request(
            SELECT + "&slug=eq.${URLEncoder.encode(slug, "UTF-8")}&published=eq.true",
            token
        ).mapCatching { articles ->
            articles.firstOrNull() ?: throw IOException("article not found: $slug")
        }

    private suspend fun request(query: String, token: String?): Result<List<Article>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder()
                    .url("${BuildConfig.SUPABASE_URL}/rest/v1/articles?$query")
                    .header("apikey", BuildConfig.SUPABASE_ANON_KEY)
                if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")

                client.newCall(builder.get().build()).execute().use { response ->
                    val payload = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        Log.w(TAG, "articles ${response.code}: ${payload.take(200)}")
                        throw IOException("HTTP ${response.code}")
                    }
                    parseArticles(payload)
                }
            }
        }

    private fun parseArticles(payload: String): List<Article> {
        val array = JSONArray(payload)
        return (0 until array.length()).map { index ->
            val json = array.getJSONObject(index)
            Article(
                slug = json.optString("slug"),
                title = json.optString("title"),
                excerpt = json.optString("excerpt"),
                bodyMarkdown = json.optString("body_markdown"),
                conceptTags = json.optJSONArray("concept_tags")?.let { tags ->
                    (0 until tags.length()).map { index -> tags.optString(index) }
                }.orEmpty(),
                publishedAt = json.optString("published_at")
                    .takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }

    companion object {
        private const val TAG = "BlogApiService"
        private const val SELECT =
            "select=slug,title,excerpt,body_markdown,concept_tags,published_at"

        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
