package com.gymtracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.gymtracker.app.ui.theme.*
import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.util.ExerciseNameCheck
import com.gymtracker.app.util.ExerciseNames
import com.gymtracker.app.util.ExerciseSuggestion

/**
 * Dialog pour ajouter un nouvel exercice
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun AddExerciseDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, restTimeSeconds: Int) -> Unit,
    existingExerciseNames: List<String>,
    commonExercises: List<String> = com.gymtracker.app.data.SettingsManager.DEFAULT_EXERCISES,
    defaultRestSeconds: Int = 180
) {
    var exerciseName by remember { mutableStateOf("") }
    var restTimeSeconds by remember { mutableStateOf(defaultRestSeconds.toString()) }
    var showSuggestions by remember { mutableStateOf(false) }
    // Nom connu proposé quand le nom saisi ressemble à une faute de frappe
    var typoSuggestion by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Suggestions tolérantes aux fautes : favoris, puis historique, puis catalogue
    val suggestions = remember(exerciseName, existingExerciseNames, commonExercises) {
        ExerciseNames.suggest(
            query = exerciseName,
            favorites = commonExercises,
            history = existingExerciseNames,
            catalog = SettingsManager.ALL_EXERCISES,
            exclude = listOf(exerciseName)
        )
    }
    val knownNames = remember(existingExerciseNames, commonExercises) {
        existingExerciseNames + commonExercises + SettingsManager.ALL_EXERCISES
    }

    val restSeconds = { restTimeSeconds.toIntOrNull() ?: defaultRestSeconds }
    // Avant de créer l'exercice : reprendre l'orthographe connue, ou demander
    // confirmation si le nom ressemble à une faute de frappe (« Trictions »)
    val submit: () -> Unit = {
        val typed = exerciseName.trim()
        if (typed.isNotEmpty()) {
            when (val check = ExerciseNames.check(typed, knownNames)) {
                is ExerciseNameCheck.Known -> onConfirm(check.canonical, restSeconds())
                is ExerciseNameCheck.LikelyTypo -> {
                    typoSuggestion = check.suggestion
                    showSuggestions = false
                    keyboardController?.hide()
                }
                ExerciseNameCheck.New -> onConfirm(typed, restSeconds())
            }
        }
    }
    
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "Nouvel exercice",
                    style = MaterialTheme.typography.headlineSmall,
                    color = OnSurface
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = exerciseName,
                    onValueChange = {
                        exerciseName = it
                        showSuggestions = it.length >= 2
                        typoSuggestion = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    label = { Text("Nom de l'exercice") },
                    placeholder = { Text("ex: Développé couché") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        cursorColor = Primary
                    )
                )
                
                // Suggestions d'exercices
                if (showSuggestions && suggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ExerciseSuggestionList(
                        suggestions = suggestions,
                        onPick = {
                            exerciseName = it
                            showSuggestions = false
                            typoSuggestion = null
                        }
                    )
                }

                // Faute de frappe probable : on demande avant de créer un doublon
                typoSuggestion?.let { suggestion ->
                    Spacer(modifier = Modifier.height(8.dp))
                    TypoCorrectionPrompt(
                        typed = exerciseName.trim(),
                        suggestion = suggestion,
                        onUseSuggestion = { onConfirm(suggestion, restSeconds()) },
                        onKeepTyped = { onConfirm(exerciseName.trim(), restSeconds()) }
                    )
                }
                
                Spacer(modifier = Modifier.height(16.dp))

                // Temps de repos
                OutlinedTextField(
                    value = restTimeSeconds,
                    onValueChange = { newValue ->
                        restTimeSeconds = newValue.filter { it.isDigit() }.take(3)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Temps de repos (secondes)") },
                    placeholder = { Text("180") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            submit()
                        }
                    ),
                    leadingIcon = {
                        Icon(Icons.Default.Timer, contentDescription = null)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        cursorColor = Primary
                    )
                )

                // Exercices courants
                if (exerciseName.isEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Exercices courants",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        commonExercises.forEach { exercise ->
                            SuggestionChip(
                                onClick = {
                                    exerciseName = exercise
                                },
                                label = { Text(exercise, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Annuler")
                    }
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    Button(
                        onClick = submit,
                        // Pendant la question « Tu voulais dire… », on répond d'abord à celle-ci
                        enabled = exerciseName.isNotBlank() && typoSuggestion == null,
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Text("Ajouter")
                    }
                }
            }
        }
    }
}

/**
 * Suggestions de noms d'exercices, avec leur groupe musculaire.
 * Si toutes sont des corrections de fautes, la liste le dit.
 */
