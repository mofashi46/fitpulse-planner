package com.fitpulse.planner.data

import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.BackupEnvelope
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.TemplateExercise
import com.fitpulse.planner.model.TemplateSet
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WorkoutSet
import com.fitpulse.planner.model.WorkoutTemplate
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

data class BackupPreview(
    val exportedAt: String,
    val profileName: String,
    val recordedDays: Int,
    val firstDate: String?,
    val lastDate: String?,
    val customExerciseCount: Int,
    val customFoodCount: Int,
    val isDemoData: Boolean,
)

object BackupCodec {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encode(state: AppState, exportedAt: String = Instant.now().toString()): String =
        json.encodeToString(BackupEnvelope(exportedAt = exportedAt, data = state))

    fun decode(raw: String): AppState = parseEnvelope(raw).data

    private fun parseEnvelope(raw: String): BackupEnvelope {
        require(raw.length <= 5_000_000) { "备份文件过大" }
        val envelope = json.decodeFromString<BackupEnvelope>(raw)
        require(envelope.format == BackupEnvelope.BACKUP_FORMAT) { "不是 FitPulse 备份文件" }
        require(envelope.version in 1..1) { "暂不支持此备份版本" }
        return envelope.copy(data = sanitize(envelope.data))
    }

    fun preview(raw: String): BackupPreview {
        val envelope = parseEnvelope(raw)
        val dates = envelope.data.days.keys.sorted()
        return BackupPreview(
            exportedAt = envelope.exportedAt,
            profileName = envelope.data.profile.name,
            recordedDays = envelope.data.days.count { (_, day) ->
                day.exercises.any { it.sets.any { set -> set.completed } } ||
                    day.meals.any { it.consumed } || day.waterMl > 0 || day.bodyWeightKg != null ||
                    day.waistCm != null || day.hipCm != null || day.chestCm != null || day.bodyFatPercent != null
            },
            firstDate = dates.firstOrNull(),
            lastDate = dates.lastOrNull(),
            customExerciseCount = envelope.data.customExercises.size,
            customFoodCount = envelope.data.customFoods.size,
            isDemoData = envelope.data.isDemoData,
        )
    }

    fun mergeStates(current: AppState, imported: AppState): AppState {
        val exerciseIds = current.customExercises.mapTo(mutableSetOf()) { it.id }
        val foodIds = current.customFoods.mapTo(mutableSetOf()) { it.id }
        val mergedExercises = current.customExercises + imported.customExercises.filter { exerciseIds.add(it.id) }
        val mergedFoods = current.customFoods + imported.customFoods.filter { foodIds.add(it.id) }
        val templateIds = current.customWorkoutTemplates.mapTo(mutableSetOf()) { it.id }
        val mergedTemplates = (current.customWorkoutTemplates +
            imported.customWorkoutTemplates.filter { templateIds.add(it.id) }).take(50)
        return current.copy(
            days = imported.days + current.days,
            customExercises = mergedExercises,
            customFoods = mergedFoods,
            customWorkoutTemplates = mergedTemplates,
            isOnboardingCompleted = true,
            favoriteFoodIds = (current.favoriteFoodIds + imported.favoriteFoodIds).distinct().take(200),
            recentFoodIds = (current.recentFoodIds + imported.recentFoodIds).distinct().take(12),
        )
    }

