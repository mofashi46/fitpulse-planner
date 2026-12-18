package com.fitpulse.planner.domain

import com.fitpulse.planner.model.ActivityLevel
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.FitnessGoal
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MuscleGroup
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.Sex
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.shortLabel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class MacroTargets(val bmr: Int, val tdee: Int, val calories: Int, val proteinG: Int, val carbsG: Int, val fatG: Int)
data class MealTotals(val calories: Int = 0, val proteinG: Double = 0.0, val carbsG: Double = 0.0, val fatG: Double = 0.0)
data class ExerciseSummary(
    val totalSets: Int,
    val completedSets: Int,
    val isExerciseDone: Boolean,
    val totalVolumeKg: Int,
    val completedVolumeKg: Int,
    val caloriesBurned: Int,
)
data class WorkoutSummary(
    val totalExercises: Int = 0,
    val completedExercises: Int = 0,
    val totalSets: Int = 0,
    val completedSets: Int = 0,
    val totalVolumeKg: Int = 0,
    val completedVolumeKg: Int = 0,
    val estimatedCaloriesBurned: Int = 0,
)
data class DailyMetric(
    val date: String,
    val calories: Int,
    val proteinG: Double,
    val completedVolumeKg: Int,
    val workoutDone: Boolean,
)
data class WeeklySummary(
    val days: List<DailyMetric>,
    val workoutDays: Int,
    val totalVolumeKg: Int,
    val averageCalories: Int,
    val averageProteinG: Double,
    val weightEntries: List<Pair<String, Double>>,
)

fun activityMultiplier(level: ActivityLevel): Double = when (level) {
    ActivityLevel.SEDENTARY -> 1.2
    ActivityLevel.LIGHT -> 1.375
    ActivityLevel.MODERATE -> 1.55
    ActivityLevel.ACTIVE -> 1.725
    ActivityLevel.ATHLETE -> 1.9
}

fun calculateMacroTargets(profile: UserProfile): MacroTargets {
    val baseBmr = 10.0 * profile.weightKg + 6.25 * profile.heightCm - 5.0 * profile.age
    val bmr = (if (profile.sex == Sex.MALE) baseBmr + 5.0 else baseBmr - 161.0).roundToInt()
    val tdee = (bmr * activityMultiplier(profile.activityLevel)).roundToInt()
    if (profile.useCustomTargets) {
        return MacroTargets(
            bmr = bmr,
            tdee = tdee,
            calories = max(1000, profile.customCalories),
            proteinG = max(30, profile.customProteinG),
            carbsG = max(20, profile.customCarbsG),
            fatG = max(15, profile.customFatG),
        )
    }
    val calories = when (profile.goal) {
        FitnessGoal.CUT -> max(1200, tdee - 400)
        FitnessGoal.MAINTAIN -> tdee
        FitnessGoal.BULK -> tdee + 300
    }
    val proteinPerKg = when (profile.goal) {
        FitnessGoal.CUT -> 2.1
        FitnessGoal.BULK -> 1.9
        FitnessGoal.MAINTAIN -> 1.8
    }
    val proteinG = (profile.weightKg * proteinPerKg).roundToInt()
    val fatG = max((profile.weightKg * 0.85).roundToInt(), (calories * 0.22 / 9.0).roundToInt())
    val remainingCal = max(200, calories - proteinG * 4 - fatG * 9)
    val carbsG = (remainingCal / 4.0).roundToInt()
    return MacroTargets(bmr, tdee, calories, proteinG, carbsG, fatG)
}

fun calculateMealEntryMacros(entry: MealEntry): MealTotals {
    val ratio = entry.grams / 100.0
    return MealTotals(
        calories = (entry.caloriesPer100g * ratio).roundToInt(),
        proteinG = roundOne(entry.proteinPer100g * ratio),
        carbsG = roundOne(entry.carbsPer100g * ratio),
        fatG = roundOne(entry.fatPer100g * ratio),
    )
}

fun summarizeDayNutrition(meals: List<MealEntry>, onlyConsumed: Boolean = false): MealTotals {
    var calories = 0
    var protein = 0.0
    var carbs = 0.0
    var fat = 0.0
    for (item in meals) {
        if (onlyConsumed && !item.consumed) continue
        val m = calculateMealEntryMacros(item)
        calories += m.calories
        protein = roundOne(protein + m.proteinG)
        carbs = roundOne(carbs + m.carbsG)
        fat = roundOne(fat + m.fatG)
    }
    return MealTotals(calories, protein, carbs, fat)
}

