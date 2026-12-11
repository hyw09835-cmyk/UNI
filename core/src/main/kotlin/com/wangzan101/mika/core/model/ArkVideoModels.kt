package com.wangzan101.mika.core.model

import com.wangzan101.mika.core.net.jsonObjectOrNull
import com.wangzan101.mika.core.net.str
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 火山方舟 Models API 里的视频生成模型列表。
 * `GET {base}/models`,筛 `domain=VideoGeneration`(见方舟「Models API」);没有 domain 时用 id/name 含 seedance 兜底。
 */
object ArkVideoModels {
    const val DOMAIN = "VideoGeneration"

    private val json = Json { ignoreUnknownKeys = true }

    /** 解析官方列表响应;只留视频生成模型,便宜档(mini / flash / fast)排前面。 */
    fun parse(root: JsonObject): List<VideoModelOption> {
        val data = root["data"] as? JsonArray ?: return emptyList()
        return data.mapNotNull { (it as? JsonObject)?.let(::option) }
            .distinctBy { it.id.lowercase() }
            .sortedWith(compareBy<VideoModelOption> { cheapRank(it.id) }.thenBy { it.label.lowercase() })
    }

    suspend fun list(
        baseUrl: String,
        apiKey: String?,
        http: OkHttpClient,
        headers: Map<String, String> = emptyMap(),
    ): Result<List<VideoModelOption>> {
        val url = (baseUrl.trim().trimEnd('/') + "/models").toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("bad_url"))
        val req = try {
            Request.Builder().url(url).get().apply {
                headers.forEach { (k, v) -> header(k, v) }
                if (!apiKey.isNullOrEmpty()) header("Authorization", "Bearer $apiKey")
            }.build()
        } catch (e: IllegalArgumentException) {
            return Result.failure(e)
        }
        return try {
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("http_${resp.code}"))
                }
                val root = json.jsonObjectOrNull(body)
                    ?: return Result.failure(IllegalStateException("bad_json"))
                Result.success(parse(root))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun option(o: JsonObject): VideoModelOption? {
        val id = o.str("id")?.takeIf { it.isNotBlank() } ?: return null
        val domain = o.str("domain").orEmpty()
        val name = o.str("name").orEmpty()
        val video = domain.equals(DOMAIN, ignoreCase = true) ||
            "seedance" in id.lowercase() ||
            "seedance" in name.lowercase()
        if (!video) return null
        val version = o.str("version").orEmpty()
        val label = when {
            name.isNotEmpty() && version.isNotEmpty() && !name.contains(version) -> "$name ($version)"
            name.isNotEmpty() -> name
            else -> id
        }
        return VideoModelOption(id, label)
    }

    /** mini / flash / fast 优先,方便选最便宜的。 */
    private fun cheapRank(id: String): Int {
        val s = id.lowercase()
        return when {
            "mini" in s -> 0
            "flash" in s -> 1
            "fast" in s -> 2
            else -> 3
        }
    }
}
