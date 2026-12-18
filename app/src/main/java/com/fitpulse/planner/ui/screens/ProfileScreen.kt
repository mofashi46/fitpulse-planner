package com.fitpulse.planner.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitpulse.planner.AppInfo
import com.fitpulse.planner.data.BackupPreview
import com.fitpulse.planner.domain.MacroTargets
import com.fitpulse.planner.domain.calculateMacroTargets
import com.fitpulse.planner.domain.formatMass
import com.fitpulse.planner.domain.weightFromKg
import com.fitpulse.planner.domain.weightToKg
import com.fitpulse.planner.model.ActivityLevel
import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.FitnessGoal
import com.fitpulse.planner.model.Sex
import com.fitpulse.planner.model.ThemeMode
import com.fitpulse.planner.model.ThemePalette
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.detailLabel
import com.fitpulse.planner.model.label
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.UpdateUiState
import com.fitpulse.planner.ui.ScreenIntro
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.ChoiceChips
import com.fitpulse.planner.ui.components.LabeledField
import com.fitpulse.planner.ui.components.SectionHeader
import com.fitpulse.planner.ui.components.StatTile
import com.fitpulse.planner.ui.components.Tag
import com.fitpulse.planner.ui.theme.CarbsColor
import com.fitpulse.planner.ui.theme.FatColor
import com.fitpulse.planner.ui.theme.ProteinColor
import com.fitpulse.planner.ui.theme.SuccessColor
import com.fitpulse.planner.ui.theme.iconLabel
import com.fitpulse.planner.ui.theme.label as paletteLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class ProfileSection(val title: String) {
    PROFILE("个人资料"),
    GOALS("目标"),
    DATA("数据与备份"),
    CLOUD("云端识别"),
    ABOUT("关于"),
}

private val ActivityLevel.formLabel: String
    get() = when (this) {
        ActivityLevel.SEDENTARY -> "久坐"
        ActivityLevel.LIGHT -> "轻度活动"
        ActivityLevel.MODERATE -> "中度活跃"
        ActivityLevel.ACTIVE -> "高强度"
        ActivityLevel.ATHLETE -> "专业/双练"
    }

private fun profileIntInput(input: String): String = input.filter { it.isDigit() }.take(5)

private fun profileDecimalInput(input: String): String = input.filter { it.isDigit() || it == '.' }.take(7)

private data class PendingBackup(val raw: String, val preview: BackupPreview)

