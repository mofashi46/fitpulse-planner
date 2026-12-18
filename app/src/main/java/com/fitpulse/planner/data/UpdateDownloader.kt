package com.fitpulse.planner.data

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.fitpulse.planner.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class InstallLaunchResult { LAUNCHED, NEEDS_PERMISSION, FAILED }

object UpdateDownloader {
    private const val MAX_BYTES = 150L * 1024L * 1024L
    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val FILE_NAME = "fitpulse-update.apk"

    fun hasInstallPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.packageManager.canRequestPackageInstalls() else true

    suspend fun download(
        context: Context,
        asset: UpdateAsset,
        onProgress: (Int?) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        if (!asset.downloadUrl.startsWith("https://")) {
            throw UpdateCheckException("更新安装包地址不安全，已停止下载")
        }
        if (asset.size > MAX_BYTES) throw UpdateCheckException("安装包体积异常，已停止下载")
        val dir = File(context.cacheDir, "updates")
        dir.mkdirs()
        val target = File(dir, FILE_NAME)
        val temp = File(dir, "$FILE_NAME.part")
        target.delete()
        temp.delete()
        val connection = runCatching { URL(asset.downloadUrl).openConnection() as HttpURLConnection }.getOrElse {
            throw UpdateCheckException("更新下载地址无效")
        }
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "FitPulse-Android/${AppInfo.VERSION_NAME}")
            when (val code = connection.responseCode) {
                in 200..299 -> Unit
                403, 429 -> throw UpdateCheckException("下载请求受限，请稍后重试")
                else -> throw UpdateCheckException("下载失败（HTTP $code）")
            }
            val total = connection.contentLengthLong.takeIf { it in 1..MAX_BYTES }
            var downloaded = 0L
            var lastPercent = -1
            connection.inputStream.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        downloaded += count
                        if (downloaded > MAX_BYTES) throw UpdateCheckException("安装包体积异常，已停止下载")
                        output.write(buffer, 0, count)
                        if (total != null) {
                            val percent = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
            if (downloaded <= 0L) throw UpdateCheckException("下载内容为空，请稍后重试")
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            onProgress(100)
            target
        } catch (error: UpdateCheckException) {
            temp.delete()
            throw error
        } catch (_: IOException) {
            temp.delete()
            throw UpdateCheckException("下载中断，请检查网络后重试")
        } finally {
            connection.disconnect()
            temp.delete()
        }
    }

    fun downloadedFile(context: Context): File = File(File(context.cacheDir, "updates"), FILE_NAME)

    fun launchInstaller(context: Context, apk: File): InstallLaunchResult = runCatching {
        if (!apk.isFile) return InstallLaunchResult.FAILED
        if (!hasInstallPermission(context)) {
            openInstallPermissionSettings(context)
            return InstallLaunchResult.NEEDS_PERMISSION
        }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        (context.applicationContext as? Application ?: context).startActivity(intent)
        InstallLaunchResult.LAUNCHED
    }.getOrDefault(InstallLaunchResult.FAILED)

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

}
