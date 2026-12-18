package com.fitpulse.planner.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitpulse.planner.data.CLOUD_FOOD_ID_PREFIX
import com.fitpulse.planner.data.CloudFoodSettings
import com.fitpulse.planner.data.CloudRecognitionState
import com.fitpulse.planner.data.MealPhotoStore
import com.fitpulse.planner.data.toFoodLibraryItem
import com.fitpulse.planner.domain.formatMass
import com.fitpulse.planner.model.FoodCategory
import com.fitpulse.planner.model.FoodLibraryItem
import com.fitpulse.planner.model.MealPortion
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.label
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.ui.components.ChoiceChips
import com.fitpulse.planner.ui.components.SectionHeader
import com.fitpulse.planner.ui.components.Tag
import com.fitpulse.planner.ui.theme.CarbsColor
import com.fitpulse.planner.ui.theme.FatColor
import com.fitpulse.planner.ui.theme.ProteinColor
import kotlin.math.roundToInt

private data class PhotoMealDraft(
    val food: FoodLibraryItem,
    val gramsText: String,
    val grams: Double?,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
) {
    val valid: Boolean get() = grams != null && grams.isFinite() && grams in 0.1..10000.0
}

private fun photoDecimalInput(input: String): String = input.filter { it.isDigit() || it == '.' }.take(7)

private fun recommendedFoodCategories(mealType: MealType): Set<FoodCategory> = when (mealType) {
    MealType.BREAKFAST -> setOf(FoodCategory.CARB, FoodCategory.PROTEIN, FoodCategory.BEVERAGE, FoodCategory.VEGGIE)
    MealType.LUNCH, MealType.DINNER -> setOf(FoodCategory.PROTEIN, FoodCategory.CARB, FoodCategory.VEGGIE, FoodCategory.FAT)
    MealType.SNACK -> setOf(FoodCategory.SNACK, FoodCategory.BEVERAGE, FoodCategory.PROTEIN)
}

