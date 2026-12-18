package com.fitpulse.planner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.model.ThemeMode
import com.fitpulse.planner.model.ThemePalette
import com.fitpulse.planner.ui.theme.label
import com.fitpulse.planner.ui.theme.LocalIsDarkTheme
import com.fitpulse.planner.ui.theme.darkColorsFor
import com.fitpulse.planner.ui.theme.iconLabel
import com.fitpulse.planner.ui.theme.lightColorsFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    themeMode: ThemeMode,
    themePalette: ThemePalette,
    hasCustomBackground: Boolean,
    onSelectMode: (ThemeMode) -> Unit,
    onSelectPalette: (ThemePalette) -> Unit,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit,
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
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Column(Modifier.padding(start = 11.dp)) {
                    Text("主题与背景", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "颜色会立即生效，并同时照顾卡片与文字的对比度",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("外观模式", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            ChoiceChips(
                options = ThemeMode.entries.map { it to it.iconLabel },
                selected = themeMode,
                onSelect = onSelectMode,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
            Text("颜色主题", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(
                "共 ${ThemePalette.entries.size} 套，均为浅色与深色模式分别校准",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            ThemePalette.entries.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    row.forEach { palette ->
                        PaletteCard(
                            palette = palette,
                            selected = palette == themePalette,
                            onClick = { onSelectPalette(palette) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(9.dp))
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 9.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.padding(start = 9.dp)) {
                    Text("自定义背景图片", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (hasCustomBackground) "已启用本地背景，可为当前主题自动叠加可读性遮罩" else "从相册选择一张图片，卡片和文字会自动保持清晰",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onPickBackground, modifier = Modifier.weight(1f)) {
                    Text(if (hasCustomBackground) "更换图片" else "选择图片")
                }
                if (hasCustomBackground) {
                    OutlinedButton(onClick = onClearBackground, modifier = Modifier.weight(1f)) {
                        Text("移除背景")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "图片压缩后仅保存在本机，不会写入备份，也不会随主题选择上传。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PaletteCard(
    palette: ThemePalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalIsDarkTheme.current
    val colors = remember(palette, dark) { if (dark) darkColorsFor(palette) else lightColorsFor(palette) }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.background,
        contentColor = colors.onBackground,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else colors.outline.copy(alpha = 0.65f),
        ),
    ) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PaletteDot(colors.primary)
                PaletteDot(colors.primaryContainer)
                PaletteDot(colors.secondaryContainer)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                palette.label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
            if (selected) {
                Text(
                    "已选",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Spacer(Modifier.height(15.dp))
            }
        }
    }
}

@Composable
private fun PaletteDot(color: Color) {
    Surface(
        modifier = Modifier.size(16.dp),
        shape = CircleShape,
        color = color,
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.08f)),
        content = {},
    )
}
