package com.fitpulse.planner.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fitpulse.planner.domain.shiftDate
import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.ThemeMode
import com.fitpulse.planner.model.ThemePalette
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WorkoutSet
import com.fitpulse.planner.model.WorkoutTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID

private val Context.fitPulseDataStore by preferencesDataStore(name = "fitpulse_preferences")

object SeedData {
    fun instantiate(template: WorkoutTemplate, custom: List<com.fitpulse.planner.model.ExerciseLibraryItem> = emptyList()): List<PlannedExercise> {
        val map = (Library.exercises + custom).associateBy { it.id }
        return template.exercises.mapNotNull { planned ->
            val def = map[planned.exerciseId] ?: return@mapNotNull null
            PlannedExercise(
                id = uid("pex"), exerciseId = def.id, name = def.name, muscleGroup = def.muscleGroup,
                equipment = def.equipment, caloriesPerSet = def.caloriesPerSet, isCardio = def.isCardio,
                restSeconds = planned.restSeconds,
                restEnabled = planned.restEnabled,
                sets = planned.sets.map { WorkoutSet(uid("set"), it.weightKg, it.reps) },
            )
        }
    }

    private fun meal(foodId: String, type: MealType, grams: Double, consumed: Boolean): MealEntry {
        val f = Library.foods.first { it.id == foodId }
        return MealEntry(uid("meal"), f.id, f.name, type, grams, f.caloriesPer100g, f.proteinPer100g, f.carbsPer100g, f.fatPer100g, consumed)
    }

    private fun completed(exercises: List<PlannedExercise>, all: Boolean = true): List<PlannedExercise> =
        exercises.mapIndexed { index, ex -> ex.copy(sets = ex.sets.mapIndexed { s, set -> set.copy(completed = if (all) true else index == 0 || (index == 1 && s < 2)) }) }

    fun create(today: String, profile: UserProfile = UserProfile()): AppState {
        val push = Library.templates[0]
        val pull = Library.templates[1]
        val legs = Library.templates[2]
        val cardio = Library.templates[3]
        val todayPlan = DayPlan(
            date = today,
            workoutTitle = push.title,
            exercises = completed(instantiate(push), all = false),
            meals = listOf(
                meal("food-oats", MealType.BREAKFAST, 50.0, true), meal("food-egg-whole", MealType.BREAKFAST, 100.0, true),
                meal("food-milk-skim", MealType.BREAKFAST, 250.0, true), meal("food-chicken-breast", MealType.LUNCH, 180.0, true),
                meal("food-brown-rice", MealType.LUNCH, 180.0, true), meal("food-broccoli", MealType.LUNCH, 150.0, true),
                meal("food-olive-oil", MealType.LUNCH, 8.0, true), meal("food-beef-lean", MealType.DINNER, 150.0, false),
                meal("food-sweet-potato", MealType.DINNER, 180.0, false), meal("food-spinach", MealType.DINNER, 150.0, false),
                meal("food-banana", MealType.SNACK, 110.0, true), meal("food-whey", MealType.SNACK, 32.0, false),
            ),
            waterMl = 1500,
            bodyWeightKg = profile.weightKg,
            waistCm = 80.0,
            hipCm = 96.0,
            chestCm = 98.0,
            bodyFatPercent = 18.0,
            dailyNote = "演示日：卧推最后两组注意控制离心下放 2 秒，晚上加餐练后及时补蛋白。",
        )

        fun history(offset: Long, template: WorkoutTemplate, weight: Double, water: Int, rice: Double): Pair<String, DayPlan> {
            val date = shiftDate(today, offset)
            return date to DayPlan(
                date = date,
                workoutTitle = template.title,
                exercises = completed(instantiate(template)),
                meals = listOf(
                    meal("food-oats", MealType.BREAKFAST, 50.0, true), meal("food-egg-whole", MealType.BREAKFAST, 100.0, true),
                    meal("food-chicken-breast", MealType.LUNCH, 180.0, true), meal("food-brown-rice", MealType.LUNCH, rice, true),
                    meal("food-broccoli", MealType.LUNCH, 150.0, true), meal("food-salmon", MealType.DINNER, 140.0, true),
                    meal("food-sweet-potato", MealType.DINNER, 170.0, true), meal("food-whey", MealType.SNACK, 32.0, true),
                ),
                waterMl = water,
                bodyWeightKg = weight,
            )
        }

        val tomorrow = shiftDate(today, 1)
        val tomorrowPlan = DayPlan(
            date = tomorrow,
            workoutTitle = pull.title,
            exercises = instantiate(pull),
            meals = listOf(
                meal("food-whole-wheat-bread", MealType.BREAKFAST, 70.0, false), meal("food-egg-whole", MealType.BREAKFAST, 100.0, false),
                meal("food-greek-yogurt", MealType.BREAKFAST, 150.0, false), meal("food-shrimp", MealType.LUNCH, 180.0, false),
                meal("food-white-rice", MealType.LUNCH, 180.0, false), meal("food-broccoli", MealType.LUNCH, 150.0, false),
            ),
            dailyNote = "演示日：明日拉日，重点激活背阔肌。",
        )
        val base = profile.weightKg
        val historyPairs = listOf(
            history(-4, push, base + 0.8, 2200, 180.0), history(-3, legs, base + 0.6, 2500, 220.0),
            history(-2, cardio, base + 0.4, 2600, 150.0), history(-1, pull, base + 0.2, 2400, 180.0),
        )
        val days = buildMap {
            historyPairs.forEach { put(it.first, it.second) }
            put(today, todayPlan)
            put(tomorrow, tomorrowPlan)
        }
        return AppState(
            profile = profile,
            days = days,
            isOnboardingCompleted = true,
            isDemoData = true,
            favoriteFoodIds = listOf("food-chicken-breast", "food-egg-whole", "food-white-rice"),
            recentFoodIds = listOf("food-chicken-breast", "food-white-rice", "food-egg-whole", "food-oats"),
        )
    }
}

