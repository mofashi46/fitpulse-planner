package com.fitpulse.planner.data

import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.BackupEnvelope
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.MuscleGroup
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.TemplateExercise
import com.fitpulse.planner.model.TemplateSet
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WorkoutSet
import com.fitpulse.planner.model.WorkoutTemplate
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecV120Test {

    @Test
    fun decode_legacyBackupWithoutV120Fields_usesSafeDefaults() {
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
        val day = decoded.days.getValue("2026-11-01")
        // 旧备份未记录休息开关时默认为开启，不影响原有倒计时行为
        assertTrue(day.exercises.single().restEnabled)
        // 旧备份没有照片信息时保持为空，不误标为估算餐
        assertNull(day.meals.single().photoFile)
        assertFalse(day.meals.single().photoEstimated)
        assertTrue(decoded.customWorkoutTemplates.isEmpty())
    }

    @Test
    fun encodeDecode_roundTripsRestSwitchPhotoAndCustomTemplates() {
        val state = stateWithV120Fields()
        val raw = BackupCodec.encode(state, exportedAt = "2026-12-17T08:00:00Z")
        val decoded = BackupCodec.decode(raw)

        assertEquals(state, decoded)
        assertFalse(decoded.days.getValue("2026-12-17").exercises.single().restEnabled)
        val meal = decoded.days.getValue("2026-12-17").meals.single()
        assertEquals("meal_1700000000000_abcd1234.jpg", meal.photoFile)
        assertTrue(meal.photoEstimated)
        val template = decoded.customWorkoutTemplates.single()
        assertEquals("tpl-custom-1", template.id)
        assertFalse(template.exercises[0].restEnabled)
        assertTrue(template.exercises[1].restEnabled)
    }

    @Test
    fun decode_cleansUnsafePhotoFileNameAndClearsEstimatedFlag() {
        val state = stateWithV120Fields().let { original ->
            val day = original.days.getValue("2026-12-17")
            val meal = day.meals.single()
            original.copy(
                days = original.days + ("2026-12-17" to day.copy(
                    meals = listOf(
                        meal.copy(id = "m-traversal", photoFile = "../../evil.jpg", photoEstimated = true),
                        meal.copy(id = "m-slash", photoFile = "sub/dir.jpg", photoEstimated = true),
                        meal.copy(id = "m-hidden", photoFile = ".hidden.jpg", photoEstimated = true),
                        meal.copy(id = "m-space", photoFile = "meal 1.jpg", photoEstimated = true),
                        meal.copy(id = "m-safe", photoFile = "  meal_1700000000000_abcd1234.jpg  ", photoEstimated = true),
                        meal.copy(id = "m-null", photoFile = null, photoEstimated = true),
                    ),
                )),
            )
        }
        val raw = BackupCodec.json.encodeToString(BackupEnvelope(exportedAt = "2026-12-17T08:00:00Z", data = state))
        val decoded = BackupCodec.decode(raw).days.getValue("2026-12-17").meals.associateBy { it.id }

        listOf("m-traversal", "m-slash", "m-hidden", "m-space", "m-null").forEach { id ->
            assertNull(id, decoded.getValue(id).photoFile)
            assertFalse(id, decoded.getValue(id).photoEstimated)
        }
        assertEquals("meal_1700000000000_abcd1234.jpg", decoded.getValue("m-safe").photoFile)
        assertTrue(decoded.getValue("m-safe").photoEstimated)
    }

    @Test
    fun decode_sanitizesCustomTemplateBoundsAndKeepsRestSwitch() {
        val manyExercises = (0 until 22).map { index ->
            TemplateExercise(
                exerciseId = if (index == 18) "   " else if (index == 19) "ex-empty-sets" else "ex-$index",
                restSeconds = if (index == 0) 1 else if (index == 1) 9_999 else 90,
                sets = if (index == 19) emptyList() else (0 until 15).map { setIndex ->
                    TemplateSet(
                        weightKg = when {
                            index == 0 && setIndex == 0 -> -5.0
                            index == 0 && setIndex == 1 -> 9_999.0
                            else -> 60.0
                        },
                        reps = if (index == 0 && setIndex == 2) 99_999 else 8,
                    )
                },
                restEnabled = index != 0,
            )
        }
        val messyTemplate = WorkoutTemplate(
            id = "   ",
            title = "   ",
            subtitle = " ",
            tags = listOf(
                MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS,
                MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.CORE, MuscleGroup.CARDIO,
                MuscleGroup.CHEST, MuscleGroup.BACK,
            ),
            exercises = manyExercises,
        )
        val validTemplates = (0 until 54).map { index ->
            WorkoutTemplate(
                id = "tpl-valid-$index",
                title = "模板 $index",
                subtitle = "由当前训练保存 · 1 个动作",
                tags = listOf(MuscleGroup.CHEST),
                exercises = listOf(TemplateExercise("ex-0", 90, listOf(TemplateSet(20.0, 10)), restEnabled = true)),
            )
        }
        val state = AppState(
            customWorkoutTemplates = listOf(messyTemplate) + validTemplates,
        )
        val raw = BackupCodec.json.encodeToString(BackupEnvelope(exportedAt = "2026-12-17T08:00:00Z", data = state))
        val decoded = BackupCodec.decode(raw).customWorkoutTemplates

        assertEquals(50, decoded.size)
        val cleaned = decoded.first()
        assertEquals("tpl-custom-imported-0", cleaned.id)
        assertEquals("自定义模板", cleaned.title)
        assertTrue(cleaned.subtitle.startsWith("由当前训练保存"))
        assertEquals(7, cleaned.tags.size)
        assertEquals(cleaned.tags.distinct().size, cleaned.tags.size)
        // 先按上限取前 20 个动作，其中 1 个空 ID、1 个无组动作随后被过滤，剩余 18 个
        assertEquals(18, cleaned.exercises.size)
        assertTrue(cleaned.exercises.all { it.exerciseId.isNotBlank() && it.sets.isNotEmpty() })
        assertTrue(cleaned.exercises.all { it.sets.size <= 12 })
        assertEquals(10, cleaned.exercises[0].restSeconds)
        assertEquals(600, cleaned.exercises[1].restSeconds)
        assertEquals(90, cleaned.exercises[2].restSeconds)
        assertFalse(cleaned.exercises[0].restEnabled)
        assertTrue(cleaned.exercises[1].restEnabled)
        val firstSets = cleaned.exercises[0].sets
        assertEquals(0.0, firstSets[0].weightKg, 0.001)
        assertEquals(2_000.0, firstSets[1].weightKg, 0.001)
        assertEquals(10_000, firstSets[2].reps)
    }

    @Test
    fun decode_dropsTemplatesWithoutUsableExercises() {
        val state = AppState(
            customWorkoutTemplates = listOf(
                WorkoutTemplate(
                    id = "tpl-empty",
                    title = "空模板",
                    subtitle = "无动作",
                    tags = emptyList(),
                    exercises = listOf(TemplateExercise("  ", 90, listOf(TemplateSet(10.0, 5)))),
                ),
                WorkoutTemplate(
                    id = "tpl-no-sets",
                    title = "无组模板",
                    subtitle = "无组",
                    tags = emptyList(),
                    exercises = listOf(TemplateExercise("ex-1", 90, emptyList())),
                ),
                WorkoutTemplate(
                    id = "tpl-good",
                    title = "有效模板",
                    subtitle = "有效",
                    tags = listOf(MuscleGroup.BACK),
                    exercises = listOf(TemplateExercise("ex-1", 90, listOf(TemplateSet(10.0, 5)))),
                ),
            ),
        )
        val raw = BackupCodec.json.encodeToString(BackupEnvelope(exportedAt = "2026-12-17T08:00:00Z", data = state))
        val decoded = BackupCodec.decode(raw).customWorkoutTemplates
        assertEquals(listOf("tpl-good"), decoded.map { it.id })
    }

    @Test
    fun mergeStates_mergesCustomTemplatesById_keepingCurrentOnConflict() {
        val current = AppState(
            customWorkoutTemplates = listOf(
                template("tpl-1", "本机模板"),
                template("tpl-2", "本机模板 2"),
            ),
        )
        val imported = AppState(
            customWorkoutTemplates = listOf(
                template("tpl-1", "导入模板"),
                template("tpl-3", "导入模板 3"),
            ),
        )
        val merged = BackupCodec.mergeStates(current, imported).customWorkoutTemplates
        assertEquals(listOf("tpl-1", "tpl-2", "tpl-3"), merged.map { it.id })
        assertEquals("本机模板", merged.first { it.id == "tpl-1" }.title)
        assertNotNull(merged.firstOrNull { it.id == "tpl-3" })
    }

    private fun template(id: String, title: String) = WorkoutTemplate(
        id = id,
        title = title,
        subtitle = "由当前训练保存 · 1 个动作",
        tags = listOf(MuscleGroup.CHEST),
        exercises = listOf(TemplateExercise("ex-1", 90, listOf(TemplateSet(20.0, 10)))),
    )

    private fun stateWithV120Fields() = AppState(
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
                        sets = listOf(WorkoutSet(id = "s-1", weightKg = 60.0, reps = 8, completed = true)),
                        restEnabled = false,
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
                        photoFile = "meal_1700000000000_abcd1234.jpg",
                        photoEstimated = true,
                    ),
                ),
            ),
        ),
        customWorkoutTemplates = listOf(
            WorkoutTemplate(
                id = "tpl-custom-1",
                title = "我的上肢推",
                subtitle = "由当前训练保存 · 2 个动作",
                tags = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS),
                exercises = listOf(
                    TemplateExercise(
                        exerciseId = "ex-1",
                        restSeconds = 120,
                        sets = listOf(TemplateSet(60.0, 8), TemplateSet(62.5, 6)),
                        restEnabled = false,
                    ),
                    TemplateExercise(
                        exerciseId = "ex-2",
                        restSeconds = 75,
                        sets = listOf(TemplateSet(20.0, 12)),
                        restEnabled = true,
                    ),
                ),
            ),
        ),
    )
}