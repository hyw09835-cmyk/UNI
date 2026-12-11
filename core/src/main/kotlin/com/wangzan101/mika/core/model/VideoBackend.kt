package com.wangzan101.mika.core.model

import okhttp3.OkHttpClient

/**
 * 建一个视频模型要的连接信息:地址、Key、模型名、请求头都取自用户选的那家服务商。
 * Key 只放在这里交给适配器,不进日志、不进报错文字。
 * [nextKey] 不为 null 时适配器每次请求现取密钥池里的一把;[onKeyRejected] 是这把密钥被上游拒绝(429/401/403)时的记账回调。
 */
class VideoEndpoint(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val http: OkHttpClient,
    val headers: Map<String, String> = emptyMap(),
    val nextKey: (() -> String?)? = null,
    val onKeyRejected: ((key: String, retryAfterMs: Long?, status: Int) -> Unit)? = null,
)

/** 设置页点选用的视频模型:[id] 发给服务商,[label] 给人看。 */
data class VideoModelOption(val id: String, val label: String)

/**
 * 一种视频生成接口(协议)的声明:哪些服务商地址说这种协议、每个模型能做什么、怎么建适配器。
 *
 * 视频生成是服务商的一项能力,不是每家都有:设置页只列 [serves] 认得的服务商,任务里也只给认得的建端口。
 * 新接一家:写一个 [VideoModel] 适配器加一个 [VideoBackend],登记进 [VideoBackends.all];
 * 工具(`video_generate`)、App 侧的生成端口和任务都不用改。服务商须主流可信(见项目规则)。
 */
interface VideoBackend {
    /** 存进设置的名字;只能往后加,不改名、不删。 */
    val id: String

    /** 设置页模型输入框的示例(官方文档里的模型 ID)。 */
    val modelHint: String

    /** 服务商的这个 Base URL 说不说这种协议。只认官方文档写明的地址,自定义地址、中转一律不认。 */
    fun serves(baseUrl: String): Boolean

    /**
     * 这个 ID 是不是本协议认得出的视频模型。设置页只许从清单点选,任务里也只对认得出的建端口;
     * 手填的推理接入点、对话模型 ID 一律不认,避免时长/画幅按错能力配。
     */
    fun recognizes(model: String): Boolean

    /** [model] 能做什么,照官方文档逐个模型声明;只应对 [recognizes] 为真的 ID 调用。 */
    fun capabilities(model: String): VideoCapabilities

    /**
     * 从服务商官方接口拉当前账号可见的视频模型;没有列表接口时返回文档写明的那几档(如 OpenAI Sora)。
     * 失败时 [Result] 为 failure,成功时列表可能为空(账号未开通视频模型)。设置页不提供手填。
     */
    suspend fun listModels(
        baseUrl: String,
        apiKey: String?,
        http: OkHttpClient,
        headers: Map<String, String> = emptyMap(),
    ): Result<List<VideoModelOption>>

    fun create(endpoint: VideoEndpoint): VideoModel
}

/** 已接入的视频生成协议。 */
object VideoBackends {
    val all: List<VideoBackend> = listOf(ArkSeedance, OpenAiVideos)

    fun of(id: String?): VideoBackend? = all.firstOrNull { it.id == id }

    /** 这个服务商地址能用哪种协议生成视频;都不认时为 null。 */
    fun forBaseUrl(baseUrl: String): VideoBackend? = all.firstOrNull { it.serves(baseUrl) }
}