    private fun sanitize(state: AppState): AppState {
        val profile: UserProfile = state.profile.copy(
            name = state.profile.name.trim().take(30).ifBlank { "健身伙伴" },
            age = state.profile.age.coerceIn(10, 100),
            heightCm = state.profile.heightCm.finiteOr(176.0).coerceIn(100.0, 250.0),
            weightKg = state.profile.weightKg.finiteOr(73.2).coerceIn(20.0, 400.0),
            targetWeightKg = state.profile.targetWeightKg.finiteOr(70.0).coerceIn(20.0, 400.0),
            customCalories = state.profile.customCalories.coerceIn(1000, 10000),
            customProteinG = state.profile.customProteinG.coerceIn(30, 1000),
            customCarbsG = state.profile.customCarbsG.coerceIn(20, 1500),
            customFatG = state.profile.customFatG.coerceIn(15, 500),
            waterGoalMl = state.profile.waterGoalMl.coerceIn(500, 10000),
        )
        val days = state.days.mapNotNull { (key, day) ->
            if (runCatching { LocalDate.parse(key) }.isFailure || key != day.date) return@mapNotNull null
            key to day.copy(
                workoutTitle = day.workoutTitle.take(80),
                waterMl = day.waterMl.coerceIn(0, 20000),
                bodyWeightKg = day.bodyWeightKg?.takeIf { it.isFinite() }?.coerceIn(20.0, 400.0),
                waistCm = day.waistCm?.takeIf { it.isFinite() }?.coerceIn(20.0, 300.0),
                hipCm = day.hipCm?.takeIf { it.isFinite() }?.coerceIn(20.0, 300.0),
                chestCm = day.chestCm?.takeIf { it.isFinite() }?.coerceIn(20.0, 300.0),
                bodyFatPercent = day.bodyFatPercent?.takeIf { it.isFinite() }?.coerceIn(1.0, 75.0),
                workoutStartedAt = day.workoutStartedAt?.takeIf { it > 0L },
                workoutFinishedAt = day.workoutFinishedAt?.takeIf { it > 0L },
                dailyNote = day.dailyNote.take(2000),
                exercises = day.exercises.map { it.sanitize() },
                meals = day.meals.map { meal ->
                    val photo = MealPhotoStore.sanitizeFileName(meal.photoFile)
                    meal.copy(
                        name = meal.name.trim().take(60).ifBlank { "未命名食物" },
                        grams = meal.grams.finiteOr(0.0).coerceIn(0.0, 10000.0),
                        caloriesPer100g = meal.caloriesPer100g.finiteOr(0.0).coerceIn(0.0, 10000.0),
                        proteinPer100g = meal.proteinPer100g.finiteOr(0.0).coerceIn(0.0, 1000.0),
                        carbsPer100g = meal.carbsPer100g.finiteOr(0.0).coerceIn(0.0, 1000.0),
                        fatPer100g = meal.fatPer100g.finiteOr(0.0).coerceIn(0.0, 1000.0),
                        photoFile = photo,
                        photoEstimated = photo != null && meal.photoEstimated,
                    )
                },
            )
        }.toMap()
        return state.copy(
            schemaVersion = 1,
            profile = profile,
            days = days,
            customExercises = state.customExercises.take(500).map { item ->
                item.copy(name = item.name.trim().take(60).ifBlank { "自定义动作" }, caloriesPerSet = item.caloriesPerSet.coerceIn(1, 500))
            },
            customFoods = state.customFoods.take(500).map { item ->
                item.copy(
                    name = item.name.trim().take(60).ifBlank { "自定义食物" },
                    caloriesPer100g = item.caloriesPer100g.finiteOr(0.0).coerceIn(0.0, 10000.0),
                    proteinPer100g = item.proteinPer100g.finiteOr(0.0).coerceIn(0.0, 1000.0),
                    carbsPer100g = item.carbsPer100g.finiteOr(0.0).coerceIn(0.0, 1000.0),
                    fatPer100g = item.fatPer100g.finiteOr(0.0).coerceIn(0.0, 1000.0),
                    defaultServingG = item.defaultServingG.finiteOr(100.0).coerceIn(1.0, 5000.0),
                    servingOptions = item.servingOptions.take(8).map { option ->
                        option.copy(label = option.label.trim().take(20), grams = option.grams.finiteOr(100.0).coerceIn(0.1, 5000.0))
                    },
                )
            },
            favoriteFoodIds = state.favoriteFoodIds.map { it.take(80) }.distinct().take(200),
            recentFoodIds = state.recentFoodIds.map { it.take(80) }.distinct().take(12),
            customWorkoutTemplates = sanitizeTemplates(state.customWorkoutTemplates),
        )
    }

    private fun sanitizeTemplates(templates: List<WorkoutTemplate>): List<WorkoutTemplate> =
        templates.take(50).mapIndexedNotNull { index, template ->
            val exercises = template.exercises.take(20).map { exercise ->
                TemplateExercise(
                    exerciseId = exercise.exerciseId.trim().take(80),
                    restSeconds = exercise.restSeconds.coerceIn(10, 600),
                    sets = exercise.sets.take(12).map { set ->
                        TemplateSet(
                            weightKg = set.weightKg.finiteOr(0.0).coerceIn(0.0, 2000.0),
                            reps = set.reps.coerceIn(0, 10000),
                        )
                    },
                    restEnabled = exercise.restEnabled,
                )
            }.filter { it.exerciseId.isNotBlank() && it.sets.isNotEmpty() }
            if (exercises.isEmpty()) return@mapIndexedNotNull null
            template.copy(
                id = template.id.trim().take(80).ifBlank { "tpl-custom-imported-$index" },
                title = template.title.trim().take(60).ifBlank { "自定义模板" },
                subtitle = template.subtitle.trim().take(120).ifBlank { "由当前训练保存 · ${exercises.size} 个动作" },
                tags = template.tags.distinct().take(7),
                exercises = exercises,
            )
        }.distinctBy { it.id }

    private fun PlannedExercise.sanitize(): PlannedExercise = copy(
        name = name.trim().take(60).ifBlank { "未命名动作" },
        caloriesPerSet = caloriesPerSet.coerceIn(1, 500),
        restSeconds = restSeconds.coerceIn(10, 600),
        notes = notes?.take(500),
        sets = sets.map { set: WorkoutSet ->
            set.copy(weightKg = set.weightKg.finiteOr(0.0).coerceIn(0.0, 2000.0), reps = set.reps.coerceIn(0, 10000))
        },
    )

    private fun Double.finiteOr(fallback: Double): Double = if (isFinite()) this else fallback
}
