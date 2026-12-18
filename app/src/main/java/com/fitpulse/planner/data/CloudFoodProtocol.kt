package com.fitpulse.planner.data

import com.fitpulse.planner.model.FoodCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.net.URI
import java.util.Base64
import kotlin.math.roundToInt

const val CLOUD_FOOD_ID_PREFIX = "food-cloud-"

class CloudFoodException(message: String) : Exception(message)

data class CloudFoodEstimate(
    val id: String,
    val name: String,
    val grams: Double,
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val category: FoodCategory,
    val confidence: Double,
    val note: String,
)

data class CloudFoodRecognitionResult(
    val estimates: List<CloudFoodEstimate>,
    val assumptions: String,
)

fun CloudFoodEstimate.toFoodLibraryItem(): com.fitpulse.planner.model.FoodLibraryItem =
    com.fitpulse.planner.model.FoodLibraryItem(
        id = id,
        name = name,
        category = category,
        caloriesPer100g = caloriesPer100g,
        proteinPer100g = proteinPer100g,
        carbsPer100g = carbsPer100g,
        fatPer100g = fatPer100g,
        defaultServingG = grams,
        unitHint = "AI 估算",
        isCustom = true,
    )

fun normalizeFoodName(raw: String): String =
    raw.trim().lowercase().replace(Regex("\\s+"), " ")

/** 云端多模态协议、响应清洗与安全边界；不依赖 Android，便于单元测试。 */
object CloudFoodProtocol {
    private const val MAX_FOODS = 15
    private const val MAX_ASSUMPTION_CHARS = 500
    private const val MAX_NOTE_CHARS = 160
    private const val MAX_NAME_CHARS = 60
    private const val MAX_ERROR_DETAIL_CHARS = 160
    private const val LEGACY_DEEPSEEK_HOST = "platform.deepseek.com"
    private const val DEEPSEEK_API_HOST = "api.deepseek.com"
    private val json = Json { ignoreUnknownKeys = true }

    private const val SYSTEM_PROMPT =
        "你是一名严谨的健身饮食与营养识别助手。请识别照片中所有可食用食物，并估算照片中这一份的实际重量、热量、蛋白质、碳水和脂肪。只输出一个 JSON 对象，不要 Markdown 代码块、解释或额外文字。格式必须为：{\"foods\":[{\"name\":\"食物名称\",\"grams\":150,\"calories\":250,\"protein_g\":35,\"carbs_g\":0,\"fat_g\":5,\"category\":\"PROTEIN\",\"confidence\":0.85,\"note\":\"估算依据\"}],\"assumptions\":\"份量、烹调油或酱料等额外假设\"}。category 只能是 PROTEIN、CARB、FAT、VEGGIE、SUPPLEMENT、SNACK、BEVERAGE；grams 是该份可食部分的克数；calories 是整份千卡；三大营养素均为整份克数；confidence 为 0 到 1；看不到食物时返回 foods 为空数组。"

    private const val USER_PROMPT =
        "请分析这张餐食照片。逐项列出可见食物，按常见中餐份量估算，并特别注明烹调油、酱料、油炸或勾芡带来的不确定性。只返回约定的 JSON。"