/**
 * 整餐照片记录面板：配置并授权云端多模态接口后，上传照片自动识别食物并换算每 100g 营养值；
 * 识别结果会加入下方清单，用户可修改份量、删除误识别项或继续手动搜索添加，未配置时仍可手动选择。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoMealSheet(
    photoUri: Uri,
    library: List<FoodLibraryItem>,
    favoriteIds: List<String>,
    recentIds: List<String>,
    initialMealType: MealType,
    cloudSettings: CloudFoodSettings,
    cloudRecognition: CloudRecognitionState,
    onRecognize: () -> Unit,
    onOpenCloudSettings: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (MealType, List<MealPortion>, Boolean) -> Unit,
) {
    var mealType by rememberSaveable { mutableStateOf(initialMealType) }
    var consumed by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var gramsTexts by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var appliedCloudIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var appliedCloudSignature by rememberSaveable { mutableStateOf("") }

    val cloudEstimates = (cloudRecognition as? CloudRecognitionState.Success)?.result?.estimates.orEmpty()
    val cloudItems = remember(cloudEstimates) { cloudEstimates.map { it.toFoodLibraryItem() } }
    val cloudNotes = remember(cloudEstimates) { cloudEstimates.associate { it.id to it.note } }
    val effectiveLibrary = remember(library, cloudItems) { (cloudItems + library).distinctBy { it.id } }

    // 识别成功时自动加入清单：只替换上一轮 AI 自动添加的食物，保留用户手动选择与手动改过的其它项。
    LaunchedEffect(cloudRecognition) {
        val success = cloudRecognition as? CloudRecognitionState.Success ?: return@LaunchedEffect
        val signature = success.result.estimates.joinToString("|") { "${it.id}:${it.grams}" }
        if (signature == appliedCloudSignature) return@LaunchedEffect
        val previous = appliedCloudIds.toSet()
        val items = success.result.estimates.map { it.toFoodLibraryItem() }
        selectedIds = (selectedIds.filterNot { it in previous } + items.map { it.id }).distinct()
        gramsTexts = gramsTexts.filterKeys { it !in previous } + success.result.estimates.associate { it.id to formatMass(it.grams) }
        appliedCloudIds = items.map { it.id }
        appliedCloudSignature = signature
    }

    val favoriteSet = remember(favoriteIds) { favoriteIds.toSet() }
    val drafts = selectedIds.mapNotNull { id ->
        val food = effectiveLibrary.firstOrNull { it.id == id } ?: return@mapNotNull null
        val gramsText = gramsTexts[id] ?: formatMass(food.defaultServingG)
        val grams = gramsText.toDoubleOrNull()
        val ratio = (grams ?: 0.0).coerceAtLeast(0.0) / 100.0
        PhotoMealDraft(
            food = food,
            gramsText = gramsText,
            grams = grams,
            calories = food.caloriesPer100g * ratio,
            protein = food.proteinPer100g * ratio,
            carbs = food.carbsPer100g * ratio,
            fat = food.fatPer100g * ratio,
        )
    }
    val allValid = drafts.isNotEmpty() && drafts.all { it.valid }
    val totalCalories = drafts.sumOf { it.calories }.roundToInt()
    val totalProtein = drafts.sumOf { it.protein }
    val totalCarbs = drafts.sumOf { it.carbs }
    val totalFat = drafts.sumOf { it.fat }
    val proteinEnergy = totalProtein * 4.0
    val carbsEnergy = totalCarbs * 4.0
    val fatEnergy = totalFat * 9.0
    val macroEnergy = proteinEnergy + carbsEnergy + fatEnergy
    val proteinPercent = if (macroEnergy > 0.0) (proteinEnergy / macroEnergy * 100.0).roundToInt() else 0
    val carbsPercent = if (macroEnergy > 0.0) (carbsEnergy / macroEnergy * 100.0).roundToInt() else 0
    val fatPercent = if (macroEnergy > 0.0) (fatEnergy / macroEnergy * 100.0).roundToInt() else 0

    val analysisLines = remember(drafts, allValid, totalCalories, totalProtein, proteinPercent, carbsPercent, fatPercent) {
        buildList {
            if (drafts.isEmpty()) {
                add("先从下方选择这餐吃过的食物，并填写大致份量，这里会实时估算营养。")
            } else if (!allValid) {
                add("有食物的份量尚未填写正确，修正后即可查看完整分析。")
            } else if (macroEnergy <= 0.0) {
                add("当前食物组合的热量极低，暂无足够的宏量营养数据可供分析。")
            } else {
                if (proteinPercent < 15) add("蛋白质供能占比偏低（${proteinPercent}%），可补充鸡胸肉、鱼虾、鸡蛋或豆制品。")
                if (fatPercent > 35) add("脂肪供能占比偏高（${fatPercent}%），留意烹调油、油炸做法与酱料。")
                if (carbsPercent > 60) add("碳水供能占比较高（${carbsPercent}%），可以搭配更多蛋白质与蔬菜。")
                if (proteinPercent >= 15 && fatPercent <= 35 && carbsPercent <= 60) add("三大营养素供能比例较均衡。")
                if (totalProtein < 20.0) add("这一餐蛋白质合计约 ${formatMass(totalProtein)}g，健身期可按全天目标分配到每一餐。")
                if (totalCalories > 900) add("本餐估算热量较高（${totalCalories} kcal），如处于减脂期可留意后续餐次的份量。")
            }
        }
    }

    val candidates = remember(effectiveLibrary, query, recentIds, favoriteIds, mealType) {
        val needle = query.trim().lowercase()
        if (needle.isNotBlank()) {
            effectiveLibrary.filter { item ->
                item.name.lowercase().contains(needle) || item.category.label.contains(needle)
            }.sortedByDescending { it.id in favoriteSet }.take(10)
        } else {
            val preferred = buildList {
                recentIds.forEach { id -> effectiveLibrary.firstOrNull { it.id == id }?.let { add(it) } }
                favoriteIds.forEach { id -> effectiveLibrary.firstOrNull { it.id == id }?.let { add(it) } }
                val categories = recommendedFoodCategories(mealType)
                effectiveLibrary.filter { it.category in categories }.forEach { add(it) }
            }
            preferred.distinctBy { it.id }.take(10)
        }
    }

    val addFood: (FoodLibraryItem) -> Unit = { food ->
        val existing = gramsTexts[food.id]?.toDoubleOrNull()
        val next = ((existing ?: 0.0) + food.defaultServingG).coerceIn(0.1, 10000.0)
        gramsTexts = gramsTexts + (food.id to formatMass(next))
        if (food.id !in selectedIds) selectedIds = selectedIds + food.id
    }
    val removeFood: (String) -> Unit = { id ->
        selectedIds = selectedIds - id
        gramsTexts = gramsTexts - id
    }
    val setGrams: (String, String) -> Unit = { id, text ->
        gramsTexts = gramsTexts + (id to text)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 720.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SectionHeader("拍照记餐", "核对这餐实际吃过的食物与份量；云端识别结果可逐项修改份量或删除")
            }
            item {
                PhotoPreview(photoUri)
            }
            item {
                CloudRecognitionCard(
                    settings = cloudSettings,
                    state = cloudRecognition,
                    onRecognize = onRecognize,
                    onOpenSettings = onOpenCloudSettings,
                )
            }
            item {
                Text("这是哪一餐", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                ChoiceChips(
                    options = MealType.entries.map { it to it.shortLabel },
                    selected = mealType,
                    onSelect = { mealType = it },
                )
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("记作已吃", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (consumed) "保存后计入今日已摄入热量与营养" else "保存为计划，勾选后才计入已摄入",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = consumed, onCheckedChange = { consumed = it })
                    }
                }
            }
            item {
                Text("这餐吃了什么", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(30) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("搜索食物或分类，如米饭、鸡胸、蛋白") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                if (candidates.isEmpty()) {
                    Text(
                        "没有找到匹配的食物，可返回饮食页用「自定义」创建后再来添加。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        candidates.forEach { food ->
                            val selected = food.id in selectedIds
                            Surface(
                                onClick = { addFood(food) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(food.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${food.caloriesPer100g.roundToInt()} kcal/100g · 蛋白 ${formatMass(food.proteinPer100g)}g · 碳水 ${formatMass(food.carbsPer100g)}g · 脂肪 ${formatMass(food.fatPer100g)}g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        if (selected) "再加一份" else "添加",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("已选食物与份量", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${drafts.size} 项", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                if (drafts.isEmpty()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Text(
                            "还没有添加食物。点击上方食物即可加入，默认按常用份量填写，可随时修改克数。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        drafts.forEach { draft ->
                            DraftFoodCard(
                                draft = draft,
                                note = cloudNotes[draft.food.id].orEmpty(),
                                isAiEstimate = draft.food.id.startsWith(CLOUD_FOOD_ID_PREFIX),
                                onGramsChange = { setGrams(draft.food.id, it) },
                                onRemove = { removeFood(draft.food.id) },
                            )
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("本餐估算合计", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                if (allValid) totalCalories.toString() else "—",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroTile("蛋白质", totalProtein, proteinPercent, ProteinColor, if (allValid) "g" else "", Modifier.weight(1f))
                            MacroTile("碳水", totalCarbs, carbsPercent, CarbsColor, if (allValid) "g" else "", Modifier.weight(1f))
                            MacroTile("脂肪", totalFat, fatPercent, FatColor, if (allValid) "g" else "", Modifier.weight(1f))
                        }
                        if (allValid && macroEnergy > 0.0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "供能占比：蛋白质 $proteinPercent% · 碳水 $carbsPercent% · 脂肪 $fatPercent%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        analysisLines.forEach { line ->
                            Spacer(Modifier.height(6.dp))
                            Text("· $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp)) {
                        Text("估算说明（重要）", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "热量与三大营养素按所选食物的每 100g 数值和份量折算；云端识别结果由你配置的第三方多模态接口生成，会换算为每 100g 数值后再按份量计算。供能占比按蛋白/碳水 4 kcal/g、脂肪 9 kcal/g 折算。份量、烹调油、酱料、勾芡和烹饪方式都会影响准确率，建议把油和酱料单独记录。结果仅供参考，不替代专业营养建议。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        if (!allValid) return@Button
                        val portions = drafts.mapNotNull { draft ->
                            val grams = draft.grams ?: return@mapNotNull null
                            MealPortion(draft.food, grams)
                        }
                        onConfirm(mealType, portions, consumed)
                    },
                    enabled = allValid,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(
                        when {
                            drafts.isEmpty() -> "请先添加这餐的食物"
                            !allValid -> "请修正份量（0.1–10000g）"
                            consumed -> "保存照片并记录到${mealType.shortLabel}（已吃）"
                            else -> "保存照片并加入${mealType.shortLabel}计划"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoPreview(photoUri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(photoUri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photoUri) {
        bitmap = MealPhotoStore.loadPreviewBitmap(context.applicationContext, photoUri, 720)
    }
    Surface(
        modifier = modifier.fillMaxWidth().height(190.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        val current = bitmap
        if (current == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
        } else {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = "待记录的餐食照片",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun DraftFoodCard(
    draft: PhotoMealDraft,
    note: String,
    isAiEstimate: Boolean,
    onGramsChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            draft.food.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isAiEstimate) {
                            Spacer(Modifier.width(6.dp))
                            Tag(text = "AI 估算", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(
                        "每100g：${draft.food.caloriesPer100g.roundToInt()} kcal · 蛋白 ${formatMass(draft.food.proteinPer100g)}g · 碳水 ${formatMass(draft.food.carbsPer100g)}g · 脂肪 ${formatMass(draft.food.fatPer100g)}g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "移除${draft.food.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.gramsText,
                    onValueChange = { onGramsChange(photoDecimalInput(it)) },
                    modifier = Modifier.weight(1f),
                    label = { Text("份量") },
                    suffix = { Text("g") },
                    singleLine = true,
                    isError = draft.gramsText.isNotBlank() && !draft.valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(13.dp),
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (draft.valid) "${draft.calories.roundToInt()} kcal" else "— kcal",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (draft.valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        if (draft.valid) "蛋白 ${formatMass(draft.protein)}g" else "份量无效",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        if (draft.valid) "碳水 ${formatMass(draft.carbs)}g · 脂 ${formatMass(draft.fat)}g" else "0.1–10000g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (!draft.valid && draft.gramsText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("请输入 0.1–10000g 之间的有效份量", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            if (note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "识别依据：$note",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = {
                        val current = draft.grams ?: draft.food.defaultServingG
                        onGramsChange(formatMass((current - 25.0).coerceAtLeast(0.1)))
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) { Text("−25g") }
                TextButton(
                    onClick = {
                        val current = draft.grams ?: draft.food.defaultServingG
                        onGramsChange(formatMass((current + 25.0).coerceAtMost(10000.0)))
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) { Text("+25g") }
                Spacer(Modifier.weight(1f))
                val servingOptions = draft.food.servingOptions
                if (servingOptions.isNotEmpty()) {
                    Text(
                        "常用份量：${servingOptions.joinToString(" / ") { "${it.label} ${formatMass(it.grams)}g" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (draft.food.servingOptions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    draft.food.servingOptions.forEach { option ->
                        Surface(
                            onClick = { onGramsChange(formatMass(option.grams)) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (draft.grams == option.grams) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        ) {
                            Text(
                                "${option.label} · ${formatMass(option.grams)}g",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (draft.grams == option.grams) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudRecognitionCard(
    settings: CloudFoodSettings,
    state: CloudRecognitionState,
    onRecognize: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val statusText = when {
        !settings.isReady -> "未启用"
        state is CloudRecognitionState.Loading -> "识别中"
        state is CloudRecognitionState.Success -> "已识别"
        state is CloudRecognitionState.Error -> "识别失败"
        else -> "已启用"
    }
    val statusColor = when {
        !settings.isReady -> MaterialTheme.colorScheme.onSurfaceVariant
        state is CloudRecognitionState.Error -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("云端多模态识别", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Tag(text = statusText, color = statusColor)
            }
            Spacer(Modifier.height(8.dp))
            when {
                !settings.isReady -> {
                    Text(
                        "配置一个支持图片输入的 OpenAI 兼容接口并授权后，上传照片即可自动识别食物种类并估算整份热量、蛋白质、碳水与脂肪；未配置时仍可手动选择食物。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("去“我的 → 云端识别”配置")
                    }
                }
                state is CloudRecognitionState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("正在上传照片并识别食物，通常需要数秒…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                state is CloudRecognitionState.Success -> {
                    val count = state.result.estimates.size
                    Text(
                        "已识别 $count 项食物并自动加入下方清单，请核对名称与份量，可修改或删除。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (state.result.assumptions.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "估算假设：${state.result.assumptions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onRecognize) { Text("重新识别") }
                        TextButton(onClick = onOpenSettings) { Text("识别设置") }
                    }
                }
                state is CloudRecognitionState.Error -> {
                    Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onRecognize) { Text("重试") }
                        TextButton(onClick = onOpenSettings) { Text("检查配置") }
                    }
                }
                else -> {
                    Text(
                        "已启用云端识别。识别时会把这张照片上传到你在“我的 → 云端识别”中填写的服务。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = onRecognize, modifier = Modifier.fillMaxWidth()) { Text("识别这张照片") }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "识别结果由第三方多模态模型生成，调用可能产生费用；份量与烹调方式会影响准确率。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
@Composable
private fun MacroTile(label: String, grams: Double, percent: Int, color: androidx.compose.ui.graphics.Color, unit: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.13f), border = BorderStroke(1.dp, color.copy(alpha = 0.25f))) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                if (unit.isEmpty()) "—" else "${formatMass(grams)}g",
                style = MaterialTheme.typography.titleSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                if (unit.isEmpty()) "待填写份量" else "$percent% 供能",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** 饮食卡片内的餐次照片缩略图，同一餐的多条食物共用一张照片。 */
