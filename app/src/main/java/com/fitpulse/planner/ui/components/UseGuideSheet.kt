package com.fitpulse.planner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.AppInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UseGuideSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandIcon(size = 54.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text("使用必读", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "FitPulse v${AppInfo.VERSION_NAME} · 先了解数据、云端识别与备份",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(
                    "FitPulse 是一款本地优先的健身、饮食与身材管理工具。你可以记录训练组、餐食、体重趋势和周报，但所有估算都只用于日常自我管理。",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(12.dp))
            GuideItem(
                icon = Icons.Outlined.FitnessCenter,
                title = "你可以记录什么",
                body = "按日安排训练动作与组数，记录已吃餐食和营养估算，查看近 7 天训练、热量、体重与目标进度。无需注册账号。",
            )
            GuideItem(
                icon = Icons.Outlined.Lock,
                title = "数据默认只在本机",
                body = "个人资料、训练、饮食、体重、自定义动作和食物保存在当前设备。应用不会在后台建立账号或上传这些记录。",
            )
            GuideItem(
                icon = Icons.Outlined.Cloud,
                title = "云端食物识别会主动上传照片",
                body = "只有在“我的 → 云端识别”中由你填写并启用第三方多模态接口后，餐食照片才会发送到该接口。API Key 加密保存在本机，不写入备份；未配置时可继续手动记录。",
            )
            GuideItem(
                icon = Icons.Outlined.Save,
                title = "请定期导出备份",
                body = "卸载应用、清除应用数据或更换手机前，请到“我的 → 数据与备份”导出 JSON。自动备份只保留上一状态，不能替代手动备份。",
            )
            GuideItem(
                icon = Icons.Outlined.Info,
                title = "健康提示",
                body = "热量、营养素、运动消耗与体重预测均为估算，不替代医生、康复师或注册营养师的个体化建议。如有伤病、孕期或慢性病情况，请先咨询专业人士。",
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            GuideItem(
                icon = Icons.Outlined.Email,
                title = "项目与联系",
                body = "GitHub：${AppInfo.githubUrl}\n邮箱：${AppInfo.AUTHOR_EMAIL}",
            )
            Text(
                "之后可随时在“我的 → 关于 → 使用必读”再次查看本说明。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("我知道了")
            }
        }
    }
}

@Composable
private fun GuideItem(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(9.dp).size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
