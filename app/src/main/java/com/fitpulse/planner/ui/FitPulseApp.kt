package com.fitpulse.planner.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreTime
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitpulse.planner.domain.calculateMacroTargets
import com.fitpulse.planner.domain.formatDateDisplay
import com.fitpulse.planner.model.ThemeMode
import com.fitpulse.planner.model.ThemePalette
import com.fitpulse.planner.model.label
import com.fitpulse.planner.ui.components.BrandIcon
import com.fitpulse.planner.ui.components.ThemePickerSheet
import com.fitpulse.planner.ui.components.UseGuideSheet
import com.fitpulse.planner.ui.screens.DietScreen
import com.fitpulse.planner.ui.screens.OnboardingScreen
import com.fitpulse.planner.ui.screens.ProfileScreen
import com.fitpulse.planner.ui.screens.TodayScreen
import com.fitpulse.planner.ui.screens.WeeklyScreen
import com.fitpulse.planner.ui.screens.WorkoutScreen
import com.fitpulse.planner.ui.theme.LocalHasCustomBackground
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class AppTab(val label: String, val icon: ImageVector) {
    TODAY("今日", Icons.Outlined.Home),
    WORKOUT("训练", Icons.Outlined.FitnessCenter),
    DIET("饮食", Icons.Outlined.Restaurant),
    WEEKLY("周报", Icons.Outlined.BarChart),
    PROFILE("我的", Icons.Outlined.Person),
}

@Composable
fun FitPulseApp(viewModel: FitPulseViewModel, ready: Boolean) {
    if (!ready) {
        FitPulseLoading()
        return
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val themePalette by viewModel.themePalette.collectAsStateWithLifecycle()
    val themeBackgroundVersion by viewModel.themeBackgroundVersion.collectAsStateWithLifecycle()
    val guideSeen by viewModel.guideSeen.collectAsStateWithLifecycle()

    if (!uiState.app.isOnboardingCompleted) {
        OnboardingScreen(viewModel = viewModel)
    } else {
        FitPulseHome(
            viewModel = viewModel,
            uiState = uiState,
            themeMode = themeMode,
            themePalette = themePalette,
            themeBackgroundVersion = themeBackgroundVersion,
        )
    }

    // 首次打开（或清空数据后）在根级展示“使用必读”，关闭后不会再次自动弹出。
    if (!guideSeen) {
        UseGuideSheet(onDismiss = viewModel::markUserGuideSeen)
    }
}

@Composable
private fun FitPulseHome(
    viewModel: FitPulseViewModel,
    uiState: FitPulseUiState,
    themeMode: ThemeMode,
    themePalette: ThemePalette,
    themeBackgroundVersion: String,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.TODAY) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var openCloudSettings by rememberSaveable { mutableStateOf(false) }
    var showThemePicker by rememberSaveable { mutableStateOf(false) }
    var showUseGuide by rememberSaveable { mutableStateOf(false) }
    val hasCustomBackground = LocalHasCustomBackground.current
    val targets = remember(uiState.app.profile) { calculateMacroTargets(uiState.app.profile) }
    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val backgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.setThemeBackground(uri)
    }
    val context = LocalContext.current
    LaunchedEffect(uiState.restTimer.active) {
        if (uiState.restTimer.active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(uiState.undo) {
        val undo = uiState.undo ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = undo.description,
            actionLabel = "撤消",
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoLastRemoval()
        viewModel.dismissUndo()
    }

    if (showDatePicker) {
        FitPulseDatePickerDialog(
            initialIso = uiState.selectedDate,
            onDismiss = { showDatePicker = false },
            onSelect = { date ->
                viewModel.selectDate(date)
                showDatePicker = false
            },
        )
    }

    if (showThemePicker) {
        ThemePickerSheet(
            themeMode = themeMode,
            themePalette = themePalette,
            hasCustomBackground = themeBackgroundVersion.isNotBlank(),
            onSelectMode = viewModel::setThemeMode,
            onSelectPalette = viewModel::setThemePalette,
            onPickBackground = { backgroundLauncher.launch("image/*") },
            onClearBackground = viewModel::clearThemeBackground,
            onDismiss = { showThemePicker = false },
        )
    }

    if (showUseGuide) {
        UseGuideSheet(
            onDismiss = {
                showUseGuide = false
                viewModel.markUserGuideSeen()
            },
        )
    }

    Scaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            FitPulseTopBar(
                uiState = uiState,
                targetCalories = targets.calories,
                onPickDate = { showDatePicker = true },
                onOpenThemePicker = { showThemePicker = true },
            )
        },
        bottomBar = {
            Column {
                AnimatedVisibility(
                    visible = uiState.restTimer.active,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    RestTimerBar(
                        timer = uiState.restTimer,
                        onToggle = viewModel::toggleRestTimer,
                        onExtend = { viewModel.extendRestTimer(30) },
                        onDismiss = viewModel::dismissRestTimer,
                    )
                }
                FitPulseNavigationBar(selected = selectedTab, onSelect = { selectedTab = it })
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                AppTab.TODAY -> TodayScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenWorkout = { selectedTab = AppTab.WORKOUT },
                    onOpenDiet = { selectedTab = AppTab.DIET },
                    onOpenWeekly = { selectedTab = AppTab.WEEKLY },
                    onPickDate = { showDatePicker = true },
                )

                AppTab.WORKOUT -> WorkoutScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onPickDate = { showDatePicker = true },
                    notify = notify,
                )

                AppTab.DIET -> DietScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onPickDate = { showDatePicker = true },
                    onOpenCloudSettings = {
                        openCloudSettings = true
                        selectedTab = AppTab.PROFILE
                    },
                    notify = notify,
                )

                AppTab.WEEKLY -> WeeklyScreen(
                    app = uiState.app,
                    today = uiState.today,
                    targets = targets,
                    onOpenWorkout = { selectedTab = AppTab.WORKOUT },
                    onOpenDiet = { selectedTab = AppTab.DIET },
                )

                AppTab.PROFILE -> ProfileScreen(
                    app = uiState.app,
                    themeMode = themeMode,
                    themePalette = themePalette,
                    hasCustomBackground = themeBackgroundVersion.isNotBlank(),
                    viewModel = viewModel,
                    openCloudSection = openCloudSettings,
                    onCloudSectionConsumed = { openCloudSettings = false },
                    onOpenThemePicker = { showThemePicker = true },
                    onOpenUseGuide = { showUseGuide = true },
                    notify = notify,
                )
            }
        }
    }
}

