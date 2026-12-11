package com.wangzan101.mika.core.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

/**
 * 火山方舟 Seedance 视频生成的声明。依据方舟官方文档(2026-11 核对):
 * - 数据面 Base URL 只有 `https://ark.cn-beijing.volces.com/api/v3`(「Base URL 及鉴权」);Coding Plan 用的是另一个地址,不能生成视频。
 * - 各模型的取值(「创建视频生成任务」的 resolution / ratio / duration):
 *   Seedance 2.5:4–30 秒,480p/720p/1080p/4k;Seedance 2.5 flash:4–30 秒,480p/720p;
 *   Seedance 2.0:4–15 秒,480p/720p/1080p/4k;Seedance 2.0 fast / mini:4–15 秒,480p/720p。
 *   宽高比都可选 16:9、4:3、1:1、3:4、9:16、21:9;Seedance 2.5 首帧生视频只支持 adaptive(沿用首帧图的比例)。
 *   generate_audio 2.x 都支持(默认 true)。
 * flash / fast / mini 的完整模型 ID 文档里没给,按名字里的词认;认不出的模型(推理接入点 ep-…、旧版本)按各模型都支持的那部分给。
 */
object ArkSeedance : VideoBackend {
    override val id = "ark-seedance"
    override val modelHint = "doubao-seedance-2-0-mini-260615"

    private const val HOST = "ark.cn-beijing.volces.com"
    private const val PATH = "/api/v3"

    override suspend fun listModels(
        baseUrl: String,
        apiKey: String?,
        http: OkHttpClient,
        headers: Map<String, String>,
    ): Result<List<VideoModelOption>> = ArkVideoModels.list(baseUrl, apiKey, http, headers)

    private val ASPECTS = setOf("16:9", "9:16", "1:1", "4:3", "3:4", "21:9")
    private val BASIC_RESOLUTIONS = setOf("480p", "720p")
    private val ALL_RESOLUTIONS = setOf("480p", "720p", "1080p", "4k")

    override fun serves(baseUrl: String): Boolean {
        val url = baseUrl.trim().toHttpUrlOrNull() ?: return false
        return url.isHttps && url.host == HOST && url.port == 443 && url.encodedPath.trimEnd('/') == PATH
    }

    /** 只认 ID 里带 seedance 的官方模型;控制台推理接入点 `ep-…`、对话模型不认。 */
    override fun recognizes(model: String): Boolean = "seedance" in model.trim().lowercase()

    override fun capabilities(model: String): VideoCapabilities {
        val id = model.trim().lowercase()
        require(recognizes(id)) { "not a Seedance video model: $model" }
        val light = listOf("flash", "fast", "mini").any { it in id }
        return when {
            "seedance-2-5" in id -> VideoCapabilities(
                durations = 4..30, aspects = ASPECTS, resolutions = if (light) BASIC_RESOLUTIONS else ALL_RESOLUTIONS,
                supportsFirstFrame = true, firstFrameKeepsAspect = true, supportsAudio = true,
            )
            else -> VideoCapabilities(
                // 2.0 与名字里只有 seedance、未标 2.5 的都按 2.0 档
                durations = 4..15, aspects = ASPECTS, resolutions = if (light) BASIC_RESOLUTIONS else ALL_RESOLUTIONS,
                supportsFirstFrame = true, firstFrameKeepsAspect = false, supportsAudio = true,
            )
        }
    }

    override fun create(endpoint: VideoEndpoint): VideoModel = ArkSeedanceModel(
        endpoint.baseUrl, endpoint.apiKey, endpoint.model, capabilities(endpoint.model), endpoint.http, endpoint.headers,
        keySupplier = endpoint.nextKey, onKeyRejected = endpoint.onKeyRejected,
    )
}
