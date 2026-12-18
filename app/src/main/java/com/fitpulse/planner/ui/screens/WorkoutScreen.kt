package com.fitpulse.planner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.data.Library
import com.fitpulse.planner.domain.LastExerciseRecord
import com.fitpulse.planner.domain.PersonalRecord
import com.fitpulse.planner.domain.emptyDay
import com.fitpulse.planner.domain.findLastExerciseRecord
import com.fitpulse.planner.domain.findPersonalRecord
import com.fitpulse.planner.domain.formatDurationMinutes
import com.fitpulse.planner.domain.formatWeight
import com.fitpulse.planner.domain.shiftDate
import com.fitpulse.planner.domain.weightFromKg
import com.fitpulse.planner.domain.weightToKg
import com.fitpulse.planner.domain.workoutDurationMinutes
import com.fitpulse.planner.domain.summarizeDayWorkout
import com.fitpulse.planner.domain.summarizeExercise
import com.fitpulse.planner.model.ExerciseLibraryItem
import com.fitpulse.planner.model.MuscleGroup
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.WorkoutSet
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.model.WorkoutTemplate
import com.fitpulse.planner.model.label
import com.fitpulse.planner.ui.FitPulseUiState
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.ScreenIntro
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.ChoiceChips
import com.fitpulse.planner.ui.components.CompactDateNavigator
import com.fitpulse.planner.ui.components.EmptyHint
import com.fitpulse.planner.ui.components.SectionHeader
import com.fitpulse.planner.ui.components.StatTile
import com.fitpulse.planner.ui.components.Tag
import com.fitpulse.planner.ui.theme.BurnColor
import com.fitpulse.planner.ui.theme.SuccessColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    uiState: FitPulseUiState,
    viewModel: FitPulseViewModel,
    onPickDate: () -> Unit,
    notify: (String) -> Unit,
) {
    val app = uiState.app
    val day = app.days[uiState.selectedDate] ?: emptyDay(uiState.selectedDate)
    val summary = remember(day.exercises) { summarizeDayWorkout(day.exercises) }
    val library = remember(app.customExercises) { Library.exercises + app.customExercises }
    val weightUnit = app.profile.weightUnit
    val canFinishWorkout = day.workoutStartedAt != null && summary.completedSets > 0 && day.workoutFinishedAt == null
    val workoutMinutes = remember(day.workoutStartedAt, day.workoutFinishedAt) { workoutDurationMinutes(day) }

    var showExercisePicker by rememberSaveable { mutableStateOf(false) }
    var showTemplatePicker by rememberSaveable { mutableStateOf(false) }
    var showCustomExercise by rememberSaveable { mutableStateOf(false) }
    var pendingExercise by remember { mutableStateOf<ExerciseLibraryItem?>(null) }
    var pendingTemplate by remember { mutableStateOf<WorkoutTemplate?>(null) }
    var confirmCopyYesterday by rememberSaveable { mutableStateOf(false) }
    var showSaveTemplateDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteTemplate by remember { mutableStateOf<WorkoutTemplate?>(null) }

    if (showExercisePicker) {
        ExercisePickerSheet(
            items = library,
            onDismiss = { showExercisePicker = false },
            onPick = { exercise ->
                showExercisePicker = false
                pendingExercise = exercise
            },
            onCreateCustom = {
                showExercisePicker = false
                showCustomExercise = true
            },
        )
    }
    pendingExercise?.let { exercise ->
        AddExerciseDialog(
            exercise = exercise,
            weightUnit = weightUnit,
            onDismiss = { pendingExercise = null },
            onConfirm = { sets, weight, reps ->
                viewModel.addExercise(exercise, sets, weight, reps)
                pendingExercise = null
                notify("已将「${exercise.name}」加入今日训练")
            },
        )
    }
    if (showTemplatePicker) {
        TemplatePickerSheet(
            customTemplates = app.customWorkoutTemplates,
            canSaveCurrent = day.exercises.isNotEmpty(),
            onDismiss = { showTemplatePicker = false },
            onPick = { template ->
                showTemplatePicker = false
                if (day.exercises.isEmpty()) {
                    viewModel.applyTemplate(template.id)
                    notify("已应用模板：${template.title}")
                } else {
                    pendingTemplate = template
                }
            },
            onRequestSave = {
                showTemplatePicker = false
                showSaveTemplateDialog = true
            },
            onDeleteCustom = { template -> pendingDeleteTemplate = template },
        )
    }
    if (showSaveTemplateDialog) {
        SaveTemplateDialog(
            initialTitle = day.workoutTitle.trim().ifBlank { "我的自定义模板" },
            exerciseCount = day.exercises.size,
            onDismiss = { showSaveTemplateDialog = false },
            onConfirm = { title ->
                viewModel.saveCurrentWorkoutAsTemplate(title)
                showSaveTemplateDialog = false
            },
        )
    }
    pendingDeleteTemplate?.let { template ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTemplate = null },
            title = { Text("删除自定义模板？") },
            text = { Text("将删除「${template.title}」，不会影响已经安排到各日期的训练。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCustomTemplate(template.id)
                    pendingDeleteTemplate = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteTemplate = null }) { Text("取消") } },
        )
    }
    pendingTemplate?.let { template ->
        AlertDialog(
            onDismissRequest = { pendingTemplate = null },
            title = { Text("覆盖当前训练？") },
            text = { Text("应用「${template.title}」会替换该日期现有的 ${day.exercises.size} 个动作，以及已填写的组数和打卡状态。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.applyTemplate(template.id)
                    pendingTemplate = null
                    notify("已应用模板：${template.title}")
                }) { Text("覆盖并应用") }
            },
            dismissButton = { TextButton(onClick = { pendingTemplate = null }) { Text("取消") } },
        )
    }
    if (showCustomExercise) {
        CustomExerciseSheet(
            weightUnit = weightUnit,
            onDismiss = { showCustomExercise = false },
            onConfirm = { name, group, equipment, calories, isCardio, setCount, weight, reps ->
                viewModel.addCustomExercise(name, group, equipment, calories, isCardio, setCount, weight, reps)
                showCustomExercise = false
                notify("已创建并添加自定义动作：$name")
            },
        )
    }
    if (confirmCopyYesterday) {
        AlertDialog(
            onDismissRequest = { confirmCopyYesterday = false },
            title = { Text("复制昨日训练？") },
            text = { Text("这会用昨日的动作和组数覆盖当前训练，今日已填写的重量与打卡状态不会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.copyYesterdayWorkout()
                    confirmCopyYesterday = false
                    notify("已复制昨日训练（打卡状态已重置）")
                }) { Text("覆盖并复制") }
            },
            dismissButton = { TextButton(onClick = { confirmCopyYesterday = false }) { Text("取消") } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenIntro(
                eyebrow = "计划与打卡",
                title = "力量训练",
                body = "勾选一组后自动开始组间休息（可按动作关闭）；重量支持小数，有氧动作按时长记录。",
            )
        }
        item {
            CompactDateNavigator(
                selectedDate = uiState.selectedDate,
                today = uiState.today,
                onPrevious = viewModel::previousDate,
                onNext = viewModel::nextDate,
                onGoToday = viewModel::goToday,
                onPickDate = onPickDate,
            )
        }
        item {
            AppCard {
                OutlinedTextField(
                    value = day.workoutTitle,
                    onValueChange = viewModel::updateWorkoutTitle,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("今日训练主题") },
                    placeholder = { Text("例如：推日 · 胸肩三头") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Button(
                        onClick = { showExercisePicker = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "添加动作",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    FilledTonalButton(
                        onClick = { showTemplatePicker = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.ViewAgenda, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "分化模板",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val yesterday = app.days[shiftDate(uiState.selectedDate, -1)]
                        if (yesterday == null || yesterday.exercises.isEmpty()) {
                            notify("昨天没有可复制的训练计划")
                        } else if (day.exercises.isEmpty()) {
                            viewModel.copyYesterdayWorkout()
                            notify("已复制昨日训练（打卡状态已重置）")
                        } else {
                            confirmCopyYesterday = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("复制昨日训练", maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(13.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "完成动作",
                        value = "${summary.completedExercises}/${summary.totalExercises}",
                        unit = "个",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "完成组数",
                        value = "${summary.completedSets}/${summary.totalSets}",
                        unit = "组",
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "估算消耗",
                        value = summary.estimatedCaloriesBurned.toString(),
                        unit = "kcal",
                        color = BurnColor,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::finishWorkout,
                    enabled = canFinishWorkout,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(if (day.workoutFinishedAt != null) "训练已完成" else "完成训练")
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    when {
                        day.workoutFinishedAt != null && workoutMinutes != null ->
                            "已记录 ${formatDurationMinutes(workoutMinutes)} · 完成 ${summary.completedSets} 组 · 容量 ${formatWeight(summary.completedVolumeKg.toDouble(), weightUnit)}"
                        day.workoutFinishedAt != null -> "已记录本次训练总结"
                        !canFinishWorkout -> "完成任意一组后，可在这里结束训练并生成总结"
                        else -> "结束后会记录用时，并汇总完成组数、训练容量与消耗"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (day.exercises.isEmpty()) {
            item {
                AppCard {
                    EmptyHint(
                        icon = Icons.Outlined.FitnessCenter,
                        title = "今天还没有训练动作",
                        body = "从动作库添加一个动作，或导入推 / 拉 / 腿 / 减脂模板开始。",
                    )
                    Button(onClick = { showExercisePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("添加第一个动作")
                    }
                }
            }
        } else {
            itemsIndexed(day.exercises, key = { _, item -> item.id }) { index, exercise ->
                val personalRecord = remember(app.days, exercise.exerciseId) {
                    findPersonalRecord(app.days, exercise.exerciseId)
                }
                val lastRecord = remember(app.days, exercise.exerciseId, uiState.selectedDate) {
                    findLastExerciseRecord(app.days, exercise.exerciseId, uiState.selectedDate)
                }
                ExerciseCard(
                    exercise = exercise,
                    index = index,
                    total = day.exercises.size,
                    weightUnit = weightUnit,
                    personalRecord = personalRecord,
                    lastRecord = lastRecord,
                    onToggleSet = { setId -> viewModel.toggleSet(exercise.id, setId) },
                    onUpdateWeight = { setId, value -> viewModel.updateSetWeight(exercise.id, setId, value) },
                    onUpdateReps = { setId, value -> viewModel.updateSetReps(exercise.id, setId, value) },
                    onUpdateRestSettings = { enabled, seconds ->
                        viewModel.updateRestSettings(exercise.id, enabled, seconds)
                        notify(
                            if (enabled) "${exercise.name}组间休息已开启：${seconds.coerceIn(10, 600)} 秒"
                            else "${exercise.name}组间休息已关闭",
                        )
                    },
                    onAddSet = { viewModel.addSet(exercise.id) },
                    onRemoveSet = { setId -> viewModel.removeSet(exercise.id, setId) },
                    onMove = { delta -> viewModel.moveExercise(exercise.id, delta) },
                    onRemove = { viewModel.removeExercise(exercise.id) },
                )
            }
        }

    }
}

@Composable
private fun ExerciseCard(
    exercise: PlannedExercise,
    index: Int,
    total: Int,
    weightUnit: WeightUnit,
    personalRecord: PersonalRecord,
    lastRecord: LastExerciseRecord?,
    onToggleSet: (String) -> Unit,
    onUpdateWeight: (String, Double) -> Unit,
    onUpdateReps: (String, Int) -> Unit,
    onUpdateRestSettings: (Boolean, Int) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (String) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val stats = remember(exercise) { summarizeExercise(exercise) }
    var showRestDialog by rememberSaveable(exercise.id) { mutableStateOf(false) }

    if (showRestDialog) {
        RestSecondsDialog(
            exerciseName = exercise.name,
            currentSeconds = exercise.restSeconds,
            currentEnabled = exercise.restEnabled,
            onDismiss = { showRestDialog = false },
            onConfirm = { enabled, seconds ->
                onUpdateRestSettings(enabled, seconds)
                showRestDialog = false
            },
        )
    }

    AppCard(containerColor = if (stats.isExerciseDone) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surface) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(7.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Tag(exercise.muscleGroup.label, MaterialTheme.colorScheme.primary)
                    Tag(exercise.equipment, MaterialTheme.colorScheme.secondary)
                    Tag(if (exercise.restEnabled) "休息 ${exercise.restSeconds}s" else "休息已关闭", BurnColor)
                }
            }
            Row {
                IconButton(onClick = { onMove(-1) }, enabled = index > 0, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "上移动作", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onMove(1) }, enabled = index < total - 1, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "下移动作", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除动作", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            buildString {
                append("完成 ${stats.completedSets}/${stats.totalSets} 组")
                if (!exercise.isCardio) {
                    val completedVolume = formatWeight(stats.completedVolumeKg.toDouble(), weightUnit)
                    val totalVolume = formatWeight(stats.totalVolumeKg.toDouble(), weightUnit)
                    append(" · 容量 $completedVolume / $totalVolume")
                }
                append(" · 消耗约 ${stats.caloriesBurned} kcal")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val prParts = mutableListOf<String>()
        if (!exercise.isCardio) {
            if (personalRecord.estimatedOneRepMaxKg > 0) {
                prParts += "估算 1RM ${formatWeight(personalRecord.estimatedOneRepMaxKg.toDouble(), weightUnit)}"
            }
            if (personalRecord.bestWeightKg > 0.0) {
                prParts += "最佳组 ${formatWeight(personalRecord.bestWeightKg, weightUnit)} × ${personalRecord.bestRepsAtWeight} 次"
            }
        }
        if (!exercise.isCardio && (lastRecord != null || prParts.isNotEmpty())) {
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp)) {
                    if (lastRecord != null) {
                        Text("上次记录 · ${lastRecord.date}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val previousTop = if (lastRecord.topWeightKg <= 0.0) {
                            "自重 × ${lastRecord.topReps} 次"
                        } else {
                            "${formatWeight(lastRecord.topWeightKg, weightUnit)} × ${lastRecord.topReps} 次"
                        }
                        Text(previousTop, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (prParts.isNotEmpty()) {
                        if (lastRecord != null) Spacer(Modifier.height(4.dp))
                        Text("个人纪录 · ${prParts.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("#", modifier = Modifier.width(24.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (!exercise.isCardio) {
                Text("重量 ${weightUnit.shortLabel}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            Text(if (exercise.isCardio) "时长 分钟" else "次数", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.width(48.dp))
            Spacer(Modifier.width(48.dp))
        }
        Spacer(Modifier.height(4.dp))
        exercise.sets.forEachIndexed { setIndex, workoutSet ->
            WorkoutSetRow(
                number = setIndex + 1,
                workoutSet = workoutSet,
                isCardio = exercise.isCardio,
                weightUnit = weightUnit,
                canRemove = exercise.sets.size > 1,
                onToggle = { onToggleSet(workoutSet.id) },
                onUpdateWeight = { onUpdateWeight(workoutSet.id, it) },
                onUpdateReps = { onUpdateReps(workoutSet.id, it) },
                onRemove = { onRemoveSet(workoutSet.id) },
            )
            if (setIndex != exercise.sets.lastIndex) Spacer(Modifier.height(7.dp))
        }
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = onAddSet,
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("加一组", maxLines = 1)
            }
            TextButton(
                onClick = { showRestDialog = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
                Text(
                    if (exercise.restEnabled) "组间休息 ${exercise.restSeconds}s · 调整" else "组间休息：关闭 · 调整",
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun RestSecondsDialog(
    exerciseName: String,
    currentSeconds: Int,
    currentEnabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Boolean, Int) -> Unit,
) {
    var restEnabled by rememberSaveable(exerciseName) { mutableStateOf(currentEnabled) }
    var secondsText by rememberSaveable(exerciseName, currentSeconds) { mutableStateOf(currentSeconds.toString()) }
    val seconds = secondsText.toIntOrNull()
    val valid = seconds != null && seconds in 10..600
    val canSave = !restEnabled || valid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("组间休息设置", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(exerciseName, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    "开启后，完成该动作的任意一组会自动开始组间休息计时；关闭后只记录训练组数，不启动计时。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("完成后自动开始休息", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (restEnabled) "已开启：完成一组后自动倒计时" else "已关闭：完成一组后不启动计时",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = restEnabled, onCheckedChange = { restEnabled = it })
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (restEnabled) {
                    Text("选择常用时长，或输入 10–600 秒", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    ChoiceChips(
                        options = listOf(30, 45, 60, 90, 120, 180, 300).map { it to "${it}秒" },
                        selected = seconds ?: -1,
                        onSelect = { secondsText = it.toString() },
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = secondsText,
                        onValueChange = { secondsText = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("自定义秒数") },
                        suffix = { Text("秒") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(13.dp),
                    )
                    if (secondsText.isNotBlank() && !valid) {
                        Spacer(Modifier.height(5.dp))
                        Text("请输入 10–600 秒之间的数字", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text(
                        "已关闭组间休息计时。原设置的 ${currentSeconds.coerceIn(10, 600)} 秒会保留，之后可随时重新开启并调整。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (canSave) onConfirm(restEnabled, if (restEnabled) (seconds ?: currentSeconds) else currentSeconds) },
                enabled = canSave,
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun WorkoutSetRow(
    number: Int,
    workoutSet: WorkoutSet,
    isCardio: Boolean,
    weightUnit: WeightUnit,
    canRemove: Boolean,
    onToggle: () -> Unit,
    onUpdateWeight: (Double) -> Unit,
    onUpdateReps: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    var weightText by remember(workoutSet.id, weightUnit) {
        mutableStateOf(formatWeight(workoutSet.weightKg, weightUnit, withUnit = false))
    }
    var repsText by remember(workoutSet.id) { mutableStateOf(workoutSet.reps.toString()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            modifier = Modifier.size(28.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!isCardio) {
            SetNumberField(
                value = weightText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(7).replace(',', '.')
                    weightText = filtered
                    val displayValue = filtered.toDoubleOrNull()
                    if (displayValue != null && displayValue <= weightFromKg(2000.0, weightUnit)) {
                        onUpdateWeight(weightToKg(displayValue, weightUnit))
                    }
                },
                modifier = Modifier.weight(1f),
                keyboardType = KeyboardType.Decimal,
            )
        }
        SetNumberField(
            value = repsText,
            onValueChange = { raw ->
                val filtered = raw.filter(Char::isDigit).take(5)
                repsText = filtered
                filtered.toIntOrNull()?.let(onUpdateReps)
            },
            modifier = Modifier.weight(1f),
            keyboardType = KeyboardType.Number,
        )
        Surface(
            onClick = onToggle,
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = if (workoutSet.completed) SuccessColor else MaterialTheme.colorScheme.surfaceVariant,
            border = if (workoutSet.completed) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (workoutSet.completed) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = "取消完成",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                    )
                }
            }
        }
        IconButton(onClick = onRemove, enabled = canRemove, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "移除该组", modifier = Modifier.size(20.dp))
        }
    }
}
@Composable
private fun SetNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    innerTextField()
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePickerSheet(
    items: List<ExerciseLibraryItem>,
    onDismiss: () -> Unit,
    onPick: (ExerciseLibraryItem) -> Unit,
    onCreateCustom: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedGroup by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    val filtered = remember(items, query, selectedGroup) {
        val needle = query.trim().lowercase()
        items.filter { item ->
            (selectedGroup == null || item.muscleGroup == selectedGroup) &&
                (needle.isBlank() || item.name.lowercase().contains(needle) || item.englishName.lowercase().contains(needle) ||
                    item.equipment.lowercase().contains(needle) || item.muscleGroup.label.contains(needle))
        }.let { list -> if (selectedGroup == null) list.sortedByDescending { it.isCustom } else list }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp)) {
            SectionHeader("选择训练动作", "动作库共 ${items.size} 个动作，可直接按名称或肌群搜索")
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索动作、器械或肌群") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(10.dp))
            ChoiceChips(
                options = listOf<Pair<MuscleGroup?, String>>(null to "全部") + MuscleGroup.entries.map { it to it.label },
                selected = selectedGroup,
                onSelect = { selectedGroup = it },
            )
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onCreateCustom, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("没有找到？创建自定义动作")
            }
            if (filtered.isEmpty()) {
                EmptyHint(Icons.Outlined.Search, "没有匹配的动作", "换个关键词，或创建一个属于你的自定义动作。")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 6.dp),
                ) {
                    items(filtered.size, key = { index -> filtered[index].id }) { index ->
                        val item = filtered[index]
                        Surface(
                            onClick = { onPick(item) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(shape = RoundedCornerShape(11.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Icon(
                                        Icons.Outlined.FitnessCenter,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(8.dp).size(19.dp),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOf(item.englishName, item.equipment, when { item.isCustom -> "自定义"; item.isCardio -> "约 ${item.caloriesPerSet} kcal/分钟"; else -> "约 ${item.caloriesPerSet} kcal/组" })
                                            .filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Tag(item.muscleGroup.label, MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddExerciseDialog(
    exercise: ExerciseLibraryItem,
    weightUnit: WeightUnit,
    onDismiss: () -> Unit,
    onConfirm: (setCount: Int, weightKg: Double, reps: Int) -> Unit,
) {
    var setCountText by remember { mutableStateOf(if (exercise.isCardio) "1" else "3") }
    var weightText by remember(weightUnit) {
        mutableStateOf(if (exercise.isCardio) "0" else formatWeight(20.0, weightUnit, withUnit = false))
    }
    var repsText by remember { mutableStateOf(if (exercise.isCardio) "20" else "10") }
    val sets = setCountText.toIntOrNull()
    val weightKg = weightText.replace(',', '.').toDoubleOrNull()?.let { weightToKg(it, weightUnit) }
    val reps = repsText.toIntOrNull()
    val valid = sets != null && sets in 1..12 && reps != null && reps in 1..10000 &&
        (exercise.isCardio || (weightKg != null && weightKg in 0.0..2000.0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加训练动作") },
        text = {
            Column {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${exercise.muscleGroup.label} · ${exercise.equipment}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = setCountText,
                    onValueChange = { setCountText = it.filter(Char::isDigit).take(2) },
                    label = { Text("组数") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                )
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (!exercise.isCardio) {
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = { value -> weightText = value.filter { it.isDigit() || it == '.' || it == ',' }.take(7) },
                            label = { Text("重量 ${weightUnit.shortLabel}") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(13.dp),
                        )
                    }
                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it.filter(Char::isDigit).take(5) },
                        label = { Text(if (exercise.isCardio) "时长 分钟" else "每组次数") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(13.dp),
                    )
                }
                if (!valid) {
                    Spacer(Modifier.height(6.dp))
                    Text("请填写有效范围：1–12 组，次数 1–10000，重量 0–${formatWeight(2000.0, weightUnit)}。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(sets!!, weightKg ?: 0.0, reps!!) }, enabled = valid) { Text("加入训练") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplatePickerSheet(
    customTemplates: List<WorkoutTemplate>,
    canSaveCurrent: Boolean,
    onDismiss: () -> Unit,
    onPick: (WorkoutTemplate) -> Unit,
    onRequestSave: () -> Unit,
    onDeleteCustom: (WorkoutTemplate) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader("分化模板", "把常练的动作组合保存下来，之后可一键套用到任意日期")
            OutlinedButton(onClick = onRequestSave, enabled = canSaveCurrent, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("保存当前训练为自定义模板")
            }
            if (!canSaveCurrent) {
                Text(
                    "当前日期还没有训练动作，先添加动作即可保存成自己的模板。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("我的模板", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (customTemplates.isEmpty()) {
                Text(
                    "还没有自定义模板。把当前训练保存后，会显示在这里。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                customTemplates.asReversed().forEach { template ->
                    TemplateCard(
                        template = template,
                        isCustom = true,
                        onClick = { onPick(template) },
                        onDelete = { onDeleteCustom(template) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("内置模板", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Library.templates.forEach { template ->
                TemplateCard(
                    template = template,
                    isCustom = false,
                    onClick = { onPick(template) },
                    onDelete = null,
                )
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: WorkoutTemplate,
    isCustom: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 15.dp, top = 13.dp, bottom = 13.dp, end = if (onDelete != null) 3.dp else 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(template.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isCustom) Tag("自定义", MaterialTheme.colorScheme.tertiary)
                }
                Spacer(Modifier.height(3.dp))
                Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    template.tags.forEach { group -> Tag(group.label, MaterialTheme.colorScheme.primary) }
                    Tag("${template.exercises.size} 个动作", MaterialTheme.colorScheme.secondary)
                    if (template.exercises.any { !it.restEnabled }) Tag("含关闭休息动作", BurnColor)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除自定义模板", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun SaveTemplateDialog(
    initialTitle: String,
    exerciseCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle.take(60)) }
    val valid = title.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("保存为自定义模板") },
        text = {
            Column {
                Text(
                    "将当前日期的 $exerciseCount 个动作，以及组数、重量、次数和休息设置保存为模板，之后可在「分化模板」中一键应用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("模板名称") },
                    placeholder = { Text("例如：我的上肢推日") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onConfirm(title.trim()) }, enabled = valid) { Text("保存模板") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomExerciseSheet(
    weightUnit: WeightUnit,
    onDismiss: () -> Unit,
    onConfirm: (String, MuscleGroup, String, Int, Boolean, Int, Double, Int) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by rememberSaveable { mutableStateOf("自重") }
    var caloriesText by rememberSaveable { mutableStateOf("10") }
    var isCardio by rememberSaveable { mutableStateOf(false) }
    var setCountText by rememberSaveable { mutableStateOf("3") }
    var weightText by rememberSaveable(weightUnit) { mutableStateOf(formatWeight(20.0, weightUnit, withUnit = false)) }
    var repsText by rememberSaveable { mutableStateOf("10") }

    val sets = setCountText.toIntOrNull()
    val calories = caloriesText.toIntOrNull()
    val weightKg = weightText.replace(',', '.').toDoubleOrNull()?.let { weightToKg(it, weightUnit) } ?: 0.0
    val reps = repsText.toIntOrNull()
    val valid = name.isNotBlank() && sets != null && sets in 1..12 && calories != null && calories in 1..500 &&
        reps != null && reps in 1..10000 && (isCardio || weightKg in 0.0..2000.0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            SectionHeader("创建自定义动作", "保存后会加入动作库，并直接添加到当前日期")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("动作名称 *") },
                placeholder = { Text("例如：史密斯上斜卧推") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Text("训练肌群", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChoiceChips(
                options = MuscleGroup.entries.map { it to it.label },
                selected = group,
                onSelect = { group = it },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = equipment,
                    onValueChange = { equipment = it.take(30) },
                    modifier = Modifier.weight(1f),
                    label = { Text("器械") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { caloriesText = it.filter(Char::isDigit).take(3) },
                    modifier = Modifier.weight(1f),
                    label = { Text(if (isCardio) "每分钟消耗" else "每组消耗") },
                    suffix = { Text("kcal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                )
            }
            Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("按有氧 / 时长记录", style = MaterialTheme.typography.titleSmall)
                        Text("开启后只记录每组分钟数，并按分钟估算消耗", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = isCardio,
                        onCheckedChange = { checked ->
                            isCardio = checked
                            if (checked) {
                                setCountText = "1"
                                repsText = "20"
                            } else {
                                setCountText = "3"
                                repsText = "10"
                            }
                        },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = setCountText,
                    onValueChange = { setCountText = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier.weight(1f),
                    label = { Text("初始组数") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                )
                if (!isCardio) {
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { value -> weightText = value.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(7) },
                        modifier = Modifier.weight(1f),
                        label = { Text("初始重量 ${weightUnit.shortLabel}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                OutlinedTextField(
                    value = repsText,
                    onValueChange = { repsText = it.filter(Char::isDigit).take(5) },
                    modifier = Modifier.weight(1f),
                    label = { Text(if (isCardio) "每组分钟" else "每组次数") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                )
            }
            if (!valid) {
                Text("请填写名称，并确保组数 1–12、次数 1–10000、重量 0–${formatWeight(2000.0, weightUnit)}、消耗 1–500 kcal。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = { onConfirm(name.trim(), group, equipment, calories!!, isCardio, sets!!, weightKg, reps!!) },
                    modifier = Modifier.weight(1f),
                    enabled = valid,
                ) { Text("创建并添加") }
            }
        }
    }
}
