package com.fitpulse.planner.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.SectionHeader
import com.fitpulse.planner.ui.components.Tag

/**
 * “我的 → 云端识别”：配置 OpenAI 兼容的多模态接口、模型名称、API Key 与隐私授权。
 * API Key 只在本地输入框内存中短暂停留，不进入可保存状态，保存后由 Keystore 加密存储。
 */
@Composable
fun CloudFoodSettingsCard(viewModel: FitPulseViewModel) {
    val settings by viewModel.cloudSettings.collectAsStateWithLifecycle()

    var baseUrl by rememberSaveable(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
    var model by rememberSaveable(settings.model) { mutableStateOf(settings.model) }
    var apiKey by remember { mutableStateOf("") }
    var consent by rememberSaveable(settings.consentAccepted) { mutableStateOf(settings.consentAccepted) }
    var enabled by rememberSaveable(settings.enabled) { mutableStateOf(settings.enabled) }
    var error by remember { mutableStateOf<String?>(null) }

    val dirty = baseUrl.trim() != settings.baseUrl || model.trim() != settings.model ||
        apiKey.isNotBlank() || consent != settings.consentAccepted || enabled != settings.enabled

    AppCard {
        SectionHeader(
            title = "云端多模态识别",
            subtitle = "拍照记餐时自动识别食物种类并估算热量与营养",
            action = {
                Tag(
                    text = when {
                        settings.isReady -> "已启用"
                        settings.isConfigured -> "未启用"
                        else -> "未配置"
                    },
                    color = if (settings.isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "填写一个支持图片输入的 OpenAI 兼容 Chat Completions 接口。保存并启用后，饮食页拍照或选图会自动上传照片，返回食物名称、估算份量与热量、蛋白质、碳水和脂肪，并换算为每 100g 数值供你核对修改。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (settings.isConfigured) {
            Spacer(Modifier.height(8.dp))
            Text(
                "当前接口：${settings.baseUrl}\n当前模型：${settings.model}\nAPI Key：已加密保存" +
                    if (settings.consentAccepted) " · 已确认隐私授权" else " · 尚未确认隐私授权",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it.take(300) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("接口地址（必须 HTTPS）") },
            placeholder = { Text("https://api.deepseek.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "DeepSeek 请填写 https://api.deepseek.com；platform.deepseek.com 是网页平台地址，不能作为 API 接口。也可填写根地址、/v1 地址或完整的 /chat/completions 地址，保存时会自动补全。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = model,
            onValueChange = { model = it.take(120) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("模型名称") },
            placeholder = { Text("例如 deepseek-flash 或服务商视觉模型名") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "模型必须同时支持图片输入与 JSON 输出；DeepSeek 视觉识别可填写 deepseek-flash。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it.take(400) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("API Key") },
            placeholder = { Text(if (settings.hasApiKey) "已保存，留空表示不修改" else "输入服务商提供的 API Key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(10.dp))

        SwitchRow(
            title = "隐私授权",
            subtitle = "我已知晓：识别时餐食照片会被上传到我填写的服务，可能产生调用费用，并且只应使用可信服务。",
            checked = consent,
            onCheckedChange = { consent = it },
        )
        Spacer(Modifier.height(8.dp))
        SwitchRow(
            title = "启用云端识别",
            subtitle = "关闭后回到手动选择食物；已保存的接口、模型与 API Key 仍会保留。",
            checked = enabled,
            onCheckedChange = { enabled = it },
        )

        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    error = null
                    val result = viewModel.saveCloudSettings(baseUrl, model, apiKey, consent, enabled)
                    if (result.isSuccess) apiKey = "" else error = result.exceptionOrNull()?.message ?: "保存失败，请检查输入"
                },
                enabled = dirty || !settings.isConfigured,
                modifier = Modifier.weight(1f),
            ) { Text("保存设置") }
            OutlinedButton(
                onClick = {
                    error = null
                    apiKey = ""
                    viewModel.clearCloudApiKey()
                },
                enabled = settings.hasApiKey,
                modifier = Modifier.weight(1f),
            ) { Text("清除 API Key") }
        }

        Spacer(Modifier.height(10.dp))
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("隐私与安全说明", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                CloudNote("照片只会发送到上方填写的接口用于本次识别，不会上传到其他服务器；本地照片仍保存在应用私有目录。")
                CloudNote("API Key 使用 Android Keystore AES-GCM 加密保存在本机，不回显、不写入备份文件；清空全部数据时一并删除。")
                CloudNote("若面向公众发布，建议通过你自建的后端中转请求，不要在客户端长期分发服务商密钥。")
                CloudNote("识别结果由第三方模型生成，只是估算，不替代专业营养建议。")
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun CloudNote(text: String) {
    Text(
        "· $text",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}