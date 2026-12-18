package com.fitpulse.planner.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

sealed interface CloudRecognitionState {
    data object Idle : CloudRecognitionState
    data object Loading : CloudRecognitionState
    data class Success(val result: CloudFoodRecognitionResult) : CloudRecognitionState
    data class Error(val message: String) : CloudRecognitionState
}

/** 直连用户自备的 OpenAI 兼容多模态 Chat Completions 接口；不记录密钥、图片或请求体。 */
class CloudFoodRecognizer {
    suspend fun recognize(
        config: CloudFoodRuntimeConfig,
        jpegBytes: ByteArray,
    ): CloudFoodRecognitionResult = withContext(Dispatchers.IO) {
        val requestJson = try {
            CloudFoodProtocol.buildRequestJson(config.model, jpegBytes)
        } catch (e: IllegalArgumentException) {
            throw CloudFoodException(e.message ?: "识别请求参数不正确")
        }
        val body = requestJson.toByteArray(Charsets.UTF_8)
        val connection = try {
            (URL(config.endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "FitPulse/1.3.0")
                setFixedLengthStreamingMode(body.size)
            }
        } catch (e: Exception) {
            throw CloudFoodException("接口地址无法访问，请检查配置")
        }
        try {
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            if (code in 200..299) {
                val responseBody = connection.inputStream.use { it.readLimited(MAX_RESPONSE_BYTES) }
                    .toString(Charsets.UTF_8)
                CloudFoodProtocol.parseResponse(responseBody)
            } else {
                runCatching { connection.errorStream?.use { it.readLimited(64_000) } }
                throw CloudFoodException(httpErrorMessage(code))
            }
        } catch (e: CloudFoodException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            throw CloudFoodException("云端识别超时，请检查网络后重试")
        } catch (_: SSLException) {
            throw CloudFoodException("HTTPS 安全连接失败，请检查接口地址与设备网络")
        } catch (_: UnknownHostException) {
            throw CloudFoodException("无法找到云端主机，请检查网络或接口地址")
        } catch (_: ConnectException) {
            throw CloudFoodException("无法连接云端服务，请检查网络或接口地址")
        } catch (_: IOException) {
            throw CloudFoodException("云端连接中断或响应异常，请稍后重试")
        } catch (_: Exception) {
            throw CloudFoodException("云端识别失败，请稍后重试")
        } finally {
            connection.disconnect()
        }
    }

    private fun InputStream.readLimited(maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw CloudFoodException("云端返回内容过大，无法安全解析")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun httpErrorMessage(code: Int): String = when (code) {
        400, 422 -> "云端拒绝了识别请求，请检查模型是否支持图片输入与 JSON 输出"
        401, 403 -> "API Key 无效或没有调用权限"
        404 -> "接口地址或模型名称不正确"
        413 -> "照片体积过大，无法上传识别"
        408 -> "云端识别超时，请稍后重试"
        429 -> "请求过于频繁或账户额度不足，请稍后重试"
        in 300..399 -> "接口地址发生重定向，请直接填写最终 HTTPS 地址"
        in 500..599 -> "云端服务暂时不可用，请稍后重试"
        else -> "云端请求失败（HTTP $code）"
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 60_000
        const val MAX_RESPONSE_BYTES = 2_000_000
    }
}
