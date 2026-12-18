package com.fitpulse.planner.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.R

/** 品牌展示统一使用角色应用图标，背景保持纯白。 */
@Composable
fun BrandIcon(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val radius = size * 0.28f
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(radius),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher_photo),
            contentDescription = "FitPulse 应用图标",
            modifier = Modifier.padding(size * 0.04f),
            contentScale = ContentScale.Fit,
        )
    }
}