    /** 接受根地址、/v1 地址、完整 /chat/completions 地址，并只允许安全 HTTPS URL。 */
    fun normalizeEndpoint(raw: String): String {
        require(raw.none { it.code < 0x20 || it.code == 0x7f }) { "接口地址不能包含控制字符" }
        val input = raw.trim()
        require(input.isNotEmpty()) { "接口地址不能为空" }
        require(input.length <= 500) { "接口地址过长" }
        require(input.none { it.code <= 0x20 || it.code == 0x7f }) { "接口地址不能包含空格或控制字符" }
        require(!input.contains('\\')) { "接口地址格式不正确" }
        val uri = try {
            URI(input)
        } catch (_: Exception) {
            throw IllegalArgumentException("接口地址格式不正确")
        }
        require(uri.scheme.equals("https", ignoreCase = true)) { "接口地址必须使用 HTTPS" }
        require(uri.rawUserInfo == null) { "接口地址不能包含用户名或密码" }
        require(uri.rawQuery == null && uri.rawFragment == null) { "接口地址不能包含查询参数或片段" }
        require(!uri.host.isNullOrBlank()) { "接口地址缺少有效主机名" }
        require(uri.port == -1 || uri.port in 1..65535) { "接口端口不正确" }

        val decodedPath = uri.path.orEmpty()
        require(decodedPath.split('/').none { it == "." || it == ".." }) { "接口地址路径不能包含 . 或 .." }
        val trimmed = decodedPath.trimEnd('/')
        val finalPath = when {
            trimmed.isEmpty() -> "/v1/chat/completions"
            trimmed.endsWith("/chat/completions") -> trimmed
            else -> "$trimmed/chat/completions"
        }
        val rawHost = uri.host.lowercase()
        val host = if (rawHost == LEGACY_DEEPSEEK_HOST) DEEPSEEK_API_HOST else rawHost
        return try {
            URI("https", null, host, uri.port, finalPath, null, null).toASCIIString()
        } catch (_: Exception) {
            throw IllegalArgumentException("接口地址格式不正确")
        }
    }

    /** 仅迁移旧版保存在本机的 DeepSeek 网页平台域名；其他有效地址保持原样。 */
    fun migrateStoredEndpoint(raw: String): String {
        val input = raw.trim()
        if (input.isEmpty()) return raw
        val host = runCatching { URI(input).host?.lowercase() }.getOrNull()
        if (host != LEGACY_DEEPSEEK_HOST) return raw
        return runCatching { normalizeEndpoint(input) }.getOrDefault(raw)
    }

    /** 把 OpenAI 兼容接口的错误响应转换为安全、可理解且不泄露密钥的中文提示。 */
    fun describeHttpError(code: Int, responseBody: String): String {
        val trimmedBody = responseBody.trim()
        val lowerBody = trimmedBody.lowercase()
        val looksLikeHtml = lowerBody.contains("<html") ||
            lowerBody.contains("<!doctype html") ||
            lowerBody.contains("<body")
        val blockedPage = lowerBody.contains("request blocked")
        if (looksLikeHtml || blockedPage) {
            return if (blockedPage) {
                "接口返回了网页防火墙拦截页面，当前地址可能不是 API 接口。如使用 DeepSeek，请填写 https://api.deepseek.com，不要填写 platform.deepseek.com"
            } else {
                "接口返回了网页内容而不是 API 数据，请检查接口地址是否正确；如使用 DeepSeek，请填写 https://api.deepseek.com"
            }
        }

        val detail = extractErrorDetail(trimmedBody)
        val baseMessage = when {
            code == 402 || (code == 429 && indicatesInsufficientBalance(detail)) ->
                "账户余额不足，请检查服务商账户额度或充值后重试"
            code == 429 -> "请求过于频繁，请稍后重试"
            code == 400 || code == 422 -> "云端拒绝了识别请求，请检查模型是否支持图片输入与 JSON 输出"
            code == 401 || code == 403 -> "API Key 无效或没有调用权限"
            code == 404 -> "接口地址或模型名称不正确"
            code == 413 -> "照片体积过大，无法上传识别"
            code == 408 -> "云端识别超时，请稍后重试"
            code in 300..399 -> "接口地址发生重定向，请直接填写最终 HTTPS 地址"
            code in 500..599 -> "云端服务暂时不可用，请稍后重试"
            else -> "云端请求失败（HTTP $code）"
        }
        return if (detail.isBlank()) baseMessage else "$baseMessage（服务端提示：$detail）"
    }