@Composable
fun ExerciseSuggestionList(
    suggestions: List<ExerciseSuggestion>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceVariant)
    ) {
        if (suggestions.all { it.isTypoFix }) {
            Text(
                "Vouliez-vous dire…",
                style = MaterialTheme.typography.labelMedium,
                color = OnSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp)
            )
        }
        Column(
            modifier = Modifier
                .heightIn(max = 264.dp)
                .verticalScroll(rememberScrollState())
        ) {
            suggestions.forEach { suggestion ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(suggestion.name) }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        // Historique : exercice que tu as déjà fait ; sinon catalogue
                        if (suggestion.fromHistory) Icons.Default.History else Icons.Default.FitnessCenter,
                        contentDescription = null,
                        tint = OnSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = suggestion.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    val group = SettingsManager.getMuscleGroup(suggestion.name)
                    if (group != SettingsManager.Companion.MuscleGroup.OTHER) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = group.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = OnSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Question posée quand le nom saisi ressemble à un exercice connu :
 * « Trictions » créerait un exercice à part, avec son propre historique.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypoCorrectionPrompt(
    typed: String,
    suggestion: String,
    onUseSuggestion: () -> Unit,
    onKeepTyped: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(InProgress.copy(alpha = 0.12f))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Spellcheck,
                contentDescription = null,
                tint = InProgress,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Tu voulais dire « $suggestion » ?",
                style = MaterialTheme.typography.titleSmall,
                color = OnSurface
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "« $typed » créerait un nouvel exercice, avec un historique séparé.",
            style = MaterialTheme.typography.bodySmall,
            color = OnSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onUseSuggestion,
                colors = ButtonDefaults.buttonColors(containerColor = Primary, contentColor = OnPrimary)
            ) {
                Text("Oui, $suggestion", maxLines = 1)
            }
            TextButton(onClick = onKeepTyped) {
                Text("Non, garder", color = OnSurfaceVariant)
            }
        }
    }
}

/**
 * Chronomètre de séance
 */
@Composable
fun WorkoutTimer(
    startTime: Long?,
    modifier: Modifier = Modifier
) {
    var elapsedTime by remember { mutableStateOf(0L) }
    
    LaunchedEffect(startTime) {
        if (startTime != null) {
            while (true) {
                elapsedTime = System.currentTimeMillis() - startTime
                kotlinx.coroutines.delay(1000)
            }
        }
    }
    
    if (startTime != null) {
        val hours = (elapsedTime / 3600000).toInt()
        val minutes = ((elapsedTime % 3600000) / 60000).toInt()
        val seconds = ((elapsedTime % 60000) / 1000).toInt()
        
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Timer,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (hours > 0) {
                    "%d:%02d:%02d".format(hours, minutes, seconds)
                } else {
                    "%02d:%02d".format(minutes, seconds)
                },
                style = MaterialTheme.typography.titleMedium,
                color = Primary
            )
        }
    }
}

/**
 * Timer de repos entre séries - utilise un service foreground pour la notification
 */
@Composable
fun RestTimer(
    totalSeconds: Int,
    onDismiss: () -> Unit,
    /**
     * Série à l'origine du repos. Changer de clé redémarre le décompte ;
     * une simple recomposition (ou un retour sur l'écran) le laisse courir.
     */
    timerKey: Long = -1L,
    playSound: Boolean = true,
    vibrate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    // Observer l'état du service
    val remainingSecondsFromService by com.gymtracker.app.service.RestTimerService.remainingSeconds.collectAsState()
    val isServiceRunning by com.gymtracker.app.service.RestTimerService.isRunning.collectAsState()
    val timerFinished by com.gymtracker.app.service.RestTimerService.timerFinished.collectAsState()

    // Utiliser la valeur du service ou la valeur initiale
    val remainingSeconds = remainingSecondsFromService ?: totalSeconds

    // Démarrer (ou redémarrer sur une nouvelle série) le décompte.
    // Le service ignore l'appel si le même repos tourne déjà.
    LaunchedEffect(timerKey, totalSeconds) {
        com.gymtracker.app.service.RestTimerService.startTimer(
            context, totalSeconds, timerKey, playSound = playSound, vibrate = vibrate
        )
    }

    // Quand le timer est terminé, fermer automatiquement
    LaunchedEffect(timerFinished) {
        if (timerFinished) {
            kotlinx.coroutines.delay(100) // Petit délai pour s'assurer que l'état est propagé
            com.gymtracker.app.service.RestTimerService.resetFinishedState()
            onDismiss()
        }
    }

    // Ne fermer que si le décompte a réellement démarré puis s'est arrêté
    // (sinon on se fermait pendant le temps de démarrage du service)
    var hasStarted by remember(timerKey) { mutableStateOf(false) }
    LaunchedEffect(isServiceRunning) {
        if (isServiceRunning) hasStarted = true
    }
    LaunchedEffect(hasStarted, isServiceRunning) {
        if (hasStarted && !isServiceRunning) {
            kotlinx.coroutines.delay(200)
            if (!com.gymtracker.app.service.RestTimerService.isRunning.value) {
                onDismiss()
            }
        }
    }

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val progress = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Timer,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Repos",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurface
                    )
                }

                IconButton(onClick = {
                    com.gymtracker.app.service.RestTimerService.stopTimer(context)
                    onDismiss()
                }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Fermer",
                        tint = OnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Timer display
            Text(
                text = "%02d:%02d".format(minutes, seconds),
                style = MaterialTheme.typography.displayMedium,
                color = Primary
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Barre de progression
            LinearProgressIndicator(
                progress = progress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = Primary,
                trackColor = SurfaceVariant
            )
        }
    }
}

