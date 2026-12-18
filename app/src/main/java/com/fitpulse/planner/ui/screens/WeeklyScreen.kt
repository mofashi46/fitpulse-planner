package com.fitpulse.planner.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.domain.DailyMetric
import com.fitpulse.planner.domain.MacroTargets
import com.fitpulse.planner.domain.WeeklySummary
import com.fitpulse.planner.domain.calculateGoalProgress
import com.fitpulse.planner.domain.calculateWeeklyGoals
import com.fitpulse.planner.domain.formatMass
import com.fitpulse.planner.domain.formatWeight
import com.fitpulse.planner.domain.summarizeLastSevenDays
import com.fitpulse.planner.domain.summarizeMuscleVolume
import com.fitpulse.planner.domain.weightTrend
import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.label
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.ui.ScreenIntro
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.ChoiceChips
import com.fitpulse.planner.ui.components.EmptyHint
import com.fitpulse.planner.ui.components.SectionHeader
import com.fitpulse.planner.ui.components.StatTile
import com.fitpulse.planner.ui.components.Tag
import com.fitpulse.planner.ui.components.ThinProgress
import com.fitpulse.planner.ui.theme.CarbsColor
import com.fitpulse.planner.ui.theme.ProteinColor
import com.fitpulse.planner.ui.theme.SuccessColor
import com.fitpulse.planner.ui.theme.WaterColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

