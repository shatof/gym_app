package com.gymtracker.app.ui.viewmodel

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.data.model.*
import com.gymtracker.app.data.repository.GymRepository
import com.gymtracker.app.util.autoExportData
import com.gymtracker.app.widget.GymWidgetProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(
    private val repository: GymRepository,
    private val settingsManager: SettingsManager
) : ViewModel() {

    // Debounce pour les mises à jour de sets : un job par série pour qu'éditer
    // une série ne fasse pas perdre l'écriture en attente d'une autre
    private val updateSetJobs = mutableMapOf<Long, Job>()

    // Dernière version saisie de chaque série, pas encore écrite en base
    private val pendingUpdates = mutableMapOf<Long, ExerciseSet>()

    // État de la séance active
    private val _activeWorkoutId = MutableStateFlow<Long?>(null)
    val activeWorkoutId: StateFlow<Long?> = _activeWorkoutId.asStateFlow()

    private val _workoutStartTime = MutableStateFlow<Long?>(null)
    val workoutStartTime: StateFlow<Long?> = _workoutStartTime.asStateFlow()

    /**
     * Type de la séance en cours (template + nom). Sert à ne comparer les
     * performances qu'avec les séances du même type.
     */
    private val _sessionContext = MutableStateFlow(SessionContext())
    val sessionContext: StateFlow<SessionContext> = _sessionContext.asStateFlow()

    // Exercices de la séance active
    val activeWorkoutExercises: Flow<List<ExerciseWithSets>> = _activeWorkoutId
        .filterNotNull()
        .flatMapLatest { workoutId ->
            repository.getExercisesWithSetsForWorkout(workoutId)
        }

    // Historique des séances
    val allWorkouts: Flow<List<WorkoutWithExercises>> = repository.allWorkoutsWithExercises

    // Noms d'exercices pour l'autocomplétion
    val exerciseNames: Flow<List<String>> = repository.allExerciseNames

    // Templates disponibles
    val allTemplates: Flow<List<TemplateWithExercises>> = repository.allTemplatesWithExercises

    // Dossiers de séances + dernier dossier ouvert (partagé avec l'onglet Séances)
    val templateFolders: StateFlow<List<TemplateFolder>> = repository.allTemplateFolders
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val openFolderId: StateFlow<Long?> = settingsManager.lastTemplateFolderId
        .combine(templateFolders) { id, folders -> id?.takeIf { folders.any { f -> f.id == it } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun openTemplateFolder(folderId: Long?) {
        viewModelScope.launch { settingsManager.setLastTemplateFolderId(folderId) }
    }

    // Incrément de charge choisi dans les paramètres (utilisé par les boutons +/-)
    val loadIncrementKg: StateFlow<Float> = settingsManager.loadIncrementKg
        .stateIn(viewModelScope, SharingStarted.Eagerly, 1.25f)

    // Sélecteur de RIR affiché ou non
    val trackRir: StateFlow<Boolean> = settingsManager.trackRir
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // Champ mioreps affiché ou non
    val trackMiorep: StateFlow<Boolean> = settingsManager.trackMiorep
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // Bannière de record activée ou non
    private val showPrCelebration: StateFlow<Boolean> = settingsManager.showPrCelebration
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // Messages UI
    private val _uiMessage = MutableSharedFlow<String>()
    val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

    // ────────────────────────────────────────────────
    // Groupe B — Undo intelligent
    // ────────────────────────────────────────────────

    sealed class UndoBuffer {
        data class DeletedSet(val set: ExerciseSet) : UndoBuffer()
        data class DeletedExercise(val exercise: Exercise, val sets: List<ExerciseSet>) : UndoBuffer()
    }

    private var undoBuffer: UndoBuffer? = null

    private val _undoEvent = MutableSharedFlow<String>()
    val undoEvent: SharedFlow<String> = _undoEvent.asSharedFlow()

    fun undoLast() {
        val buffer = undoBuffer ?: return
        undoBuffer = null
        viewModelScope.launch {
            when (buffer) {
                is UndoBuffer.DeletedSet -> {
                    repository.insertSetDirectly(buffer.set)
                    _uiMessage.emit("Série restaurée")
                }
                is UndoBuffer.DeletedExercise -> {
                    repository.insertExerciseDirectly(buffer.exercise)
                    buffer.sets.forEach { repository.insertSetDirectly(it) }
                    _uiMessage.emit("\"${buffer.exercise.name}\" restauré")
                }
            }
        }
    }

    // ────────────────────────────────────────────────
    // Groupe A — PR events
    // ────────────────────────────────────────────────

    private val _prEvent = MutableSharedFlow<PrEvent>()
    val prEvent: SharedFlow<PrEvent> = _prEvent.asSharedFlow()

    /** Exercices dont le PR a déjà été annoncé dans la séance courante */
    private val announcedPRs = mutableSetOf<String>()

    // ────────────────────────────────────────────────
    // Suggestions de progression (par exerciceId)
    // ────────────────────────────────────────────────

    private val _loadSuggestions = MutableStateFlow<Map<Long, LoadSuggestion>>(emptyMap())
    val loadSuggestions: StateFlow<Map<Long, LoadSuggestion>> = _loadSuggestions.asStateFlow()

    /**
     * Cache des suggestions : elles ne dépendent que des séances passées, donc
     * inutile de réinterroger la base à chaque frappe pendant la séance.
     * Clé = nom de l'exercice + pas de charge + type de séance.
     */
    private val suggestionCache = mutableMapOf<String, LoadSuggestion?>()

    // ────────────────────────────────────────────────
    // Groupe A — stats hebdomadaires
    // ────────────────────────────────────────────────

    private val _weeklyStats = MutableStateFlow<WeeklyStats?>(null)
    val weeklyStats: StateFlow<WeeklyStats?> = _weeklyStats.asStateFlow()

    // Séance abandonnée détectée au démarrage
    private val _staleWorkoutWarning = MutableStateFlow(false)
    val staleWorkoutWarning: StateFlow<Boolean> = _staleWorkoutWarning.asStateFlow()

    fun dismissStaleWarning() {
        _staleWorkoutWarning.value = false
    }

    fun resetWorkoutStartTime() {
        _workoutStartTime.value = System.currentTimeMillis()
        _staleWorkoutWarning.value = false
    }

    init {
        // Vérifier s'il y a une séance en cours au démarrage
        viewModelScope.launch {
            val staleHours = settingsManager.staleWorkoutHours.first()
            repository.getActiveWorkout()?.let { workout ->
                _activeWorkoutId.value = workout.id
                _workoutStartTime.value = workout.date
                _sessionContext.value = SessionContext(workout.id, workout.templateId, workout.name)
                val ageHours = (System.currentTimeMillis() - workout.date) / 3_600_000L
                if (ageHours >= staleHours) {
                    _staleWorkoutWarning.value = true
                }
            }
            _weeklyStats.value = repository.getWeeklyStats()
        }

        // Recalculer les suggestions quand la liste d'exercices, le type de séance
        // ou le pas de charge change (pas à chaque édition de série)
        viewModelScope.launch {
            combine(
                activeWorkoutExercises
                    .map { list -> list.map { it.exercise.id to it.exercise.name } }
                    .distinctUntilChanged(),
                _sessionContext,
                loadIncrementKg,
                trackRir
            ) { exercises, context, increment, useRir ->
                SuggestionInputs(exercises, context, increment, useRir)
            }
                .collectLatest { (exercises, context, increment, useRir) ->
                    if (exercises.isEmpty()) {
                        _loadSuggestions.value = emptyMap()
                        return@collectLatest
                    }
                    val suggestions = mutableMapOf<Long, LoadSuggestion>()
                    exercises.forEach { (exerciseId, name) ->
                        val key = "$name|$increment|${context.templateId}|${context.name}|$useRir"
                        val suggestion = if (suggestionCache.containsKey(key)) {
                            suggestionCache[key]
                        } else {
                            repository.getLoadSuggestion(name, increment, context, useRir)
                                .also { suggestionCache[key] = it }
                        }
                        suggestion?.let { suggestions[exerciseId] = it }
                    }
                    _loadSuggestions.value = suggestions
                }
        }
    }

    // === Gestion des séances ===

    fun startWorkout() {
        viewModelScope.launch {
            val workoutId = repository.createWorkout()
            _activeWorkoutId.value = workoutId
            _workoutStartTime.value = System.currentTimeMillis()
            _sessionContext.value = repository.getSessionContext(workoutId)
            announcedPRs.clear()
            suggestionCache.clear()
        }
    }

    fun startWorkoutFromTemplate(templateId: Long) {
        viewModelScope.launch {
            try {
                val workoutId = repository.createWorkoutFromTemplate(templateId)
                _activeWorkoutId.value = workoutId
                _workoutStartTime.value = System.currentTimeMillis()
                _sessionContext.value = repository.getSessionContext(workoutId)
                announcedPRs.clear()
                suggestionCache.clear()
                _uiMessage.emit("Séance démarrée")
            } catch (e: Exception) {
                _uiMessage.emit("Erreur: ${e.message}")
            }
        }
    }

    fun finishWorkout(notes: String = "", context: Context? = null) {
        viewModelScope.launch {
            _activeWorkoutId.value?.let { workoutId ->
                flushPendingSetUpdates()
                val duration = _workoutStartTime.value?.let {
                    ((System.currentTimeMillis() - it) / 60000).toInt()
                } ?: 0
                repository.completeWorkout(workoutId, duration, notes)
                _activeWorkoutId.value = null
                _workoutStartTime.value = null
                _sessionContext.value = SessionContext()
                announcedPRs.clear()
                suggestionCache.clear()
                _loadSuggestions.value = emptyMap()
                _uiMessage.emit("Séance terminée ! Durée: $duration minutes")
                _weeklyStats.value = repository.getWeeklyStats()

                // Export automatique silencieux
                context?.let {
                    autoExportData(
                        context = it,
                        repository = repository,
                        onSuccess = { },
                        onError = { }
                    )
                    // Rafraîchir le widget
                    val manager = AppWidgetManager.getInstance(it)
                    val ids = manager.getAppWidgetIds(ComponentName(it, GymWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        GymWidgetProvider().onUpdate(it, manager, ids)
                    }
                }
            }
        }
    }

    fun cancelWorkout() {
        viewModelScope.launch {
            _activeWorkoutId.value?.let { workoutId ->
                updateSetJobs.values.forEach { it.cancel() }
                updateSetJobs.clear()
                pendingUpdates.clear()
                repository.deleteWorkoutById(workoutId)
                _activeWorkoutId.value = null
                _workoutStartTime.value = null
                _sessionContext.value = SessionContext()
                announcedPRs.clear()
                suggestionCache.clear()
                _loadSuggestions.value = emptyMap()
                _uiMessage.emit("Séance annulée")
            }
        }
    }

    fun deleteWorkout(workout: Workout) {
        viewModelScope.launch {
            repository.deleteWorkout(workout)
            _uiMessage.emit("Séance supprimée")
        }
    }

    fun updateWorkoutHistory(workout: Workout, updatedSets: List<ExerciseSet>) {
        viewModelScope.launch {
            repository.updateWorkout(workout)
            updatedSets.forEach { set -> repository.updateSet(set) }
            _uiMessage.emit("Séance modifiée")
        }
    }

    // === Gestion des exercices ===

    fun addExercise(name: String, restTimeSeconds: Int = 90) {
        viewModelScope.launch {
            _activeWorkoutId.value?.let { workoutId ->
                val exerciseId = repository.addExercise(workoutId, name, restTimeSeconds)
                // Reprendre les dernières valeurs de la dernière séance du même type
                val lastSet = repository.getLastSetValuesForExercise(name, _sessionContext.value)
                repository.addSet(
                    exerciseId = exerciseId,
                    reps = lastSet?.reps ?: 0,
                    weight = lastSet?.weight ?: 0f,
                    miorep = lastSet?.miorep,
                    rir = lastSet?.rir
                )
            }
        }
    }

    fun deleteExercise(exerciseWithSets: ExerciseWithSets) {
        undoBuffer = UndoBuffer.DeletedExercise(exerciseWithSets.exercise, exerciseWithSets.sets)
        viewModelScope.launch {
            repository.deleteExercise(exerciseWithSets.exercise)
            _undoEvent.emit("\"${exerciseWithSets.exercise.name}\" supprimé")
        }
    }

    // === Gestion des séries ===

    fun addSet(exerciseId: Long, copyLastSet: Boolean = true) {
        viewModelScope.launch {
            val sets = repository.getSetsForExercise(exerciseId).first()
            // La dernière saisie peut ne pas être encore écrite (debounce)
            val lastSet = sets.lastOrNull()?.let { pendingUpdates[it.id] ?: it }
            if (copyLastSet && lastSet != null) {
                repository.addSet(
                    exerciseId = exerciseId,
                    reps = lastSet.reps,
                    weight = lastSet.weight,
                    miorep = lastSet.miorep,
                    rir = lastSet.rir
                )
            } else {
                repository.addSet(exerciseId)
            }
        }
    }

    /**
     * Modifie un champ d'une série.
     *
     * On part de la version en attente d'écriture si elle existe : deux champs
     * modifiés coup sur coup (reps puis RIR) se cumulent. Avant, chaque champ
     * repartait de la dernière version en base et écrasait la modification
     * précédente encore non écrite — c'est ce qui faisait perdre des RIR.
     */
    fun editSet(set: ExerciseSet, edit: SetEdit) {
        val base = pendingUpdates[set.id] ?: set
        updateSet(edit.applyTo(base))
    }

    /**
     * Écriture différée d'une série. Chaque série a son propre job : éditer
     * rapidement deux séries ne fait plus perdre la première modification.
     */
    private fun updateSet(set: ExerciseSet) {
        pendingUpdates[set.id] = set
        updateSetJobs.remove(set.id)?.cancel()
        updateSetJobs[set.id] = viewModelScope.launch {
            delay(300)
            pendingUpdates.remove(set.id)?.let { repository.updateSetFields(it) }
            updateSetJobs.remove(set.id)
        }
    }

    /** Force l'écriture immédiate de toutes les séries en attente. */
    private suspend fun flushPendingSetUpdates() {
        updateSetJobs.values.forEach { it.cancel() }
        updateSetJobs.clear()
        val pending = pendingUpdates.values.toList()
        pendingUpdates.clear()
        pending.forEach { repository.updateSetFields(it) }
    }

    fun updateSetValues(setId: Long, reps: Int, weight: Float, miorep: Int?) {
        viewModelScope.launch { repository.updateSetValues(setId, reps, weight, miorep) }
    }

    fun toggleSetCompletion(setId: Long, completed: Boolean) {
        viewModelScope.launch {
            // Écrire d'abord les valeurs en attente pour cette série : sinon
            // valider juste après avoir tapé un poids pouvait perdre la saisie
            pendingUpdates.remove(setId)?.let {
                updateSetJobs.remove(setId)?.cancel()
                repository.updateSetFields(it)
            }
            repository.toggleSetCompletion(setId, completed)
        }
    }

    fun deleteSet(set: ExerciseSet) {
        undoBuffer = UndoBuffer.DeletedSet(set)
        viewModelScope.launch {
            repository.deleteSet(set)
            _undoEvent.emit("Série ${set.setNumber} supprimée")
        }
    }

    /** Applique la charge suggérée à toutes les séries non validées de l'exercice. */
    fun applySuggestedWeight(exerciseWithSets: ExerciseWithSets, weight: Float, reps: Int?) {
        viewModelScope.launch {
            exerciseWithSets.sets.filterNot { it.isCompleted }.forEach { set ->
                // Conserver un RIR ou des mioreps saisis juste avant
                updateSetJobs.remove(set.id)?.cancel()
                val current = pendingUpdates.remove(set.id) ?: set
                repository.updateSetFields(
                    current.copy(
                        reps = reps?.takeIf { it > 0 } ?: current.reps,
                        weight = weight
                    )
                )
            }
            _uiMessage.emit("Charge appliquée : ${formatKg(weight)} kg")
        }
    }

    // ────────────────────────────────────────────────
    // Groupe A — détection de PR
    // ────────────────────────────────────────────────

    /**
     * Vérifie si [weight]/[reps]/[miorep] constitue un nouveau record pour [exerciseName]
     * et émet un [PrEvent] si oui. Chaque exercice n'annonce qu'un seul PR par séance.
     */
    fun checkAndEmitPR(exerciseName: String, weight: Float, reps: Int, miorep: Int?) {
        if (!showPrCelebration.value || exerciseName in announcedPRs || weight <= 0f) return
        viewModelScope.launch {
            val historicalMaxWeight = repository.getMaxWeightForExercise(exerciseName)
            val historicalMax1RM = repository.getBest1RMForExercise(exerciseName)
            val current1RM = calculate1RM(weight, reps, miorep)
            when {
                historicalMaxWeight > 0f && weight > historicalMaxWeight -> {
                    announcedPRs.add(exerciseName)
                    _prEvent.emit(PrEvent(exerciseName, PrType.WEIGHT, weight, historicalMaxWeight))
                }
                historicalMax1RM > 0f && current1RM > historicalMax1RM -> {
                    announcedPRs.add(exerciseName)
                    _prEvent.emit(PrEvent(exerciseName, PrType.ONE_RM, current1RM, historicalMax1RM))
                }
            }
        }
    }

    /** Entrées du calcul des suggestions */
    private data class SuggestionInputs(
        val exercises: List<Pair<Long, String>>,
        val context: SessionContext,
        val increment: Float,
        val useRir: Boolean
    )

    // Factory
    companion object {
        fun provideFactory(repository: GymRepository, settingsManager: SettingsManager): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return WorkoutViewModel(repository, settingsManager) as T
                }
            }
        }
    }
}
