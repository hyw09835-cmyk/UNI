package com.wangzan101.mika.about

import java.net.URLEncoder

/**
 * 更新与下载白名单用的地址。关于页不再展示作者、社交账号、仓库入口;
 * [X] / [NEW_ISSUE] 等个人入口留空,避免界面误开。
 */
object MikaLinks {
    const val REPO = "https://github.com/hyw09835-cmyk/UNI"
    const val REPO_LABEL = ""
    const val README = ""
    const val RELEASES = "$REPO/releases"
    const val NEW_ISSUE = ""
    const val X = ""
    const val X_HANDLE = ""
    /** 检查更新用的发布接口(不登录,每小时有次数限制)。 */
    const val LATEST_RELEASE_API = "https://api.github.com/repos/hyw09835-cmyk/UNI/releases/latest"

    /** 反馈时预先填进问题模板的设备与版本信息。 */
    data class Device(
        val manufacturer: String,
        val model: String,
        val androidRelease: String,
        val sdk: Int,
        val versionName: String,
        val build: String,
    )

    /** 问题模板 .github/ISSUE_TEMPLATE/bug_report.yml;仓库关了空白问题,反馈必须指向模板。 */
    const val BUG_TEMPLATE = "bug_report.yml"

    /** 预先填进问题模板的字段(键是模板里的字段 id):UNI 版本、机型、安卓版本。 */
    fun issueFields(d: Device): Map<String, String> {
        val model = if (d.model.startsWith(d.manufacturer, ignoreCase = true)) d.model else "${d.manufacturer} ${d.model}"
        return linkedMapOf(
            "mika-version" to "${d.versionName} (${d.build})",
            "model" to model.trim(),
            "system" to "${d.androidRelease} (SDK ${d.sdk})",
        )
    }

    /** 新建问题的地址;个人反馈入口已关闭时返回空串。 */
    fun issueUrl(d: Device): String {
        if (NEW_ISSUE.isBlank()) return ""
        return "$NEW_ISSUE?template=$BUG_TEMPLATE&" + issueFields(d).entries.joinToString("&") { (k, v) -> "$k=${encode(v)}" }
    }

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
