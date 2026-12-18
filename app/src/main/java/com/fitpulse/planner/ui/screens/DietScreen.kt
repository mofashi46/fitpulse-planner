package com.fitpulse.planner.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.DinnerDining
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitpulse.planner.data.Library
import com.fitpulse.planner.data.MealPhotoStore
import com.fitpulse.planner.domain.calculateMacroTargets
import com.fitpulse.planner.domain.calculateMealEntryMacros
import com.fitpulse.planner.domain.emptyDay
import com.fitpulse.planner.domain.formatMass
import com.fitpulse.planner.domain.shiftDate
import com.fitpulse.planner.domain.summarizeDayNutrition
import com.fitpulse.planner.model.FoodCategory
import com.fitpulse.planner.model.FoodLibraryItem
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.label
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.ui.FitPulseUiState
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.ScreenIntro
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.ChoiceChips
import com.fitpulse.planner.ui.components.CompactDateNavigator
import com.fitpulse.planner.ui.components.EmptyHint
import com.fitpulse.planner.ui.components.LabeledField
import com.fitpulse.planner.ui.components.MetricBar
import com.fitpulse.planner.ui.components.SectionHeader
import com.fitpulse.planner.ui.components.StatTile
import com.fitpulse.planner.ui.components.Tag
import com.fitpulse.planner.ui.components.ThinProgress
import com.fitpulse.planner.ui.theme.CarbsColor
import com.fitpulse.planner.ui.theme.FatColor
import com.fitpulse.planner.ui.theme.ProteinColor
import com.fitpulse.planner.ui.theme.SuccessColor
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DietScreen(
    uiState: FitPulseUiState,
    viewModel: FitPulseViewModel,
    onPickDate: () -> Unit,
    onOpenCloudSettings: () -> Unit,
    notify: (String) -> Unit,
) {
    val app = uiState.app
    val day = app.days[uiState.selectedDate] ?: emptyDay(uiState.selectedDate)
    val targets = remember(app.profile) { calculateMacroTargets(app.profile) }
    val consumed = remember(day.meals) { summarizeDayNutrition(day.meals, onlyConsumed = true) }
    val planned = remember(day.meals) { summarizeDayNutrition(day.meals, onlyConsumed = false) }
    val library = remember(app.customFoods) { Library.foods + app.customFoods }
    val suggestedMeal = remember(day.meals) {
        MealType.entries.firstOrNull { type -> day.meals.any { it.mealType == type && !it.consumed } }
            ?: MealType.entries.firstOrNull { type -> day.meals.none { it.mealType == type } }
            ?: MealType.BREAKFAST
    }

    var pickerMealType by remember { mutableStateOf<MealType?>(null) }
    var pendingMealType by remember { mutableStateOf(MealType.BREAKFAST) }
    var pendingFood by remember { mutableStateOf<FoodLibraryItem?>(null) }
    var editingMeal by remember { mutableStateOf<MealEntry?>(null) }
    var showCustomFood by rememberSaveable { mutableStateOf(false) }
    var confirmCopyYesterday by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    var photoMealType by remember { mutableStateOf(MealType.BREAKFAST) }
    var captureTarget by remember { mutableStateOf<Pair<File, Uri>?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var previewPhotoFile by remember { mutableStateOf<String?>(null) }
    val cloudSettings by viewModel.cloudSettings.collectAsStateWithLifecycle()
    val cloudRecognition by viewModel.cloudRecognition.collectAsStateWithLifecycle()

    // 每次选中新照片时清空上一次识别状态；已配置并授权时自动开始识别。
    LaunchedEffect(pendingPhotoUri) {
        viewModel.resetCloudRecognition()
        val uri = pendingPhotoUri
        if (uri != null) viewModel.maybeAutoRecognize(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val target = captureTarget
        if (success && target != null) {
            pendingPhotoUri = target.second
        } else {
            target?.first?.delete()
            notify("未完成拍照，请检查设备是否有可用的相机应用")
        }
    }
    val pickImageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingPhotoUri = uri
    }

    pendingPhotoUri?.let { uri ->
        PhotoMealSheet(
            photoUri = uri,
            library = library,
            favoriteIds = app.favoriteFoodIds,
            recentIds = app.recentFoodIds,
            initialMealType = photoMealType,
            cloudSettings = cloudSettings,
            cloudRecognition = cloudRecognition,
            onRecognize = { viewModel.recognizeFood(uri, force = true) },
            onOpenCloudSettings = {
                pendingPhotoUri = null
                captureTarget = null
                MealPhotoStore.clearCaptureCache(context)
                onOpenCloudSettings()
            },
            onDismiss = {
                pendingPhotoUri = null
                captureTarget = null
                MealPhotoStore.clearCaptureCache(context)
            },
            onConfirm = { mealType, portions, consumed ->
                // 临时照片由 ViewModel 在异步压缩保存完成后清理，避免这里提前删除导致保存失败
                viewModel.recordPhotoMeal(uri, mealType, portions, consumed)
                pendingPhotoUri = null
                captureTarget = null
            },
        )
    }
    previewPhotoFile?.let { fileName ->
        MealPhotoPreviewDialog(fileName = fileName, onDismiss = { previewPhotoFile = null })
    }

    pickerMealType?.let { mealType ->
        FoodPickerSheet(
            mealType = mealType,
            items = library,
            favoriteIds = app.favoriteFoodIds,
            recentIds = app.recentFoodIds,
            onToggleFavorite = viewModel::toggleFoodFavorite,
            onDismiss = { pickerMealType = null },
            onPick = { food ->
                pickerMealType = null
                pendingMealType = mealType
                pendingFood = food
            },
            onCreateCustom = {
                pickerMealType = null
                pendingMealType = mealType
                showCustomFood = true
            },
        )
    }
    pendingFood?.let { food ->
        AddFoodDialog(
            food = food,
            initialMealType = pendingMealType,
            onDismiss = { pendingFood = null },
            onConfirm = { mealType, grams ->
                viewModel.addFood(food, mealType, grams)
                pendingFood = null
                notify("已将「${food.name}」加入${mealType.shortLabel}")
            },
        )
    }
    editingMeal?.let { entry ->
        EditGramsDialog(
            entry = entry,
            onDismiss = { editingMeal = null },
            onConfirm = { grams ->
                viewModel.updateMealGrams(entry.id, grams)
                editingMeal = null
                notify("已更新「${entry.name}」份量")
            },
        )
    }
    if (showCustomFood) {
        CustomFoodSheet(
            initialMealType = pendingMealType,
            onDismiss = { showCustomFood = false },
            onConfirm = { name, category, grams, calories, protein, carbs, fat, mealType ->
                viewModel.addCustomFood(name, category, grams, calories, protein, carbs, fat, mealType)
                showCustomFood = false
                notify("已创建并添加自定义食物：$name")
            },
        )
    }
    if (confirmCopyYesterday) {
        AlertDialog(
            onDismissRequest = { confirmCopyYesterday = false },
            title = { Text("复制昨日饮食？") },
            text = { Text("这会用昨日的食物与份量覆盖当前日期的全部饮食记录，并重置为未吃状态。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.copyYesterdayMeals()
                    confirmCopyYesterday = false
                    notify("已复制昨日饮食为今日计划（未吃状态）")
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
                eyebrow = "计划与记录",
                title = "饮食计划",
                body = "勾选代表已经吃掉；也可以用相机或相册记录整餐，再按所选食物与份量估算热量和营养。",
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
                SectionHeader("今日饮食汇总", "已吃 ${day.meals.count { it.consumed }} 项 / 计划 ${day.meals.size} 项")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "已摄入热量",
                        value = "${consumed.calories}/${targets.calories}",
                        unit = "kcal",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        label = "计划总热量",
                        value = planned.calories.toString(),
                        unit = "kcal",
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(11.dp))
                ThinProgress((consumed.calories.toFloat() / targets.calories.coerceAtLeast(1)).coerceIn(0f, 1f))
                Spacer(Modifier.height(14.dp))
                MetricBar("蛋白质", consumed.proteinG, targets.proteinG.toDouble(), "g", ProteinColor)
                Spacer(Modifier.height(10.dp))
                MetricBar("碳水化合物", consumed.carbsG, targets.carbsG.toDouble(), "g", CarbsColor)
                Spacer(Modifier.height(10.dp))
                MetricBar("脂肪", consumed.fatG, targets.fatG.toDouble(), "g", FatColor)
                Spacer(Modifier.height(12.dp))
                Text(
                    "当前计划共 ${planned.calories} kcal；勾选实际吃掉的餐食后，上方已摄入数据才会变化。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(13.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            pendingMealType = suggestedMeal
                            pickerMealType = suggestedMeal
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "添加食物",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            pendingMealType = suggestedMeal
                            showCustomFood = true
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text(
                            "自定义",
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
                        if (yesterday == null || yesterday.meals.isEmpty()) {
                            notify("昨天没有可复制的饮食记录")
                        } else if (day.meals.isEmpty()) {
                            viewModel.copyYesterdayMeals()
                            notify("已复制昨日饮食为今日计划（未吃状态）")
                        } else {
                            confirmCopyYesterday = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("复制昨日饮食", maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            photoMealType = suggestedMeal
                            val target = MealPhotoStore.captureTarget(context)
                            if (target == null) {
                                notify("无法创建拍照临时文件，请稍后重试")
                            } else {
                                captureTarget = target
                                takePictureLauncher.launch(target.second)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "拍照记餐",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            photoMealType = suggestedMeal
                            pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "相册选图",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    "拍照或选图后可自动识别食物并估算热量与营养；在“我的 → 云端识别”配置并授权后会自动分析，未配置时仍可手动选择食物与份量并核对结果。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        MealType.entries.forEach { mealType ->
            item(key = "meal-${mealType.name}") {
                val entries = day.meals.filter { it.mealType == mealType }
                MealSectionCard(
                    mealType = mealType,
                    entries = entries,
                    onAdd = {
                        pendingMealType = mealType
                        pickerMealType = mealType
                    },
                    onToggle = viewModel::toggleMealConsumed,
                    onEditGrams = { editingMeal = it },
                    onRemove = { entry -> viewModel.removeMeal(entry.id) },
                    onMarkAll = { viewModel.markMealTypeDone(mealType) },
                    onShowPhoto = { fileName -> previewPhotoFile = fileName },
                )
            }
        }

        item {
            AppCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Outlined.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("记录小技巧", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "优先把蛋白质分配到每一餐；外卖或包装食品可直接用包装上的每 100g 数值创建自定义食物。营养值为估算，不替代专业医疗或营养建议。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}


private fun mealIcon(type: MealType): ImageVector = when (type) {
    MealType.BREAKFAST -> Icons.Outlined.FreeBreakfast
    MealType.LUNCH -> Icons.Outlined.LunchDining
    MealType.DINNER -> Icons.Outlined.DinnerDining
    MealType.SNACK -> Icons.Outlined.LocalCafe
}

@Composable
private fun MealSectionCard(
    mealType: MealType,
    entries: List<MealEntry>,
    onAdd: () -> Unit,
    onToggle: (String) -> Unit,
    onEditGrams: (MealEntry) -> Unit,
    onRemove: (MealEntry) -> Unit,
    onMarkAll: () -> Unit,
    onShowPhoto: (String) -> Unit,
) {
    val totalCalories = remember(entries) { entries.sumOf { calculateMealEntryMacros(it).calories } }
    val consumedCount = entries.count { it.consumed }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    mealIcon(mealType),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp).size(20.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(mealType.shortLabel, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (entries.isEmpty()) "还没有记录"
                    else "计划 $totalCalories kcal · 已吃 $consumedCount/${entries.size} 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entries.isNotEmpty() && consumedCount < entries.size) {
                TextButton(onClick = onMarkAll) { Text("全部已吃") }
            }
            IconButton(onClick = onAdd) {
                Icon(Icons.Outlined.Add, contentDescription = "添加${mealType.shortLabel}", tint = MaterialTheme.colorScheme.primary)
            }
        }
        val photoFiles = remember(entries) { entries.mapNotNull { it.photoFile }.distinct() }
        if (photoFiles.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            MealPhotoStrip(photoFiles = photoFiles, onClick = onShowPhoto)
        }
        if (entries.isEmpty()) {
            EmptyHint(
                icon = mealIcon(mealType),
                title = "暂无${mealType.shortLabel}记录",
                body = "点右上角加号从食物库挑选，或用上方的拍照 / 相册记录整餐。",
            )
        } else {
            entries.forEach { entry ->
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(Modifier.height(6.dp))
                MealEntryRow(
                    entry = entry,
                    onToggle = { onToggle(entry.id) },
                    onEditGrams = { onEditGrams(entry) },
                    onRemove = { onRemove(entry) },
                )
            }
        }
    }
}

@Composable
private fun MealEntryRow(
    entry: MealEntry,
    onToggle: () -> Unit,
    onEditGrams: () -> Unit,
    onRemove: () -> Unit,
) {
    val macros = remember(entry.grams, entry.caloriesPer100g, entry.proteinPer100g, entry.carbsPer100g, entry.fatPer100g) {
        calculateMealEntryMacros(entry)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) {
            Surface(
                shape = CircleShape,
                color = if (entry.consumed) MaterialTheme.colorScheme.primary else Color.Transparent,
                border = if (entry.consumed) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(24.dp),
            ) {
                if (entry.consumed) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = "已吃",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                entry.name,
                style = MaterialTheme.typography.titleSmall,
                textDecoration = if (entry.consumed) TextDecoration.LineThrough else TextDecoration.None,
                color = if (entry.consumed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    if (entry.photoEstimated) append("拍照估算 · ")
                    append("${formatMass(entry.grams)}g · ${macros.calories} kcal · 蛋白 ${formatMass(macros.proteinG)}g · 碳水 ${formatMass(macros.carbsG)}g · 脂肪 ${formatMass(macros.fatG)}g")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onEditGrams, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.Edit, contentDescription = "修改份量", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "删除", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

private enum class FoodPickerFilter(val label: String) {
    RECOMMENDED("推荐"),
    FAVORITES("收藏"),
    RECENT("最近"),
    ALL("全部"),
}

private fun recommendedCategories(mealType: MealType): Set<FoodCategory> = when (mealType) {
    MealType.BREAKFAST -> setOf(FoodCategory.CARB, FoodCategory.PROTEIN, FoodCategory.BEVERAGE, FoodCategory.VEGGIE)
    MealType.LUNCH, MealType.DINNER -> setOf(FoodCategory.PROTEIN, FoodCategory.CARB, FoodCategory.VEGGIE, FoodCategory.FAT)
    MealType.SNACK -> setOf(FoodCategory.SNACK, FoodCategory.BEVERAGE, FoodCategory.PROTEIN)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPickerSheet(
    mealType: MealType,
    items: List<FoodLibraryItem>,
    favoriteIds: List<String>,
    recentIds: List<String>,
    onToggleFavorite: (String) -> Unit,
    onDismiss: () -> Unit,
    onPick: (FoodLibraryItem) -> Unit,
    onCreateCustom: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<FoodCategory?>(null) }
    var filterName by rememberSaveable { mutableStateOf(FoodPickerFilter.RECOMMENDED.name) }
    val filter = runCatching { FoodPickerFilter.valueOf(filterName) }.getOrDefault(FoodPickerFilter.RECOMMENDED)
    val favoriteSet = remember(favoriteIds) { favoriteIds.toSet() }
    val filtered = remember(items, query, selectedCategory, filter, favoriteIds, recentIds, mealType) {
        val needle = query.trim().lowercase()
        val preferred = when (filter) {
            FoodPickerFilter.RECOMMENDED -> items.filter { it.category in recommendedCategories(mealType) }
            FoodPickerFilter.FAVORITES -> items.filter { it.id in favoriteSet }
            FoodPickerFilter.RECENT -> recentIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
            FoodPickerFilter.ALL -> items
        }
        val searched = preferred.filter { item ->
            (selectedCategory == null || item.category == selectedCategory) &&
                (needle.isBlank() || item.name.lowercase().contains(needle) || item.category.label.contains(needle))
        }
        if (filter == FoodPickerFilter.RECENT) searched else searched.sortedWith(
            compareByDescending<FoodLibraryItem> { it.id in favoriteSet }
                .thenByDescending { it.isCustom }
                .thenBy { it.name },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp)) {
            SectionHeader("为${mealType.shortLabel}添加食物", "收藏和最近常吃的食物会优先出现；营养值按每 100g 估算")
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索食物或分类") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(10.dp))
            ChoiceChips(
                options = FoodPickerFilter.entries.map { it to it.label },
                selected = filter,
                onSelect = { filterName = it.name },
            )
            Spacer(Modifier.height(8.dp))
            ChoiceChips(
                options = listOf<Pair<FoodCategory?, String>>(null to "全部分类") + FoodCategory.entries.map { it to it.label },
                selected = selectedCategory,
                onSelect = { selectedCategory = it },
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onCreateCustom, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("没有找到？创建自定义食物")
            }
            if (filtered.isEmpty()) {
                val emptyTitle = when (filter) {
                    FoodPickerFilter.FAVORITES -> "还没有收藏食物"
                    FoodPickerFilter.RECENT -> "还没有最近记录"
                    else -> "没有匹配的食物"
                }
                val emptyBody = when (filter) {
                    FoodPickerFilter.FAVORITES -> "在食物右侧点星标即可收藏，下次添加会更快找到。"
                    FoodPickerFilter.RECENT -> "添加过一次食物后，这里会自动保留最近使用的 12 项。"
                    else -> "换个关键词或分类，也可以创建一个属于你的自定义食物。"
                }
                EmptyHint(Icons.Outlined.Search, emptyTitle, emptyBody)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 6.dp),
                ) {
                    items(filtered.size, key = { index -> filtered[index].id }) { index ->
                        val item = filtered[index]
                        val favorite = item.id in favoriteSet
                        Surface(
                            onClick = { onPick(item) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 13.dp, top = 7.dp, bottom = 7.dp, end = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f, fill = false),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Tag(if (item.isCustom) "自定义" else item.category.label, MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${item.caloriesPer100g.roundToInt()} kcal · 蛋白 ${formatMass(item.proteinPer100g)}g · 碳水 ${formatMass(item.carbsPer100g)}g · 脂肪 ${formatMass(item.fatPer100g)}g",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val hint = item.unitHint?.takeIf { it.isNotBlank() } ?: "常用份量 ${formatMass(item.defaultServingG)}g"
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        hint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(item.id) },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                        contentDescription = if (favorite) "取消收藏 ${item.name}" else "收藏 ${item.name}",
                                        tint = if (favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
private fun decimalInput(input: String): String = input.filter { it.isDigit() || it == '.' }.take(7)

@Composable
private fun AddFoodDialog(
    food: FoodLibraryItem,
    initialMealType: MealType,
    onDismiss: () -> Unit,
    onConfirm: (MealType, Double) -> Unit,
) {
    var mealType by rememberSaveable { mutableStateOf(initialMealType) }
    var gramsText by rememberSaveable(food.id) { mutableStateOf(formatMass(food.defaultServingG)) }
    val grams = gramsText.toDoubleOrNull()
    val valid = grams != null && grams.isFinite() && grams in 1.0..10000.0
    val ratio = (grams ?: 0.0) / 100.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(food.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "每 100g：${food.caloriesPer100g.roundToInt()} kcal · 蛋白 ${formatMass(food.proteinPer100g)}g · 碳水 ${formatMass(food.carbsPer100g)}g · 脂肪 ${formatMass(food.fatPer100g)}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Text("加入餐次", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                ChoiceChips(
                    options = MealType.entries.map { it to it.shortLabel },
                    selected = mealType,
                    onSelect = { mealType = it },
                )
                if (food.servingOptions.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("常用份量（点选自动换算）", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    ChoiceChips(
                        options = food.servingOptions.map { it.grams to "${it.label} · ${formatMass(it.grams)}g" },
                        selected = grams ?: -1.0,
                        onSelect = { gramsText = formatMass(it) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                LabeledField(
                    label = "本次份量",
                    value = gramsText,
                    onValueChange = { gramsText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "g",
                )
                if (gramsText.isNotBlank() && !valid) {
                    Spacer(Modifier.height(5.dp))
                    Text("请输入 1–10000g 之间的有效数字", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("预计摄入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            if (valid) "${(food.caloriesPer100g * ratio).roundToInt()} kcal" else "— kcal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            if (valid) "蛋白 ${formatMass(food.proteinPer100g * ratio)}g · 碳水 ${formatMass(food.carbsPer100g * ratio)}g · 脂肪 ${formatMass(food.fatPer100g * ratio)}g"
                            else "输入份量后显示宏量营养",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onConfirm(mealType, grams ?: 0.0) }, enabled = valid) {
                Text("加入${mealType.shortLabel}")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun EditGramsDialog(
    entry: MealEntry,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var gramsText by rememberSaveable(entry.id) { mutableStateOf(formatMass(entry.grams)) }
    val grams = gramsText.toDoubleOrNull()
    val valid = grams != null && grams.isFinite() && grams in 1.0..10000.0
    val ratio = (grams ?: 0.0) / 100.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改份量") },
        text = {
            Column {
                Text(entry.name, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "每 100g：${entry.caloriesPer100g.roundToInt()} kcal · 蛋白 ${formatMass(entry.proteinPer100g)}g · 碳水 ${formatMass(entry.carbsPer100g)}g · 脂肪 ${formatMass(entry.fatPer100g)}g",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                LabeledField(
                    label = "本次份量",
                    value = gramsText,
                    onValueChange = { gramsText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "g",
                )
                if (gramsText.isNotBlank() && !valid) {
                    Spacer(Modifier.height(5.dp))
                    Text("请输入 1–10000g 之间的有效数字", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (valid) "更新后约 ${(entry.caloriesPer100g * ratio).roundToInt()} kcal" else "— kcal",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onConfirm(grams ?: 0.0) }, enabled = valid) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomFoodSheet(
    initialMealType: MealType,
    onDismiss: () -> Unit,
    onConfirm: (String, FoodCategory, Double, Double, Double, Double, Double, MealType) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(FoodCategory.PROTEIN) }
    var mealType by rememberSaveable { mutableStateOf(initialMealType) }
    var gramsText by rememberSaveable { mutableStateOf("100") }
    var caloriesText by rememberSaveable { mutableStateOf("") }
    var proteinText by rememberSaveable { mutableStateOf("") }
    var carbsText by rememberSaveable { mutableStateOf("") }
    var fatText by rememberSaveable { mutableStateOf("") }

    val grams = gramsText.toDoubleOrNull()
    val calories = caloriesText.toDoubleOrNull()
    val protein = proteinText.toDoubleOrNull()
    val carbs = carbsText.toDoubleOrNull()
    val fat = fatText.toDoubleOrNull()
    val valid = name.isNotBlank() &&
        grams != null && grams in 1.0..5000.0 &&
        calories != null && calories in 0.0..1000.0 &&
        protein != null && protein in 0.0..100.0 &&
        carbs != null && carbs in 0.0..100.0 &&
        fat != null && fat in 0.0..100.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
        ) {
            SectionHeader("创建自定义食物", "按包装营养表填写每 100g 的数值与本次吃的份量")
            Spacer(Modifier.height(12.dp))
            LabeledField(
                label = "食物名称",
                value = name,
                onValueChange = { name = it.take(40) },
                placeholder = "例如：无糖希腊酸奶",
            )
            Spacer(Modifier.height(10.dp))
            Text("分类", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            ChoiceChips(
                options = FoodCategory.entries.map { it to it.label },
                selected = category,
                onSelect = { category = it },
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledField(
                    label = "每100g 热量",
                    value = caloriesText,
                    onValueChange = { caloriesText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "kcal",
                    modifier = Modifier.weight(1f),
                )
                LabeledField(
                    label = "本次份量",
                    value = gramsText,
                    onValueChange = { gramsText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "g",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledField(
                    label = "蛋白/100g",
                    value = proteinText,
                    onValueChange = { proteinText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "g",
                    modifier = Modifier.weight(1f),
                )
                LabeledField(
                    label = "碳水/100g",
                    value = carbsText,
                    onValueChange = { carbsText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "g",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledField(
                    label = "脂肪/100g",
                    value = fatText,
                    onValueChange = { fatText = decimalInput(it) },
                    keyboardType = KeyboardType.Decimal,
                    suffix = "g",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text("加入餐次", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(6.dp))
            ChoiceChips(
                options = MealType.entries.map { it to it.shortLabel },
                selected = mealType,
                onSelect = { mealType = it },
            )
            if (!valid && (caloriesText.isNotBlank() || proteinText.isNotBlank() || carbsText.isNotBlank() || fatText.isNotBlank())) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "请完整填写名称与有效数值：每 100g 热量 0–1000 kcal，三大宏量营养 0–100g，本次份量 1–5000g。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = {
                        if (valid) {
                            onConfirm(
                                name.trim(), category,
                                grams ?: 0.0, calories ?: 0.0, protein ?: 0.0, carbs ?: 0.0, fat ?: 0.0,
                                mealType,
                            )
                        }
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                ) { Text("保存并添加") }
            }
        }
    }
}