@Composable
fun WeeklyScreen(
    app: AppState,
    today: String,
    targets: MacroTargets,
    onOpenWorkout: () -> Unit,
    onOpenDiet: () -> Unit,
) {
    val endDate = remember(today) { LocalDate.parse(today) }
    val summary = remember(app.days, today) { summarizeLastSevenDays(app.days, endDate) }
    val weeklyGoals = remember(app.days, today, targets, app.profile.goal) {
        calculateWeeklyGoals(app.days, endDate, targets, app.profile.waterGoalMl)
    }
    val goalProgress = remember(app.days, today, app.profile) { calculateGoalProgress(app.profile, app.days, endDate) }
    val muscleVolumes = remember(app.days, today) { summarizeMuscleVolume(app.days, endDate, 7) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenIntro(
                eyebrow = "趋势复盘",
                title = "近 7 天周报",
                body = "训练量只累计已完成组；热量与蛋白只统计已标记吃掉的餐食。",
            )
        }
        item { WeeklyGoalsCard(weeklyGoals, summary, app.profile.weightUnit) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("训练天数", summary.workoutDays.toString(), "/ 7 天", SuccessColor, Modifier.weight(1f))
                StatTile("日均摄入", summary.averageCalories.toString(), "kcal", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("日均蛋白", formatMass(summary.averageProteinG), "g", ProteinColor, Modifier.weight(1f))
                StatTile("周训练容量", formatWeight(summary.totalVolumeKg.toDouble(), app.profile.weightUnit, withUnit = false), app.profile.weightUnit.shortLabel, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }
        item { WeightTrendCard(app, today, goalProgress) }
        item { MuscleDistributionCard(muscleVolumes, app.profile.weightUnit) }
        item { CalorieWeekChart(summary.days, targets.calories) }
        item { VolumeWeekChart(summary.days, app.profile.weightUnit) }
        item { DailyDetailCard(summary, today, app.profile.weightUnit) }
        item {
            Text(
                "周报仅用于个人趋势参考，不替代医疗或营养建议。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun WeeklyGoalsCard(weekly: com.fitpulse.planner.domain.WeeklyGoals, summary: WeeklySummary, unit: WeightUnit) {
    AppCard {
        SectionHeader("目标达成率", "按固定 7 天口径计算 · ${weekly.recordedDays} 天有记录")
        Spacer(Modifier.height(4.dp))
        Text(weekly.conclusion, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        GoalRateRow("热量目标", weekly.calorieHitRate, "${weekly.calorieHitDays}/7 天达标", MaterialTheme.colorScheme.primary)
        GoalRateRow("蛋白目标", weekly.proteinHitRate, "${weekly.proteinHitDays}/7 天达标", ProteinColor)
        GoalRateRow("饮水目标", weekly.waterHitRate, "${weekly.waterHitDays}/7 天达标", WaterColor)
        GoalRateRow("训练频率", weekly.workoutHitRate, "${summary.workoutDays}/${weekly.workoutGoalDays.coerceAtLeast(1)} 次达标", SuccessColor)
        Spacer(Modifier.height(8.dp))
        if (weekly.nutritionLoggedDays > 0) {
            Text(
                "已记录日均：${weekly.averageCaloriesLogged} kcal · 蛋白 ${formatMass(weekly.averageProteinLogged)} g（${weekly.nutritionLoggedDays} 天）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val deltaParts = buildList {
            weekly.caloriesDelta?.let { add("日均热量较上周 ${if (it > 0) "+" else ""}$it kcal") }
            add("训练天数较上周 ${if (weekly.workoutDaysDelta >= 0) "+" else ""}${weekly.workoutDaysDelta}")
            weekly.weightChangeKg?.let { add("体重 ${if (it > 0) "+" else ""}${formatWeight(it, unit)}") }
        }
        Spacer(Modifier.height(4.dp))
        Text("周环比：" + deltaParts.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GoalRateRow(label: String, rate: Int, detail: String, color: androidx.compose.ui.graphics.Color) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text("$rate%", style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(5.dp))
        ThinProgress(rate / 100f, color)
        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeightTrendCard(app: AppState, today: String, progress: com.fitpulse.planner.domain.GoalProgress) {
    var period by rememberSaveable { mutableIntStateOf(30) }
    val endDate = remember(today) { LocalDate.parse(today) }
    val points = remember(app.days, today, period) { weightTrend(app.days, endDate, period) }
    val unit = app.profile.weightUnit
    AppCard {
        SectionHeader("体重与目标进度", "最近 $period 天 · 自动计算 7 日均线")
        Spacer(Modifier.height(8.dp))
        ChoiceChips(listOf(7 to "7 天", 30 to "30 天", 90 to "90 天"), period, { period = it })
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Icon(Icons.Outlined.MonitorWeight, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(7.dp))
            Text(formatWeight(progress.currentWeightKg, unit, withUnit = false), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(4.dp))
            Text(unit.shortLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.width(10.dp))
            Tag(
                "目标 ${formatWeight(progress.targetWeightKg, unit)} · 还差 ${formatWeight(progress.remainingKg, unit)}",
                MaterialTheme.colorScheme.secondary,
                Modifier.padding(bottom = 3.dp),
            )
        }
        if (points.size < 2) {
            EmptyHint(
                icon = Icons.Outlined.CalendarMonth,
                title = "趋势数据还不够",
                body = "至少记录 2 天体重后，就会在这里画出折线、7 日均线和目标线。",
            )
        } else {
            Spacer(Modifier.height(10.dp))
            WeightLineChart(points, app.profile.targetWeightKg)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                ChartLegend(MaterialTheme.colorScheme.primary, "实际体重")
                ChartLegend(MaterialTheme.colorScheme.tertiary, "7 日均线")
                ChartLegend(MaterialTheme.colorScheme.error, "目标线")
            }
            val change = points.last().value - points.first().value
            Spacer(Modifier.height(7.dp))
            Text(
                "区间变化 ${if (change > 0) "+" else ""}${formatWeight(change, unit)} · 每周变化 ${progress.weeklyChangeKg?.let { changeValue -> "${if (changeValue > 0) "+" else ""}${formatWeight(changeValue, unit)}" } ?: "记录不足"} · ${progress.directionText}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (progress.estimatedWeeks != null) {
                Text(
                    if (progress.estimatedWeeks == 0) "已到达目标体重" else "按近期速度，约 ${progress.estimatedWeeks} 周后接近目标",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("目标进度 ${(progress.progressFraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Text("起点 ${formatWeight(progress.startWeightKg, unit)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(5.dp))
        ThinProgress(progress.progressFraction.toFloat())
    }
}

@Composable
private fun WeightLineChart(points: List<com.fitpulse.planner.domain.TrendPoint>, targetKg: Double) {
    val primary = MaterialTheme.colorScheme.primary
    val average = MaterialTheme.colorScheme.tertiary
    val targetColor = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val left = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 10.dp.toPx()
        val values = points.map { it.value } + points.map { it.movingAverage } + targetKg
        val rawMin = values.minOrNull() ?: 0.0
        val rawMax = values.maxOrNull() ?: 1.0
        val padding = maxOf((rawMax - rawMin) * 0.12, 0.5)
        val minValue = rawMin - padding
        val maxValue = rawMax + padding
        fun x(index: Int): Float = if (points.size <= 1) left else left + (right - left) * index / (points.size - 1)
        fun y(value: Double): Float = bottom - ((value - minValue) / (maxValue - minValue)).toFloat() * (bottom - top)
        repeat(4) { line ->
            val gy = top + (bottom - top) * line / 3f
            drawLine(grid, Offset(left, gy), Offset(right, gy), strokeWidth = 1.dp.toPx())
        }
        val ty = y(targetKg)
        drawLine(targetColor, Offset(left, ty), Offset(right, ty), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
        val avgPath = Path().apply {
            points.forEachIndexed { index, point -> if (index == 0) moveTo(x(index), y(point.movingAverage)) else lineTo(x(index), y(point.movingAverage)) }
        }
        drawPath(avgPath, average, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        val actualPath = Path().apply {
            points.forEachIndexed { index, point -> if (index == 0) moveTo(x(index), y(point.value)) else lineTo(x(index), y(point.value)) }
        }
        drawPath(actualPath, primary, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        points.forEachIndexed { index, point -> drawCircle(primary, 3.5.dp.toPx(), Offset(x(index), y(point.value))) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(points.first().date.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(points.last().date.takeLast(5), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChartLegend(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(14.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MuscleDistributionCard(volumes: List<com.fitpulse.planner.domain.MuscleVolume>, unit: WeightUnit) {
    AppCard {
        SectionHeader("肌群训练分布", "近 7 天已完成组与容量")
        if (volumes.isEmpty()) {
            EmptyHint(Icons.Outlined.Insights, "还没有训练分布", "完成一组训练后，这里会展示胸、背、腿等肌群的训练量。")
        } else {
            val maxVolume = volumes.maxOfOrNull { it.volumeKg }?.coerceAtLeast(1) ?: 1
            Spacer(Modifier.height(8.dp))
            volumes.forEach { item ->
                Column(Modifier.padding(vertical = 5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.muscleGroup.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            if (item.volumeKg > 0) "${item.completedSets} 组 · ${formatWeight(item.volumeKg.toDouble(), unit)}" else "${item.completedSets} 组",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    ThinProgress((item.volumeKg.toFloat() / maxVolume).coerceIn(0f, 1f))
                }
            }
        }
    }
}


private fun weekdayShort(dateIso: String): String {
    val day = LocalDate.parse(dateIso).dayOfWeek
    val value = when (day) {
        DayOfWeek.MONDAY -> "一"
        DayOfWeek.TUESDAY -> "二"
        DayOfWeek.WEDNESDAY -> "三"
        DayOfWeek.THURSDAY -> "四"
        DayOfWeek.FRIDAY -> "五"
        DayOfWeek.SATURDAY -> "六"
        DayOfWeek.SUNDAY -> "日"
    }
    return "周$value"
}

private fun shortDate(dateIso: String): String {
    val date = LocalDate.parse(dateIso)
    return "${date.monthValue}/${date.dayOfMonth}"
}

@Composable
private fun CalorieWeekChart(days: List<DailyMetric>, targetCalories: Int) {
    val maxValue = maxOf(days.maxOfOrNull { it.calories } ?: 0, targetCalories, 1)
    val targetRatio = (targetCalories.toFloat() / maxValue).coerceIn(0f, 1f)
    val loggedDays = days.count { it.calories > 0 }
    AppCard {
        SectionHeader("每日摄入热量", "目标 $targetCalories kcal/天 · $loggedDays 天有记录")
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(128.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val ratio = (day.calories.toFloat() / maxValue).coerceIn(0f, 1f)
                    val overTarget = day.calories > targetCalories
                    val barColor = if (overTarget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    Box(Modifier.fillMaxWidth().height(92.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)))
                        if (day.calories > 0) Box(Modifier.fillMaxWidth().height((92f * ratio).coerceAtLeast(3f).dp).clip(RoundedCornerShape(6.dp)).background(barColor))
                        Box(Modifier.fillMaxWidth().height(1.5.dp).offset(y = (-(92f * targetRatio)).dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)))
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(weekdayShort(day.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (day.calories > 0) day.calories.toString() else "—", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(14.dp).height(1.5.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)))
            Spacer(Modifier.width(6.dp))
            Text("横线为目标线，超过目标的天数用红色标记", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VolumeWeekChart(days: List<DailyMetric>, unit: WeightUnit) {
    val maxVolume = maxOf(days.maxOfOrNull { it.completedVolumeKg } ?: 0, 1)
    val totalDays = days.count { it.completedVolumeKg > 0 }
    AppCard {
        SectionHeader("每日完成训练量", "单位：${unit.shortLabel} · $totalDays 天有完成组")
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(112.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val ratio = (day.completedVolumeKg.toFloat() / maxVolume).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(76.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)))
                        if (day.completedVolumeKg > 0) Box(Modifier.fillMaxWidth().height((76f * ratio).coerceAtLeast(3f).dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.secondary))
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(weekdayShort(day.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (day.completedVolumeKg > 0) formatWeight(day.completedVolumeKg.toDouble(), unit, withUnit = false) else "—", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DailyDetailCard(summary: WeeklySummary, today: String, unit: WeightUnit) {
    AppCard {
        SectionHeader("逐日明细", "最近 7 天，从今天往前排列")
        Spacer(Modifier.height(4.dp))
        summary.days.reversed().forEachIndexed { index, day ->
            if (index > 0) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(58.dp)) {
                    Text(if (day.date == today) "今天" else weekdayShort(day.date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(shortDate(day.date), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text("${if (day.calories > 0) day.calories.toString() else "—"} kcal · 蛋白 ${formatMass(day.proteinG)} g", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text("训练量 ${if (day.completedVolumeKg > 0) formatWeight(day.completedVolumeKg.toDouble(), unit) else "—"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(6.dp))
                Tag(if (day.workoutDone) "已训练" else "未训练", if (day.workoutDone) SuccessColor else MaterialTheme.colorScheme.outline)
            }
        }
    }
}