@Composable
private fun FitPulseLoading() {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandIcon(size = 78.dp)
            Spacer(Modifier.height(16.dp))
            Text("FitPulse", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text("正在整理你的今日计划…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun FitPulseTopBar(
    uiState: FitPulseUiState,
    targetCalories: Int,
    onPickDate: () -> Unit,
    onOpenThemePicker: () -> Unit,
) {
    val hasCustomBackground = LocalHasCustomBackground.current
    Surface(
        color = if (hasCustomBackground) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.80f)
        } else {
            MaterialTheme.colorScheme.background
        },
    ) {
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandIcon(size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("FitPulse", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        if (uiState.app.isDemoData) {
                            Spacer(Modifier.width(7.dp))
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer) {
                                Text(
                                    "演示",
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                    Text(
                        "${formatDateDisplay(uiState.selectedDate, uiState.today)} · ${uiState.app.profile.goal.label} · ${targetCalories} kcal/日",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPickDate) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = "选择日期")
                }
                IconButton(onClick = onOpenThemePicker) {
                    Icon(Icons.Outlined.Palette, contentDescription = "主题与背景")
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun FitPulseNavigationBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    val hasCustomBackground = LocalHasCustomBackground.current
    NavigationBar(
        containerColor = if (hasCustomBackground) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = 0.dp,
    ) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
private fun RestTimerBar(
    timer: RestTimerUi,
    onToggle: () -> Unit,
    onExtend: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary) {
                Icon(
                    Icons.Outlined.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(8.dp).size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    formatTimer(timer.remainingSeconds),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (timer.remainingSeconds == 0) "休息结束，可以开始下一组" else "组间休息 · ${timer.exerciseName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (timer.running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (timer.running) "暂停计时" else "继续计时",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            IconButton(onClick = onExtend) {
                Icon(Icons.Outlined.MoreTime, contentDescription = "延长 30 秒", tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "关闭计时", tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        com.fitpulse.planner.ui.components.ThinProgress(
            value = if (timer.totalSeconds > 0) timer.remainingSeconds.toFloat() / timer.totalSeconds else 0f,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        }
    }
}

private fun formatTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FitPulseDatePickerDialog(
    initialIso: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val initialMillis = remember(initialIso) {
        LocalDate.parse(initialIso).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = state.selectedDateMillis?.let { millis ->
                        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    } ?: initialIso
                    onSelect(selected)
                },
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    ) {
        DatePicker(state = state)
    }
}

@Composable
internal fun ScreenIntro(
    eyebrow: String,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Text(eyebrow, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(5.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal val AppHorizontalPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
