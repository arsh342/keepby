package com.arsh.keepby.data.remote

import android.content.Context
import com.arsh.keepby.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class RetailerRulesPayload(
    val schemaVersion: Int,
    val updatedAt: String,
    val retailers: List<RetailerRuleDto>,
)

@Serializable
data class RetailerRuleDto(
    val merchantKey: String,
    val displayName: String,
    val aliases: List<String> = emptyList(),
    val returnDays: Int,
    val warrantyMonths: Int = 12,
)

sealed interface RulesSyncResult {
    data class Updated(val payload: RetailerRulesPayload, val etag: String?) : RulesSyncResult
    data object NotModified : RulesSyncResult
    data class Failed(val reason: String) : RulesSyncResult
}

/**
 * Loads bundled assets/retailers.json and performs optional ETag-cached HTTPS refresh.
 * App remains 100% functional if offline or remote endpoint is unreachable.
 */
class RetailerRulesRemoteSource(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    fun loadBundledFallback(): RetailerRulesPayload {
        val assetText = runCatching {
            context.assets.open("retailers.json").bufferedReader().use { it.readText() }
        }.getOrNull()

        if (!assetText.isNullOrBlank()) {
            runCatching { json.decodeFromString<RetailerRulesPayload>(assetText) }
                .getOrNull()
                ?.let { return it }
        }

        return RetailerRulesPayload(
            schemaVersion = 1,
            updatedAt = "2026-12-24",
            retailers = listOf(
                RetailerRuleDto("amazon", "Amazon", listOf("amazon.com", "amazon.in", "amazon.co.uk"), 30, 12),
                RetailerRuleDto("flipkart", "Flipkart", listOf("flipkart.com"), 7, 12),
                RetailerRuleDto("bestbuy", "Best Buy", listOf("bestbuy.com"), 15, 12),
                RetailerRuleDto("zara", "Zara", listOf("zara.com"), 30, 0),
                RetailerRuleDto("apple", "Apple Store", listOf("apple.com"), 14, 12),
            ),
        )
    }

    suspend fun fetchRemoteIfChanged(currentEtag: String?): RulesSyncResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(BuildConfig.RETAILER_RULES_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 5_000
                    if (!currentEtag.isNullOrBlank()) setRequestProperty("If-None-Match", currentEtag)
                }
                try {
                    when (val code = connection.responseCode) {
                        HttpURLConnection.HTTP_NOT_MODIFIED -> RulesSyncResult.NotModified
                        HttpURLConnection.HTTP_OK -> {
                            val body = connection.inputStream.bufferedReader().use { it.readText() }
                            val payload = json.decodeFromString<RetailerRulesPayload>(body)
                            RulesSyncResult.Updated(payload, connection.getHeaderField("ETag"))
                        }
                        else -> RulesSyncResult.Failed("HTTP $code")
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrElse { err ->
                RulesSyncResult.Failed(err.message ?: "Network error")
            }
        }
}
