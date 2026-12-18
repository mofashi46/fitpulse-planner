package com.fitpulse.planner.data

import com.fitpulse.planner.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {

    @Test
    fun exercises_hasAtLeastEightyItems() {
        assertTrue(
            "动作库应至少有 80 个动作，当前 ${Library.exercises.size}",
            Library.exercises.size >= 80,
        )
    }

    @Test
    fun exercises_idsAreUnique() {
        val duplicates = Library.exercises.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue("存在重复的动作 ID：$duplicates", duplicates.isEmpty())
    }

    @Test
    fun exercises_allTemplateReferencesExist() {
        val ids = Library.exercises.map { it.id }.toSet()
        Library.templates.forEach { template ->
            template.exercises.forEach { item ->
                assertTrue(
                    "模板 ${template.id} 引用了不存在的动作 ${item.exerciseId}",
                    item.exerciseId in ids,
                )
            }
        }
    }

    @Test
    fun exercises_keepLegacyIds() {
        val ids = Library.exercises.map { it.id }.toSet()
        val legacy = listOf(
            "ex-bench-press", "ex-incline-db-press", "ex-cable-fly", "ex-dips",
            "ex-pull-up", "ex-lat-pulldown", "ex-barbell-row", "ex-seated-row", "ex-deadlift",
            "ex-squat", "ex-rdl", "ex-leg-press", "ex-bulgarian-split", "ex-leg-curl", "ex-calf-raise",
            "ex-ohp", "ex-lateral-raise", "ex-face-pull",
            "ex-barbell-curl", "ex-tricep-pushdown",
            "ex-hanging-leg-raise", "ex-plank",
            "ex-incline-walk", "ex-hiit-bike", "ex-rowing",
        )
        legacy.forEach { id -> assertTrue("缺少既有动作 ID：$id", id in ids) }
    }

    @Test
    fun exercises_fieldsAreNotBlank() {
        Library.exercises.forEach { item ->
            assertTrue("动作 ID 不能为空", item.id.isNotBlank())
            assertTrue("${item.id} 缺少中文名", item.name.isNotBlank())
            assertTrue("${item.id} 缺少英文名", item.englishName.isNotBlank())
            assertTrue("${item.id} 缺少器械信息", item.equipment.isNotBlank())
        }
    }

    @Test
    fun exercises_caloriesAreInReasonableRange() {
        Library.exercises.forEach { item ->
            assertTrue("${item.id} 热量估算过低：${item.caloriesPerSet}", item.caloriesPerSet in 1..60)
        }
    }

    @Test
    fun exercises_coverAllMuscleGroups() {
        val covered = Library.exercises.map { it.muscleGroup }.toSet()
        assertEquals(MuscleGroup.entries.toSet(), covered)
    }

    @Test
    fun exercises_cardioGroupIsTimeBasedExceptKettlebellSwing() {
        Library.exercises
            .filter { it.muscleGroup == MuscleGroup.CARDIO && it.id != "ex-kettlebell-swing" }
            .forEach { item ->
                assertTrue("有氧分组动作应按分钟计时：${item.id}", item.isCardio)
            }
        val swing = Library.exercises.first { it.id == "ex-kettlebell-swing" }
        assertTrue("壶铃摆动按次数计，不应按分钟计时", !swing.isCardio)
    }
}