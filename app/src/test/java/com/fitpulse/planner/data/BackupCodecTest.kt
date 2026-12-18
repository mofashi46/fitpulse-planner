package com.fitpulse.planner.data

import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.BackupEnvelope
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.ExerciseLibraryItem
import com.fitpulse.planner.model.FoodCategory
import com.fitpulse.planner.model.FoodLibraryItem
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.MuscleGroup
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.ServingOption
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.WorkoutSet
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    @Test
    fun encodeDecode_roundTripsValidState() {
        val state = validState()
        val raw = BackupCodec.encode(state, exportedAt = "2026-12-17T08:00:00Z")
        assertTrue(raw.contains(BackupEnvelope.BACKUP_FORMAT))

        val decoded = BackupCodec.decode(raw)
        assertEquals(state, decoded)
    }

    @Test
    fun decode_rejectsWrongFormat() {
        val raw = BackupCodec.json.encodeToString(
            BackupEnvelope(format = "other-backup", exportedAt = "2026-12-17T08:00:00Z", data = validState()),
        )
        val error = assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(raw) }
        assertTrue(error.message.orEmpty().contains("不是 FitPulse 备份文件"))
    }

    @Test
    fun decode_rejectsUnsupportedVersion() {
        val raw = BackupCodec.json.encodeToString(
            BackupEnvelope(version = 2, exportedAt = "2026-12-17T08:00:00Z", data = validState()),
        )
        val error = assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(raw) }
        assertTrue(error.message.orEmpty().contains("版本"))
    }

    @Test
    fun decode_rejectsEmptyAndMalformedJson() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("") }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{not-json") }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode("{}") }
    }

    @Test
    fun decode_rejectsOversizedBackup() {
        val raw = "x".repeat(5_000_001)
        val error = assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(raw) }
        assertTrue(error.message.orEmpty().contains("过大"))
    }

    @Test
    fun decode_sanitizesOutOfRangeProfileAndDayValues() {
        val state = AppState(
            profile = UserProfile(
                name = "   ",
                age = 3,
                heightCm = 999.0,
                weightKg = 5.0,
                targetWeightKg = 999.0,
                customCalories = 10,
                customProteinG = 1,
                customCarbsG = 1,
                customFatG = 1,
                waterGoalMl = 100,
            ),
            days = mapOf(
                "2026-12-17" to DayPlan(
                    date = "2026-12-17",
                    workoutTitle = "t".repeat(200),
                    waterMl = 999_999,
                    bodyWeightKg = 999.0,
                    dailyNote = "n".repeat(5_000),
                    exercises = listOf(
                        PlannedExercise(
                            id = "pe-1",
                            exerciseId = "ex-1",
                            name = " ",
                            muscleGroup = MuscleGroup.CHEST,
                            equipment = "杠铃",
                            caloriesPerSet = 9_999,
                            restSeconds = 1,
                            notes = "x".repeat(1_000),
                            sets = listOf(WorkoutSet(id = "s-1", weightKg = -5.0, reps = 99_999, completed = true)),
                        ),
                    ),
                    meals = listOf(
                        MealEntry(
                            id = "m-1",
                            foodId = "f-1",
                            name = " ",
                            mealType = MealType.LUNCH,
                            grams = -10.0,
                            caloriesPer100g = 99_999.0,
                            proteinPer100g = 99_999.0,
                            carbsPer100g = 99_999.0,
                            fatPer100g = 99_999.0,
                        ),
                    ),
                ),
            ),
            customExercises = listOf(
                ExerciseLibraryItem(
                    id = "ce-1",
                    name = " ",
                    englishName = "Custom",
                    muscleGroup = MuscleGroup.BACK,
                    equipment = "自重",
                    caloriesPerSet = 5_000,
                    isCustom = true,
                ),
            ),
            customFoods = listOf(
                FoodLibraryItem(
                    id = "cf-1",
                    name = " ",
                    category = FoodCategory.PROTEIN,
                    caloriesPer100g = 99_999.0,
                    proteinPer100g = 99_999.0,
                    carbsPer100g = -1.0,
                    fatPer100g = -1.0,
                    defaultServingG = 0.0,
                    isCustom = true,
                ),
            ),
        )

        val raw = BackupCodec.json.encodeToString(BackupEnvelope(exportedAt = "2026-12-17T08:00:00Z", data = state))
        val decoded = BackupCodec.decode(raw)

        with(decoded.profile) {
            assertEquals("健身伙伴", name)
            assertEquals(10, age)
            assertEquals(250.0, heightCm, 0.0)
            assertEquals(20.0, weightKg, 0.0)
            assertEquals(400.0, targetWeightKg, 0.0)
            assertEquals(1000, customCalories)
            assertEquals(30, customProteinG)
            assertEquals(20, customCarbsG)
            assertEquals(15, customFatG)
            assertEquals(500, waterGoalMl)
        }

        val day = decoded.days.getValue("2026-12-17")
        assertEquals(80, day.workoutTitle.length)
        assertEquals(20_000, day.waterMl)
        assertEquals(400.0, day.bodyWeightKg ?: 0.0, 0.0)
        assertEquals(2_000, day.dailyNote.length)

        val exercise = day.exercises.single()
        assertEquals("未命名动作", exercise.name)
        assertEquals(500, exercise.caloriesPerSet)
        assertEquals(10, exercise.restSeconds)
        assertEquals(500, exercise.notes?.length)
        val set = exercise.sets.single()
        assertEquals(0.0, set.weightKg, 0.0)
        assertEquals(10_000, set.reps)

        val meal = day.meals.single()
        assertEquals("未命名食物", meal.name)
        assertEquals(0.0, meal.grams, 0.0)
        assertEquals(10_000.0, meal.caloriesPer100g, 0.0)
        assertEquals(1_000.0, meal.proteinPer100g, 0.0)
        assertEquals(1_000.0, meal.carbsPer100g, 0.0)
        assertEquals(1_000.0, meal.fatPer100g, 0.0)

        val customExercise = decoded.customExercises.single()
        assertEquals("自定义动作", customExercise.name)
        assertEquals(500, customExercise.caloriesPerSet)

        val customFood = decoded.customFoods.single()
        assertEquals("自定义食物", customFood.name)
        assertEquals(10_000.0, customFood.caloriesPer100g, 0.0)
        assertEquals(1_000.0, customFood.proteinPer100g, 0.0)
        assertEquals(0.0, customFood.carbsPer100g, 0.0)
        assertEquals(0.0, customFood.fatPer100g, 0.0)
        assertEquals(1.0, customFood.defaultServingG, 0.0)
    }

    @Test
    fun decode_dropsEntriesWithInvalidOrMismatchedDateKeys() {
        val state = AppState(
            days = mapOf(
                "2026-12-17" to DayPlan(date = "2026-12-17"),
                "not-a-date" to DayPlan(date = "not-a-date"),
                "2026-12-16" to DayPlan(date = "2026-01-01"),
            ),
        )
        val raw = BackupCodec.json.encodeToString(BackupEnvelope(exportedAt = "2026-12-17T08:00:00Z", data = state))
        val decoded = BackupCodec.decode(raw)
        assertEquals(setOf("2026-12-17"), decoded.days.keys)
    }

    @Test
    fun decode_trimsNamesAndPreservesNullBodyWeight() {
        val state = AppState(
            profile = UserProfile(name = "  小明  "),
            days = mapOf(
                "2026-12-17" to DayPlan(
                    date = "2026-12-17",
                    bodyWeightKg = null,
                    meals = listOf(
                        MealEntry(
                            id = "m-1",
                            foodId = "f-1",
                            name = "  米饭  ",
                            mealType = MealType.DINNER,
                            grams = 200.0,
                            caloriesPer100g = 116.0,
                            proteinPer100g = 2.6,
                            carbsPer100g = 25.9,
                            fatPer100g = 0.3,
                        ),
                    ),
                ),
            ),
        )
        val raw = BackupCodec.json.encodeToString(BackupEnvelope(exportedAt = "2026-12-17T08:00:00Z", data = state))
        val decoded = BackupCodec.decode(raw)
        assertEquals("小明", decoded.profile.name)
        val day = decoded.days.getValue("2026-12-17")
        assertNull(day.bodyWeightKg)
        assertEquals("米饭", day.meals.single().name)
        assertFalse(day.meals.single().consumed)
    }

    @Test
    fun preview_summarizesRecordedDaysRangeAndCustomItems() {
        val state = AppState(
            profile = UserProfile(name = "小明"),
            days = mapOf(
                "2026-12-16" to DayPlan(date = "2026-12-16", waterMl = 500),
                "2026-12-17" to DayPlan(
                    date = "2026-12-17",
                    meals = listOf(
                        MealEntry("m-1", "f-1", "米饭", MealType.LUNCH, 150.0, 116.0, 2.6, 25.9, 0.3, consumed = true),
                    ),
                ),
                "2026-12-18" to DayPlan(date = "2026-12-18"),
            ),
            customExercises = listOf(
                ExerciseLibraryItem("ce-1", "绳索夹胸", "Cable Fly", MuscleGroup.CHEST, "绳索", 20, isCustom = true),
            ),
            customFoods = listOf(
                FoodLibraryItem("cf-1", "自制奶昔", FoodCategory.SUPPLEMENT, 80.0, 12.0, 5.0, 1.5, 300.0, isCustom = true),
            ),
            isDemoData = true,
        )
        val raw = BackupCodec.encode(state, exportedAt = "2026-12-17T08:00:00Z")
        val preview = BackupCodec.preview(raw)
        assertEquals("2026-12-17T08:00:00Z", preview.exportedAt)
        assertEquals("小明", preview.profileName)
        assertEquals(2, preview.recordedDays)
        assertEquals("2026-12-16", preview.firstDate)
        assertEquals("2026-12-18", preview.lastDate)
        assertEquals(1, preview.customExerciseCount)
        assertEquals(1, preview.customFoodCount)
        assertTrue(preview.isDemoData)
    }

    @Test
    fun mergeStates_keepsCurrentDatesAndUnionsCustomItems() {
        val current = AppState(
            days = mapOf(
                "2026-12-17" to DayPlan(date = "2026-12-17", waterMl = 1200, bodyWeightKg = 70.0),
                "2026-12-16" to DayPlan(date = "2026-12-16", waterMl = 500),
            ),
            customExercises = listOf(
                ExerciseLibraryItem("ce-1", "当前动作", "Current", MuscleGroup.BACK, "器械", 20, isCustom = true),
            ),
            customFoods = listOf(
                FoodLibraryItem("cf-1", "当前食物", FoodCategory.PROTEIN, 100.0, 10.0, 5.0, 2.0, 100.0, isCustom = true),
            ),
            favoriteFoodIds = listOf("a", "b"),
            recentFoodIds = listOf("x"),
            isOnboardingCompleted = false,
        )
        val imported = AppState(
            days = mapOf(
                "2026-12-17" to DayPlan(date = "2026-12-17", waterMl = 999),
                "2026-12-15" to DayPlan(date = "2026-12-15", waterMl = 300),
            ),
            customExercises = listOf(
                ExerciseLibraryItem("ce-1", "导入动作", "Imported", MuscleGroup.BACK, "器械", 20, isCustom = true),
                ExerciseLibraryItem("ce-2", "导入新动作", "Imported New", MuscleGroup.LEGS, "器械", 20, isCustom = true),
            ),
            customFoods = listOf(
                FoodLibraryItem("cf-1", "导入食物", FoodCategory.PROTEIN, 100.0, 10.0, 5.0, 2.0, 100.0, isCustom = true),
                FoodLibraryItem("cf-2", "导入新食物", FoodCategory.CARB, 100.0, 10.0, 5.0, 2.0, 100.0, isCustom = true),
            ),
            favoriteFoodIds = listOf("b", "c"),
            recentFoodIds = listOf("y", "x"),
        )

        val merged = BackupCodec.mergeStates(current, imported)
        assertEquals(setOf("2026-12-15", "2026-12-16", "2026-12-17"), merged.days.keys)
        assertEquals(1200, merged.days.getValue("2026-12-17").waterMl)
        assertEquals(300, merged.days.getValue("2026-12-15").waterMl)
        assertEquals(listOf("ce-1", "ce-2"), merged.customExercises.map { it.id })
        assertEquals("当前动作", merged.customExercises.first().name)
        assertEquals(listOf("cf-1", "cf-2"), merged.customFoods.map { it.id })
        assertEquals(listOf("a", "b", "c"), merged.favoriteFoodIds)
        assertEquals(listOf("x", "y"), merged.recentFoodIds)
        assertTrue(merged.isOnboardingCompleted)
    }

    @Test
    fun decode_sanitizesBodyMeasurementsTimerFieldsAndServingOptions() {
        val state = AppState(
            days = mapOf(
                "2026-12-17" to DayPlan(
                    date = "2026-12-17",
                    waistCm = 999.0,
                    hipCm = 5.0,
                    chestCm = -1.0,
                    bodyFatPercent = 200.0,
                    workoutStartedAt = -5L,
                    workoutFinishedAt = 0L,
                    exercises = listOf(
                        PlannedExercise(
                            id = "pe-1",
                            exerciseId = "ex-1",
                            name = "深蹲",
                            muscleGroup = MuscleGroup.LEGS,
                            equipment = "杠铃",
                            caloriesPerSet = 20,
                            restSeconds = 9999,
                            sets = listOf(WorkoutSet(id = "s-1", weightKg = 60.0, reps = 8)),
                        ),
                    ),
                ),
            ),
            customFoods = listOf(
                FoodLibraryItem(
                    id = "cf-1",
                    name = "测试食物",
                    category = FoodCategory.PROTEIN,
                    caloriesPer100g = 100.0,
                    proteinPer100g = 10.0,
                    carbsPer100g = 5.0,
                    fatPer100g = 2.0,
                    defaultServingG = 100.0,
                    servingOptions = listOf(
                        ServingOption("  一份超长标签".repeat(5) + "  ", 6000.0),
                        ServingOption("半份", 0.01),
                    ) + List(7) { ServingOption("份$it", 100.0) },
                    isCustom = true,
                ),
            ),
            favoriteFoodIds = listOf("a", "a", "b".repeat(100)),
            recentFoodIds = listOf("r1", "r1", "r2"),
        )
        val raw = BackupCodec.encode(state, exportedAt = "2026-12-17T08:00:00Z")
        val decoded = BackupCodec.decode(raw)
        val day = decoded.days.getValue("2026-12-17")
        assertEquals(300.0, day.waistCm!!, 0.001)
        assertEquals(20.0, day.hipCm!!, 0.001)
        assertEquals(20.0, day.chestCm!!, 0.001)
        assertEquals(75.0, day.bodyFatPercent!!, 0.001)
        assertNull(day.workoutStartedAt)
        assertNull(day.workoutFinishedAt)
        assertEquals(600, day.exercises.single().restSeconds)

        val options = decoded.customFoods.single().servingOptions
        assertEquals(8, options.size)
        assertEquals(20, options.first().label.length)
        assertEquals(5000.0, options.first().grams, 0.001)
        assertEquals(0.1, options[1].grams, 0.001)
        assertEquals(listOf("a", "b".repeat(80)), decoded.favoriteFoodIds)
        assertEquals(listOf("r1", "r2"), decoded.recentFoodIds)
    }

    @Test
    fun decode_acceptsLegacyBackupWithoutNewFields() {
        val legacy = """
            {
              "format": "fitpulse-android-backup",
              "version": 1,
              "exportedAt": "2026-11-01T08:00:00Z",
              "data": {
                "profile": { "name": "旧版本用户" },
                "days": {
                  "2026-11-01": {
                    "date": "2026-11-01",
                    "meals": [
                      { "id": "m-1", "foodId": "f-1", "name": "米饭", "mealType": "LUNCH", "grams": 150.0,
                        "caloriesPer100g": 116.0, "proteinPer100g": 2.6, "carbsPer100g": 25.9, "fatPer100g": 0.3 }
                    ],
                    "exercises": [
                      { "id": "pe-1", "exerciseId": "ex-1", "name": "深蹲", "muscleGroup": "LEGS",
                        "equipment": "杠铃", "caloriesPerSet": 30,
                        "sets": [ { "id": "s-1", "weightKg": 60.0, "reps": 8 } ] }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val decoded = BackupCodec.decode(legacy)
        assertEquals("旧版本用户", decoded.profile.name)
        assertEquals(WeightUnit.KG, decoded.profile.weightUnit)
        val day = decoded.days.getValue("2026-11-01")
        assertNull(day.waistCm)
        assertNull(day.hipCm)
        assertNull(day.bodyFatPercent)
        assertNull(day.workoutStartedAt)
        val exercise = day.exercises.single()
        assertEquals(90, exercise.restSeconds)
        assertFalse(exercise.isCardio)
        assertFalse(exercise.sets.single().completed)
        assertFalse(day.meals.single().consumed)
        assertTrue(decoded.favoriteFoodIds.isEmpty())
        assertTrue(decoded.recentFoodIds.isEmpty())
        assertTrue(decoded.isOnboardingCompleted)
    }
    private fun validState() = AppState(
        profile = UserProfile(
            name = "测试用户",
            age = 28,
            heightCm = 178.0,
            weightKg = 72.5,
            targetWeightKg = 70.0,
            waterGoalMl = 2600,
        ),
        days = mapOf(
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                workoutTitle = "上肢推",
                exercises = listOf(
                    PlannedExercise(
                        id = "pe-1",
                        exerciseId = "ex-1",
                        name = "卧推",
                        muscleGroup = MuscleGroup.CHEST,
                        equipment = "杠铃",
                        caloriesPerSet = 30,
                        restSeconds = 120,
                        notes = "注意肩胛收紧",
                        sets = listOf(WorkoutSet(id = "s-1", weightKg = 60.0, reps = 8, completed = true, rpe = 8)),
                    ),
                ),
                meals = listOf(
                    MealEntry(
                        id = "m-1",
                        foodId = "f-1",
                        name = "鸡胸肉",
                        mealType = MealType.LUNCH,
                        grams = 150.0,
                        caloriesPer100g = 133.0,
                        proteinPer100g = 24.6,
                        carbsPer100g = 0.0,
                        fatPer100g = 2.6,
                        consumed = true,
                    ),
                ),
                waterMl = 1200,
                bodyWeightKg = 72.4,
                dailyNote = "状态不错",
            ),
        ),
        customExercises = listOf(
            ExerciseLibraryItem(
                id = "ce-1",
                name = "绳索夹胸",
                englishName = "Cable Fly",
                muscleGroup = MuscleGroup.CHEST,
                equipment = "绳索",
                caloriesPerSet = 20,
                isCustom = true,
            ),
        ),
        customFoods = listOf(
            FoodLibraryItem(
                id = "cf-1",
                name = "自制蛋白奶昔",
                category = FoodCategory.SUPPLEMENT,
                caloriesPer100g = 80.0,
                proteinPer100g = 12.0,
                carbsPer100g = 5.0,
                fatPer100g = 1.5,
                defaultServingG = 300.0,
                isCustom = true,
            ),
        ),
    )
}
