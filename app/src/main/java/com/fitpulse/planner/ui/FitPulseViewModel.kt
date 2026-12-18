package com.fitpulse.planner.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fitpulse.planner.AppInfo
import com.fitpulse.planner.data.AppRepository
import com.fitpulse.planner.data.BackupPreview
import com.fitpulse.planner.data.CLOUD_FOOD_ID_PREFIX
import com.fitpulse.planner.data.CloudFoodConfigStore
import com.fitpulse.planner.data.CloudFoodException
import com.fitpulse.planner.data.CloudFoodRecognizer
import com.fitpulse.planner.data.CloudFoodSettings
import com.fitpulse.planner.data.CloudRecognitionState
import com.fitpulse.planner.data.Library
import com.fitpulse.planner.data.MealPhotoStore
import com.fitpulse.planner.data.SeedData
import com.fitpulse.planner.data.ThemeBackgroundStore
import com.fitpulse.planner.data.UpdateAsset
import com.fitpulse.planner.data.UpdateCheckException
import com.fitpulse.planner.data.UpdateChecker
import com.fitpulse.planner.data.UpdateDownloader
import com.fitpulse.planner.data.UpdateRelease
import com.fitpulse.planner.data.normalizeFoodName
import com.fitpulse.planner.data.uid
import com.fitpulse.planner.domain.WorkoutSummary
import com.fitpulse.planner.domain.emptyDay
import com.fitpulse.planner.domain.findPersonalRecord
import com.fitpulse.planner.domain.formatDurationMinutes
import com.fitpulse.planner.domain.formatWeight
import com.fitpulse.planner.domain.shiftDate
import com.fitpulse.planner.domain.summarizeDayWorkout
import com.fitpulse.planner.domain.todayIso
import com.fitpulse.planner.domain.workoutDurationMinutes
import com.fitpulse.planner.model.AppState
import com.fitpulse.planner.model.DayPlan
import com.fitpulse.planner.model.ExerciseLibraryItem
import com.fitpulse.planner.model.FoodCategory
import com.fitpulse.planner.model.FoodLibraryItem
import com.fitpulse.planner.model.MealEntry
import com.fitpulse.planner.model.MealPortion
import com.fitpulse.planner.model.MealType
import com.fitpulse.planner.model.MuscleGroup
import com.fitpulse.planner.model.PlannedExercise
import com.fitpulse.planner.model.TemplateExercise
import com.fitpulse.planner.model.TemplateSet
import com.fitpulse.planner.model.ThemeMode
import com.fitpulse.planner.model.UserProfile
import com.fitpulse.planner.model.WeightUnit
import com.fitpulse.planner.model.WorkoutSet
import com.fitpulse.planner.model.WorkoutTemplate
import com.fitpulse.planner.model.shortLabel
import com.fitpulse.planner.rest.RestTimerNotifications
import com.fitpulse.planner.rest.RestTimerScheduler
import com.fitpulse.planner.rest.RestTimerSnapshot
import com.fitpulse.planner.rest.RestTimerStore
import com.fitpulse.planner.model.ThemePalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RestTimerUi(
    val active: Boolean = false,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val running: Boolean = false,
    val endAtMillis: Long = 0L,
    val exerciseName: String = "",
    val exerciseId: String = "",
    val date: String = "",
)

sealed interface UndoState {
    val description: String
    data class RemovedMeal(val date: String, val index: Int, val meal: MealEntry) : UndoState {
        override val description: String = "已移除 ${meal.name}"
    }
    data class RemovedSet(val date: String, val exerciseId: String, val index: Int, val set: WorkoutSet) : UndoState {
        override val description: String = "已移除 1 组训练"
    }
    data class RemovedExercise(val date: String, val index: Int, val exercise: PlannedExercise) : UndoState {
        override val description: String = "已移除 ${exercise.name}"
    }
}

private data class SelectionState(
    val selectedDate: String = todayIso(),
    val today: String = todayIso(),
    val includePlannedInSummary: Boolean = false,
)

data class FitPulseUiState(
    val app: AppState = AppState(),
    val selectedDate: String = todayIso(),
    val today: String = todayIso(),
    val includePlannedInSummary: Boolean = false,
    val restTimer: RestTimerUi = RestTimerUi(),
    val undo: UndoState? = null,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val release: UpdateRelease, val asset: UpdateAsset?) : UpdateUiState
    data class Downloading(val percent: Int?) : UpdateUiState
    data class ReadyToInstall(val release: UpdateRelease) : UpdateUiState
    data class NeedsPermission(val release: UpdateRelease) : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Failed(val message: String, val releaseUrl: String? = null) : UpdateUiState
}

class FitPulseViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val timerStore = RestTimerStore(application)
    private val _selection = MutableStateFlow(SelectionState())
    private val _restTimer = MutableStateFlow(RestTimerUi())
    private val _undo = MutableStateFlow<UndoState?>(null)
    private val _ready = MutableStateFlow(false)
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    private val cloudFoodStore = CloudFoodConfigStore(application)
    private val cloudFoodRecognizer = CloudFoodRecognizer()
    private var cloudRecognitionJob: Job? = null
    private var autoRecognizedUri: Uri? = null
    private val _cloudRecognition = MutableStateFlow<CloudRecognitionState>(CloudRecognitionState.Idle)
    private val _themePalette = MutableStateFlow(ThemePalette.JADE)
    private val _themeBackgroundVersion = MutableStateFlow("")
    private val _guideSeen = MutableStateFlow(false)
    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)

    val cloudSettings: StateFlow<CloudFoodSettings> = cloudFoodStore.settings
    val cloudRecognition: StateFlow<CloudRecognitionState> = _cloudRecognition

    val ready: StateFlow<Boolean> = _ready
    val events: SharedFlow<String> = _events
    val themeMode: StateFlow<ThemeMode> = repository.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)
    val themePalette: StateFlow<ThemePalette> = _themePalette
    val themeBackgroundVersion: StateFlow<String> = _themeBackgroundVersion
    val guideSeen: StateFlow<Boolean> = _guideSeen
    val updateState: StateFlow<UpdateUiState> = _updateState
    val autoBackupAt = repository.autoBackupAt

    val uiState: StateFlow<FitPulseUiState> = combine(
        repository.state.filterNotNull(), _selection, _restTimer, _undo,
    ) { app, selection, timer, undo ->
        FitPulseUiState(
            app = app,
            selectedDate = selection.selectedDate,
            today = selection.today,
            includePlannedInSummary = selection.includePlannedInSummary,
            restTimer = timer,
            undo = undo,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, FitPulseUiState())

    init {
        restoreTimerState()
        viewModelScope.launch {
            repository.ensureInitialized(_selection.value.today)
            _themePalette.value = repository.themePalette.first()
            _themeBackgroundVersion.value = repository.themeBackgroundVersion.first()
            _guideSeen.value = repository.guideSeen.first()
            _ready.value = true
            refreshToday()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(250)
                val timer = _restTimer.value
                if (!timer.active || !timer.running) continue
                val remaining = remainingFor(timer.endAtMillis)
                if (remaining != timer.remainingSeconds) {
                    _restTimer.value = timer.copy(remainingSeconds = remaining)
                }
                if (remaining == 0) {
                    // 保留系统闹钟，由通知接收器负责响铃、震动并更新持久状态。
                    _restTimer.value = _restTimer.value.copy(running = false, remainingSeconds = 0)
                }
            }
        }
    }

    private fun restoreTimerState() {
        val saved = timerStore.read() ?: return
        val remaining = if (saved.running) remainingFor(saved.endAtMillis) else saved.remainingSeconds
        _restTimer.value = saved.toUi(remaining)
        if (saved.running && saved.endAtMillis > System.currentTimeMillis()) {
            RestTimerScheduler.schedule(getApplication(), saved.endAtMillis)
            RestTimerNotifications.showOngoing(getApplication(), saved)
        } else if (saved.running) {
            timerStore.save(saved.copy(running = false, remainingSeconds = 0))
        }
    }

    fun refreshToday() {
        val newToday = todayIso()
        val old = _selection.value
        if (newToday == old.today) return
        _selection.value = old.copy(
            today = newToday,
            selectedDate = if (old.selectedDate == old.today) newToday else old.selectedDate,
        )
    }

    fun selectDate(date: String) { _selection.value = _selection.value.copy(selectedDate = date); _undo.value = null }
    fun previousDate() { selectDate(shiftDate(_selection.value.selectedDate, -1)) }
    fun nextDate() { selectDate(shiftDate(_selection.value.selectedDate, 1)) }
    fun goToday() { selectDate(_selection.value.today) }
    fun toggleIncludePlanned() {
        val selection = _selection.value
        _selection.value = selection.copy(includePlannedInSummary = !selection.includePlannedInSummary)
    }

    private fun updateDay(transform: (DayPlan) -> DayPlan) {
        val date = _selection.value.selectedDate
        viewModelScope.launch { updateDayForDate(date, transform) }
    }

    private suspend fun updateDayForDate(date: String, transform: (DayPlan) -> DayPlan) {
        repository.update { app ->
            val current = app.days[date] ?: emptyDay(date)
            app.copy(days = app.days + (date to transform(current)))
        }
    }

    fun updateWorkoutTitle(value: String) = updateDay { it.copy(workoutTitle = value.take(80)) }
    fun updateDailyNote(value: String) = updateDay { it.copy(dailyNote = value.take(2000)) }

    fun applyTemplate(templateId: String) {
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            repository.update { app ->
                val template = (Library.templates + app.customWorkoutTemplates).firstOrNull { it.id == templateId }
                    ?: return@update app
                val current = app.days[date] ?: emptyDay(date)
                val updated = current.copy(
                    workoutTitle = template.title,
                    exercises = SeedData.instantiate(template, app.customExercises),
                    workoutStartedAt = null,
                    workoutFinishedAt = null,
                )
                app.copy(days = app.days + (date to updated))
            }
        }
    }

    fun saveCurrentWorkoutAsTemplate(title: String) {
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isBlank()) return
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            var savedCount = 0
            repository.update { app ->
                val day = app.days[date]
                if (day == null || day.exercises.isEmpty()) return@update app
                val template = WorkoutTemplate(
                    id = uid("tpl-custom"),
                    title = cleanTitle,
                    subtitle = "由当前训练保存 · ${day.exercises.size} 个动作",
                    tags = day.exercises.map { it.muscleGroup }.distinct(),
                    exercises = day.exercises.map { exercise ->
                        TemplateExercise(
                            exerciseId = exercise.exerciseId,
                            restSeconds = exercise.restSeconds.coerceIn(10, 600),
                            sets = exercise.sets.map { TemplateSet(it.weightKg, it.reps) },
                            restEnabled = exercise.restEnabled,
                        )
                    },
                )
                savedCount = day.exercises.size
                app.copy(customWorkoutTemplates = (app.customWorkoutTemplates + template).takeLast(50))
            }
            if (savedCount > 0) {
                _events.tryEmit("已保存自定义模板「$cleanTitle」（$savedCount 个动作）")
            } else {
                _events.tryEmit("当前日期还没有训练动作，无法保存为模板")
            }
        }
    }

    fun deleteCustomTemplate(templateId: String) {
        viewModelScope.launch {
            var removed = false
            repository.update { app ->
                val next = app.customWorkoutTemplates.filterNot { it.id == templateId }
                if (next.size == app.customWorkoutTemplates.size) return@update app
                removed = true
                app.copy(customWorkoutTemplates = next)
            }
            if (removed) _events.tryEmit("已删除自定义模板")
        }
    }

    fun copyYesterdayWorkout() {
        val date = _selection.value.selectedDate
        val yesterday = shiftDate(date, -1)
        viewModelScope.launch {
            repository.update { app ->
                val source = app.days[yesterday] ?: return@update app
                if (source.exercises.isEmpty()) return@update app
                val current = app.days[date] ?: emptyDay(date)
                val cloned = source.exercises.map { ex ->
                    ex.copy(id = uid("pex"), sets = ex.sets.map { it.copy(id = uid("set"), completed = false) })
                }
                val updated = current.copy(
                    workoutTitle = source.workoutTitle,
                    exercises = cloned,
                    workoutStartedAt = null,
                    workoutFinishedAt = null,
                )
                app.copy(days = app.days + (date to updated))
            }
        }
    }

    fun addExercise(exercise: ExerciseLibraryItem, setCount: Int, weightKg: Double, reps: Int) {
        val planned = PlannedExercise(
            id = uid("pex"), exerciseId = exercise.id, name = exercise.name, muscleGroup = exercise.muscleGroup,
            equipment = exercise.equipment, caloriesPerSet = exercise.caloriesPerSet, isCardio = exercise.isCardio,
            restSeconds = 90,
            sets = List(setCount.coerceIn(1, 12)) { WorkoutSet(uid("set"), weightKg.coerceIn(0.0, 2000.0), reps.coerceIn(0, 10000)) },
        )
        updateDay { it.copy(exercises = it.exercises + planned, workoutFinishedAt = null) }
    }

    fun addCustomExercise(
        name: String, group: MuscleGroup, equipment: String, caloriesPerSet: Int, isCardio: Boolean,
        setCount: Int, weightKg: Double, reps: Int,
    ) {
        val item = ExerciseLibraryItem(
            id = uid("custom-ex"), name = name.trim().take(60), englishName = "", muscleGroup = group,
            equipment = equipment.trim().take(30).ifBlank { "自重" }, caloriesPerSet = caloriesPerSet.coerceIn(1, 500),
            isCardio = isCardio, isCustom = true,
        )
        val planned = PlannedExercise(
            uid("pex"), item.id, item.name, item.muscleGroup, item.equipment, item.caloriesPerSet,
            isCardio = item.isCardio, restSeconds = 90,
            sets = List(setCount.coerceIn(1, 12)) { WorkoutSet(uid("set"), weightKg.coerceIn(0.0, 2000.0), reps.coerceIn(0, 10000)) },
        )
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            repository.update { app ->
                val day = app.days[date] ?: emptyDay(date)
                app.copy(
                    customExercises = app.customExercises + item,
                    days = app.days + (date to day.copy(exercises = day.exercises + planned, workoutFinishedAt = null)),
                )
            }
        }
    }

    fun toggleSet(exerciseId: String, setId: String) {
        val date = _selection.value.selectedDate
        val app = uiState.value.app
        val currentDay = app.days[date] ?: emptyDay(date)
        val currentExercise = currentDay.exercises.firstOrNull { it.id == exerciseId }
        val targetSet = currentExercise?.sets?.firstOrNull { it.id == setId }
        val willComplete = targetSet != null && !targetSet.completed
        if (currentExercise == null || targetSet == null) return
        val updatedDay = currentDay.copy(
            exercises = currentDay.exercises.map { ex ->
                if (ex.id != exerciseId) ex else ex.copy(
                    sets = ex.sets.map { set -> if (set.id == setId) set.copy(completed = !set.completed) else set },
                )
            },
            workoutStartedAt = if (willComplete) currentDay.workoutStartedAt ?: System.currentTimeMillis() else currentDay.workoutStartedAt,
            workoutFinishedAt = null,
        )
        val oldRecord = findPersonalRecord(app.days, currentExercise.exerciseId, excludeDate = date)
        viewModelScope.launch {
            updateDayForDate(date) { updatedDay }
            if (willComplete) {
                val newRecord = findPersonalRecord(app.days + (date to updatedDay), currentExercise.exerciseId)
                val improved = newRecord.estimatedOneRepMaxKg > oldRecord.estimatedOneRepMaxKg ||
                    newRecord.bestWeightKg > oldRecord.bestWeightKg ||
                    newRecord.bestSetVolumeKg > oldRecord.bestSetVolumeKg
                if (improved) _events.tryEmit("刷新个人纪录：${currentExercise.name} · 估算 1RM ${formatWeight(newRecord.estimatedOneRepMaxKg.toDouble(), app.profile.weightUnit)}")
                if (currentExercise.restEnabled) {
                    startRestTimer(currentExercise.restSeconds, currentExercise.name, currentExercise.id, date)
                }
            }
        }
    }

    fun updateSetWeight(exerciseId: String, setId: String, weightKg: Double) = updateDay { day ->
        day.copy(exercises = day.exercises.map { ex ->
            if (ex.id != exerciseId) ex else ex.copy(sets = ex.sets.map { set -> if (set.id == setId) set.copy(weightKg = weightKg.coerceIn(0.0, 2000.0)) else set })
        }, workoutFinishedAt = null)
    }

    fun updateSetReps(exerciseId: String, setId: String, reps: Int) = updateDay { day ->
        day.copy(exercises = day.exercises.map { ex ->
            if (ex.id != exerciseId) ex else ex.copy(sets = ex.sets.map { set -> if (set.id == setId) set.copy(reps = reps.coerceIn(0, 10000)) else set })
        }, workoutFinishedAt = null)
    }

    fun updateRestSeconds(exerciseId: String, seconds: Int) = updateDay { day ->
        day.copy(exercises = day.exercises.map { ex ->
            if (ex.id == exerciseId) ex.copy(restSeconds = seconds.coerceIn(10, 600)) else ex
        })
    }

    fun updateRestSettings(exerciseId: String, enabled: Boolean, seconds: Int) = updateDay { day ->
        day.copy(exercises = day.exercises.map { ex ->
            if (ex.id == exerciseId) {
                ex.copy(restEnabled = enabled, restSeconds = seconds.coerceIn(10, 600))
            } else {
                ex
            }
        })
    }

    fun addSet(exerciseId: String) = updateDay { day ->
        day.copy(exercises = day.exercises.map { ex ->
            if (ex.id != exerciseId) ex else {
                val last = ex.sets.lastOrNull()
                ex.copy(sets = ex.sets + WorkoutSet(uid("set"), last?.weightKg ?: 0.0, last?.reps ?: 10))
            }
        }, workoutFinishedAt = null)
    }

    fun removeSet(exerciseId: String, setId: String) {
        val date = _selection.value.selectedDate
        val day = uiState.value.app.days[date] ?: return
        val exercise = day.exercises.firstOrNull { it.id == exerciseId } ?: return
        val index = exercise.sets.indexOfFirst { it.id == setId }
        if (index < 0) return
        _undo.value = UndoState.RemovedSet(date, exerciseId, index, exercise.sets[index])
        updateDay { current -> current.copy(exercises = current.exercises.map { ex -> if (ex.id == exerciseId) ex.copy(sets = ex.sets.filterNot { it.id == setId }) else ex }) }
    }

    fun removeExercise(exerciseId: String) {
        val date = _selection.value.selectedDate
        val day = uiState.value.app.days[date] ?: return
        val index = day.exercises.indexOfFirst { it.id == exerciseId }
        if (index < 0) return
        _undo.value = UndoState.RemovedExercise(date, index, day.exercises[index])
        updateDay { current -> current.copy(exercises = current.exercises.filterNot { it.id == exerciseId }) }
    }

    fun moveExercise(exerciseId: String, delta: Int) = updateDay { day ->
        val list = day.exercises.toMutableList()
        val index = list.indexOfFirst { it.id == exerciseId }
        val target = index + delta
        if (index >= 0 && target in list.indices) { val item = list.removeAt(index); list.add(target, item) }
        day.copy(exercises = list)
    }

    fun finishWorkout() {
        val date = _selection.value.selectedDate
        val day = uiState.value.app.days[date] ?: return
        val started = day.workoutStartedAt ?: return
        if (day.exercises.none { ex -> ex.sets.any { it.completed } }) return
        val now = maxOf(System.currentTimeMillis(), started + 60_000L)
        val finished = day.copy(workoutFinishedAt = now)
        viewModelScope.launch {
            updateDayForDate(date) { finished }
            val summary: WorkoutSummary = summarizeDayWorkout(finished.exercises)
            val duration = workoutDurationMinutes(finished) ?: 1
            val weightUnit = uiState.value.app.profile.weightUnit
            _events.tryEmit("训练完成：${summary.completedSets} 组 · 容量 ${formatWeight(summary.completedVolumeKg.toDouble(), weightUnit)} · 用时 ${formatDurationMinutes(duration)}")
        }
    }

    fun addFood(food: FoodLibraryItem, mealType: MealType, grams: Double) {
        val entry = MealEntry(
            uid("meal"), food.id, food.name, mealType, grams.coerceIn(0.0, 10000.0), food.caloriesPer100g,
            food.proteinPer100g, food.carbsPer100g, food.fatPer100g, false,
        )
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            repository.update { app ->
                val day = app.days[date] ?: emptyDay(date)
                val recent = (listOf(food.id) + app.recentFoodIds.filterNot { it == food.id }).take(12)
                app.copy(recentFoodIds = recent, days = app.days + (date to day.copy(meals = day.meals + entry)))
            }
        }
    }

    fun recordPhotoMeal(uri: Uri, mealType: MealType, portions: List<MealPortion>, consumed: Boolean) {
        val validPortions = portions.mapNotNull { portion ->
            val grams = portion.grams.takeIf { it.isFinite() && it in 0.1..10000.0 } ?: return@mapNotNull null
            portion.copy(grams = grams)
        }
        if (validPortions.isEmpty()) {
            _events.tryEmit("请先选择至少一种食物并填写有效份量")
            return
        }
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            val app = getApplication<Application>()
            val fileName = MealPhotoStore.saveFromUri(app, uri)
            if (fileName == null) {
                MealPhotoStore.clearCaptureCache(app)
                _events.tryEmit("照片保存失败，请重新拍照或选图")
                return@launch
            }
            val entries = validPortions.map { portion ->
                val food = portion.food
                MealEntry(
                    id = uid("meal"), foodId = food.id, name = food.name, mealType = mealType,
                    grams = portion.grams, caloriesPer100g = food.caloriesPer100g,
                    proteinPer100g = food.proteinPer100g, carbsPer100g = food.carbsPer100g,
                    fatPer100g = food.fatPer100g, consumed = consumed,
                    photoFile = fileName, photoEstimated = true,
                )
            }
            repository.update { state ->
                val day = state.days[date] ?: emptyDay(date)
                val newIds = validPortions.map { it.food.id }
                val recent = (newIds + state.recentFoodIds.filterNot { it in newIds }).distinct().take(12)
                val cloudPortions = validPortions.map { it.food }.filter { it.id.startsWith(CLOUD_FOOD_ID_PREFIX) }
                state.copy(
                    recentFoodIds = recent,
                    customFoods = if (cloudPortions.isEmpty()) state.customFoods else mergeCloudFoods(state.customFoods, cloudPortions),
                    days = state.days + (date to day.copy(meals = day.meals + entries)),
                )
            }
            MealPhotoStore.clearCaptureCache(app)
            _events.tryEmit("已记录${mealType.shortLabel}：${entries.size} 项食物，照片已保存")
        }
    }

    private fun mergeCloudFoods(existing: List<FoodLibraryItem>, incoming: List<FoodLibraryItem>): List<FoodLibraryItem> {
        val incomingNames = incoming.map { normalizeFoodName(it.name) }.toSet()
        val kept = existing.filter { food ->
            !food.id.startsWith(CLOUD_FOOD_ID_PREFIX) || normalizeFoodName(food.name) !in incomingNames
        }
        return (kept + incoming.distinctBy { it.id }).distinctBy { it.id }
    }

    fun saveCloudSettings(
        baseUrl: String,
        model: String,
        apiKey: String,
        consentAccepted: Boolean,
        enabled: Boolean,
    ): Result<Unit> {
        val result = cloudFoodStore.save(baseUrl, model, apiKey, enabled, consentAccepted)
        result.onSuccess {
            resetCloudRecognition()
            _events.tryEmit(if (enabled) "云端识别配置已保存并启用" else "云端识别配置已保存（未启用）")
        }.onFailure {
            _events.tryEmit(it.message ?: "保存云端识别配置失败")
        }
        return result
    }

    fun clearCloudApiKey() {
        cloudFoodStore.clearApiKey()
        resetCloudRecognition()
        _events.tryEmit("已清除 API Key，云端识别已停用")
    }

    fun maybeAutoRecognize(uri: Uri) {
        if (autoRecognizedUri == uri) return
        autoRecognizedUri = uri
        if (!cloudSettings.value.isReady) return
        recognizeFood(uri, force = true)
    }

    fun recognizeFood(uri: Uri, force: Boolean = false) {
        if (!force && _cloudRecognition.value is CloudRecognitionState.Loading) return
        val settings = cloudSettings.value
        if (!settings.isReady) {
            _cloudRecognition.value = CloudRecognitionState.Error(
                when {
                    !settings.isConfigured -> "请先在“我的 → 云端识别”填写接口地址、模型名称与 API Key"
                    !settings.consentAccepted -> "请先在“我的 → 云端识别”确认照片上传与费用提示"
                    else -> "请先在“我的 → 云端识别”开启云端识别"
                },
            )
            return
        }
        val config = cloudFoodStore.runtimeConfig()
        if (config == null) {
            _cloudRecognition.value = CloudRecognitionState.Error("API Key 读取失败，请重新填写后再试")
            return
        }
        cloudRecognitionJob?.cancel()
        _cloudRecognition.value = CloudRecognitionState.Loading
        cloudRecognitionJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val bytes = MealPhotoStore.encodeForCloud(app, uri)
            if (bytes == null) {
                _cloudRecognition.value = CloudRecognitionState.Error("照片读取失败，请重新拍照或选图")
                return@launch
            }
            try {
                val result = cloudFoodRecognizer.recognize(config, bytes)
                if (isActive) _cloudRecognition.value = CloudRecognitionState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudFoodException) {
                _cloudRecognition.value = CloudRecognitionState.Error(e.message ?: "云端识别失败，请稍后重试")
            } catch (e: Exception) {
                _cloudRecognition.value = CloudRecognitionState.Error("云端识别失败，请稍后重试")
            }
        }
    }

    fun resetCloudRecognition() {
        cloudRecognitionJob?.cancel()
        cloudRecognitionJob = null
        autoRecognizedUri = null
        if (_cloudRecognition.value != CloudRecognitionState.Idle) {
            _cloudRecognition.value = CloudRecognitionState.Idle
        }
    }
    fun toggleFoodFavorite(foodId: String) {
        viewModelScope.launch {
            repository.update { app ->
                app.copy(
                    favoriteFoodIds = if (foodId in app.favoriteFoodIds) app.favoriteFoodIds - foodId
                    else (app.favoriteFoodIds + foodId).distinct().takeLast(40),
                )
            }
        }
    }

    fun addCustomFood(
        name: String, category: FoodCategory, grams: Double, calories: Double, protein: Double, carbs: Double, fat: Double,
        mealType: MealType,
    ) {
        val item = FoodLibraryItem(
            id = uid("custom-food"), name = name.trim().take(60), category = category,
            caloriesPer100g = calories.coerceIn(0.0, 10000.0), proteinPer100g = protein.coerceIn(0.0, 1000.0),
            carbsPer100g = carbs.coerceIn(0.0, 1000.0), fatPer100g = fat.coerceIn(0.0, 1000.0),
            defaultServingG = grams.coerceIn(1.0, 5000.0), isCustom = true,
        )
        val entry = MealEntry(uid("meal"), item.id, item.name, mealType, grams.coerceIn(0.0, 10000.0), item.caloriesPer100g, item.proteinPer100g, item.carbsPer100g, item.fatPer100g)
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            repository.update { app ->
                val day = app.days[date] ?: emptyDay(date)
                val recent = (listOf(item.id) + app.recentFoodIds.filterNot { it == item.id }).take(12)
                app.copy(customFoods = app.customFoods + item, recentFoodIds = recent, days = app.days + (date to day.copy(meals = day.meals + entry)))
            }
        }
    }

    fun toggleMealConsumed(mealId: String) = updateDay { day -> day.copy(meals = day.meals.map { if (it.id == mealId) it.copy(consumed = !it.consumed) else it }) }
    fun updateMealGrams(mealId: String, grams: Double) = updateDay { day -> day.copy(meals = day.meals.map { if (it.id == mealId) it.copy(grams = grams.coerceIn(0.0, 10000.0)) else it }) }

    fun removeMeal(mealId: String) {
        val date = _selection.value.selectedDate
        val day = uiState.value.app.days[date] ?: return
        val index = day.meals.indexOfFirst { it.id == mealId }
        if (index < 0) return
        _undo.value = UndoState.RemovedMeal(date, index, day.meals[index])
        updateDay { current -> current.copy(meals = current.meals.filterNot { it.id == mealId }) }
    }

    fun undoLastRemoval() {
        val undo = _undo.value ?: return
        _undo.value = null
        when (undo) {
            is UndoState.RemovedMeal -> viewModelScope.launch {
                updateDayForDate(undo.date) { day ->
                    if (day.meals.any { it.id == undo.meal.id }) day else {
                        val list = day.meals.toMutableList()
                        list.add(undo.index.coerceIn(0, list.size), undo.meal)
                        day.copy(meals = list)
                    }
                }
            }
            is UndoState.RemovedSet -> viewModelScope.launch {
                updateDayForDate(undo.date) { day ->
                    day.copy(exercises = day.exercises.map { ex ->
                        if (ex.id != undo.exerciseId || ex.sets.any { it.id == undo.set.id }) ex else {
                            val list = ex.sets.toMutableList()
                            list.add(undo.index.coerceIn(0, list.size), undo.set)
                            ex.copy(sets = list)
                        }
                    })
                }
            }
            is UndoState.RemovedExercise -> viewModelScope.launch {
                updateDayForDate(undo.date) { day ->
                    if (day.exercises.any { it.id == undo.exercise.id }) day else {
                        val list = day.exercises.toMutableList()
                        list.add(undo.index.coerceIn(0, list.size), undo.exercise)
                        day.copy(exercises = list)
                    }
                }
            }
        }
    }

    fun dismissUndo() { _undo.value = null }

    fun markMealTypeDone(type: MealType) = updateDay { day -> day.copy(meals = day.meals.map { if (it.mealType == type) it.copy(consumed = true) else it }) }

    fun copyYesterdayMeals() {
        val date = _selection.value.selectedDate
        val yesterday = shiftDate(date, -1)
        viewModelScope.launch {
            repository.update { app ->
                val source = app.days[yesterday] ?: return@update app
                if (source.meals.isEmpty()) return@update app
                val day = app.days[date] ?: emptyDay(date)
                val cloned = source.meals.map { it.copy(id = uid("meal"), consumed = false) }
                app.copy(days = app.days + (date to day.copy(meals = cloned)))
            }
        }
    }

    fun adjustWater(deltaMl: Int) = updateDay { it.copy(waterMl = (it.waterMl + deltaMl).coerceAtLeast(0)) }

    fun setBodyWeight(weightKg: Double?) {
        val value = weightKg?.takeIf { it.isFinite() }?.coerceIn(20.0, 400.0)
        val date = _selection.value.selectedDate
        viewModelScope.launch {
            repository.update { app ->
                val day = app.days[date] ?: emptyDay(date)
                val updated = app.copy(days = app.days + (date to day.copy(bodyWeightKg = value)))
                if (date == _selection.value.today && value != null) updated.copy(profile = app.profile.copy(weightKg = value)) else updated
            }
        }
    }

    fun setBodyMeasurements(waistCm: Double?, hipCm: Double?, chestCm: Double?, bodyFatPercent: Double?) {
        fun clean(value: Double?, range: ClosedFloatingPointRange<Double>) =
            value?.takeIf { it.isFinite() }?.coerceIn(range)
        val waist = clean(waistCm, 30.0..250.0)
        val hip = clean(hipCm, 30.0..250.0)
        val chest = clean(chestCm, 30.0..250.0)
        val fat = clean(bodyFatPercent, 2.0..75.0)
        updateDay { it.copy(waistCm = waist, hipCm = hip, chestCm = chest, bodyFatPercent = fat) }
    }

    fun saveProfile(profile: UserProfile) {
        viewModelScope.launch { repository.update { it.copy(profile = profile) } }
    }

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch { repository.update { it.copy(profile = it.profile.copy(weightUnit = unit)) } }
    }

    fun completeOnboarding(profile: UserProfile, loadDemo: Boolean) {
        viewModelScope.launch {
            repository.completeOnboarding(profile, loadDemo, _selection.value.today)
            _selection.value = SelectionState()
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            cloudFoodStore.clear()
            resetCloudRecognition()
            _undo.value = null
            _selection.value = SelectionState()
            _themePalette.value = ThemePalette.JADE
            _themeBackgroundVersion.value = ""
            _guideSeen.value = false
            _updateState.value = UpdateUiState.Idle
            _events.tryEmit("已清空本机记录、云端配置、主题背景与照片，并保留上一次自动备份")
        }
    }

    fun resetDemo() {
        viewModelScope.launch {
            repository.resetDemo(_selection.value.today)
            _undo.value = null
            _selection.value = SelectionState()
            _events.tryEmit("演示数据已载入，可在“我的 > 数据与备份”清空")
        }
    }

    fun restoreAutoBackupAsync() {
        viewModelScope.launch {
            val restored = repository.restoreAutoBackup()
            _undo.value = null
            _selection.value = SelectionState()
            _events.tryEmit(if (restored) "已恢复上一次自动备份" else "没有可恢复的自动备份")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        _themePalette.value = palette
        viewModelScope.launch { repository.setThemePalette(palette) }
    }

    fun setThemeBackground(uri: Uri) {
        viewModelScope.launch {
            val saved = ThemeBackgroundStore.saveFromUri(getApplication(), uri)
            if (saved) {
                val version = System.currentTimeMillis().toString()
                _themeBackgroundVersion.value = version
                repository.setThemeBackgroundVersion(version)
                _events.tryEmit("自定义背景已保存，仅保存在本机")
            } else {
                _events.tryEmit("背景图片读取失败，请换一张较小的图片重试")
            }
        }
    }

    fun clearThemeBackground() {
        ThemeBackgroundStore.clear(getApplication())
        _themeBackgroundVersion.value = ""
        viewModelScope.launch {
            repository.setThemeBackgroundVersion("")
            _events.tryEmit("已移除自定义背景")
        }
    }

    fun markUserGuideSeen() {
        if (_guideSeen.value) return
        _guideSeen.value = true
        viewModelScope.launch { repository.markUserGuideSeen() }
    }

    fun checkForUpdates() {
        if (_updateState.value is UpdateUiState.Checking || _updateState.value is UpdateUiState.Downloading) return
        _updateState.value = UpdateUiState.Checking
        viewModelScope.launch {
            try {
                val release = UpdateChecker.checkLatest()
                val newer = UpdateChecker.isNewerVersion(release.displayVersion, AppInfo.VERSION_NAME)
                _updateState.value = if (newer) {
                    UpdateUiState.Available(release, UpdateChecker.selectApkAsset(release))
                } else {
                    UpdateUiState.UpToDate(AppInfo.VERSION_NAME)
                }
            } catch (error: UpdateCheckException) {
                _updateState.value = UpdateUiState.Failed(error.message ?: "检查更新失败，请稍后重试")
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _updateState.value = UpdateUiState.Failed("检查更新失败，请稍后重试")
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val available = _updateState.value as? UpdateUiState.Available ?: return
        val asset = available.asset
        if (asset == null) {
            openReleasePage(available.release.htmlUrl)
            return
        }
        if (_updateState.value is UpdateUiState.Downloading) return
        _updateState.value = UpdateUiState.Downloading(null)
        viewModelScope.launch {
            try {
                val apk = UpdateDownloader.download(getApplication(), asset) { percent ->
                    _updateState.value = if (percent == null) {
                        UpdateUiState.Downloading(null)
                    } else {
                        UpdateUiState.Downloading(percent)
                    }
                }
                when (UpdateDownloader.launchInstaller(getApplication(), apk)) {
                    com.fitpulse.planner.data.InstallLaunchResult.LAUNCHED -> _updateState.value = UpdateUiState.ReadyToInstall(available.release)
                    com.fitpulse.planner.data.InstallLaunchResult.NEEDS_PERMISSION -> _updateState.value = UpdateUiState.NeedsPermission(available.release)
                    com.fitpulse.planner.data.InstallLaunchResult.FAILED -> _updateState.value = UpdateUiState.Failed("无法打开系统安装器，请稍后重试", available.release.htmlUrl)
                }
            } catch (error: UpdateCheckException) {
                _updateState.value = UpdateUiState.Failed(error.message ?: "更新下载失败，请稍后重试", available.release.htmlUrl)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _updateState.value = UpdateUiState.Failed("更新下载失败，请稍后重试", available.release.htmlUrl)
            }
        }
    }

    fun continueInstallDownloadedUpdate() {
        val release = when (val state = _updateState.value) {
            is UpdateUiState.NeedsPermission -> state.release
            is UpdateUiState.ReadyToInstall -> state.release
            else -> return
        }
        val apk = UpdateDownloader.downloadedFile(getApplication())
        when (UpdateDownloader.launchInstaller(getApplication(), apk)) {
            com.fitpulse.planner.data.InstallLaunchResult.LAUNCHED -> _updateState.value = UpdateUiState.ReadyToInstall(release)
            com.fitpulse.planner.data.InstallLaunchResult.NEEDS_PERMISSION -> _updateState.value = UpdateUiState.NeedsPermission(release)
            com.fitpulse.planner.data.InstallLaunchResult.FAILED -> _updateState.value = UpdateUiState.Failed("找不到已下载的安装包，请重新下载", release.htmlUrl)
        }
    }

    fun openReleasePage(url: String? = null) {
        val target = url?.takeIf { it.startsWith("https://") } ?: AppInfo.githubReleasesUrl
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            getApplication<Application>().startActivity(intent)
        }.onFailure { _events.tryEmit("无法打开浏览器，请手动访问 $target") }
    }

    fun cycleTheme() {
        val next = when (themeMode.value) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
    }

    suspend fun exportBackup(): String = repository.exportBackup()
    fun previewBackup(raw: String): Result<BackupPreview> = runCatching { repository.previewBackup(raw) }
    fun importBackup(raw: String, merge: Boolean) {
        viewModelScope.launch {
            val result = runCatching { repository.importBackup(raw, merge) }
            _selection.value = SelectionState()
            _events.tryEmit(
                if (result.isSuccess) (if (merge) "已完成合并导入" else "已完成覆盖导入")
                else "导入失败：${result.exceptionOrNull()?.message ?: "文件格式不正确"}",
            )
        }
    }

    fun startRestTimer(seconds: Int, exerciseName: String, exerciseId: String = "", date: String = _selection.value.selectedDate) {
        val safe = seconds.coerceIn(10, 600)
        val endAt = System.currentTimeMillis() + safe * 1000L
        val snapshot = RestTimerSnapshot(
            active = true,
            totalSeconds = safe,
            remainingSeconds = safe,
            running = true,
            endAtMillis = endAt,
            exerciseName = exerciseName,
            exerciseId = exerciseId,
            date = date,
        )
        timerStore.save(snapshot)
        RestTimerNotifications.showOngoing(getApplication(), snapshot)
        RestTimerScheduler.schedule(getApplication(), endAt)
        _restTimer.value = snapshot.toUi(safe)
    }

    fun toggleRestTimer() {
        val timer = _restTimer.value
        if (!timer.active) return
        val app = getApplication<Application>()
        if (timer.running) {
            val remaining = remainingFor(timer.endAtMillis)
            val snapshot = timer.toSnapshot().copy(running = false, remainingSeconds = remaining)
            timerStore.save(snapshot)
            RestTimerScheduler.cancel(app)
            RestTimerNotifications.cancelOngoing(app)
            _restTimer.value = snapshot.toUi(remaining)
        } else {
            val remaining = if (timer.remainingSeconds > 0) timer.remainingSeconds else timer.totalSeconds
            val endAt = System.currentTimeMillis() + remaining * 1000L
            val snapshot = timer.toSnapshot().copy(running = true, remainingSeconds = remaining, endAtMillis = endAt)
            timerStore.save(snapshot)
            RestTimerNotifications.showOngoing(app, snapshot)
            RestTimerScheduler.schedule(app, endAt)
            _restTimer.value = snapshot.toUi(remaining)
        }
    }

    fun extendRestTimer(seconds: Int = 30) {
        val timer = _restTimer.value
        if (!timer.active) return
        val newRemaining = timer.remainingSeconds + seconds
        val endAt = if (timer.running) System.currentTimeMillis() + newRemaining * 1000L else timer.endAtMillis
        val snapshot = timer.toSnapshot().copy(remainingSeconds = newRemaining, endAtMillis = endAt)
        timerStore.save(snapshot)
        if (timer.running) {
            RestTimerScheduler.schedule(getApplication(), endAt)
            RestTimerNotifications.showOngoing(getApplication(), snapshot)
        }
        _restTimer.value = snapshot.toUi(newRemaining)
    }

    fun dismissRestTimer() {
        val app = getApplication<Application>()
        timerStore.clear()
        RestTimerScheduler.cancel(app)
        RestTimerNotifications.cancelAll(app)
        _restTimer.value = RestTimerUi()
    }

    private fun remainingFor(endAtMillis: Long): Int =
        ((endAtMillis - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)

    private fun RestTimerSnapshot.toUi(remaining: Int) = RestTimerUi(
        active = active,
        totalSeconds = totalSeconds,
        remainingSeconds = remaining.coerceAtLeast(0),
        running = running && remaining > 0,
        endAtMillis = endAtMillis,
        exerciseName = exerciseName,
        exerciseId = exerciseId,
        date = date,
    )

    private fun RestTimerUi.toSnapshot() = RestTimerSnapshot(
        active = active,
        totalSeconds = totalSeconds,
        remainingSeconds = remainingSeconds,
        running = running,
        endAtMillis = endAtMillis,
        exerciseName = exerciseName,
        exerciseId = exerciseId,
        date = date,
    )
}