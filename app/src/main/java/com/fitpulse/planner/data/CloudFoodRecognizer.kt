package com.fitpulse.planner.data

import com.fitpulse.planner.AppInfo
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
                setRequestProperty("User-Agent", "FitPulse/${AppInfo.VERSION_NAME}")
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
                val errorBody = runCatching {
                    connection.errorStream?.use { it.readAtMost(MAX_ERROR_BYTES) }
                        ?.toString(Charsets.UTF_8)
                        .orEmpty()
                }.getOrDefault("")
                throw CloudFoodException(CloudFoodProtocol.describeHttpError(code, errorBody))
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

    private fun InputStream.readAtMost(maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var remaining = maxBytes
        while (remaining > 0) {
            val count = read(buffer, 0, minOf(buffer.size, remaining))
            if (count <= 0) break
            output.write(buffer, 0, count)
            remaining -= count
        }
        return output.toByteArray()
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 60_000
        const val MAX_RESPONSE_BYTES = 2_000_000
        const val MAX_ERROR_BYTES = 64_000
    }
}