fun uid(prefix: String): String = "$prefix-${UUID.randomUUID().toString().take(8)}"

class AppRepository(private val context: Context) {
    private val stateKey = stringPreferencesKey("state_json")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val paletteKey = stringPreferencesKey("theme_palette")
    private val backgroundVersionKey = stringPreferencesKey("theme_background_version")
    private val guideSeenKey = booleanPreferencesKey("user_guide_seen")
    private val autoBackupKey = stringPreferencesKey("auto_backup_json")
    private val autoBackupAtKey = stringPreferencesKey("auto_backup_at")
    private val mutex = Mutex()

    val state: Flow<AppState?> = context.fitPulseDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { prefs -> prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() } }

    val themeMode: Flow<ThemeMode> = context.fitPulseDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { prefs -> prefs[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM }

    val themePalette: Flow<ThemePalette> = context.fitPulseDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { prefs -> prefs[paletteKey]?.let { runCatching { ThemePalette.valueOf(it) }.getOrNull() } ?: ThemePalette.JADE }

    val themeBackgroundVersion: Flow<String> = context.fitPulseDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { prefs -> prefs[backgroundVersionKey].orEmpty() }

    val guideSeen: Flow<Boolean> = context.fitPulseDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { prefs -> prefs[guideSeenKey] ?: false }

    val autoBackupAt: Flow<Long?> = context.fitPulseDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { prefs -> prefs[autoBackupAtKey]?.toLongOrNull() }

    suspend fun ensureInitialized(today: String) {
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val existing = prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() }
                if (existing == null) {
                    // 首次安装不写入演示用户数据；旧版本已有数据会因默认字段继续被识别为已完成引导。
                    val fresh = AppState(
                        profile = UserProfile(name = ""),
                        days = emptyMap(),
                        isOnboardingCompleted = false,
                        isDemoData = false,
                    )
                    prefs[stateKey] = BackupCodec.encode(fresh)
                }
                if (prefs[themeKey] == null) prefs[themeKey] = ThemeMode.SYSTEM.name
                if (prefs[paletteKey] == null) prefs[paletteKey] = ThemePalette.JADE.name
                if (prefs[backgroundVersionKey] == null) prefs[backgroundVersionKey] = ""
                if (prefs[guideSeenKey] == null) prefs[guideSeenKey] = false
            }
        }
    }

    suspend fun update(transform: (AppState) -> AppState) {
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val current = prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() }
                    ?: AppState(profile = UserProfile(name = ""), isOnboardingCompleted = false)
                val next = transform(current)
                if (next != current) {
                    // 自动备份保存“修改前”的上一状态，与界面“每次修改都会保留上一状态”的说明一致。
                    prefs[autoBackupKey] = BackupCodec.encode(current)
                    prefs[autoBackupAtKey] = System.currentTimeMillis().toString()
                    prefs[stateKey] = BackupCodec.encode(next)
                }
            }
        }
    }

    suspend fun completeOnboarding(profile: UserProfile, loadDemo: Boolean, today: String) {
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val next = if (loadDemo) SeedData.create(today, profile) else AppState(
                    profile = profile,
                    days = emptyMap(),
                    isOnboardingCompleted = true,
                    isDemoData = false,
                )
                val encoded = BackupCodec.encode(next)
                prefs[stateKey] = encoded
                prefs[autoBackupKey] = encoded
                prefs[autoBackupAtKey] = System.currentTimeMillis().toString()
            }
        }
    }

    suspend fun resetDemo(today: String) {
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val current = prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() }
                val profile = current?.profile?.takeIf { it.name.isNotBlank() } ?: UserProfile()
                val next = SeedData.create(today, profile)
                prefs[autoBackupKey] = BackupCodec.encode(current ?: next)
                prefs[autoBackupAtKey] = System.currentTimeMillis().toString()
                prefs[stateKey] = BackupCodec.encode(next)
            }
        }
    }

    suspend fun clearAllData() {
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val current = prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() } ?: AppState()
                // 清空后回到首次引导：资料与偏好一并重置为空白状态。
                val next = AppState(
                    profile = UserProfile(name = ""),
                    days = emptyMap(),
                    customExercises = emptyList(),
                    customFoods = emptyList(),
                    favoriteFoodIds = emptyList(),
                    recentFoodIds = emptyList(),
                    customWorkoutTemplates = emptyList(),
                    isOnboardingCompleted = false,
                    isDemoData = false,
                )
                val encoded = BackupCodec.encode(next)
                prefs[autoBackupKey] = BackupCodec.encode(current)
                prefs[autoBackupAtKey] = System.currentTimeMillis().toString()
                prefs[stateKey] = encoded
                prefs[themeKey] = ThemeMode.SYSTEM.name
                prefs[paletteKey] = ThemePalette.JADE.name
                prefs[backgroundVersionKey] = ""
                prefs[guideSeenKey] = false
            }
            MealPhotoStore.clear(context)
            ThemeBackgroundStore.clear(context)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.fitPulseDataStore.edit { prefs -> prefs[themeKey] = mode.name }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.fitPulseDataStore.edit { prefs -> prefs[paletteKey] = palette.name }
    }

    suspend fun setThemeBackgroundVersion(version: String) {
        context.fitPulseDataStore.edit { prefs -> prefs[backgroundVersionKey] = version }
    }

    suspend fun markUserGuideSeen() {
        context.fitPulseDataStore.edit { prefs -> prefs[guideSeenKey] = true }
    }

    suspend fun exportBackup(): String {
        var result = ""
        mutex.withLock {
            val prefs = context.fitPulseDataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.first()
            val current = prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() } ?: AppState()
            result = BackupCodec.encode(current)
        }
        return result
    }

    fun previewBackup(raw: String): BackupPreview = BackupCodec.preview(raw)

    /** 恢复最近一次自动备份（导入/清空前自动留下的那份），成功返回 true。 */
    suspend fun restoreAutoBackup(): Boolean {
        var restored = false
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val raw = prefs[autoBackupKey] ?: return@edit
                val snapshot = runCatching { BackupCodec.decode(raw) }.getOrNull() ?: return@edit
                prefs[stateKey] = BackupCodec.encode(snapshot.copy(isOnboardingCompleted = true))
                restored = true
            }
        }
        return restored
    }

    suspend fun importBackup(raw: String, merge: Boolean = false) {
        val imported = BackupCodec.decode(raw)
        mutex.withLock {
            context.fitPulseDataStore.edit { prefs ->
                val current = prefs[stateKey]?.let { runCatching { BackupCodec.decode(it) }.getOrNull() } ?: AppState()
                val next = if (merge) BackupCodec.mergeStates(current, imported) else imported.copy(isOnboardingCompleted = true)
                val encoded = BackupCodec.encode(next)
                // 导入前保留一份本地滚动副本，误覆盖时仍可恢复到导入前状态。
                prefs[autoBackupKey] = BackupCodec.encode(current)
                prefs[autoBackupAtKey] = System.currentTimeMillis().toString()
                prefs[stateKey] = encoded
            }
        }
    }
}
