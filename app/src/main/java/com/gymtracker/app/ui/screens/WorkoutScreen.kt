package com.gymtracker.app.ui.screens

import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.data.model.PrEvent
import com.gymtracker.app.data.model.PrType
import com.gymtracker.app.data.model.TemplateFolder
import com.gymtracker.app.data.model.TemplateWithExercises
import com.gymtracker.app.data.model.WeeklyStats
import com.gymtracker.app.ui.components.*
import com.gymtracker.app.ui.theme.*
import com.gymtracker.app.ui.viewmodel.WorkoutViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel,
    settingsManager: SettingsManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeWorkoutId by viewModel.activeWorkoutId.collectAsState()
    val workoutStartTime by viewModel.workoutStartTime.collectAsState()
    val exercises by viewModel.activeWorkoutExercises.collectAsState(initial = emptyList())
    val exerciseNames by viewModel.exerciseNames.collectAsState(initial = emptyList())
    val templates by viewModel.allTemplates.collectAsState(initial = emptyList())
    val templateFolders by viewModel.templateFolders.collectAsState()
    val openFolderId by viewModel.openFolderId.collectAsState()
    val loadSuggestions by viewModel.loadSuggestions.collectAsState()
    val weeklyStats by viewModel.weeklyStats.collectAsState()
    val trackRir by viewModel.trackRir.collectAsState()
    val trackMiorep by viewModel.trackMiorep.collectAsState()
    val loadIncrementKg by viewModel.loadIncrementKg.collectAsState()

    // Texte et image d'accueil personnalisés
    val welcomeText by settingsManager.welcomeText.collectAsState(initial = SettingsManager.DEFAULT_WELCOME_TEXT)
    val welcomeImageUri by settingsManager.welcomeImageUri.collectAsState(initial = null)

    // Objectifs configurables
    val weeklySessionsGoal by settingsManager.weeklySessionsGoal.collectAsState(initial = 4)
    val weeklyMinutesGoal by settingsManager.weeklyMinutesGoal.collectAsState(initial = 120)

    // Personnalisation (réglages par appareil)
    val showWeeklyGoals by settingsManager.showWeeklyGoals.collectAsState(initial = true)
    val showSuggestions by settingsManager.showSuggestions.collectAsState(initial = true)
    val plateCalculatorEnabled by settingsManager.plateCalculatorEnabled.collectAsState(initial = true)
    val barWeightKg by settingsManager.barWeightKg.collectAsState(initial = 20f)
    val restTimerEnabled by settingsManager.restTimerEnabled.collectAsState(initial = true)
    val restTimerSound by settingsManager.restTimerSound.collectAsState(initial = true)
    val restTimerVibration by settingsManager.restTimerVibration.collectAsState(initial = true)
    val defaultRestSeconds by settingsManager.defaultRestSeconds.collectAsState(initial = 180)
    // Raccourcis du dialogue « Nouvel exercice » : la liste réglée dans Réglages
    // (elle était ignorée, le dialogue montrait toujours la liste d'origine)
    val commonExercises by settingsManager.commonExercises.collectAsState(initial = SettingsManager.DEFAULT_EXERCISES)

    // Séance abandonnée détectée
    val staleWorkoutWarning by viewModel.staleWorkoutWarning.collectAsState()

    var showAddExerciseDialog by remember { mutableStateOf(false) }
    var showFinishDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showTemplateSelectionDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    var workoutNotes by remember { mutableStateOf("") }

    // Timer de repos (exercice + série qui l'a déclenché)
    var restTimerState by remember { mutableStateOf<RestTimerState?>(null) }

    // Cocher une autre série déplace simplement le repos : on ne coupe le timer
    // que si la série décochée est bien celle qui l'a déclenché.
    val stopRestTimerFor: (Long) -> Unit = { setId ->
        if (restTimerState?.setId == setId) {
            restTimerState = null
            com.gymtracker.app.service.RestTimerService.stopTimer(context)
        }
    }
    val stopRestTimer: () -> Unit = {
        restTimerState = null
        com.gymtracker.app.service.RestTimerService.stopTimer(context)
    }

    // ── Groupe A : PR celebration ──────────────────────────────────────
    var currentPREvent by remember { mutableStateOf<PrEvent?>(null) }
    LaunchedEffect(Unit) {
        viewModel.prEvent.collect { event ->
            currentPREvent = event
        }
    }
    LaunchedEffect(currentPREvent) {
        if (currentPREvent != null) {
            delay(4500)
            currentPREvent = null
        }
    }
    // ──────────────────────────────────────────────────────────────────

    // Couleurs pour les groupes de superset
    val supersetColors = SupersetColors

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (activeWorkoutId != null) "Séance en cours" else "Séance",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (activeWorkoutId != null) {
                            WorkoutTimer(startTime = workoutStartTime)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Background,
                    titleContentColor = OnBackground
                ),
                actions = {
                    if (activeWorkoutId != null) {
                        IconButton(onClick = { showNotesDialog = true }) {
                            Icon(
                                Icons.Default.NoteAdd,
                                contentDescription = "Ajouter une note",
                                tint = if (workoutNotes.isNotBlank()) Primary else OnSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (activeWorkoutId != null) {
                ExtendedFloatingActionButton(
                    onClick = { showFinishDialog = true },
                    containerColor = Completed,
                    contentColor = OnCompleted
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Terminer")
                }
            }
        },
        containerColor = Background
    ) { paddingValues ->

        Box(modifier = Modifier.fillMaxSize()) {

            if (activeWorkoutId == null) {
                // ── Mode Aujourd'hui (écran d'accueil enrichi) ───────────────────
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        // Image ou icône
                        if (welcomeImageUri != null) {
                            Image(
                                painter = rememberAsyncImagePainter(
                                    ImageRequest.Builder(context)
                                        .data(Uri.parse(welcomeImageUri))
                                        .crossfade(true)
                                        .build()
                                ),
                                contentDescription = "Image d'accueil",
                                modifier = Modifier.size(120.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                Icons.Default.FitnessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(80.dp),
                                tint = Primary
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = welcomeText,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Sélectionne une séance ou\ncommence une séance libre",
                            style = MaterialTheme.typography.bodyLarge,
                            color = OnSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        if (templates.isNotEmpty()) {
                            Button(
                                onClick = { showTemplateSelectionDialog = true },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                                shape = MaterialTheme.shapes.large
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Choisir une séance", style = MaterialTheme.typography.titleMedium)
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedButton(
                                onClick = { viewModel.startWorkout() },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = MaterialTheme.shapes.large
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Séance libre", style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.startWorkout() },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                                shape = MaterialTheme.shapes.large
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Commencer la séance", style = MaterialTheme.typography.titleMedium)
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "Crée des séances toutes faites dans \"Séances\"\npour gagner du temps",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        // ── Objectifs de la semaine ──────────────────────────
                        weeklyStats?.takeIf { showWeeklyGoals }?.let { stats ->
                            Spacer(modifier = Modifier.height(24.dp))
                            WeeklyGoalsCard(
                                stats = stats.copy(
                                    sessionsGoal = weeklySessionsGoal,
                                    minutesGoal = weeklyMinutesGoal
                                )
                            )
                        }
                    }
                }

            } else {
                // ── Séance active ─────────────────────────────────────────────
                val groupedExercises by remember {
                    derivedStateOf {
                        val result = mutableListOf<List<com.gymtracker.app.data.model.ExerciseWithSets>>()
                        val processed = mutableSetOf<Long>()
                        exercises.forEach { exercise ->
                            if (exercise.exercise.id !in processed) {
                                val supersetGroupId = exercise.exercise.supersetGroupId
                                if (supersetGroupId != null) {
                                    val supersetExercises = exercises.filter {
                                        it.exercise.supersetGroupId == supersetGroupId
                                    }
                                    result.add(supersetExercises)
                                    supersetExercises.forEach { processed.add(it.exercise.id) }
                                } else {
                                    result.add(listOf(exercise))
                                    processed.add(exercise.exercise.id)
                                }
                            }
                        }
                        result
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    groupedExercises.forEach { exerciseGroup ->
                        item(key = exerciseGroup.map { it.exercise.id }.joinToString(",")) {
                            if (exerciseGroup.size > 1) {
                                val supersetGroupId = exerciseGroup.first().exercise.supersetGroupId
                                val supersetColor = supersetGroupId?.let { groupId ->
                                    supersetColors.getOrNull((groupId - 1) % supersetColors.size)
                                }

                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Link, contentDescription = null,
                                            tint = supersetColor ?: Primary, modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "SUPERSET",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = supersetColor ?: Primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        exerciseGroup.forEach { exerciseWithSets ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                ExerciseCard(
                                                    exerciseWithSets = exerciseWithSets,
                                                    onAddSet = { viewModel.addSet(exerciseWithSets.exercise.id) },
                                                    onDeleteExercise = { viewModel.deleteExercise(exerciseWithSets) },
                                                    onSetEdited = { set, edit -> viewModel.editSet(set, edit) },
                                                    onSetCompleted = { setId, completed ->
                                                        viewModel.toggleSetCompletion(setId, completed)
                                                        if (completed) {
                                                            exerciseWithSets.sets.find { it.id == setId }?.let { set ->
                                                                viewModel.checkAndEmitPR(exerciseWithSets.exercise.name, set.weight, set.reps, set.miorep)
                                                            }
                                                        }
                                                    },
                                                    onDeleteSet = { viewModel.deleteSet(it) },
                                                    onRestTimerStart = { setId, seconds ->
                                                        if (restTimerEnabled) {
                                                            restTimerState = RestTimerState(exerciseWithSets.exercise.id, setId, seconds)
                                                        }
                                                    },
                                                    onRestTimerStop = stopRestTimerFor,
                                                    supersetColor = supersetColor,
                                                    isCompactMode = true,
                                                    loadIncrementKg = loadIncrementKg,
                                                    showPlateCalculator = plateCalculatorEnabled,
                                                    defaultBarWeightKg = barWeightKg
                                                )
                                            }
                                        }
                                    }

                                    val activeTimerExercise = exerciseGroup.find { it.exercise.id == restTimerState?.exerciseId }
                                    if (activeTimerExercise != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        RestTimer(
                                            totalSeconds = restTimerState!!.seconds,
                                            timerKey = restTimerState!!.setId,
                                            playSound = restTimerSound,
                                            vibrate = restTimerVibration,
                                            onDismiss = { restTimerState = null }
                                        )
                                    }
                                }
                            } else {
                                val exerciseWithSets = exerciseGroup.first()
                                val supersetColor = exerciseWithSets.exercise.supersetGroupId?.let { groupId ->
                                    supersetColors.getOrNull((groupId - 1) % supersetColors.size)
                                }

                                Column {
                                    ExerciseCard(
                                        exerciseWithSets = exerciseWithSets,
                                        onAddSet = { viewModel.addSet(exerciseWithSets.exercise.id) },
                                        onDeleteExercise = { viewModel.deleteExercise(exerciseWithSets) },
                                        onSetEdited = { set, edit -> viewModel.editSet(set, edit) },
                                        onSetCompleted = { setId, completed ->
                                            viewModel.toggleSetCompletion(setId, completed)
                                            if (completed) {
                                                exerciseWithSets.sets.find { it.id == setId }?.let { set ->
                                                    viewModel.checkAndEmitPR(exerciseWithSets.exercise.name, set.weight, set.reps, set.miorep)
                                                }
                                            }
                                        },
                                        onDeleteSet = { viewModel.deleteSet(it) },
                                        onRestTimerStart = { setId, seconds ->
                                            if (restTimerEnabled) {
                                                restTimerState = RestTimerState(exerciseWithSets.exercise.id, setId, seconds)
                                            }
                                        },
                                        onRestTimerStop = stopRestTimerFor,
                                        supersetColor = supersetColor,
                                        loadSuggestion = loadSuggestions[exerciseWithSets.exercise.id]?.takeIf { showSuggestions },
                                        showRir = trackRir,
                                        showMiorep = trackMiorep,
                                        loadIncrementKg = loadIncrementKg,
                                        onApplySuggestion = { weight, reps ->
                                            viewModel.applySuggestedWeight(exerciseWithSets, weight, reps)
                                        },
                                        activeRestTimerSetId = restTimerState
                                            ?.takeIf { it.exerciseId == exerciseWithSets.exercise.id }
                                            ?.setId,
                                        showPlateCalculator = plateCalculatorEnabled,
                                        defaultBarWeightKg = barWeightKg,
                                        restTimerContent = {
                                            RestTimer(
                                                totalSeconds = restTimerState?.seconds ?: 0,
                                                timerKey = restTimerState?.setId ?: -1L,
                                                playSound = restTimerSound,
                                                vibrate = restTimerVibration,
                                                onDismiss = { restTimerState = null }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        AddExerciseButton(onClick = { showAddExerciseDialog = true })
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        OutlinedButton(
                            onClick = { showCancelDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            )
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Annuler la séance")
                        }
                    }

                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }

            // ── Bannière PR (overlay, uniquement pendant une séance) ─────────
            AnimatedVisibility(
                visible = currentPREvent != null && activeWorkoutId != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = paddingValues.calculateTopPadding() + 8.dp,
                        start = 16.dp, end = 16.dp
                    )
            ) {
                currentPREvent?.let { event ->
                    PRCelebrationBanner(event = event, onDismiss = { currentPREvent = null })
                }
            }
        }
    }

    // ── Dialogs ──────────────────────────────────────────────────────────

    if (showAddExerciseDialog) {
        AddExerciseDialog(
            onDismiss = { showAddExerciseDialog = false },
            onConfirm = { name, restTimeSeconds ->
                viewModel.addExercise(name, restTimeSeconds)
                showAddExerciseDialog = false
            },
            existingExerciseNames = exerciseNames,
            commonExercises = commonExercises,
            defaultRestSeconds = defaultRestSeconds
        )
    }

    if (showFinishDialog) {
        val completedSets = exercises.sumOf { ex -> ex.sets.count { it.isCompleted } }
        val totalSets = exercises.sumOf { it.sets.size }
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("Terminer la séance ?") },
            text = {
                Column {
                    Text("Résumé de votre séance :")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("• ${exercises.size} exercice(s)")
                    Text("• $completedSets/$totalSets série(s) complétée(s)")
                    if (workoutNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.StickyNote2,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Note ajoutée", color = Primary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinishDialog = false
                        stopRestTimer()
                        viewModel.finishWorkout(workoutNotes, context)
                        workoutNotes = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Completed)
                ) { Text("Terminer") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) { Text("Continuer") }
            }
        )
    }

    if (showNotesDialog) {
        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            title = { Text("Note de séance") },
            text = {
                OutlinedTextField(
                    value = workoutNotes,
                    onValueChange = { workoutNotes = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                    placeholder = { Text("Ex: Douleur au dos, fatigue, bonne forme...") },
                    maxLines = 5
                )
            },
            confirmButton = {
                Button(onClick = { showNotesDialog = false }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { workoutNotes = ""; showNotesDialog = false }) { Text("Effacer") }
            }
        )
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Annuler la séance ?", color = MaterialTheme.colorScheme.error) },
            text = { Text("Cette action supprimera définitivement la séance en cours et toutes les données saisies. Cette action est irréversible.") },
            confirmButton = {
                Button(
                    onClick = {
                        stopRestTimer()
                        viewModel.cancelWorkout()
                        showCancelDialog = false
                        workoutNotes = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Annuler la séance") }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Continuer") }
            }
        )
    }

    if (showTemplateSelectionDialog) {
        TemplateSelectionDialog(
            templates = templates,
            folders = templateFolders,
            openFolderId = openFolderId,
            onOpenFolder = { viewModel.openTemplateFolder(it) },
            onDismiss = { showTemplateSelectionDialog = false },
            onTemplateSelected = { templateId ->
                viewModel.startWorkoutFromTemplate(templateId)
                showTemplateSelectionDialog = false
            }
        )
    }

    // ── Dialogue séance abandonnée ────────────────────────────────────
    if (staleWorkoutWarning) {
        val ageHours = workoutStartTime?.let {
            ((System.currentTimeMillis() - it) / 3_600_000L).toInt()
        } ?: 0

        AlertDialog(
            onDismissRequest = { viewModel.dismissStaleWarning() },
            title = { Text("Séance de ${ageHours}h détectée") },
            text = {
                Text("Une séance a été laissée ouverte depuis $ageHours heure(s). Que veux-tu faire ?")
            },
            confirmButton = {
                TextButton(onClick = {
                    stopRestTimer()
                    viewModel.finishWorkout(context = context)
                    viewModel.dismissStaleWarning()
                }) {
                    Text("Terminer", color = Primary)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        stopRestTimer()
                        viewModel.cancelWorkout()
                        viewModel.dismissStaleWarning()
                    }) {
                        Text("Annuler la séance", color = Error)
                    }
                    TextButton(onClick = { viewModel.resetWorkoutStartTime() }) {
                        Text("Reprendre")
                    }
                }
            }
        )
    }
}

/** Timer de repos en cours : la série [setId] de l'exercice [exerciseId] l'a déclenché. */
private data class RestTimerState(
    val exerciseId: Long,
    val setId: Long,
    val seconds: Int
)

// ── Bannière de célébration PR ────────────────────────────────────────────

@Composable
private fun PRCelebrationBanner(event: PrEvent, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Completed),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = OnCompleted,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Nouveau record !",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = OnCompleted
                )
                val detail = if (event.type == PrType.WEIGHT) {
                    val prev = formatPRValue(event.previousValue)
                    val next = formatPRValue(event.newValue)
                    "${event.exerciseName} — $next kg (précédent : $prev kg)"
                } else {
                    val prev = formatPRValue(event.previousValue)
                    val next = formatPRValue(event.newValue)
                    "${event.exerciseName} — 1RM : $next kg (précédent : $prev)"
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = OnCompleted)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Fermer", tint = OnCompleted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

private fun formatPRValue(value: Float): String =
    if (value == value.toInt().toFloat()) value.toInt().toString()
    else String.format("%.1f", value).replace(",", ".")

// ── Objectifs de la semaine (Mode Aujourd'hui) ───────────────────────────

@Composable
private fun WeeklyGoalsCard(stats: WeeklyStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = Primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cette semaine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Séances
            WeeklyGoalRow(
                icon = Icons.Default.FitnessCenter,
                label = "Séances",
                current = stats.sessionsCount,
                goal = stats.sessionsGoal,
                unit = ""
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Temps
            WeeklyGoalRow(
                icon = Icons.Default.Timer,
                label = "Temps",
                current = stats.totalMinutes,
                goal = stats.minutesGoal,
                unit = " min"
            )

            if (stats.totalVolumeKg > 0f) {
                Spacer(modifier = Modifier.height(8.dp))
                val volumeDisplay = if (stats.totalVolumeKg >= 1000f)
                    "${String.format("%.1f", stats.totalVolumeKg / 1000f)} t"
                else
                    "${stats.totalVolumeKg.toInt()} kg"
                Text(
                    "Volume total : $volumeDisplay",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WeeklyGoalRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    current: Int,
    goal: Int,
    unit: String
) {
    val progress = (current.toFloat() / goal).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (progress >= 1f) Completed else OnSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                Text(
                    "$current/$goal$unit",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (progress >= 1f) Completed else OnSurface
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = if (progress >= 1f) Completed else Primary,
                trackColor = SurfaceVariant
            )
        }
    }
}

// ── Sélection de template ─────────────────────────────────────────────────

@Composable
private fun TemplateSelectionDialog(
    templates: List<TemplateWithExercises>,
    folders: List<TemplateFolder>,
    openFolderId: Long?,
    onOpenFolder: (Long?) -> Unit,
    onDismiss: () -> Unit,
    onTemplateSelected: (Long) -> Unit
) {
    // Le dernier dossier ouvert est rouvert directement
    val openFolder = folders.find { it.id == openFolderId }
    val visibleTemplates = templates.filter { it.template.folderId == openFolder?.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        // Fond uni pour que les cartes de séance s'en détachent
        containerColor = Surface,
        tonalElevation = 0.dp,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (openFolder != null) {
                    IconButton(onClick = { onOpenFolder(null) }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Tous les dossiers")
                    }
                }
                Text(openFolder?.name ?: "Choisir une séance")
            }
        },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (openFolder == null) {
                    items(folders, key = { "folder-${it.id}" }) { folder ->
                        TemplateFolderCard(
                            folder = folder,
                            templateCount = templates.count { it.template.folderId == folder.id },
                            onClick = { onOpenFolder(folder.id) },
                            containerColor = SurfaceVariant
                        )
                    }
                } else if (visibleTemplates.isEmpty()) {
                    item {
                        Text(
                            text = "Aucune séance dans ce dossier",
                            color = OnSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                }
                items(visibleTemplates, key = { it.template.id }) { templateWithExercises ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTemplateSelected(templateWithExercises.template.id) },
                        colors = CardDefaults.cardColors(containerColor = SurfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = templateWithExercises.template.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${templateWithExercises.exercises.size} exercice(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Primary
                            )
                            if (templateWithExercises.exercises.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = templateWithExercises.exercises.joinToString(", ") { it.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
