package com.fitpulse.planner.domain

import com.fitpulse.planner.model.ActivityLevel
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.FitnessGoal
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.MuscleGroup
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.Sex
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FitnessMathTest {

    @Test
    fun maleCutTargets_matchMifflinStJeor() {
        val targets = calculateMacroTargets(UserProfile())
        assertEquals(1702, targets.bmr)
        assertEquals(2638, targets.tdee)
        assertEquals(2238, targets.calories)
        assertEquals(154, targets.proteinG)
        assertEquals(266, targets.carbsG)
        assertEquals(62, targets.fatG)
    }

    @Test
    fun femaleSedentaryMaintain_hasExpectedTargets() {
        val profile = UserProfile(
            sex = Sex.FEMALE,
            age = 30,
            heightCm = 165.0,
            weightKg = 60.0,
            activityLevel = ActivityLevel.SEDENTARY,
            goal = FitnessGoal.MAINTAIN,
        )
        val targets = calculateMacroTargets(profile)
        assertEquals(1320, targets.bmr)
        assertEquals(1584, targets.tdee)
        assertEquals(1584, targets.calories)
        assertEquals(108, targets.proteinG)
        assertEquals(173, targets.carbsG)
        assertEquals(51, targets.fatG)
    }

    @Test
    fun bulkGoal_addsThreeHundredToTdee() {
        val profile = UserProfile(
            sex = Sex.MALE,
            age = 30,
            heightCm = 180.0,
            weightKg = 80.0,
            activityLevel = ActivityLevel.ACTIVE,
        )
        val maintain = calculateMacroTargets(profile.copy(goal = FitnessGoal.MAINTAIN))
        val bulk = calculateMacroTargets(profile.copy(goal = FitnessGoal.BULK))
        assertEquals(maintain.tdee + 300, bulk.calories)
        assertEquals(152, bulk.proteinG)
    }

    @Test
    fun cutGoal_subtractsFourHundredFromTdeeWithFloor() {
        val profile = UserProfile(weightKg = 45.0, heightCm = 155.0, age = 40, activityLevel = ActivityLevel.SEDENTARY)
        val targets = calculateMacroTargets(profile.copy(goal = FitnessGoal.CUT))
        assertEquals(1200, targets.calories)
        assertTrue(targets.calories <= targets.tdee)
    }

    @Test
    fun customTargets_overrideRecommendedValues() {
        val profile = UserProfile(
            useCustomTargets = true,
            customCalories = 2000,
            customProteinG = 150,
            customCarbsG = 200,
            customFatG = 60,
        )
        val targets = calculateMacroTargets(profile)
        assertEquals(2000, targets.calories)
        assertEquals(150, targets.proteinG)
        assertEquals(200, targets.carbsG)
        assertEquals(60, targets.fatG)
        assertEquals(1702, targets.bmr)
        assertEquals(2638, targets.tdee)
    }

    @Test
    fun customTargets_areClampedToSafeMinimums() {
        val profile = UserProfile(
            useCustomTargets = true,
            customCalories = 500,
            customProteinG = 10,
            customCarbsG = 5,
            customFatG = 5,
        )
        val targets = calculateMacroTargets(profile)
        assertEquals(1000, targets.calories)
        assertEquals(30, targets.proteinG)
        assertEquals(20, targets.carbsG)
        assertEquals(15, targets.fatG)
    }

    @Test
    fun mealEntryMacros_scaleByGrams() {
        val entry = meal(grams = 150.0, calories = 120.0, protein = 20.0, carbs = 10.0, fat = 5.0, consumed = true)
        val macros = calculateMealEntryMacros(entry)
        assertEquals(180, macros.calories)
        assertEquals(30.0, macros.proteinG, 0.001)
        assertEquals(15.0, macros.carbsG, 0.001)
        assertEquals(7.5, macros.fatG, 0.001)
    }

    @Test
    fun summarizeDayNutrition_filtersConsumedOnlyWhenRequested() {
        val eaten = meal(grams = 100.0, calories = 100.0, protein = 10.0, carbs = 5.0, fat = 2.0, consumed = true)
        val planned = meal(grams = 200.0, calories = 50.0, protein = 4.0, carbs = 8.0, fat = 1.0, consumed = false)
        val consumedOnly = summarizeDayNutrition(listOf(eaten, planned), onlyConsumed = true)
        assertEquals(100, consumedOnly.calories)
        assertEquals(10.0, consumedOnly.proteinG, 0.001)
        assertEquals(5.0, consumedOnly.carbsG, 0.001)
        assertEquals(2.0, consumedOnly.fatG, 0.001)

        val all = summarizeDayNutrition(listOf(eaten, planned), onlyConsumed = false)
        assertEquals(200, all.calories)
        assertEquals(18.0, all.proteinG, 0.001)
    }

    @Test
    fun summarizeDayWorkout_countsVolumeAndCalories() {
        val strength = exercise(
            isCardio = false,
            caloriesPerSet = 25,
            sets = listOf(
                workoutSet(100.0, 5, completed = true),
                workoutSet(100.0, 5, completed = false),
            ),
        )
        val cardio = exercise(
            isCardio = true,
            caloriesPerSet = 8,
            sets = listOf(workoutSet(0.0, 10, completed = true)),
        )
        val summary = summarizeDayWorkout(listOf(strength, cardio))
        assertEquals(2, summary.totalExercises)
        assertEquals(1, summary.completedExercises)
        assertEquals(3, summary.totalSets)
        assertEquals(2, summary.completedSets)
        assertEquals(1000, summary.totalVolumeKg)
        assertEquals(500, summary.completedVolumeKg)
        assertEquals(25 + 8 * 10, summary.estimatedCaloriesBurned)
    }

    @Test
    fun summarizeExercise_marksDoneOnlyWhenAllSetsCompleted() {
        val partial = exercise(sets = listOf(workoutSet(50.0, 8, true), workoutSet(50.0, 8, false)))
        assertFalse(summarizeExercise(partial).isExerciseDone)

        val done = exercise(sets = listOf(workoutSet(50.0, 8, true), workoutSet(50.0, 8, true)))
        assertTrue(summarizeExercise(done).isExerciseDone)
    }

    @Test
    fun streak_countsFromTodayWhenActiveAndFromYesterdayOtherwise() {
        val today = LocalDate.parse("2026-12-17")
        val days = mapOf(
            "2026-12-17" to activeDay("2026-12-17"),
            "2026-12-16" to activeDay("2026-12-16"),
            "2026-12-14" to activeDay("2026-12-14"),
        )
        assertEquals(2, calculateStreak(days, today))

        val withoutToday = days.filterKeys { it != "2026-12-17" }
        assertEquals(1, calculateStreak(withoutToday, today))

        val empty = emptyMap<String, DayPlan>()
        assertEquals(0, calculateStreak(empty, today))
    }

    @Test
    fun weeklySummary_usesFixedSevenDayDenominator() {
        val today = LocalDate.parse("2026-12-17")
        val days = mapOf(
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                meals = listOf(meal(grams = 100.0, calories = 700.0, protein = 70.0, carbs = 0.0, fat = 0.0, consumed = true)),
            ),
        )
        val summary = summarizeLastSevenDays(days, today)
        assertEquals(7, summary.days.size)
        assertEquals(100, summary.averageCalories)
        assertEquals(10.0, summary.averageProteinG, 0.001)
        assertEquals(0, summary.workoutDays)
    }

    @Test
    fun weeklySummary_countsWorkoutDaysFromCompletedSets() {
        val today = LocalDate.parse("2026-12-17")
        val days = mapOf(
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                exercises = listOf(
                    exercise(
                        isCardio = false,
                        sets = listOf(workoutSet(60.0, 8, completed = true)),
                    ),
                ),
            ),
            "2026-12-16" to DayPlan(
                date = "2026-12-16",
                exercises = listOf(
                    exercise(isCardio = false, sets = listOf(workoutSet(60.0, 8, completed = false))),
                ),
            ),
        )
        val summary = summarizeLastSevenDays(days, today)
        assertEquals(1, summary.workoutDays)
        assertEquals(480, summary.totalVolumeKg)
    }

    @Test
    fun weeklySummary_ignoresPlannedFoodByDefault() {
        val today = LocalDate.parse("2026-12-17")
        val days = mapOf(
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                meals = listOf(meal(grams = 100.0, calories = 700.0, protein = 70.0, carbs = 0.0, fat = 0.0, consumed = false)),
            ),
        )
        assertEquals(0, summarizeLastSevenDays(days, today).averageCalories)
        assertEquals(100, summarizeLastSevenDays(days, today, includePlanned = true).averageCalories)
    }

    @Test
    fun dateHelpers_shiftAndCompare() {
        assertEquals("2026-12-16", shiftDate("2026-12-17", -1))
        assertEquals("2026-12-18", shiftDate("2026-12-17", 1))
        assertEquals(1L, daysBetween("2026-12-17", "2026-12-18"))
        assertEquals("今天", formatDateDisplay("2026-12-17", "2026-12-17"))
        assertEquals("昨天", formatDateDisplay("2026-12-16", "2026-12-17"))
    }

    @Test
    fun weightUnitConversions_roundTripAndFormat() {
        assertEquals(140.0, weightFromKg(70.0, WeightUnit.JIN), 0.001)
        assertEquals(70.0, weightToKg(140.0, WeightUnit.JIN), 0.001)
        assertEquals(70.0, weightToKg(70.0, WeightUnit.KG), 0.001)
        assertEquals("140 斤", formatWeight(70.0, WeightUnit.JIN))
        assertEquals("70 kg", formatWeight(70.0, WeightUnit.KG))
        assertEquals("140", formatWeight(70.0, WeightUnit.JIN, withUnit = false))
    }

    @Test
    fun movementAverage_usesTrailingWindow() {
        val points = listOf(
            "2026-12-01" to 70.0,
            "2026-12-03" to 72.0,
            "2026-12-10" to 74.0,
        )
        val weekly = movementAverage(points, 7)
        assertEquals(3, weekly.size)
        assertEquals(70.0, weekly[0].movingAverage, 0.001)
        assertEquals(71.0, weekly[1].movingAverage, 0.001)
        assertEquals(74.0, weekly[2].movingAverage, 0.001)
        val monthly = movementAverage(points, 30)
        assertEquals(72.0, monthly.last().movingAverage, 0.001)
        assertTrue(movementAverage(emptyList<Pair<String, Double>>()).isEmpty())
    }

    @Test
    fun weightTrend_filtersPeriodAndSortsByDate() {
        val end = LocalDate.parse("2026-12-17")
        val days = mapOf(
            "2026-11-20" to DayPlan(date = "2026-11-20", bodyWeightKg = 80.0),
            "2026-12-12" to DayPlan(date = "2026-12-12", bodyWeightKg = 71.0),
            "2026-12-11" to DayPlan(date = "2026-12-11", bodyWeightKg = null),
            "2026-12-18" to DayPlan(date = "2026-12-18", bodyWeightKg = 69.0),
        )
        val points = weightTrend(days, end, 7)
        assertEquals(listOf("2026-12-12"), points.map { it.date })
        assertEquals(71.0, points.single().movingAverage, 0.001)
    }

    @Test
    fun calculateGoalProgress_estimatesWeeklyPaceAndRemaining() {
        val today = LocalDate.parse("2026-12-17")
        val profile = UserProfile(weightKg = 76.0, targetWeightKg = 70.0)
        val days = mapOf(
            "2026-11-20" to DayPlan(date = "2026-11-20", bodyWeightKg = 76.0),
            "2026-12-17" to DayPlan(date = "2026-12-17", bodyWeightKg = 72.0),
        )
        val progress = calculateGoalProgress(profile, days, today)
        assertEquals(76.0, progress.startWeightKg, 0.001)
        assertEquals(72.0, progress.currentWeightKg, 0.001)
        assertEquals(70.0, progress.targetWeightKg, 0.001)
        assertEquals(2.0, progress.remainingKg, 0.001)
        assertEquals(4.0 / 6.0, progress.progressFraction, 0.001)
        assertEquals(-1.0, progress.weeklyChangeKg!!, 0.001)
        assertEquals(2, progress.estimatedWeeks)
        assertEquals("减脂", progress.directionText)

        val gaining = calculateGoalProgress(
            profile = UserProfile(weightKg = 60.0, targetWeightKg = 70.0),
            days = mapOf(
                "2026-11-20" to DayPlan(date = "2026-11-20", bodyWeightKg = 60.0),
                "2026-12-17" to DayPlan(date = "2026-12-17", bodyWeightKg = 64.0),
            ),
            today = today,
        )
        assertEquals(0.4, gaining.progressFraction, 0.001)
        assertEquals(1.0, gaining.weeklyChangeKg!!, 0.001)
        assertEquals(6, gaining.estimatedWeeks)
        assertEquals("增重", gaining.directionText)
    }

    @Test
    fun calculateGoalProgress_whenAlreadyAtTarget_returnsComplete() {
        val today = LocalDate.parse("2026-12-17")
        val progress = calculateGoalProgress(UserProfile(weightKg = 70.0, targetWeightKg = 70.0), emptyMap(), today)
        assertEquals(1.0, progress.progressFraction, 0.001)
        assertEquals(0, progress.estimatedWeeks)
        assertNull(progress.weeklyChangeKg)
    }

    @Test
    fun calculateWeeklyGoals_measuresHitsAndWeekOverWeek() {
        val today = LocalDate.parse("2026-12-17")
        val targets = MacroTargets(bmr = 1700, tdee = 2600, calories = 2000, proteinG = 150, carbsG = 200, fatG = 60)
        val days = mapOf(
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                meals = listOf(meal(100.0, 2000.0, 150.0, 0.0, 0.0, consumed = true)),
                waterMl = 2000,
                exercises = listOf(exercise(sets = listOf(workoutSet(50.0, 10, true)))),
            ),
            "2026-12-15" to DayPlan(
                date = "2026-12-15",
                meals = listOf(meal(100.0, 1500.0, 100.0, 0.0, 0.0, consumed = true)),
                waterMl = 1700,
                exercises = listOf(exercise(sets = listOf(workoutSet(40.0, 10, true)))),
            ),
            "2026-12-13" to DayPlan(date = "2026-12-13", bodyWeightKg = 70.0),
            "2026-12-09" to DayPlan(
                date = "2026-12-09",
                meals = listOf(meal(100.0, 1800.0, 120.0, 0.0, 0.0, consumed = true)),
                bodyWeightKg = 71.0,
            ),
        )
        val weekly = calculateWeeklyGoals(days, today, targets, 2000, workoutGoalDays = 4)
        assertEquals(3, weekly.recordedDays)
        assertEquals(2, weekly.nutritionLoggedDays)
        assertEquals(1750, weekly.averageCaloriesLogged)
        assertEquals(125.0, weekly.averageProteinLogged, 0.001)
        assertEquals(1, weekly.calorieHitDays)
        assertEquals(1, weekly.proteinHitDays)
        assertEquals(2, weekly.waterHitDays)
        assertEquals(50, weekly.calorieHitRate)
        assertEquals(50, weekly.proteinHitRate)
        assertEquals(100, weekly.waterHitRate)
        assertEquals(50, weekly.workoutHitRate)
        assertEquals(-50, weekly.caloriesDelta)
        assertEquals(2, weekly.workoutDaysDelta)
        assertEquals(-1.0, weekly.weightChangeKg!!, 0.001)
        assertTrue(weekly.conclusion.contains("本周已记录 3 天"))
    }

    @Test
    fun summarizeMuscleVolume_sumsCompletedSetsByGroup() {
        val end = LocalDate.parse("2026-12-17")
        val days = mapOf(
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                exercises = listOf(
                    exercise(sets = listOf(workoutSet(50.0, 10, true), workoutSet(50.0, 10, true), workoutSet(60.0, 10, false))),
                ),
            ),
            "2026-12-16" to DayPlan(
                date = "2026-12-16",
                exercises = listOf(exercise(sets = listOf(workoutSet(40.0, 8, true)))),
            ),
            "2026-12-15" to DayPlan(
                date = "2026-12-15",
                exercises = listOf(exercise(sets = listOf(workoutSet(60.0, 5, true))).copy(muscleGroup = MuscleGroup.LEGS)),
            ),
            "2026-12-01" to DayPlan(
                date = "2026-12-01",
                exercises = listOf(exercise(sets = listOf(workoutSet(100.0, 10, true)))),
            ),
        )
        val volumes = summarizeMuscleVolume(days, end, 7)
        assertEquals(2, volumes.size)
        assertEquals(MuscleGroup.CHEST, volumes[0].muscleGroup)
        assertEquals(1320, volumes[0].volumeKg)
        assertEquals(3, volumes[0].completedSets)
        assertEquals(MuscleGroup.LEGS, volumes[1].muscleGroup)
        assertEquals(300, volumes[1].volumeKg)
        assertEquals(1, volumes[1].completedSets)
    }

    @Test
    fun estimateOneRepMax_matchesEpleyAndCapsReps() {
        assertEquals(117, estimateOneRepMax(100.0, 5))
        assertEquals(100, estimateOneRepMax(100.0, 1))
        assertEquals(167, estimateOneRepMax(100.0, 30))
        assertEquals(0, estimateOneRepMax(0.0, 5))
        assertEquals(0, estimateOneRepMax(100.0, 0))
        assertEquals(0, estimateOneRepMax(-10.0, 5))
    }

    @Test
    fun findPersonalRecord_tracksBestSetAndIgnoresUncompletedSets() {
        val days = mapOf(
            "2026-12-15" to DayPlan(
                date = "2026-12-15",
                exercises = listOf(
                    exercise(
                        sets = listOf(
                            workoutSet(100.0, 5, true),
                            workoutSet(80.0, 10, true),
                        ),
                    ),
                ),
            ),
            "2026-12-16" to DayPlan(
                date = "2026-12-16",
                exercises = listOf(exercise(sets = listOf(workoutSet(200.0, 5, false)))),
            ),
        )
        val record = findPersonalRecord(days, "ex-lib-test")
        assertEquals(100.0, record.bestWeightKg, 0.001)
        assertEquals(5, record.bestRepsAtWeight)
        assertEquals(800, record.bestSetVolumeKg)
        assertEquals(117, record.estimatedOneRepMaxKg)
        assertEquals("2026-12-15", record.achievedDate)
    }

    @Test
    fun findPersonalRecord_canExcludeCurrentDate() {
        val days = mapOf(
            "2026-12-15" to DayPlan(
                date = "2026-12-15",
                exercises = listOf(exercise(sets = listOf(workoutSet(100.0, 5, true)))),
            ),
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                exercises = listOf(exercise(sets = listOf(workoutSet(140.0, 5, true)))),
            ),
        )
        val excludingToday = findPersonalRecord(days, "ex-lib-test", excludeDate = "2026-12-17")
        assertEquals(100.0, excludingToday.bestWeightKg, 0.001)
        assertEquals(117, excludingToday.estimatedOneRepMaxKg)
        assertEquals("2026-12-15", excludingToday.achievedDate)

        val includingToday = findPersonalRecord(days, "ex-lib-test")
        assertEquals(140.0, includingToday.bestWeightKg, 0.001)
        assertEquals(163, includingToday.estimatedOneRepMaxKg)
        assertEquals("2026-12-17", includingToday.achievedDate)
        assertEquals(0.0, findPersonalRecord(emptyMap(), "ex-lib-test").bestWeightKg, 0.001)
    }

    @Test
    fun findLastExerciseRecord_usesMostRecentCompletedDayBeforeDate() {
        val days = mapOf(
            "2026-12-10" to DayPlan(
                date = "2026-12-10",
                exercises = listOf(
                    exercise(sets = listOf(workoutSet(60.0, 8, true), workoutSet(60.0, 8, true))),
                ),
            ),
            "2026-12-15" to DayPlan(
                date = "2026-12-15",
                exercises = listOf(exercise(sets = listOf(workoutSet(80.0, 5, false)))),
            ),
            "2026-12-17" to DayPlan(
                date = "2026-12-17",
                exercises = listOf(exercise(sets = listOf(workoutSet(100.0, 5, true)))),
            ),
        )
        val record = findLastExerciseRecord(days, "ex-lib-test", "2026-12-17")!!
        assertEquals("2026-12-10", record.date)
        assertEquals(60.0, record.topWeightKg, 0.001)
        assertEquals(8, record.topReps)
        assertEquals("60 kg×8 · 60 kg×8", record.setsSummary)
        assertEquals(
            "120 斤×8 · 120 斤×8",
            findLastExerciseRecord(days, "ex-lib-test", "2026-12-17", WeightUnit.JIN)!!.setsSummary,
        )
        assertNull(findLastExerciseRecord(days, "ex-lib-test", "2026-12-10"))
    }

    @Test
    fun workoutDurationMinutes_handlesEdgeCases() {
        val start = 1_700_000_000_000L
        assertEquals(1, workoutDurationMinutes(DayPlan(date = "2026-12-17", workoutStartedAt = start, workoutFinishedAt = start + 30_000)))
        assertEquals(59, workoutDurationMinutes(DayPlan(date = "2026-12-17", workoutStartedAt = start, workoutFinishedAt = start + 59 * 60_000)))
        assertEquals(60, workoutDurationMinutes(DayPlan(date = "2026-12-17", workoutStartedAt = start, workoutFinishedAt = start + 60 * 60_000)))
        assertNull(workoutDurationMinutes(DayPlan(date = "2026-12-17", workoutStartedAt = start, workoutFinishedAt = start)))
        assertNull(workoutDurationMinutes(DayPlan(date = "2026-12-17", workoutStartedAt = start, workoutFinishedAt = start - 1)))
        assertNull(workoutDurationMinutes(DayPlan(date = "2026-12-17", workoutStartedAt = start)))
        assertNull(workoutDurationMinutes(null))
    }

    @Test
    fun latestBodyMeasurements_picksNewestValuePerFieldThroughDate() {
        val days = mapOf(
            "2026-12-10" to DayPlan(date = "2026-12-10", waistCm = 80.0, hipCm = 95.0, chestCm = 98.0, bodyFatPercent = 18.0),
            "2026-12-15" to DayPlan(date = "2026-12-15", waistCm = 79.0),
            "2026-12-18" to DayPlan(date = "2026-12-18", waistCm = 70.0, hipCm = 90.0),
        )
        val result = latestBodyMeasurements(days, LocalDate.parse("2026-12-17"))
        assertEquals(79.0, result.waistCm!!, 0.001)
        assertEquals(95.0, result.hipCm!!, 0.001)
        assertEquals(98.0, result.chestCm!!, 0.001)
        assertEquals(18.0, result.bodyFatPercent!!, 0.001)
        assertEquals("2026-12-15", result.recordedDate)

        val empty = latestBodyMeasurements(emptyMap(), LocalDate.parse("2026-12-17"))
        assertNull(empty.waistCm)
        assertNull(empty.recordedDate)
    }

    @Test
    fun formatDurationMinutes_handlesHoursAndNegative() {
        assertEquals("0 分钟", formatDurationMinutes(-5))
        assertEquals("59 分钟", formatDurationMinutes(59))
        assertEquals("1 小时 0 分钟", formatDurationMinutes(60))
        assertEquals("2 小时 5 分钟", formatDurationMinutes(125))
    }
    private fun meal(
        grams: Double,
        calories: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        consumed: Boolean,
    ) = MealEntry(
        id = "meal-test",
        foodId = "food-test",
        name = "测试食物",
        mealType = MealType.LUNCH,
        grams = grams,
        caloriesPer100g = calories,
        proteinPer100g = protein,
        carbsPer100g = carbs,
        fatPer100g = fat,
        consumed = consumed,
    )

    private fun activeDay(date: String) = DayPlan(
        date = date,
        meals = listOf(meal(100.0, 100.0, 10.0, 10.0, 3.0, consumed = true)),
    )

    private fun workoutSet(weightKg: Double, reps: Int, completed: Boolean) =
        WorkoutSet(id = "set-test", weightKg = weightKg, reps = reps, completed = completed)

    private fun exercise(isCardio: Boolean = false, caloriesPerSet: Int = 20, sets: List<WorkoutSet>) = PlannedExercise(
        id = "ex-test",
        exerciseId = "ex-lib-test",
        name = "测试动作",
        muscleGroup = if (isCardio) MuscleGroup.CARDIO else MuscleGroup.CHEST,
        equipment = "测试器械",
        caloriesPerSet = caloriesPerSet,
        isCardio = isCardio,
        sets = sets,
    )
}