@Composable
fun ProfileScreen(
    app: AppState,
    themeMode: ThemeMode,
    themePalette: ThemePalette,
    hasCustomBackground: Boolean,
    viewModel: FitPulseViewModel,
    openCloudSection: Boolean = false,
    onCloudSectionConsumed: () -> Unit = {},
    onOpenThemePicker: () -> Unit,
    onOpenUseGuide: () -> Unit,
    notify: (String) -> Unit,
) {
    val profile = app.profile
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val autoBackupAt by viewModel.autoBackupAt.collectAsStateWithLifecycle(initialValue = null)
    val updateState by viewModel.updateState.collectAsStateWithLifecycle(initialValue = UpdateUiState.Idle)

    var sectionName by rememberSaveable { mutableStateOf(ProfileSection.PROFILE.name) }
    val section = runCatching { ProfileSection.valueOf(sectionName) }.getOrDefault(ProfileSection.PROFILE)

    LaunchedEffect(openCloudSection) {
        if (openCloudSection) {
            sectionName = ProfileSection.CLOUD.name
            onCloudSectionConsumed()
        }
    }

    var name by rememberSaveable(profile.name) { mutableStateOf(profile.name) }
    var sex by rememberSaveable(profile.sex.name) { mutableStateOf(profile.sex) }
    var ageText by rememberSaveable(profile.age) { mutableStateOf(profile.age.toString()) }
    var heightText by rememberSaveable(profile.heightCm) { mutableStateOf(formatMass(profile.heightCm)) }
    var unitName by rememberSaveable(profile.weightUnit.name) { mutableStateOf(profile.weightUnit.name) }
    val unit = runCatching { WeightUnit.valueOf(unitName) }.getOrDefault(profile.weightUnit)
    var weightText by rememberSaveable(profile.weightKg, unitName) {
        mutableStateOf(formatMass(weightFromKg(profile.weightKg, unit)))
    }
    var targetWeightText by rememberSaveable(profile.targetWeightKg, unitName) {
        mutableStateOf(formatMass(weightFromKg(profile.targetWeightKg, unit)))
    }
    var activity by rememberSaveable(profile.activityLevel.name) { mutableStateOf(profile.activityLevel) }
    var goal by rememberSaveable(profile.goal.name) { mutableStateOf(profile.goal) }
    var waterText by rememberSaveable(profile.waterGoalMl) { mutableStateOf(profile.waterGoalMl.toString()) }
    var useCustom by rememberSaveable(profile.useCustomTargets) { mutableStateOf(profile.useCustomTargets) }
    var customCalorieText by rememberSaveable(profile.customCalories) { mutableStateOf(profile.customCalories.toString()) }
    var customProteinText by rememberSaveable(profile.customProteinG) { mutableStateOf(profile.customProteinG.toString()) }
    var customCarbsText by rememberSaveable(profile.customCarbsG) { mutableStateOf(profile.customCarbsG.toString()) }
    var customFatText by rememberSaveable(profile.customFatG) { mutableStateOf(profile.customFatG.toString()) }

    var pendingImport by remember { mutableStateOf<PendingBackup?>(null) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showDemoConfirm by rememberSaveable { mutableStateOf(false) }
    var showRestoreConfirm by rememberSaveable { mutableStateOf(false) }

    val age = ageText.toIntOrNull()
    val height = heightText.toDoubleOrNull()
    val weightInput = weightText.toDoubleOrNull()
    val targetInput = targetWeightText.toDoubleOrNull()
    val weightKg = weightInput?.takeIf { it.isFinite() }?.let { weightToKg(it, unit) }
    val targetWeightKg = targetInput?.takeIf { it.isFinite() }?.let { weightToKg(it, unit) }
    val water = waterText.toIntOrNull()
    val customCalories = customCalorieText.toIntOrNull()
    val customProtein = customProteinText.toIntOrNull()
    val customCarbs = customCarbsText.toIntOrNull()
    val customFat = customFatText.toIntOrNull()

    val basicValid = name.isNotBlank() &&
        age != null && age in 10..100 &&
        height != null && height.isFinite() && height in 100.0..250.0 &&
        weightKg != null && weightKg in 30.0..300.0 &&
        targetWeightKg != null && targetWeightKg in 30.0..300.0
    val goalsValid = water != null && water in 500..8000
    val customValid = !useCustom || (
        customCalories != null && customCalories in 1000..8000 &&
            customProtein != null && customProtein in 30..500 &&
            customCarbs != null && customCarbs in 20..1000 &&
            customFat != null && customFat in 15..400
        )
    val formValid = basicValid && goalsValid && customValid

    val candidate = if (formValid) {
        profile.copy(
            name = name.trim(),
            sex = sex,
            age = age ?: profile.age,
            heightCm = height ?: profile.heightCm,
            weightKg = weightKg ?: profile.weightKg,
            targetWeightKg = targetWeightKg ?: profile.targetWeightKg,
            activityLevel = activity,
            goal = goal,
            useCustomTargets = useCustom,
            customCalories = customCalories ?: profile.customCalories,
            customProteinG = customProtein ?: profile.customProteinG,
            customCarbsG = customCarbs ?: profile.customCarbsG,
            customFatG = customFat ?: profile.customFatG,
            waterGoalMl = water ?: profile.waterGoalMl,
            weightUnit = unit,
        )
    } else null
    val dirty = candidate != null && candidate != profile
    val preview = remember(candidate) { candidate?.let(::calculateMacroTargets) }
    val targetPreview = preview ?: remember(profile) { calculateMacroTargets(profile) }

    fun resetForm() {
        name = profile.name
        sex = profile.sex
        ageText = profile.age.toString()
        heightText = formatMass(profile.heightCm)
        unitName = profile.weightUnit.name
        weightText = formatMass(weightFromKg(profile.weightKg, profile.weightUnit))
        targetWeightText = formatMass(weightFromKg(profile.targetWeightKg, profile.weightUnit))
        activity = profile.activityLevel
        goal = profile.goal
        waterText = profile.waterGoalMl.toString()
        useCustom = profile.useCustomTargets
        customCalorieText = profile.customCalories.toString()
        customProteinText = profile.customProteinG.toString()
        customCarbsText = profile.customCarbsG.toString()
        customFatText = profile.customFatG.toString()
    }

    fun saveForm() {
        val value = candidate
        if (value == null) {
            notify("请先修正标红的资料后再保存")
            return
        }
        viewModel.saveProfile(value)
        notify("资料与目标已保存")
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val json = viewModel.exportBackup()
                    val stream = context.contentResolver.openOutputStream(uri) ?: error("无法打开目标文件")
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                notify(if (result.isSuccess) "备份已导出为 JSON 文件" else "导出失败：${result.exceptionOrNull()?.message ?: "未知错误"}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("无法读取所选文件")
                    }
                }.getOrNull()
                if (raw == null) {
                    notify("读取备份文件失败")
                } else {
                    viewModel.previewBackup(raw)
                        .onSuccess { pendingImport = PendingBackup(raw, it) }
                        .onFailure { notify("无法识别该备份：${it.message ?: "文件格式不正确"}") }
                }
            }
        }
    }

    pendingImport?.let { pending ->
        ImportPreviewDialog(
            preview = pending.preview,
            onDismiss = { pendingImport = null },
            onImport = { merge ->
                pendingImport = null
                viewModel.importBackup(pending.raw, merge)
            },
        )
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "清空全部本机记录？",
            body = "会删除当前资料、训练、饮食、体重、自定义动作和食物，并回到首次引导。系统会保留上一次自动备份，但建议现在先导出文件备份。",
            confirmLabel = "清空全部数据",
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                showClearConfirm = false
                viewModel.clearAllData()
            },
        )
    }

    if (showDemoConfirm) {
        ConfirmDialog(
            title = "加载演示数据？",
            body = "这会用示例资料与最近几天的训练、饮食数据替换当前记录，并在顶栏显示“演示”标签。原数据会进入上一次自动备份，建议先导出备份。",
            confirmLabel = "加载演示数据",
            onDismiss = { showDemoConfirm = false },
            onConfirm = {
                showDemoConfirm = false
                viewModel.resetDemo()
            },
        )
    }

    if (showRestoreConfirm) {
        ConfirmDialog(
            title = "恢复上一次自动备份？",
            body = "将用最近一次修改前自动保存的快照覆盖当前记录。导入备份前的最新状态也会保存在这里。",
            confirmLabel = "恢复备份",
            onDismiss = { showRestoreConfirm = false },
            onConfirm = {
                showRestoreConfirm = false
                viewModel.restoreAutoBackupAsync()
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenIntro(
                eyebrow = "本地资料与偏好",
                title = "我的",
                body = "资料、目标和主题保存在这台手机上。修改时可随时恢复已保存值，数据支持预览后合并或覆盖导入。",
            )
        }
        item {
            ChoiceChips(
                options = ProfileSection.entries.map { it to it.title },
                selected = section,
                onSelect = { sectionName = it.name },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (section == ProfileSection.PROFILE) {
            item {
                AppCard {
                    SectionHeader(
                        title = "身体资料",
                        subtitle = "用于估算基础代谢、每日热量与体重进度",
                        action = { FormStatusTag(dirty) },
                    )
                    Spacer(Modifier.height(10.dp))
                    LabeledField("昵称", name, { name = it.take(24) }, placeholder = "怎么称呼你")
                    Spacer(Modifier.height(10.dp))
                    Text("生理性别", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(5.dp))
                    ChoiceChips(Sex.entries.map { it to it.label }, sex, { sex = it })
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("年龄", ageText, { ageText = profileIntInput(it) }, Modifier.weight(1f), KeyboardType.Number, suffix = "岁", placeholder = "10–100")
                        LabeledField("身高", heightText, { heightText = profileDecimalInput(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "cm")
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("体重单位", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(5.dp))
                    ChoiceChips(
                        options = WeightUnit.entries.map { it to it.shortLabel },
                        selected = unit,
                        onSelect = { nextUnit ->
                            if (nextUnit != unit) {
                                val currentWeight = weightText.toDoubleOrNull()
                                val currentTarget = targetWeightText.toDoubleOrNull()
                                if (currentWeight != null) {
                                    weightText = formatMass(weightFromKg(weightToKg(currentWeight, unit), nextUnit))
                                }
                                if (currentTarget != null) {
                                    targetWeightText = formatMass(weightFromKg(weightToKg(currentTarget, unit), nextUnit))
                                }
                                unitName = nextUnit.name
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("当前体重", weightText, { weightText = profileDecimalInput(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = unit.shortLabel)
                        LabeledField("目标体重", targetWeightText, { targetWeightText = profileDecimalInput(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = unit.shortLabel)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "换算范围：体重约 30–300 kg（${formatMass(weightFromKg(30.0, unit))}–${formatMass(weightFromKg(300.0, unit))} ${unit.shortLabel}）。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FormValidationMessage(basicValid)
                    Spacer(Modifier.height(14.dp))
                    FormActionRow(
                        dirty = dirty,
                        valid = formValid,
                        onReset = ::resetForm,
                        onSave = ::saveForm,
                    )
                }
            }
        }

        if (section == ProfileSection.GOALS) {
            item {
                AppCard {
                    SectionHeader(
                        title = "阶段目标",
                        subtitle = "活动量、方向和每日饮水目标",
                        action = { FormStatusTag(dirty) },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("日常活动量", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(5.dp))
                    ChoiceChips(ActivityLevel.entries.map { it to it.formLabel }, activity, { activity = it })
                    Spacer(Modifier.height(12.dp))
                    Text("当前阶段", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(5.dp))
                    ChoiceChips(FitnessGoal.entries.map { it to it.label }, goal, { goal = it })
                    Spacer(Modifier.height(6.dp))
                    Text(goal.detailLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Text("每日饮水目标", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(5.dp))
                    ChoiceChips(listOf(1500, 2000, 2500, 3000).map { it to "$it ml" }, water ?: -1, { waterText = it.toString() })
                    Spacer(Modifier.height(10.dp))
                    LabeledField("自定义饮水量", waterText, { waterText = profileIntInput(it) }, keyboardType = KeyboardType.Number, suffix = "ml", placeholder = "500–8000")
                    FormValidationMessage(goalsValid)
                }
            }
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("手动设置宏量目标", style = MaterialTheme.typography.titleMedium)
                            Text("默认按公式自动计算；需要教练方案时可开启。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = useCustom, onCheckedChange = { useCustom = it })
                    }
                    if (useCustom) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LabeledField("热量", customCalorieText, { customCalorieText = profileIntInput(it) }, Modifier.weight(1f), KeyboardType.Number, suffix = "kcal")
                            LabeledField("蛋白质", customProteinText, { customProteinText = profileIntInput(it) }, Modifier.weight(1f), KeyboardType.Number, suffix = "g")
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LabeledField("碳水", customCarbsText, { customCarbsText = profileIntInput(it) }, Modifier.weight(1f), KeyboardType.Number, suffix = "g")
                            LabeledField("脂肪", customFatText, { customFatText = profileIntInput(it) }, Modifier.weight(1f), KeyboardType.Number, suffix = "g")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    TargetPreview(targetPreview)
                    FormValidationMessage(customValid)
                    Spacer(Modifier.height(14.dp))
                    FormActionRow(
                        dirty = dirty,
                        valid = formValid,
                        onReset = ::resetForm,
                        onSave = ::saveForm,
                    )
                }
            }
        }

        if (section == ProfileSection.DATA) {
            item {
                AppCard {
                    SectionHeader("自动备份与文件迁移", "每次修改都会自动保留一份上一状态")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        formatAutoBackupTime(autoBackupAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("fitpulse-backup-${LocalDate.now()}.json") },
                            modifier = Modifier.weight(1f),
                        ) { Text("导出备份") }
                        FilledTonalButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f),
                        ) { Text("导入备份") }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showRestoreConfirm = true },
                        enabled = autoBackupAt != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("恢复上一次自动备份") }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "导入前会先显示记录范围、自定义内容数量和演示标记，再由你选择合并或覆盖。备份是 FitPulse Android JSON 格式。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                AppCard {
                    SectionHeader("主题与背景", "颜色主题、浅深色模式和本地背景图片都会立即生效")
                    Spacer(Modifier.height(8.dp))
                    ChoiceChips(
                        options = ThemeMode.entries.map { it to it.iconLabel },
                        selected = themeMode,
                        onSelect = viewModel::setThemeMode,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "当前主题：${themePalette.paletteLabel} · ${themeMode.iconLabel} · 自定义背景${if (hasCustomBackground) "已启用" else "未启用"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onOpenThemePicker, modifier = Modifier.fillMaxWidth()) {
                        Text("选择主题与背景")
                    }
                }
            }
            item {
                AppCard {
                    SectionHeader("清空与演示", "高风险操作均需二次确认")
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { showClearConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("清空全部数据并重新引导", color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { showDemoConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("加载演示数据")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("清空不会删除刚才自动保留的上一次备份；演示数据会带有醒目的“演示”标记。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (section == ProfileSection.CLOUD) {
            item {
                CloudFoodSettingsCard(viewModel = viewModel)
            }
        }
        if (section == ProfileSection.ABOUT) {
            item {
                AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)) {
                    SectionHeader("关于 FitPulse", "版本 ${AppInfo.VERSION_NAME} · 原生 Android 应用")
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onOpenUseGuide, modifier = Modifier.weight(1f)) {
                            Text("使用必读")
                        }
                        OutlinedButton(onClick = { viewModel.openReleasePage(AppInfo.githubUrl) }, modifier = Modifier.weight(1f)) {
                            Text("打开 GitHub")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    AboutLine("隐私", "不需要账号。训练、饮食与身体数据默认只保存在当前设备；只有你在“我的 → 云端识别”主动配置并授权后，餐食照片才会发送到你填写的第三方接口。")
                    HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    AboutLine("网络与费用", "云端食物识别和检查更新需要联网，第三方接口或网络请求可能产生费用；API Key 使用 Android Keystore 加密保存在本机，不写入备份。")
                    HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    AboutLine("项目地址", AppInfo.githubUrl)
                    AboutLine("作者邮箱", AppInfo.AUTHOR_EMAIL)
                    HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    AboutLine("备份", "卸载或清除应用数据会删除文件，请定期从“数据与备份”导出 JSON 文件。")
                    HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    AboutLine("提醒", "休息计时器使用系统定时与本地通知；Android 13 及以上需要允许通知权限。")
                    HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    AboutLine("免责声明", "营养、训练消耗与体重估算仅用于日常管理，不替代医生、康复师或注册营养师建议。")
                    HorizontalDivider(Modifier.padding(vertical = 11.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    SectionHeader("检查更新", "从 GitHub Release 获取新版本")
                    Spacer(Modifier.height(8.dp))
                    UpdateStatusPanel(
                        state = updateState,
                        onCheck = viewModel::checkForUpdates,
                        onDownload = viewModel::downloadAndInstallUpdate,
                        onContinueInstall = viewModel::continueInstallDownloadedUpdate,
                        onOpenRelease = { viewModel.openReleasePage(it) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "下载完成后仍需由 Android 系统安装器确认，应用不会静默覆盖安装。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FormStatusTag(dirty: Boolean) {
    Tag(
        text = if (dirty) "有未保存修改" else "已保存",
        color = if (dirty) MaterialTheme.colorScheme.tertiary else SuccessColor,
    )
}

@Composable
private fun FormValidationMessage(valid: Boolean) {
    if (!valid) {
        Spacer(Modifier.height(8.dp))
        Text(
            "还有资料超出有效范围，请检查上方标红的输入项。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun FormActionRow(
    dirty: Boolean,
    valid: Boolean,
    onReset: () -> Unit,
    onSave: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onReset, enabled = dirty, modifier = Modifier.weight(1f)) { Text("恢复已保存值") }
        Button(onClick = onSave, enabled = dirty && valid, modifier = Modifier.weight(1f)) { Text("保存修改") }
    }
}

@Composable
private fun UpdateStatusPanel(
    state: UpdateUiState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onContinueInstall: () -> Unit,
    onOpenRelease: (String?) -> Unit,
) {
    when (state) {
        UpdateUiState.Idle -> {
            Button(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                Text("检查更新")
            }
        }
        UpdateUiState.Checking -> {
            Text("正在检查更新…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        is UpdateUiState.UpToDate -> {
            Text(
                "已是最新版本 v${state.currentVersion}",
                style = MaterialTheme.typography.bodyMedium,
                color = SuccessColor,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                Text("重新检查")
            }
        }
        is UpdateUiState.Available -> {
            Text(
                "发现新版本 ${state.release.displayVersion}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            val summary = state.release.notes.trim().lineSequence().firstOrNull { it.isNotBlank() }?.take(160).orEmpty()
            if (summary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            if (state.asset != null) {
                Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
                    Text("下载并安装")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onOpenRelease(state.release.htmlUrl.ifBlank { null }) }, modifier = Modifier.fillMaxWidth()) {
                    Text("打开发布页")
                }
            } else {
                Text(
                    "该 Release 没有可直接下载的 HTTPS APK，请前往发布页手动下载。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onOpenRelease(state.release.htmlUrl.ifBlank { null }) }, modifier = Modifier.fillMaxWidth()) {
                    Text("打开发布页")
                }
            }
        }
        is UpdateUiState.Downloading -> {
            Text(
                if (state.percent == null) "正在下载更新包…" else "正在下载更新包… ${state.percent}%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        is UpdateUiState.ReadyToInstall -> {
            Text(
                "v${state.release.displayVersion} 已交给系统安装器",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text("请按系统提示确认安装；如果安装器已关闭，可重新打开。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onContinueInstall, modifier = Modifier.fillMaxWidth()) {
                Text("继续安装")
            }
        }
        is UpdateUiState.NeedsPermission -> {
            Text(
                "需要允许 FitPulse 安装未知来源应用",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text("请在系统设置中允许后返回，再点击“继续安装”。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onContinueInstall, modifier = Modifier.fillMaxWidth()) {
                Text("继续安装")
            }
        }
        is UpdateUiState.Failed -> {
            Text("更新未完成", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(4.dp))
            Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            if (state.releaseUrl != null) {
                OutlinedButton(onClick = { onOpenRelease(state.releaseUrl) }, modifier = Modifier.fillMaxWidth()) {
                    Text("打开发布页")
                }
                Spacer(Modifier.height(8.dp))
            }
            Button(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                Text("重新检查")
            }
        }
    }
}

@Composable
private fun AboutLine(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatAutoBackupTime(timestamp: Long?): String {
    if (timestamp == null) return "还没有自动备份记录；完成首次资料保存或日常记录后会自动生成。"
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    val text = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(formatter)
    return "最近自动备份：$text（每次修改前保留上一状态）"
}

@Composable
private fun ImportPreviewDialog(
    preview: BackupPreview,
    onDismiss: () -> Unit,
    onImport: (merge: Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导入前确认") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PreviewLine("用户昵称", preview.profileName.ifBlank { "未填写" })
                PreviewLine("记录天数", "${preview.recordedDays} 天")
                PreviewLine(
                    "日期范围",
                    if (preview.firstDate != null && preview.lastDate != null) "${preview.firstDate} 至 ${preview.lastDate}" else "暂无日期记录",
                )
                PreviewLine("自定义动作 / 食物", "${preview.customExerciseCount} 个 / ${preview.customFoodCount} 个")
                if (preview.isDemoData) {
                    Text("这份备份包含演示数据标记，导入后顶栏会显示“演示”。", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
                Spacer(Modifier.height(4.dp))
                Text("合并导入：保留本机已有记录，同一天以本机为准，并补齐本机缺少的日期和自定义项。\n覆盖导入：用文件内容替换当前全部记录。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onImport(true) }) { Text("合并导入") }
                Button(onClick = { onImport(false) }) { Text("覆盖导入") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun PreviewLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1.4f))
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun TargetPreview(preview: MacroTargets) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("每日热量", preview.calories.toString(), "kcal", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        StatTile("蛋白质", preview.proteinG.toString(), "g", ProteinColor, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile("碳水", preview.carbsG.toString(), "g", CarbsColor, Modifier.weight(1f))
        StatTile("脂肪", preview.fatG.toString(), "g", FatColor, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "基础代谢 BMR 约 ${preview.bmr} kcal，日常总消耗 TDEE 约 ${preview.tdee} kcal。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        "自动模式按 Mifflin-St Jeor 公式估算，并依据减脂 / 维持 / 增肌与体重分配宏量营养。",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