@Composable
fun MealPhotoStrip(
    photoFiles: List<String>,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (photoFiles.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        photoFiles.forEach { fileName ->
            val context = LocalContext.current
            var bitmap by remember(fileName) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(fileName) {
                bitmap = MealPhotoStore.loadBitmap(context.applicationContext, fileName, 320)
            }
            Surface(
                onClick = { onClick(fileName) },
                modifier = Modifier.size(66.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                val current = bitmap
                if (current != null) {
                    Image(
                        bitmap = current.asImageBitmap(),
                        contentDescription = "查看餐食照片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.BrokenImage, contentDescription = "正在加载或照片不可用", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

/** 大图预览；若备份来自其他设备而当前没有图片文件，给出明确说明而不是崩溃。 */
@Composable
fun MealPhotoPreviewDialog(
    fileName: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(fileName) {
        bitmap = MealPhotoStore.loadBitmap(context.applicationContext, fileName, 1200)
    }
    val fileExists = remember(fileName) { MealPhotoStore.photoFile(context.applicationContext, fileName) != null }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    val current = bitmap
                    when {
                        current != null -> Image(
                            bitmap = current.asImageBitmap(),
                            contentDescription = "餐食照片大图",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
                        )
                        fileExists -> Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 2.5.dp)
                        }
                        else -> Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("照片可能来自其他设备备份，当前设备未找到文件", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            Text("餐食名称与营养记录仍会保留，可手动修改份量。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text("关闭") }
                    }
                }
            }
        }
    }
}
