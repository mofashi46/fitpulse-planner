package com.fitpulse.planner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.domain.calculateMacroTargets
import com.fitpulse.planner.domain.calculateStreak
import com.fitpulse.planner.domain.emptyDay
import com.fitpulse.planner.domain.formatDateShort
import com.fitpulse.planner.domain.formatFullDate
import com.fitpulse.planner.domain.shiftDate
import com.fitpulse.planner.domain.summarizeDayNutrition
import com.fitpulse.planner.domain.summarizeDayWorkout
import com.fitpulse.planner.model.label
import com.fitpulse.planner.ui.FitPulseUiState
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.CalorieRing
import com.fitpulse.planner.ui.components.Tag
import com.fitpulse.planner.ui.theme.BurnColor
import com.fitpulse.planner.ui.theme.SuccessColor
import java.time.LocalDate

@Composable
fun TodayScreen(
    uiState: FitPulseUiState,
    viewModel: FitPulseViewModel,
    onOpenWorkout: () -> Unit,
    onOpenDiet: () -> Unit,
    onOpenWeekly: () -> Unit,
    onPickDate: () -> Unit,
) {
    val app = uiState.app
    val profile = app.profile
    val day = app.days[uiState.selectedDate] ?: emptyDay(uiState.selectedDate)
    val targets = remember(profile) { calculateMacroTargets(profile) }
    val nutrition = remember(day.meals, uiState.includePlannedInSummary) {
        summarizeDayNutrition(day.meals, onlyConsumed = !uiState.includePlannedInSummary)
    }
    val workout = remember(day.exercises) { summarizeDayWorkout(day.exercises) }
    val streak = remember(app.days, uiState.today) { calculateStreak(app.days, LocalDate.parse(uiState.today)) }
    val trainingDoneDates = remember(app.days) {
        app.days.filterValues { dayPlan ->
            dayPlan.exercises.any { exercise -> exercise.sets.any { it.completed } }
        }.keys
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 620.dp
        val veryCompact = maxHeight < 540.dp
        val horizontalPadding = if (compact) 12.dp else 16.dp
        val topPadding = if (compact) 8.dp else 14.dp
        val bottomPadding = if (compact) 10.dp else 18.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = horizontalPadding, top = topPadding, end = horizontalPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            DateNavigator(
                selectedDate = uiState.selectedDate,
                today = uiState.today,
                activeDates = trainingDoneDates,
                compact = compact,
                onSelectDate = viewModel::selectDate,
                onPrevious = viewModel::previousDate,
                onNext = viewModel::nextDate,
                onToday = viewModel::goToday,
                onPickDate = onPickDate,
            )
            TodayHeroCard(
                name = profile.name,
                goal = profile.goal.label,
                streak = streak,
                workoutDone = workout.completedSets > 0,
                compact = compact,
            )
            CalorieSummaryCard(
                consumed = nutrition.calories,
                target = targets.calories,
                burned = workout.estimatedCaloriesBurned,
                includePlanned = uiState.includePlannedInSummary,
                compact = compact,
                veryCompact = veryCompact,
                onToggleIncludePlanned = viewModel::toggleIncludePlanned,
                modifier = Modifier.weight(1f),
            )
            TodayQuickActions(
                compact = compact,
                onOpenWorkout = onOpenWorkout,
                onOpenDiet = onOpenDiet,
                onOpenWeekly = onOpenWeekly,
            )
        }
    }
}