    private fun extractErrorDetail(body: String): String {
        if (body.isBlank()) return ""
        val parsed = runCatching { json.parseToJsonElement(body) }.getOrNull()
        val root = parsed as? JsonObject
            ?: return sanitizeServerDetail(body.take(2_000))
        val error = root["error"]
        val rawDetail = when (error) {
            is JsonObject -> error.stringValue("message")
                ?: error.stringValue("msg")
                ?: error.stringValue("detail")
                ?: error.stringValue("code")
                ?: error.stringValue("type")
            is JsonPrimitive -> if (error is JsonNull) null else error.content
            else -> root.stringValue("message")
                ?: root.stringValue("detail")
                ?: root.stringValue("msg")
        } ?: root.stringValue("message")
            ?: root.stringValue("detail")
            ?: root.stringValue("msg")
            ?: root.stringValue("error")
        return sanitizeServerDetail(rawDetail.orEmpty())
    }

    private fun sanitizeServerDetail(raw: String): String {
        var safe = raw
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        safe = Regex("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{4,}").replace(safe, "Bearer [已隐藏]")
        safe = Regex("(?i)\\b(?:sk|rk|pk)-[A-Za-z0-9_-]{6,}\\b").replace(safe, "[密钥已隐藏]")
        safe = Regex("(?i)\\b(api[_-]?key|access[_-]?token|token)\\s*[:=]\\s*[^\\s,;\"']+").replace(safe) { match ->
            "${match.groupValues[1]}=[已隐藏]"
        }
        return if (safe.length > MAX_ERROR_DETAIL_CHARS) {
            safe.take(MAX_ERROR_DETAIL_CHARS).trimEnd() + "…"
        } else {
            safe
        }
    }

    private fun indicatesInsufficientBalance(detail: String): Boolean {
        val lower = detail.lowercase()
        return listOf(
            "insufficient balance",
            "insufficient_balance",
            "insufficient quota",
            "quota exceeded",
            "余额不足",
            "额度不足",
            "欠费",
            "账户余额",
        ).any { it in lower }
    }

