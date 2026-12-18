package com.fitpulse.planner.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitpulse.planner.domain.calculateMacroTargets
import com.fitpulse.planner.domain.formatMass
import com.fitpulse.planner.domain.weightFromKg
import com.fitpulse.planner.domain.weightToKg
import com.fitpulse.planner.model.ActivityLevel
import com.fitpulse.planner.model.FitnessGoal
import com.fitpulse.planner.model.Sex
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.detailLabel
import com.fitpulse.planner.model.label
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.components.AppCard
import com.fitpulse.planner.ui.components.BrandIcon
import com.fitpulse.planner.ui.components.ChoiceChips
import com.fitpulse.planner.ui.components.LabeledField
import com.fitpulse.planner.ui.components.StatTile
import com.fitpulse.planner.ui.components.ThinProgress

private fun onboardingInt(input: String): String = input.filter { it.isDigit() }.take(5)
private fun onboardingDecimal(input: String): String = input.filter { it.isDigit() || it == '.' }.take(7)

@Composable
fun OnboardingScreen(viewModel: FitPulseViewModel) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var sex by rememberSaveable { mutableStateOf(Sex.MALE) }
    var ageText by rememberSaveable { mutableStateOf("27") }
    var heightText by rememberSaveable { mutableStateOf("170") }
    var unit by rememberSaveable { mutableStateOf(WeightUnit.KG) }
    var weightText by rememberSaveable { mutableStateOf("70") }
    var targetText by rememberSaveable { mutableStateOf("65") }
    var activity by rememberSaveable { mutableStateOf(ActivityLevel.MODERATE) }
    var goal by rememberSaveable { mutableStateOf(FitnessGoal.CUT) }
    var waterGoal by rememberSaveable { mutableIntStateOf(2000) }
    var loadDemo by rememberSaveable { mutableStateOf(false) }

    val age = ageText.toIntOrNull()
    val height = heightText.toDoubleOrNull()
    val weightInput = weightText.toDoubleOrNull()
    val targetInput = targetText.toDoubleOrNull()
    val weightKg = weightInput?.let { weightToKg(it, unit) }
    val targetKg = targetInput?.let { weightToKg(it, unit) }
    val basicValid = age != null && age in 10..100 &&
        height != null && height in 100.0..250.0 &&
        weightKg != null && weightKg in 30.0..300.0 &&
        targetKg != null && targetKg in 30.0..300.0
    val baseProfile = UserProfile(
        name = name.trim().ifBlank { "健身伙伴" },
        sex = sex,
        age = age ?: 27,
        heightCm = height ?: 170.0,
        weightKg = weightKg ?: 70.0,
        targetWeightKg = targetKg ?: 65.0,
        activityLevel = activity,
        goal = goal,
        waterGoalMl = waterGoal,
        weightUnit = unit,
    )
    val targets = remember(baseProfile) { calculateMacroTargets(baseProfile) }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandIcon(size = 42.dp)
                    Column(Modifier.padding(start = 11.dp).weight(1f)) {
                        Text("欢迎使用 FitPulse", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                        Text("花一分钟建立属于你的身材管理目标", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${step + 1}/3", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(14.dp))
                ThinProgress((step + 1) / 3f)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (step == 0) {
                    item {
                        AppCard {
                            Text("先认识一下你", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(5.dp))
                            Text("这些数据只保存在本机，用于计算每日热量与训练后的恢复建议。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(14.dp))
                            LabeledField("昵称（选填）", name, { name = it.take(20) }, placeholder = "例如：小叶")
                            Spacer(Modifier.height(10.dp))
                            Text("生理性别", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(5.dp))
                            ChoiceChips(listOf(Sex.MALE to "男", Sex.FEMALE to "女"), sex, { sex = it })
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LabeledField("年龄", ageText, { ageText = onboardingInt(it) }, Modifier.weight(1f), KeyboardType.Number, suffix = "岁")
                                LabeledField("身高", heightText, { heightText = onboardingDecimal(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = "cm")
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("体重单位", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(5.dp))
                            ChoiceChips(listOf(WeightUnit.KG to "公斤 kg", WeightUnit.JIN to "斤"), unit, { next ->
                                if (next != unit) {
                                    weightText = weightInput?.let { formatMass(weightFromKg(weightToKg(it, unit), next)) } ?: weightText
                                    targetText = targetInput?.let { formatMass(weightFromKg(weightToKg(it, unit), next)) } ?: targetText
                                    unit = next
                                }
                            })
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LabeledField("当前体重", weightText, { weightText = onboardingDecimal(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = unit.shortLabel)
                                LabeledField("目标体重", targetText, { targetText = onboardingDecimal(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = unit.shortLabel)
                            }
                            if (!basicValid) {
                                Spacer(Modifier.height(7.dp))
                                Text("请填写有效范围：年龄 10–100，身高 100–250 cm，体重约 30–300 kg。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (step == 1) {
                    item {
                        AppCard {
                            Text("你的日常节奏与阶段目标", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(12.dp))
                            Text("日常活动量", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(5.dp))
                            ChoiceChips(
                                ActivityLevel.entries.map { it to it.label.substringBefore("（") },
                                activity,
                                { activity = it },
                            )
                            Spacer(Modifier.height(14.dp))
                            Text("当前阶段", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(5.dp))
                            ChoiceChips(FitnessGoal.entries.map { it to it.label }, goal, { goal = it })
                            Spacer(Modifier.height(8.dp))
                            Text(goal.detailLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(14.dp))
                            Text("每日饮水目标", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(5.dp))
                            ChoiceChips(listOf(1500, 2000, 2500, 3000).map { it to "${it} ml" }, waterGoal, { waterGoal = it })
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LabeledField("目标体重", targetText, { targetText = onboardingDecimal(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = unit.shortLabel)
                                LabeledField("当前体重", weightText, { weightText = onboardingDecimal(it) }, Modifier.weight(1f), KeyboardType.Decimal, suffix = unit.shortLabel)
                            }
                            if (!basicValid) {
                                Spacer(Modifier.height(7.dp))
                                Text("体重或目标体重超出有效范围，请返回上一步检查。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (step == 2) {
                    item {
                        AppCard {
                            Text("你的每日建议目标", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(5.dp))
                            Text("根据 Mifflin–St Jeor 公式与活动量估算，可随时在“我的 > 目标”中调整。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile("基础代谢", targets.bmr.toString(), "kcal", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                                StatTile("维持消耗", targets.tdee.toString(), "kcal", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile("每日热量", targets.calories.toString(), "kcal", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                StatTile("蛋白质", targets.proteinG.toString(), "g", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("碳水 ${targets.carbsG} g · 脂肪 ${targets.fatG} g · 饮水 $waterGoal ml", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item {
                        AppCard {
                            Text("怎么开始？", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(selected = !loadDemo, onClick = { loadDemo = false }, label = { Text("从空白开始") }, modifier = Modifier.weight(1f))
                                FilterChip(selected = loadDemo, onClick = { loadDemo = true }, label = { Text("先看演示数据") }, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(7.dp))
                            Text(
                                if (loadDemo) "会载入一份标有“演示”的示例记录，帮助你了解训练、饮食和周报；之后可一键清空。"
                                else "只保存你的资料和目标，不预填任何虚构的训练或饮食记录。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item {
                        AppCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary)
                                Column(Modifier.padding(start = 10.dp)) {
                                    Text("离线与隐私", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("FitPulse 不需要账号、不会上传数据，也不请求联网权限。建议定期在“我的 > 数据与备份”导出 JSON 备份。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(100.dp)) }
            }

            Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0) {
                        OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f)) { Text("上一步") }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            if (step < 2) step++ else viewModel.completeOnboarding(baseProfile, loadDemo)
                        },
                        enabled = if (step == 2) basicValid else basicValid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (step < 2) "继续" else "进入 FitPulse")
                    }
                }
            }
        }
    }
}