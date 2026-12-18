package com.fitpulse.planner.model

import kotlinx.serialization.Serializable

@Serializable
enum class FitnessGoal { CUT, MAINTAIN, BULK }

@Serializable
enum class Sex { MALE, FEMALE }

@Serializable
enum class ActivityLevel { SEDENTARY, LIGHT, MODERATE, ACTIVE, ATHLETE }

@Serializable
enum class MuscleGroup { CHEST, BACK, LEGS, SHOULDERS, ARMS, CORE, CARDIO }

@Serializable
enum class MealType { BREAKFAST, LUNCH, DINNER, SNACK }

@Serializable
enum class FoodCategory { PROTEIN, CARB, FAT, VEGGIE, SUPPLEMENT, SNACK, BEVERAGE }

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class ThemePalette { JADE, MINT, SKY, INDIGO, LAVENDER, SAKURA, CRIMSON, SUNSET, CHARCOAL }

@Serializable
enum class WeightUnit { KG, JIN }

@Serializable
data class ServingOption(
    val label: String,
    val grams: Double,
)

@Serializable
data class UserProfile(
    val name: String = "Alex",
    val sex: Sex = Sex.MALE,
    val age: Int = 27,
    val heightCm: Double = 176.0,
    val weightKg: Double = 73.2,
    val targetWeightKg: Double = 70.0,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val goal: FitnessGoal = FitnessGoal.CUT,
    val useCustomTargets: Boolean = false,
    val customCalories: Int = 2150,
    val customProteinG: Int = 160,
    val customCarbsG: Int = 220,
    val customFatG: Int = 65,
    val waterGoalMl: Int = 2500,
    val weightUnit: WeightUnit = WeightUnit.KG,
)

@Serializable
data class ExerciseLibraryItem(
    val id: String,
    val name: String,
    val englishName: String,
    val muscleGroup: MuscleGroup,
    val equipment: String,
    val caloriesPerSet: Int,
    val isCardio: Boolean = false,
    val isCustom: Boolean = false,
)

@Serializable
data class WorkoutSet(
    val id: String,
    val weightKg: Double,
    val reps: Int,
    val completed: Boolean = false,
    val rpe: Int? = null,
)

@Serializable
data class PlannedExercise(
    val id: String,
    val exerciseId: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: String,
    val caloriesPerSet: Int,
    val isCardio: Boolean = false,
    val restSeconds: Int = 90,
    val notes: String? = null,
    val sets: List<WorkoutSet> = emptyList(),
    val restEnabled: Boolean = true,
)

@Serializable
data class FoodLibraryItem(
    val id: String,
    val name: String,
    val category: FoodCategory,
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val defaultServingG: Double,
    val unitHint: String? = null,
    val isCustom: Boolean = false,
    val servingOptions: List<ServingOption> = emptyList(),
)

@Serializable
data class MealEntry(
    val id: String,
    val foodId: String,
    val name: String,
    val mealType: MealType,
    val grams: Double,
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val consumed: Boolean = false,
    val photoFile: String? = null,
    val photoEstimated: Boolean = false,
)

@Serializable
data class MealPortion(
    val food: FoodLibraryItem,
    val grams: Double,
)

@Serializable
data class DayPlan(
    val date: String,
    val workoutTitle: String = "",
    val exercises: List<PlannedExercise> = emptyList(),
    val meals: List<MealEntry> = emptyList(),
    val waterMl: Int = 0,
    val bodyWeightKg: Double? = null,
    val dailyNote: String = "",
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val chestCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val workoutStartedAt: Long? = null,
    val workoutFinishedAt: Long? = null,
)

@Serializable
data class TemplateExercise(
    val exerciseId: String,
    val restSeconds: Int,
    val sets: List<TemplateSet>,
    val restEnabled: Boolean = true,
)

@Serializable
data class TemplateSet(val weightKg: Double, val reps: Int)

@Serializable
data class WorkoutTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val tags: List<MuscleGroup>,
    val exercises: List<TemplateExercise>,
)

@Serializable
data class AppState(
    val schemaVersion: Int = 1,
    val profile: UserProfile = UserProfile(),
    val days: Map<String, DayPlan> = emptyMap(),
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val customFoods: List<FoodLibraryItem> = emptyList(),
    val isOnboardingCompleted: Boolean = true,
    val isDemoData: Boolean = false,
    val favoriteFoodIds: List<String> = emptyList(),
    val recentFoodIds: List<String> = emptyList(),
    val customWorkoutTemplates: List<WorkoutTemplate> = emptyList(),
)

@Serializable
data class BackupEnvelope(
    val format: String = BACKUP_FORMAT,
    val version: Int = 1,
    val exportedAt: String,
    val data: AppState,
) {
    companion object { const val BACKUP_FORMAT = "fitpulse-android-backup" }
}

val FitnessGoal.label: String
    get() = when (this) {
        FitnessGoal.CUT -> "减脂塑形"
        FitnessGoal.MAINTAIN -> "维持体脂"
        FitnessGoal.BULK -> "干净增肌"
    }

val FitnessGoal.detailLabel: String
    get() = when (this) {
        FitnessGoal.CUT -> "减脂塑形（约 -400 kcal）"
        FitnessGoal.MAINTAIN -> "维持体脂（TDEE 平衡）"
        FitnessGoal.BULK -> "干净增肌（约 +300 kcal）"
    }

val Sex.label: String get() = if (this == Sex.MALE) "男" else "女"

val ActivityLevel.label: String
    get() = when (this) {
        ActivityLevel.SEDENTARY -> "久坐办公（几乎不运动）"
        ActivityLevel.LIGHT -> "轻度活动（每周 1–3 次）"
        ActivityLevel.MODERATE -> "中度活跃（每周 3–5 次）"
        ActivityLevel.ACTIVE -> "高强度训练（每周 6–7 次）"
        ActivityLevel.ATHLETE -> "专业 / 双练级运动量"
    }

val MuscleGroup.label: String
    get() = when (this) {
        MuscleGroup.CHEST -> "胸部"
        MuscleGroup.BACK -> "背部"
        MuscleGroup.LEGS -> "腿部"
        MuscleGroup.SHOULDERS -> "肩部"
        MuscleGroup.ARMS -> "手臂"
        MuscleGroup.CORE -> "核心"
        MuscleGroup.CARDIO -> "有氧"
    }

val MealType.label: String
    get() = when (this) {
        MealType.BREAKFAST -> "早餐"
        MealType.LUNCH -> "午餐"
        MealType.DINNER -> "晚餐"
        MealType.SNACK -> "加餐 / 练前练后"
    }

val MealType.shortLabel: String
    get() = when (this) {
        MealType.BREAKFAST -> "早餐"
        MealType.LUNCH -> "午餐"
        MealType.DINNER -> "晚餐"
        MealType.SNACK -> "加餐"
    }

val FoodCategory.label: String
    get() = when (this) {
        FoodCategory.PROTEIN -> "优质蛋白"
        FoodCategory.CARB -> "复合碳水"
        FoodCategory.FAT -> "健康脂肪"
        FoodCategory.VEGGIE -> "蔬果膳食"
        FoodCategory.SUPPLEMENT -> "运动补剂"
        FoodCategory.SNACK -> "零食点心"
        FoodCategory.BEVERAGE -> "饮品"
    }

val WeightUnit.label: String
    get() = if (this == WeightUnit.KG) "公斤 kg" else "斤"

val WeightUnit.shortLabel: String
    get() = if (this == WeightUnit.KG) "kg" else "斤"