    fun buildRequestJson(model: String, jpegBytes: ByteArray): String {
        val safeModel = model.trim()
        require(safeModel.isNotEmpty()) { "模型名称不能为空" }
        require(safeModel.length <= 120) { "模型名称过长" }
        require(jpegBytes.isNotEmpty()) { "照片内容为空" }
        require(jpegBytes.size <= 4_000_000) { "照片过大，无法上传识别" }
        val dataUrl = "data:image/jpeg;base64,${Base64.getEncoder().encodeToString(jpegBytes)}"
        return buildJsonObject {
            put("model", safeModel)
            put("temperature", 0.1)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", SYSTEM_PROMPT)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", USER_PROMPT)
                        })
                        add(buildJsonObject {
                            put("type", "image_url")
                            putJsonObject("image_url") { put("url", dataUrl) }
                        })
                    })
                })
            })
        }.toString()
    }

    fun parseResponse(responseJson: String): CloudFoodRecognitionResult {
        val root = try {
            json.parseToJsonElement(responseJson)
        } catch (_: Exception) {
            throw CloudFoodException("云端返回格式无法解析，请检查模型是否支持图片与 JSON 输出")
        }
        if (root is JsonObject && root["foods"] != null) return parsePayload(root)
        val content = extractAssistantContent(root)
            ?: throw CloudFoodException("云端响应中没有可读取的识别内容")
        val payload = extractFoodsObject(content)
            ?: throw CloudFoodException("云端没有返回符合约定的食物 JSON")
        return parsePayload(payload)
    }

    private fun extractAssistantContent(root: JsonElement): String? {
        val rootObject = root as? JsonObject ?: return null
        val choice = (rootObject["choices"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val message = choice["message"] as? JsonObject
        val content = message?.get("content")
        when (content) {
            is JsonPrimitive -> if (content !is JsonNull) return content.content.takeIf { it.isNotBlank() }
            is JsonArray -> {
                val text = content.mapNotNull { part ->
                    val obj = part as? JsonObject ?: return@mapNotNull null
                    val type = (obj["type"] as? JsonPrimitive)?.content.orEmpty()
                    if (type.isNotBlank() && type != "text" && type != "output_text") return@mapNotNull null
                    (obj["text"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
                }.joinToString("\n").takeIf { it.isNotBlank() }
                if (text != null) return text
            }
            else -> Unit
        }
        return (choice["text"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
    }

    /** 仅扫描字符串之外的平衡花括号，避免把食物备注里的 { } 当成 JSON 边界。 */
    private fun extractFoodsObject(content: String): JsonObject? {
        val candidates = mutableListOf<String>()
        var start = -1
        var depth = 0
        var inString = false
        var escaped = false
        content.forEachIndexed { index, char ->
            if (inString) {
                when {
                    escaped -> escaped = false
                    char == '\\' -> escaped = true
                    char == '"' -> inString = false
                }
            } else {
                when (char) {
                    '"' -> if (depth > 0) inString = true
                    '{' -> {
                        if (depth == 0) start = index
                        depth += 1
                    }
                    '}' -> if (depth > 0) {
                        depth -= 1
                        if (depth == 0 && start >= 0) {
                            candidates += content.substring(start, index + 1)
                            start = -1
                        }
                    }
                }
            }
        }
        val fenced = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
            .findAll(content)
            .map { it.groupValues[1].trim() }
            .toList()
        (candidates + fenced).forEach { candidate ->
            val parsed = runCatching { json.parseToJsonElement(candidate) }.getOrNull() as? JsonObject
            if (parsed != null && parsed["foods"] is JsonArray) return parsed
        }
        return null
    }

    private fun parsePayload(payload: JsonObject): CloudFoodRecognitionResult {
        val foods = payload["foods"] as? JsonArray
            ?: throw CloudFoodException("云端返回格式不符合约定：缺少 foods 列表")
        val estimates = foods.take(MAX_FOODS).mapIndexedNotNull { index, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            parseFood(obj, index)
        }
        if (estimates.isEmpty()) {
            throw CloudFoodException("未识别到清晰的食物，请重新拍摄或手动选择食物")
        }
        val assumptions = payload.stringValue("assumptions")
            ?.trim()
            ?.take(MAX_ASSUMPTION_CHARS)
            .orEmpty()
        return CloudFoodRecognitionResult(estimates, assumptions)
    }

    private fun parseFood(obj: JsonObject, index: Int): CloudFoodEstimate? {
        val name = obj.stringValue("name")?.trim()?.take(MAX_NAME_CHARS).orEmpty()
        if (name.isEmpty()) return null
        val rawGrams = obj.finiteNumber("grams") ?: return null
        if (rawGrams <= 0.0) return null
        val grams = rawGrams.coerceIn(1.0, 5000.0)
        val calories = (obj.finiteNumber("calories", "calories_kcal", "kcal") ?: 0.0).coerceIn(0.0, 50_000.0)
        val protein = (obj.finiteNumber("protein_g", "protein") ?: 0.0).coerceIn(0.0, 5000.0)
        val carbs = (obj.finiteNumber("carbs_g", "carbs", "carbohydrate_g") ?: 0.0).coerceIn(0.0, 5000.0)
        val fat = (obj.finiteNumber("fat_g", "fat") ?: 0.0).coerceIn(0.0, 5000.0)
        val factor = 100.0 / grams
        val caloriesPer100g = roundTwo((calories * factor).coerceIn(0.0, 10_000.0))
        val proteinPer100g = roundTwo((protein * factor).coerceIn(0.0, 1000.0))
        val carbsPer100g = roundTwo((carbs * factor).coerceIn(0.0, 1000.0))
        val fatPer100g = roundTwo((fat * factor).coerceIn(0.0, 1000.0))
        val rawConfidence = obj.finiteNumber("confidence") ?: 0.5
        val confidence = (if (rawConfidence > 1.0 && rawConfidence <= 100.0) rawConfidence / 100.0 else rawConfidence)
            .coerceIn(0.0, 1.0)
        val category = parseCategory(obj.stringValue("category"), name, protein, carbs, fat)
        val note = obj.stringValue("note")?.trim()?.take(MAX_NOTE_CHARS).orEmpty()
        val nameHash = Integer.toUnsignedString(normalizeFoodName(name).hashCode(), 16)
        val id = "$CLOUD_FOOD_ID_PREFIX$nameHash-${(caloriesPer100g * 10).roundToInt()}-$index"
        return CloudFoodEstimate(
            id = id,
            name = name,
            grams = grams,
            caloriesPer100g = caloriesPer100g,
            proteinPer100g = proteinPer100g,
            carbsPer100g = carbsPer100g,
            fatPer100g = fatPer100g,
            category = category,
            confidence = confidence,
            note = note,
        )
    }

    private fun parseCategory(raw: String?, name: String, protein: Double, carbs: Double, fat: Double): FoodCategory {
        val category = raw?.trim()?.uppercase().orEmpty()
        val mapped = when (category) {
            "PROTEIN", "蛋白质", "蛋白", "肉蛋", "肉蛋奶" -> FoodCategory.PROTEIN
            "CARB", "CARBS", "碳水化合物", "碳水", "主食" -> FoodCategory.CARB
            "FAT", "FATS", "脂肪", "油脂" -> FoodCategory.FAT
            "VEGGIE", "VEGETABLE", "FRUIT", "蔬菜", "水果", "蔬果", "蔬果膳食" -> FoodCategory.VEGGIE
            "SUPPLEMENT", "补剂", "运动补剂" -> FoodCategory.SUPPLEMENT
            "BEVERAGE", "DRINK", "饮品", "饮料" -> FoodCategory.BEVERAGE
            "SNACK", "DESSERT", "零食", "点心", "甜点" -> FoodCategory.SNACK
            else -> null
        }
        if (mapped != null) return mapped
        val lowerName = name.lowercase()
        return when {
            listOf("饮料", "牛奶", "豆浆", "咖啡", "茶", "果汁", "可乐", "苏打", "奶昔").any { it in lowerName } -> FoodCategory.BEVERAGE
            listOf("蛋白粉", "增肌粉", "补剂").any { it in lowerName } -> FoodCategory.SUPPLEMENT
            listOf("沙拉", "青菜", "蔬", "西兰花", "菠菜", "生菜", "番茄", "黄瓜", "水果", "苹果", "香蕉", "橙", "莓").any { it in lowerName } -> FoodCategory.VEGGIE
            listOf("蛋糕", "饼干", "薯片", "甜点", "冰淇淋", "巧克力", "糖").any { it in lowerName } -> FoodCategory.SNACK
            else -> {
                val proteinEnergy = protein * 4.0
                val carbEnergy = carbs * 4.0
                val fatEnergy = fat * 9.0
                when {
                    proteinEnergy >= carbEnergy && proteinEnergy >= fatEnergy && proteinEnergy > 0.0 -> FoodCategory.PROTEIN
                    fatEnergy >= carbEnergy && fatEnergy >= proteinEnergy && fatEnergy > 0.0 -> FoodCategory.FAT
                    carbEnergy > 0.0 -> FoodCategory.CARB
                    else -> FoodCategory.SNACK
                }
            }
        }
    }

    private fun JsonObject.stringValue(name: String): String? {
        val primitive = this[name] as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null
        return primitive.content.takeIf { primitive.isString }
    }

    private fun JsonObject.finiteNumber(vararg names: String): Double? {
        names.forEach { name ->
            val primitive = this[name] as? JsonPrimitive ?: return@forEach
            if (primitive is JsonNull) return@forEach
            val value = primitive.content.trim().toDoubleOrNull() ?: return@forEach
            if (value.isFinite()) return value
        }
        return null
    }

    private fun roundTwo(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}
