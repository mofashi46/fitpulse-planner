package com.fitpulse.planner.data

import com.fitpulse.planner.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    val size: Long = 0L,
)

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList(),
    val draft: Boolean = false,
    val prerelease: Boolean = false,
)

data class UpdateAsset(
    val name: String,
    val downloadUrl: String,
    val size: Long,
)

data class UpdateRelease(
    val tagName: String,
    val name: String,
    val notes: String,
    val htmlUrl: String,
    val assets: List<UpdateAsset>,
) {
    val displayVersion: String
        get() = tagName.ifBlank { name.ifBlank { "未知版本" } }
}

class UpdateCheckException(message: String) : Exception(message)

object UpdateChecker {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    fun parseLatestRelease(raw: String): UpdateRelease {
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(raw) }.getOrElse {
            throw UpdateCheckException("更新信息解析失败，请稍后重试")
        }
        val assets = dto.assets.map { UpdateAsset(it.name, it.downloadUrl, it.size) }
        return UpdateRelease(dto.tagName, dto.name, dto.body, dto.htmlUrl, assets)
    }

    fun compareVersions(left: String, right: String): Int {
        val a = versionParts(left)
        val b = versionParts(right)
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val diff = (a.getOrElse(index) { 0 }).compareTo(b.getOrElse(index) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    fun isNewerVersion(latest: String, current: String): Boolean = compareVersions(latest, current) > 0

    fun selectApkAsset(release: UpdateRelease): UpdateAsset? = release.assets.firstOrNull { asset ->
        asset.name.endsWith(".apk", ignoreCase = true) && asset.downloadUrl.startsWith("https://")
    }

    suspend fun checkLatest(): UpdateRelease = withContext(Dispatchers.IO) {
        if (AppInfo.isPlaceholderRepo) {
            throw UpdateCheckException("当前版本未配置更新地址，暂时无法检查更新")
        }
        val connection = runCatching {
            URL(AppInfo.githubLatestReleaseApi).openConnection() as HttpURLConnection
        }.getOrElse {
            throw UpdateCheckException("更新地址无效，请检查仓库配置")
        }
        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 12_000
            connection.readTimeout = 12_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "FitPulse-Android/${AppInfo.VERSION_NAME}")
            when (val code = connection.responseCode) {
                in 200..299 -> {
                    val raw = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    parseLatestRelease(raw)
                }
                404 -> throw UpdateCheckException("仓库中还没有发布 Release，请稍后再试")
                403, 429 -> throw UpdateCheckException("GitHub 请求过于频繁或受限，请稍后重试")
                else -> throw UpdateCheckException("检查更新失败（HTTP $code），请稍后重试")
            }
        } catch (error: UpdateCheckException) {
            throw error
        } catch (_: IOException) {
            throw UpdateCheckException("网络连接失败，请检查网络后重试")
        } finally {
            connection.disconnect()
        }
    }

    private fun versionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        return cleaned.split('.').map { part -> part.toIntOrNull() ?: 0 }
    }
}
