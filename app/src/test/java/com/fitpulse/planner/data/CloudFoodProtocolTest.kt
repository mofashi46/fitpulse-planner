package com.fitpulse.planner.data

import com.fitpulse.planner.model.FoodCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

class CloudFoodProtocolTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun foodJson(
        name: String = "鸡胸肉",
        grams: String = "150",
        calories: String = "250",
        protein: String = "35",
        carbs: String = "0",
        fat: String = "5",
        category: String? = "PROTEIN",
        confidence: String = "0.85",
        note: String? = "估算依据",
    ): String = buildJsonObject {
        put("name", name)
        put("grams", grams.toDouble())
        put("calories", calories.toDouble())
        put("protein_g", protein.toDouble())
        put("carbs_g", carbs.toDouble())
        put("fat_g", fat.toDouble())
        if (category != null) put("category", category)
        put("confidence", confidence.toDouble())
        if (note != null) put("note", note)
    }.toString()

    private fun foodsPayload(vararg foods: String, assumptions: String = "按常见中餐份量估算"): String =
        """{"foods":[${foods.joinToString(",")}],"assumptions":${JsonPrimitive(assumptions)}}"""

    private fun chatResponse(content: String): String = buildJsonObject {
        put("id", "chatcmpl-test")
        put("choices", buildJsonArray {
            add(buildJsonObject {
                put("index", 0)
                put("message", buildJsonObject {
                    put("role", "assistant")
                    put("content", content)
                })
            })
        })
    }.toString()

    private fun chatResponseParts(vararg parts: String): String = buildJsonObject {
        put("choices", buildJsonArray {
            add(buildJsonObject {
                put("message", buildJsonObject {
                    put("content", buildJsonArray {
                        parts.forEach { text ->
                            add(buildJsonObject {
                                put("type", "text")
                                put("text", text)
                            })
                        }
                    })
                })
            })
        })
    }.toString()

    private fun assertRejectsEndpoint(raw: String) {
        try {
            CloudFoodProtocol.normalizeEndpoint(raw)
            fail("应拒绝非法接口地址：$raw")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    // ---------- 1. URL 校验与规范化 ----------

    @Test
    fun normalizeEndpoint_completesMissingPathSegments() {
        assertEquals("https://api.example.com/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://api.example.com"))
        assertEquals("https://api.example.com/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://api.example.com/"))
        assertEquals("https://api.example.com/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://api.example.com/v1"))
        assertEquals("https://api.example.com/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://api.example.com/v1/"))
        assertEquals("https://api.example.com/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://api.example.com/v1/chat/completions"))
        assertEquals("https://api.example.com/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("  https://api.example.com/v1  "))
    }

    @Test
    fun normalizeEndpoint_keepsPortAndLowercasesHost() {
        assertEquals("https://api.example.com:8443/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("HTTPS://API.Example.COM:8443/v1"))
        assertEquals("https://gateway.example.com/openai/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://gateway.example.com/openai/v1"))
        assertEquals("https://gateway.example.com/openai/v1/chat/completions", CloudFoodProtocol.normalizeEndpoint("https://gateway.example.com/openai/v1/chat/completions"))
    }

    @Test
    fun normalizeEndpoint_rejectsUnsafeOrMalformedAddresses() {
        listOf(
            "",
            "   ",
            "http://api.example.com/v1",
            "ftp://api.example.com/v1",
            "api.example.com/v1",
            "https://user:pass@api.example.com/v1",
            "https://api.example.com/v1?key=1",
            "https://api.example.com/v1#frag",
            "https://api.example.com/v1/../admin",
            "https://api.example.com/./v1",
            "https://api example.com/v1",
            "https://api.example.com/v1\\evil",
            "https://",
            "https://api.example.com/v1\n",
            "https://api.example.com:99999/v1",
        ).forEach { assertRejectsEndpoint(it) }
    }

    @Test
    fun normalizeEndpoint_upgradesLegacyDeepSeekPlatformHost() {
        val expected = "https://api.deepseek.com/v1/chat/completions"
        listOf(
            "https://platform.deepseek.com",
            "https://platform.deepseek.com/",
            "https://platform.deepseek.com/v1",
            "https://platform.deepseek.com/v1/",
            "https://platform.deepseek.com/v1/chat/completions",
            "  HTTPS://PLATFORM.DEEPSEEK.COM/v1  ",
        ).forEach { raw ->
            assertEquals(raw, expected, CloudFoodProtocol.normalizeEndpoint(raw))
        }
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            CloudFoodProtocol.normalizeEndpoint("https://platform.deepseek.com/chat/completions"),
        )
        assertEquals(expected, CloudFoodProtocol.normalizeEndpoint("https://api.deepseek.com"))
    }

    @Test
    fun normalizeEndpoint_doesNotRewriteLookalikeHosts() {
        assertEquals(
            "https://platform.deepseek.com.evil.example/v1/chat/completions",
            CloudFoodProtocol.normalizeEndpoint("https://platform.deepseek.com.evil.example/v1"),
        )
        assertEquals(
            "https://api-platform.deepseek.com/v1/chat/completions",
            CloudFoodProtocol.normalizeEndpoint("https://api-platform.deepseek.com/v1"),
        )
    }

    @Test
    fun migrateStoredEndpoint_onlyUpgradesLegacyDeepSeekHost() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            CloudFoodProtocol.migrateStoredEndpoint("https://platform.deepseek.com/v1"),
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            CloudFoodProtocol.migrateStoredEndpoint(" HTTPS://PLATFORM.DEEPSEEK.COM/v1 "),
        )
        val current = "https://api.deepseek.com/v1"
        assertEquals(current, CloudFoodProtocol.migrateStoredEndpoint(current))
        val gateway = "https://gateway.example.com/openai/v1"
        assertEquals(gateway, CloudFoodProtocol.migrateStoredEndpoint(gateway))
        val malformed = "https://platform.deepseek.com/v1/../admin"
        assertEquals(malformed, CloudFoodProtocol.migrateStoredEndpoint(malformed))
        assertEquals("", CloudFoodProtocol.migrateStoredEndpoint(""))
    }

    @Test
    fun describeHttpError_keepsSanitizedServerDetail() {
        val message = CloudFoodProtocol.describeHttpError(
            401,
            """{"error":{"message":"Authentication Fails","type":"authentication_error"}}""",
        )
        assertTrue(message.contains("API Key 无效或没有调用权限"))
        assertTrue(message.contains("Authentication Fails"))
    }

    @Test
    fun describeHttpError_distinguishesBalanceFromRateLimit() {
        val balance = CloudFoodProtocol.describeHttpError(
            402,
            """{"error":{"message":"Insufficient Balance"}}""",
        )
        assertTrue(balance.contains("账户余额不足"))
        assertTrue(balance.contains("Insufficient Balance"))

        val rateLimit = CloudFoodProtocol.describeHttpError(
            429,
            """{"error":{"message":"Rate limit reached"}}""",
        )
        assertTrue(rateLimit.contains("请求过于频繁，请稍后重试"))
        assertFalse(rateLimit.contains("余额不足"))

        val quotaOn429 = CloudFoodProtocol.describeHttpError(
            429,
            """{"error":{"message":"insufficient_balance"}}""",
        )
        assertTrue(quotaOn429.contains("账户余额不足"))
    }

    @Test
    fun describeHttpError_flagsHtmlBlockPageWithDeepSeekHint() {
        val blocked = CloudFoodProtocol.describeHttpError(
            429,
            "<html><body>Error - Request Blocked</body></html>",
        )
        assertTrue(blocked.contains("网页防火墙拦截页面"))
        assertTrue(blocked.contains("https://api.deepseek.com"))
        assertTrue(blocked.contains("platform.deepseek.com"))
        assertFalse(blocked.contains("请求过于频繁，请稍后重试"))

        val genericHtml = CloudFoodProtocol.describeHttpError(502, "<html><body>Bad Gateway</body></html>")
        assertTrue(genericHtml.contains("网页内容而不是 API 数据"))
        assertTrue(genericHtml.contains("https://api.deepseek.com"))
    }

    @Test
    fun describeHttpError_handlesPlainTextFallbackAndEmptyBody() {
        val plain = CloudFoodProtocol.describeHttpError(502, "upstream unavailable")
        assertTrue(plain.contains("云端服务暂时不可用，请稍后重试"))
        assertTrue(plain.contains("服务端提示：upstream unavailable"))
        assertEquals("云端服务暂时不可用，请稍后重试", CloudFoodProtocol.describeHttpError(503, "   "))

        val rootMessage = CloudFoodProtocol.describeHttpError(404, """{"message":"Model not found"}""")
        assertTrue(rootMessage.contains("接口地址或模型名称不正确"))
        assertTrue(rootMessage.contains("Model not found"))
    }

    @Test
    fun describeHttpError_redactsSecrets() {
        val payload = buildJsonObject {
            put("error", buildJsonObject {
                put("message", "Bad key sk-abcdef1234567890 / Bearer abc.def.ghi / api_key=topsecret99")
            })
        }.toString()
        val message = CloudFoodProtocol.describeHttpError(401, payload)
        assertFalse(message.contains("abcdef1234567890"))
        assertFalse(message.contains("abc.def.ghi"))
        assertFalse(message.contains("topsecret99"))
        assertTrue(message.contains("[密钥已隐藏]"))
        assertTrue(message.contains("Bearer [已隐藏]"))
        assertTrue(message.contains("api_key=[已隐藏]"))
    }

    @Test
    fun describeHttpError_truncatesLongMessageAndNormalizesWhitespace() {
        val payload = buildJsonObject {
            put("error", buildJsonObject {
                put("message", " 第一行\n  第二行 " + "长".repeat(300))
            })
        }.toString()
        val message = CloudFoodProtocol.describeHttpError(500, payload)
        assertTrue(message.contains("第一行 第二行"))
        assertTrue(message.contains("…）"))
        assertFalse(message.contains("\n"))
        assertTrue(message.length < 260)
    }

    @Test
    fun describeHttpError_usesStatusFallbackWhenBodyIsEmpty() {
        assertEquals("接口地址或模型名称不正确", CloudFoodProtocol.describeHttpError(404, ""))
        assertEquals("照片体积过大，无法上传识别", CloudFoodProtocol.describeHttpError(413, ""))
        assertEquals("云端识别超时，请稍后重试", CloudFoodProtocol.describeHttpError(408, ""))
        assertEquals("请求过于频繁，请稍后重试", CloudFoodProtocol.describeHttpError(429, ""))
        assertEquals("接口地址发生重定向，请直接填写最终 HTTPS 地址", CloudFoodProtocol.describeHttpError(302, ""))
    }

    // ---------- 2. 请求 JSON ----------

    @Test
    fun buildRequestJson_containsModelAndImageDataUrl() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        val raw = CloudFoodProtocol.buildRequestJson("vision-model", bytes)
        val request = json.parseToJsonElement(raw).jsonObject
        assertEquals("vision-model", request["model"]!!.jsonPrimitive.content)
        assertEquals("0.1", request["temperature"]!!.jsonPrimitive.content)
        val messages = request["messages"]!!.jsonArray
        assertEquals(2, messages.size)
        val userContent = messages[1].jsonObject["content"]!!.jsonArray
        val imagePart = userContent.last().jsonObject
        assertEquals("image_url", imagePart["type"]!!.jsonPrimitive.content)
        val url = imagePart["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content
        assertEquals("data:image/jpeg;base64," + Base64.getEncoder().encodeToString(bytes), url)
        assertFalse("请求体只应包含图片数据与提示词", raw.contains("sk-secret"))
    }

    @Test
    fun buildRequestJson_rejectsInvalidInputs() {
        try {
            CloudFoodProtocol.buildRequestJson("", byteArrayOf(1))
            fail("模型名为空应拒绝")
        } catch (_: IllegalArgumentException) {
        }
        try {
            CloudFoodProtocol.buildRequestJson("m", ByteArray(0))
            fail("空图片应拒绝")
        } catch (_: IllegalArgumentException) {
        }
        try {
            CloudFoodProtocol.buildRequestJson("m", ByteArray(4_000_001))
            fail("超大图片应拒绝")
        } catch (_: IllegalArgumentException) {
        }
    }

    // ---------- 3. 响应解析 ----------

    @Test
    fun parseResponse_handlesPlainContentString() {
        val content = foodsPayload(foodJson())
        val result = CloudFoodProtocol.parseResponse(chatResponse(content))
        assertEquals(1, result.estimates.size)
        val food = result.estimates.first()
        assertEquals("鸡胸肉", food.name)
        assertEquals(150.0, food.grams, 0.0001)
        assertEquals("按常见中餐份量估算", result.assumptions)
    }

    @Test
    fun parseResponse_handlesSegmentedContentArray() {
        val content = foodsPayload(foodJson(name = "糙米饭", category = "CARB"))
        val half = content.length / 2
        val response = chatResponseParts(content.substring(0, half), content.substring(half))
        val result = CloudFoodProtocol.parseResponse(response)
        assertEquals("糙米饭", result.estimates.first().name)
        assertEquals(FoodCategory.CARB, result.estimates.first().category)
    }

    @Test
    fun parseResponse_handlesMarkdownJsonFence() {
        val content = "```json\n${foodsPayload(foodJson())}\n```"
        val result = CloudFoodProtocol.parseResponse(chatResponse(content))
        assertEquals(1, result.estimates.size)
    }

    @Test
    fun parseResponse_handlesExplanatoryProseAroundJson() {
        val content = "好的，以下是估算结果：\n${foodsPayload(foodJson())}\n以上仅供参考。"
        val result = CloudFoodProtocol.parseResponse(chatResponse(content))
        assertEquals(1, result.estimates.size)
    }

    @Test
    fun parseResponse_bracesInsideStringsDoNotBreakExtraction() {
        val content = "说明 {不是JSON} 结果：${foodsPayload(foodJson(name = "鸡胸肉{香煎}", note = "含 { } 的备注"))}"
        val result = CloudFoodProtocol.parseResponse(chatResponse(content))
        val food = result.estimates.first()
        assertEquals("鸡胸肉{香煎}", food.name)
        assertEquals("含 { } 的备注", food.note)
    }

    @Test
    fun parseResponse_acceptsDirectFoodsObject() {
        val result = CloudFoodProtocol.parseResponse(foodsPayload(foodJson()))
        assertEquals(1, result.estimates.size)
    }

    @Test
    fun parseResponse_rejectsInvalidJsonAndEmptyFoods() {
        try {
            CloudFoodProtocol.parseResponse("not a json at all")
            fail("非法 JSON 应抛出 CloudFoodException")
        } catch (e: CloudFoodException) {
            assertTrue(e.message.orEmpty().isNotBlank())
        }
        try {
            CloudFoodProtocol.parseResponse(chatResponse("""{"foods":[]}"""))
            fail("空 foods 应抛出 CloudFoodException")
        } catch (e: CloudFoodException) {
            assertTrue(e.message.orEmpty().contains("未识别"))
        }
    }

    @Test
    fun parseResponse_skipsNonFiniteAndNonNumericValues() {
        val bad = buildJsonObject {
            put("name", "神秘食物")
            put("grams", "NaN")
            put("calories", 100)
        }.toString()
        try {
            CloudFoodProtocol.parseResponse(chatResponse("""{"foods":[$bad]}"""))
            fail("非有限数值应被跳过并最终报错")
        } catch (e: CloudFoodException) {
            assertTrue(e.message.orEmpty().contains("未识别"))
        }

        val mixed = buildJsonObject {
            put("name", "混合餐")
            put("grams", 100)
            put("calories", "abc")
            put("protein_g", "Infinity")
        }.toString()
        val result = CloudFoodProtocol.parseResponse(chatResponse("""{"foods":[$mixed]}"""))
        assertEquals(1, result.estimates.size)
        assertEquals(0.0, result.estimates.first().caloriesPer100g, 0.0001)
        assertEquals(0.0, result.estimates.first().proteinPer100g, 0.0001)
    }

    // ---------- 4. 数值清洗与边界 ----------

    @Test
    fun parseFood_convertsWholeDishTotalsToPer100g() {
        val result = CloudFoodProtocol.parseResponse(
            chatResponse(foodsPayload(foodJson(name = "烤鸡腿", grams = "200", calories = "300", protein = "40", carbs = "10", fat = "5"))),
        )
        val food = result.estimates.first()
        assertEquals(150.0, food.caloriesPer100g, 0.0001)
        assertEquals(20.0, food.proteinPer100g, 0.0001)
        assertEquals(5.0, food.carbsPer100g, 0.0001)
        assertEquals(2.5, food.fatPer100g, 0.0001)
        assertEquals(200.0, food.grams, 0.0001)
    }

    @Test
    fun parseFood_clampsOutOfRangeValues() {
        val huge = CloudFoodProtocol.parseResponse(
            chatResponse(foodsPayload(foodJson(grams = "999999", calories = "999999", protein = "99999", carbs = "99999", fat = "99999"))),
        ).estimates.first()
        assertEquals(5000.0, huge.grams, 0.0001)
        assertTrue(huge.caloriesPer100g <= 10_000.0)
        assertTrue(huge.proteinPer100g <= 1000.0)
        assertTrue(huge.carbsPer100g <= 1000.0)
        assertTrue(huge.fatPer100g <= 1000.0)

        val negative = CloudFoodProtocol.parseResponse(
            chatResponse(foodsPayload(foodJson(grams = "100", calories = "-50", protein = "-1", carbs = "-2", fat = "-3"))),
        ).estimates.first()
        assertEquals(0.0, negative.caloriesPer100g, 0.0001)
        assertEquals(0.0, negative.proteinPer100g, 0.0001)
        assertEquals(0.0, negative.carbsPer100g, 0.0001)
        assertEquals(0.0, negative.fatPer100g, 0.0001)
    }

    @Test
    fun parseResponse_capsFoodCountAt15() {
        val foods = (1..20).map { foodJson(name = "食物$it") }
        val result = CloudFoodProtocol.parseResponse(chatResponse(foodsPayload(*foods.toTypedArray())))
        assertEquals(15, result.estimates.size)
    }

    @Test
    fun parseResponse_clampsConfidenceAndSupportsPercentInput() {
        val low = CloudFoodProtocol.parseResponse(chatResponse(foodsPayload(foodJson(confidence = "-1")))).estimates.first()
        assertEquals(0.0, low.confidence, 0.0001)
        val percent = CloudFoodProtocol.parseResponse(chatResponse(foodsPayload(foodJson(confidence = "85")))).estimates.first()
        assertEquals(0.85, percent.confidence, 0.0001)
        val high = CloudFoodProtocol.parseResponse(chatResponse(foodsPayload(foodJson(confidence = "999")))).estimates.first()
        assertEquals(1.0, high.confidence, 0.0001)
        val missing = CloudFoodProtocol.parseResponse(
            chatResponse("""{"foods":[{"name":"水煮蛋","grams":60,"calories":90,"protein_g":7,"carbs_g":1,"fat_g":6}]}"""),
        ).estimates.first()
        assertEquals(0.5, missing.confidence, 0.0001)
    }

    @Test
    fun parseResponse_truncatesLongAssumptionsAndNotes() {
        val longNote = "注".repeat(400)
        val longAssumption = "假".repeat(800)
        val content = buildJsonObject {
            put("foods", buildJsonArray {
                add(json.parseToJsonElement(foodJson(note = longNote)))
            })
            put("assumptions", longAssumption)
        }.toString()
        val result = CloudFoodProtocol.parseResponse(chatResponse(content))
        assertEquals(160, result.estimates.first().note.length)
        assertEquals(500, result.assumptions.length)
    }

    @Test
    fun parseResponse_mapsChineseAndEnglishCategories() {
        val cases = listOf(
            "蛋白质" to FoodCategory.PROTEIN,
            "carbs" to FoodCategory.CARB,
            "脂肪" to FoodCategory.FAT,
            "蔬菜" to FoodCategory.VEGGIE,
            "补剂" to FoodCategory.SUPPLEMENT,
            "饮料" to FoodCategory.BEVERAGE,
            "甜点" to FoodCategory.SNACK,
        )
        cases.forEach { (raw, expected) ->
            val result = CloudFoodProtocol.parseResponse(
                chatResponse(foodsPayload(foodJson(name = "测试$raw", category = raw))),
            )
            assertEquals("分类映射：$raw", expected, result.estimates.first().category)
        }
    }

    @Test
    fun parseResponse_infersCategoryFromMacrosWhenMissing() {
        val proteinRich = CloudFoodProtocol.parseResponse(
            chatResponse(foodsPayload(foodJson(name = "某肉类", category = null, protein = "40", carbs = "1", fat = "2"))),
        ).estimates.first()
        assertEquals(FoodCategory.PROTEIN, proteinRich.category)

        val carbRich = CloudFoodProtocol.parseResponse(
            chatResponse(foodsPayload(foodJson(name = "某主食", category = null, protein = "4", carbs = "50", fat = "1"))),
        ).estimates.first()
        assertEquals(FoodCategory.CARB, carbRich.category)

        val fatRich = CloudFoodProtocol.parseResponse(
            chatResponse(foodsPayload(foodJson(name = "某油脂", category = null, protein = "1", carbs = "1", fat = "30"))),
        ).estimates.first()
        assertEquals(FoodCategory.FAT, fatRich.category)
    }

    // ---------- 5. 食物库条目转换 ----------

    @Test
    fun estimate_mapsToFoodLibraryItemWithCloudPrefix() {
        val estimate = CloudFoodProtocol.parseResponse(chatResponse(foodsPayload(foodJson()))).estimates.first()
        assertTrue(estimate.id.startsWith(CLOUD_FOOD_ID_PREFIX))
        val item = estimate.toFoodLibraryItem()
        assertEquals(estimate.id, item.id)
        assertEquals(estimate.name, item.name)
        assertEquals(estimate.category, item.category)
        assertEquals(estimate.caloriesPer100g, item.caloriesPer100g, 0.0001)
        assertEquals(estimate.proteinPer100g, item.proteinPer100g, 0.0001)
        assertEquals(estimate.carbsPer100g, item.carbsPer100g, 0.0001)
        assertEquals(estimate.fatPer100g, item.fatPer100g, 0.0001)
        assertEquals(estimate.grams, item.defaultServingG, 0.0001)
        assertTrue(item.isCustom)
        assertEquals("AI 估算", item.unitHint)
    }

    @Test
    fun normalizeFoodName_collapsesWhitespaceAndCase() {
        assertEquals("chicken breast", normalizeFoodName("  Chicken   Breast "))
        assertEquals("鸡胸肉", normalizeFoodName("鸡胸肉"))
    }

    @Test
    fun parseResponse_skipsEntriesWithoutNameOrGrams() {
        val missingName = """{"grams":100,"calories":100}"""
        val zeroGrams = """{"name":"零克食物","grams":0,"calories":100}"""
        val valid = foodJson(name = "有效食物", note = null)
        val result = CloudFoodProtocol.parseResponse(chatResponse("""{"foods":[$missingName,$zeroGrams,$valid]}"""))
        assertEquals(1, result.estimates.size)
        assertEquals("有效食物", result.estimates.first().name)
        assertNotNull(result.estimates.first().id)
        assertTrue(result.estimates.first().note.isBlank())
    }
}