fun summarizeExercise(exercise: PlannedExercise): ExerciseSummary {
    var completedSets = 0
    var totalVolume = 0
    var completedVolume = 0
    var calories = 0
    for (set in exercise.sets) {
        val volume = if (exercise.isCardio) 0 else (set.weightKg * set.reps).roundToInt()
        totalVolume += volume
        if (set.completed) {
            completedSets++
            completedVolume += volume
            calories += if (exercise.isCardio) set.reps * exercise.caloriesPerSet else exercise.caloriesPerSet
        }
    }
    return ExerciseSummary(
        totalSets = exercise.sets.size,
        completedSets = completedSets,
        isExerciseDone = exercise.sets.isNotEmpty() && completedSets == exercise.sets.size,
        totalVolumeKg = totalVolume,
        completedVolumeKg = completedVolume,
        caloriesBurned = calories,
    )
}

fun summarizeDayWorkout(exercises: List<PlannedExercise>): WorkoutSummary {
    var totalExercises = 0
    var completedExercises = 0
    var totalSets = 0
    var completedSets = 0
    var totalVolume = 0
    var completedVolume = 0
    var calories = 0
    for (exercise in exercises) {
        val s = summarizeExercise(exercise)
        totalExercises++
        if (s.isExerciseDone) completedExercises++
        totalSets += s.totalSets
        completedSets += s.completedSets
        totalVolume += s.totalVolumeKg
        completedVolume += s.completedVolumeKg
        calories += s.caloriesBurned
    }
    return WorkoutSummary(totalExercises, completedExercises, totalSets, completedSets, totalVolume, completedVolume, calories)
}

fun emptyDay(date: String): DayPlan = DayPlan(date = date)

fun isDayActive(day: DayPlan?): Boolean =
    day != null && (day.exercises.any { it.sets.any { set -> set.completed } } || day.meals.any { it.consumed })

fun calculateStreak(days: Map<String, DayPlan>, today: LocalDate): Int {
    var cursor = today
    if (!isDayActive(days[cursor.toString()])) cursor = cursor.minusDays(1)
    var streak = 0
    while (isDayActive(days[cursor.toString()])) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}

fun summarizeLastSevenDays(
    days: Map<String, DayPlan>,
    today: LocalDate,
    includePlanned: Boolean = false,
): WeeklySummary {
    val dates = (6L downTo 0L).map { today.minusDays(it).toString() }
    val daily = dates.map { date ->
        val plan = days[date]
        val nutrition = summarizeDayNutrition(plan?.meals.orEmpty(), onlyConsumed = !includePlanned)
        val workout = summarizeDayWorkout(plan?.exercises.orEmpty())
        DailyMetric(
            date = date,
            calories = nutrition.calories,
            proteinG = nutrition.proteinG,
            completedVolumeKg = workout.completedVolumeKg,
            workoutDone = workout.completedSets > 0,
        )
    }
    val weightEntries = dates.mapNotNull { date -> days[date]?.bodyWeightKg?.let { date to it } }
    return WeeklySummary(
        days = daily,
        workoutDays = daily.count { it.workoutDone },
        totalVolumeKg = daily.sumOf { it.completedVolumeKg },
        averageCalories = if (daily.isEmpty()) 0 else (daily.sumOf { it.calories } / daily.size.toDouble()).roundToInt(),
        averageProteinG = if (daily.isEmpty()) 0.0 else roundOne(daily.sumOf { it.proteinG } / daily.size),
        weightEntries = weightEntries,
    )
}

fun todayIso(date: LocalDate = LocalDate.now()): String = date.toString()
fun shiftDate(iso: String, delta: Long): String = LocalDate.parse(iso).plusDays(delta).toString()
fun daysBetween(fromIso: String, toIso: String): Long = ChronoUnit.DAYS.between(LocalDate.parse(fromIso), LocalDate.parse(toIso))

fun formatDateDisplay(iso: String, todayIso: String): String {
    val date = LocalDate.parse(iso)
    val today = LocalDate.parse(todayIso)
    val delta = ChronoUnit.DAYS.between(today, date)
    return when (delta) {
        -1L -> "昨天"
        0L -> "今天"
        1L -> "明天"
        else -> "${date.monthValue}月${date.dayOfMonth}日 · ${weekdayLabel(date.dayOfWeek)}"
    }
}