@Composable
private fun DateNavigator(
    selectedDate: String,
    today: String,
    activeDates: Set<String>,
    compact: Boolean,
    onSelectDate: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onPickDate: () -> Unit,
) {
    val cardHeight = if (compact) 58.dp else 68.dp
    val cardWidth = if (compact) 48.dp else 54.dp
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = "前一天", modifier = Modifier.size(22.dp))
            }
            Surface(
                onClick = onPickDate,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 2.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        formatFullDate(selectedDate),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("选择日期", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (selectedDate != today) {
                Surface(
                    onClick = onToday,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        "今天",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Outlined.ChevronRight, contentDescription = "后一天", modifier = Modifier.size(22.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            (-3..3).forEach { offset ->
                val iso = shiftDate(selectedDate, offset.toLong())
                val (top, bottom) = formatDateShort(iso, today)
                val selected = iso == selectedDate
                val trainingDone = iso in activeDates
                Surface(
                    onClick = { onSelectDate(iso) },
                    modifier = Modifier.width(cardWidth).height(cardHeight),
                    shape = RoundedCornerShape(if (compact) 13.dp else 15.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(vertical = if (compact) 5.dp else 7.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(top, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Clip)
                        Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
                        Text(bottom, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
                        Text(
                            text = "√",
                            modifier = Modifier.height(16.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                selected && trainingDone -> MaterialTheme.colorScheme.onPrimary
                                !selected && trainingDone -> MaterialTheme.colorScheme.primary
                                else -> Color.Transparent
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeroCard(
    name: String,
    goal: String,
    streak: Int,
    workoutDone: Boolean,
    compact: Boolean,
) {
    val badgeSize = if (compact) 62.dp else 74.dp
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = if (compact) 14.dp else 18.dp, vertical = if (compact) 11.dp else 15.dp),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "今天也稳稳推进",
                    style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                Text(
                    "${name.ifBlank { "健身伙伴" }}，${if (workoutDone) "训练已经启动，继续保持节奏。" else "先从一个小目标开始。"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
                Tag(goal, MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                modifier = Modifier.size(badgeSize),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 19.dp))
                    Text(streak.toString(), style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text("连续天", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun CalorieSummaryCard(
    consumed: Int,
    target: Int,
    burned: Int,
    includePlanned: Boolean,
    compact: Boolean,
    veryCompact: Boolean,
    onToggleIncludePlanned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(if (veryCompact) 11.dp else if (compact) 13.dp else 17.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(
                    "热量预算",
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (!compact) {
                    Spacer(Modifier.height(2.dp))
                    Text("每日可用预算 = 目标 + 运动消耗", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onToggleIncludePlanned,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    if (includePlanned) "含计划" else "仅已吃",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Spacer(Modifier.height(if (compact) 7.dp else 12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CalorieRing(
                consumed = consumed,
                target = target,
                burned = burned,
                size = when {
                    veryCompact -> 92.dp
                    compact -> 108.dp
                    else -> 132.dp
                },
            )
            Spacer(Modifier.width(if (compact) 10.dp else 16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (veryCompact) 2.dp else 5.dp),
            ) {
                BudgetLine("每日目标", "$target kcal", MaterialTheme.colorScheme.onSurface)
                BudgetLine(if (includePlanned) "已吃 + 计划" else "已摄入", "$consumed kcal", MaterialTheme.colorScheme.primary)
                BudgetLine("运动消耗", "+$burned kcal", BurnColor)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                BudgetLine("今日剩余", "${(target + burned - consumed).coerceAtLeast(0)} kcal", if (consumed > target + burned) MaterialTheme.colorScheme.error else SuccessColor)
            }
        }
        if (!veryCompact) {
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(6.dp))
            Text(
                if (includePlanned) "当前把计划餐食一并计入，适合提前安排全天饮食。" else "当前只统计已勾选的餐食，未吃计划不会占用预算。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun BudgetLine(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun TodayQuickActions(
    compact: Boolean,
    onOpenWorkout: () -> Unit,
    onOpenDiet: () -> Unit,
    onOpenWeekly: () -> Unit,
) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 7.dp else 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
            Button(
                onClick = onOpenWorkout,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = if (compact) 4.dp else 5.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.FitnessCenter, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("去训练", style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            FilledTonalButton(
                onClick = onOpenDiet,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = if (compact) 4.dp else 5.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Restaurant, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("记饮食", style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            OutlinedButton(
                onClick = onOpenWeekly,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = if (compact) 4.dp else 5.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Insights, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("周复盘", style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        }
    }
}