fun formatDateShort(iso: String, todayIso: String): Pair<String, String> {
    val date = LocalDate.parse(iso)
    val top = when (daysBetween(todayIso, iso)) {
        -1L -> "昨天"
        0L -> "今天"
        1L -> "明天"
        else -> weekdayLabel(date.dayOfWeek, short = true)
    }
    return top to "${date.monthValue}/${date.dayOfMonth}"
}

fun formatFullDate(iso: String): String = LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("yyyy年M月d日"))

private fun weekdayLabel(day: DayOfWeek, short: Boolean = false): String {
    val value = when (day) {
        DayOfWeek.MONDAY -> "一"
        DayOfWeek.TUESDAY -> "二"
        DayOfWeek.WEDNESDAY -> "三"
        DayOfWeek.THURSDAY -> "四"
        DayOfWeek.FRIDAY -> "五"
        DayOfWeek.SATURDAY -> "六"
        DayOfWeek.SUNDAY -> "日"
    }
    return if (short) "周$value" else "星期$value"
}

fun formatMass(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
fun roundOne(value: Double): Double = (value * 10.0).roundToInt() / 10.0


data class TrendPoint(
    val date: String,
    val value: Double,
    val movingAverage: Double,
)

data class BodyMeasurements(
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val chestCm: Double? = null,
    val bodyFatPercent: Double? = null,
    val recordedDate: String? = null,
)

data class GoalProgress(
    val startWeightKg: Double,
    val currentWeightKg: Double,
    val targetWeightKg: Double,
    val progressFraction: Double,
    val remainingKg: Double,
    val weeklyChangeKg: Double?,
    val estimatedWeeks: Int?,
    val directionText: String,
)

data class WeeklyGoals(
    val recordedDays: Int,
    val nutritionLoggedDays: Int,
    val averageCaloriesLogged: Int,
    val averageProteinLogged: Double,
    val calorieHitDays: Int,
    val proteinHitDays: Int,
    val waterHitDays: Int,
    val workoutGoalDays: Int,
    val calorieHitRate: Int,
    val proteinHitRate: Int,
    val waterHitRate: Int,
    val workoutHitRate: Int,
    val caloriesDelta: Int?,
    val workoutDaysDelta: Int,
    val weightChangeKg: Double?,
    val conclusion: String,
)

data class MuscleVolume(
    val muscleGroup: MuscleGroup,
    val volumeKg: Int,
    val completedSets: Int,
)

data class PersonalRecord(
    val bestWeightKg: Double = 0.0,
    val bestRepsAtWeight: Int = 0,
    val bestSetVolumeKg: Int = 0,
    val estimatedOneRepMaxKg: Int = 0,
    val achievedDate: String? = null,
)

data class LastExerciseRecord(
    val date: String,
    val setsSummary: String,
    val topWeightKg: Double,
    val topReps: Int,
)

fun weightFromKg(weightKg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.JIN) weightKg * 2.0 else weightKg

fun weightToKg(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.JIN) value / 2.0 else value

fun formatWeight(weightKg: Double, unit: WeightUnit, withUnit: Boolean = true): String {
    val value = weightFromKg(weightKg, unit)
    val numeric = if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
    return if (withUnit) "$numeric ${unit.shortLabel}" else numeric
}

fun formatDurationMinutes(minutes: Int): String =
    if (minutes < 60) "${minutes.coerceAtLeast(0)} 分钟" else "${minutes / 60} 小时 ${minutes % 60} 分钟"

fun movementAverage(points: List<Pair<String, Double>>, windowDays: Int = 7): List<TrendPoint> {
    if (points.isEmpty()) return emptyList()
    val safeWindow = windowDays.coerceAtLeast(1)
    return points.sortedBy { it.first }.map { (dateIso, value) ->
        val date = LocalDate.parse(dateIso)
        val from = date.minusDays((safeWindow - 1).toLong())
        val slice = points.filter { (otherDate, _) ->
            val d = LocalDate.parse(otherDate)
            !d.isBefore(from) && !d.isAfter(date)
        }
        TrendPoint(dateIso, value, roundOne(slice.map { it.second }.average()))
    }
}

fun weightTrend(days: Map<String, DayPlan>, endDate: LocalDate, periodDays: Int): List<TrendPoint> {
    val safePeriod = periodDays.coerceIn(2, 365)
    val from = endDate.minusDays((safePeriod - 1).toLong()).toString()
    val to = endDate.toString()
    val points = days.values.mapNotNull { day ->
        val weight = day.bodyWeightKg ?: return@mapNotNull null
        if (day.date !in from..to) null else day.date to weight
    }.sortedBy { it.first }
    return movementAverage(points, 7)
}

fun latestBodyMeasurements(days: Map<String, DayPlan>, throughDate: LocalDate): BodyMeasurements {
    val eligible = days.values.filter { !LocalDate.parse(it.date).isAfter(throughDate) }.sortedByDescending { it.date }
    fun latest(selector: (DayPlan) -> Double?): Pair<Double, String>? {
        for (day in eligible) {
            val value = selector(day) ?: continue
            return value to day.date
        }
        return null
    }
    val waist = latest { it.waistCm }
    val hip = latest { it.hipCm }
    val chest = latest { it.chestCm }
    val fat = latest { it.bodyFatPercent }
    return BodyMeasurements(
        waistCm = waist?.first,
        hipCm = hip?.first,
        chestCm = chest?.first,
        bodyFatPercent = fat?.first,
        recordedDate = listOfNotNull(waist?.second, hip?.second, chest?.second, fat?.second).maxOrNull(),
    )
}

fun calculateGoalProgress(profile: UserProfile, days: Map<String, DayPlan>, today: LocalDate): GoalProgress {
    val trend = weightTrend(days, today, 120)
    val start = trend.firstOrNull()?.value ?: profile.weightKg
    val current = trend.lastOrNull()?.value ?: profile.weightKg
    val target = profile.targetWeightKg
    val total = target - start
    val moved = current - start
    val fraction = when {
        abs(total) < 0.05 -> if (abs(target - current) < 0.05) 1.0 else 0.0
        else -> (moved / total).coerceIn(0.0, 1.0)
    }
    val windowStart = today.minusDays(27)
    val recent = trend.filter {
        val date = LocalDate.parse(it.date)
        !date.isBefore(windowStart) && !date.isAfter(today)
    }
    val weeklyChange = if (recent.size >= 2 && recent.first().date != recent.last().date) {
        val spanDays = daysBetween(recent.first().date, recent.last().date).coerceAtLeast(1)
        roundOne((recent.last().value - recent.first().value) * 7.0 / spanDays)
    } else null
    val needed = (target - current) * if (target >= current) 1.0 else -1.0
    val correctWeeklyMove = weeklyChange?.takeIf { change ->
        val towardTarget = (target >= current && change > 0.0) || (target < current && change < 0.0)
        towardTarget && abs(change) >= 0.05
    }
    val estimatedWeeks = if (needed <= 0.05) 0 else if (correctWeeklyMove != null) {
        ceil(abs(target - current) / abs(correctWeeklyMove)).toInt().coerceIn(1, 520)
    } else null
    val direction = when {
        needed <= 0.05 -> "已到达目标，继续保持稳定习惯"
        target < current -> "减脂"
        else -> "增重"
    }
    return GoalProgress(start, current, target, fraction, roundOne(abs(target - current)), weeklyChange, estimatedWeeks, direction)
}

fun summarizePeriod(
    days: Map<String, DayPlan>,
    endDate: LocalDate,
    periodDays: Int,
    includePlanned: Boolean = false,
): WeeklySummary {
    val safePeriod = periodDays.coerceIn(1, 365)
    val dates = ((safePeriod - 1).toLong() downTo 0L).map { endDate.minusDays(it).toString() }
    val daily = dates.map { date ->
        val plan = days[date]
        val nutrition = summarizeDayNutrition(plan?.meals.orEmpty(), onlyConsumed = !includePlanned)
        val workout = summarizeDayWorkout(plan?.exercises.orEmpty())
        DailyMetric(
            date = date,
            calories = nutrition.calories,
            proteinG = nutrition.proteinG,
            completedVolumeKg = workout.completedVolumeKg,
            workoutDone = workout.completedSets > 0,
        )
    }
    val weights = dates.mapNotNull { date -> days[date]?.bodyWeightKg?.let { date to it } }
    return WeeklySummary(
        days = daily,
        workoutDays = daily.count { it.workoutDone },
        totalVolumeKg = daily.sumOf { it.completedVolumeKg },
        averageCalories = (daily.sumOf { it.calories } / daily.size.toDouble()).roundToInt(),
        averageProteinG = roundOne(daily.sumOf { it.proteinG } / daily.size),
        weightEntries = weights,
    )
}

fun calculateWeeklyGoals(
    days: Map<String, DayPlan>,
    today: LocalDate,
    targets: MacroTargets,
    waterGoalMl: Int,
    workoutGoalDays: Int = 4,
): WeeklyGoals {
    val current = summarizePeriod(days, today, 7)
    val previous = summarizePeriod(days, today.minusDays(7), 7)
    val currentDates = current.days.map { it.date }
    val nutritionDays = current.days.filter { it.calories > 0 }
    val proteinDays = current.days.filter { it.proteinG > 0.0 }
    val averageCalories = if (nutritionDays.isEmpty()) 0 else (nutritionDays.sumOf { it.calories } / nutritionDays.size.toDouble()).roundToInt()
    val averageProtein = if (proteinDays.isEmpty()) 0.0 else roundOne(proteinDays.sumOf { it.proteinG } / proteinDays.size)
    val calorieHits = nutritionDays.count { it.calories in (targets.calories * 0.8).roundToInt()..(targets.calories * 1.05).roundToInt() }
    val proteinHits = proteinDays.count { it.proteinG >= targets.proteinG * 0.9 }
    val waterDays = currentDates.mapNotNull { date -> days[date]?.waterMl?.takeIf { it > 0 } }
    val waterHits = waterDays.count { it >= waterGoalMl * 0.85 }
    val goalWorkoutDays = workoutGoalDays.coerceIn(0, 7)
    val previousCalories = previous.days.filter { it.calories > 0 }.takeIf { it.isNotEmpty() }?.let { list ->
        (list.sumOf { it.calories } / list.size.toDouble()).roundToInt()
    }
    val currentWeight = current.weightEntries.lastOrNull()?.second
    val previousWeight = previous.weightEntries.lastOrNull()?.second
    val weightChange = if (currentWeight != null && previousWeight != null) roundOne(currentWeight - previousWeight) else null
    val recordedDays = currentDates.count { date ->
        val day = days[date]
        day != null && (day.meals.any { it.consumed } || day.exercises.any { e -> e.sets.any { it.completed } } || day.waterMl > 0 || day.bodyWeightKg != null)
    }
    val conclusion = buildString {
        when {
            recordedDays == 0 -> append("这 7 天还没有记录，从今天的一餐或一次训练开始吧。")
            else -> {
                append("本周已记录 $recordedDays 天")
                if (calorieHits + proteinHits > 0) append("，饮食目标推进得不错")
                if (current.workoutDays >= goalWorkoutDays) append("，训练目标已达成")
                append("。")
                val calorieDelta = previousCalories?.let { averageCalories - it }
                if (calorieDelta != null && nutritionDays.isNotEmpty()) {
                    append(if (calorieDelta >= 0) "已记录日均热量较上周多 ${calorieDelta} kcal，" else "已记录日均热量较上周少 ${-calorieDelta} kcal，")
                }
                if (weightChange != null) {
                    append("体重较上周变化 ${if (weightChange > 0) "+" else ""}${formatMass(weightChange)} kg。")
                }
            }
        }
    }
    return WeeklyGoals(
        recordedDays = recordedDays,
        nutritionLoggedDays = nutritionDays.size,
        averageCaloriesLogged = averageCalories,
        averageProteinLogged = averageProtein,
        calorieHitDays = calorieHits,
        proteinHitDays = proteinHits,
        waterHitDays = waterHits,
        workoutGoalDays = goalWorkoutDays,
        calorieHitRate = if (nutritionDays.isEmpty()) 0 else (calorieHits * 100.0 / nutritionDays.size).roundToInt(),
        proteinHitRate = if (proteinDays.isEmpty()) 0 else (proteinHits * 100.0 / proteinDays.size).roundToInt(),
        waterHitRate = if (waterDays.isEmpty()) 0 else (waterHits * 100.0 / waterDays.size).roundToInt(),
        workoutHitRate = if (goalWorkoutDays == 0) 100 else (current.workoutDays * 100.0 / goalWorkoutDays).toInt().coerceIn(0, 100),
        caloriesDelta = previousCalories?.let { averageCalories - it },
        workoutDaysDelta = current.workoutDays - previous.workoutDays,
        weightChangeKg = weightChange,
        conclusion = conclusion,
    )
}

fun summarizeMuscleVolume(days: Map<String, DayPlan>, endDate: LocalDate, periodDays: Int = 7): List<MuscleVolume> {
    val from = endDate.minusDays((periodDays.coerceAtLeast(1) - 1).toLong()).toString()
    val to = endDate.toString()
    val volumes = mutableMapOf<MuscleGroup, Int>()
    val sets = mutableMapOf<MuscleGroup, Int>()
    days.values.filter { it.date in from..to }.forEach { day ->
        day.exercises.forEach { exercise ->
            val completed = exercise.sets.filter { it.completed }
            sets[exercise.muscleGroup] = (sets[exercise.muscleGroup] ?: 0) + completed.size
            val volume = if (exercise.isCardio) 0 else completed.sumOf { (it.weightKg * it.reps).roundToInt() }
            volumes[exercise.muscleGroup] = (volumes[exercise.muscleGroup] ?: 0) + volume
        }
    }
    return sets.map { (group, count) -> MuscleVolume(group, volumes[group] ?: 0, count) }
        .sortedWith(compareByDescending<MuscleVolume> { it.volumeKg }.thenByDescending { it.completedSets })
}

fun estimateOneRepMax(weightKg: Double, reps: Int): Int {
    if (!weightKg.isFinite() || weightKg <= 0.0 || reps <= 0) return 0
    if (reps == 1) return weightKg.roundToInt()
    val safeReps = reps.coerceAtMost(20)
    return (weightKg * (1.0 + safeReps / 30.0)).roundToInt()
}

fun findPersonalRecord(days: Map<String, DayPlan>, exerciseId: String, excludeDate: String? = null): PersonalRecord {
    var record = PersonalRecord()
    days.values.asSequence()
        .filter { it.date != excludeDate }
        .sortedBy { it.date }
        .forEach { day ->
            day.exercises.filter { it.exerciseId == exerciseId }.forEach { exercise ->
                exercise.sets.filter { it.completed }.forEach { set ->
                    val setVolume = (set.weightKg * set.reps).roundToInt()
                    val oneRm = estimateOneRepMax(set.weightKg, set.reps)
                    var improved = false
                    if (set.weightKg > record.bestWeightKg || (set.weightKg == record.bestWeightKg && set.reps > record.bestRepsAtWeight)) {
                        record = record.copy(bestWeightKg = set.weightKg, bestRepsAtWeight = set.reps)
                        improved = true
                    }
                    if (setVolume > record.bestSetVolumeKg) {
                        record = record.copy(bestSetVolumeKg = setVolume)
                        improved = true
                    }
                    if (oneRm > record.estimatedOneRepMaxKg) {
                        record = record.copy(estimatedOneRepMaxKg = oneRm)
                        improved = true
                    }
                    if (improved) record = record.copy(achievedDate = day.date)
                }
            }
        }
    return record
}

fun findLastExerciseRecord(days: Map<String, DayPlan>, exerciseId: String, beforeDate: String, unit: WeightUnit = WeightUnit.KG): LastExerciseRecord? {
    val target = LocalDate.parse(beforeDate)
    val entry = days.values.asSequence()
        .filter { day -> LocalDate.parse(day.date).isBefore(target) }
        .sortedByDescending { it.date }
        .mapNotNull { day -> day.exercises.firstOrNull { it.exerciseId == exerciseId }?.let { day.date to it } }
        .firstOrNull { (_, exercise) -> exercise.sets.any { it.completed } } ?: return null
    val completed = entry.second.sets.filter { it.completed }
    val top = completed.maxWithOrNull(compareBy<com.fitpulse.planner.model.WorkoutSet> { it.weightKg }.thenBy { it.reps })
    val summary = completed.take(4).joinToString(" · ") { set ->
        if (set.weightKg <= 0.0) "自重×${set.reps}" else "${formatWeight(set.weightKg, unit)}×${set.reps}"
    }
    return LastExerciseRecord(entry.first, summary, top?.weightKg ?: 0.0, top?.reps ?: 0)
}

fun workoutDurationMinutes(day: DayPlan?): Int? {
    val start = day?.workoutStartedAt ?: return null
    val end = day.workoutFinishedAt ?: return null
    if (end <= start) return null
    return ((end - start) / 60_000L).toInt().coerceAtLeast(1)
}

