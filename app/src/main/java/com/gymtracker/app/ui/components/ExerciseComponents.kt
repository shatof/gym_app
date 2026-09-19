package com.gymtracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymtracker.app.data.model.ExerciseSet
import com.gymtracker.app.data.model.ExerciseWithSets
import com.gymtracker.app.data.model.LoadSuggestion
import com.gymtracker.app.data.model.ProgressionTrend
import com.gymtracker.app.data.model.formatKg
import com.gymtracker.app.ui.theme.*
import kotlin.math.roundToInt

/**
 * Card pour afficher un exercice avec ses séries
 */
@Composable
fun ExerciseCard(
    exerciseWithSets: ExerciseWithSets,
    onAddSet: () -> Unit,
    onDeleteExercise: () -> Unit,
    onSetUpdated: (ExerciseSet) -> Unit,
    onSetCompleted: (Long, Boolean) -> Unit,
    onDeleteSet: (ExerciseSet) -> Unit,
    onRestTimerStart: (Long, Int) -> Unit = { _, _ -> }, // (setId, secondes)
    onRestTimerStop: (Long) -> Unit = {},                // setId décoché
    supersetColor: Color? = null, // Couleur du superset si applicable
    isCompactMode: Boolean = false, // Mode compact pour affichage superset côte à côte
    loadSuggestion: LoadSuggestion? = null, // Suggestion issue des séances du même type
    showRir: Boolean = true, // Afficher la colonne RIR
    loadIncrementKg: Float = 1.25f, // Pas des boutons +/-
    onApplySuggestion: ((Float, Int?) -> Unit)? = null, // Appliquer la charge suggérée
    activeRestTimerSetId: Long? = null, // Série sous laquelle afficher le timer de repos
    restTimerContent: @Composable () -> Unit = {}, // Timer de repos, rendu sous la série active
    modifier: Modifier = Modifier
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    val supersetGroupId = exerciseWithSets.exercise.supersetGroupId

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(16.dp),
        border = if (supersetGroupId != null && supersetColor != null) {
            androidx.compose.foundation.BorderStroke(2.dp, supersetColor)
        } else null
    ) {
        Column {
            // Indicateur de superset (masqué en mode compact car affiché au niveau parent)
            if (supersetGroupId != null && supersetColor != null && !isCompactMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(supersetColor.copy(alpha = 0.2f))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Link,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = supersetColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Superset $supersetGroupId",
                        style = MaterialTheme.typography.labelSmall,
                        color = supersetColor
                    )
                }
            }

            Column(
                modifier = Modifier.padding(if (isCompactMode) 8.dp else 12.dp)
            ) {
                // Header avec nom de l'exercice
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = exerciseWithSets.exercise.name,
                        style = if (isCompactMode) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        maxLines = if (isCompactMode) 2 else Int.MAX_VALUE,
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = if (isCompactMode) Modifier.size(32.dp) else Modifier
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Supprimer",
                            tint = OnSurfaceVariant,
                            modifier = if (isCompactMode) Modifier.size(18.dp) else Modifier
                        )
                    }
                }

                // Suggestion de progression (mode normal uniquement)
                if (loadSuggestion != null && !isCompactMode) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ProgressionSuggestionPanel(
                        suggestion = loadSuggestion,
                        onApply = onApplySuggestion?.let { apply ->
                            { apply(loadSuggestion.suggestedWeight, loadSuggestion.suggestedReps) }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactMode) 8.dp else 12.dp))

                // En-tête des colonnes (simplifié en mode compact)
                if (!isCompactMode) {
                    SetRowHeader(showRir = showRir)
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Liste des séries
                exerciseWithSets.sets.sortedBy { it.setNumber }.forEach { set ->
                    // key() : l'état de saisie suit la série, même après ajout/suppression
                    key(set.id) {
                        val onCompleted: (Boolean) -> Unit = { completed ->
                            onSetCompleted(set.id, completed)
                            if (completed) {
                                // Démarrer (ou relancer) le repos pour CETTE série
                                onRestTimerStart(set.id, exerciseWithSets.exercise.restTimeSeconds)
                            } else {
                                // Ne couper le repos que s'il appartient à cette série
                                onRestTimerStop(set.id)
                            }
                        }

                        if (isCompactMode) {
                            CompactSetRow(
                                set = set,
                                onSetUpdated = onSetUpdated,
                                onSetCompleted = onCompleted,
                                onDelete = { onDeleteSet(set) },
                                loadIncrementKg = loadIncrementKg
                            )
                        } else {
                            SetRow(
                                set = set,
                                onSetUpdated = onSetUpdated,
                                onSetCompleted = onCompleted,
                                onDelete = { onDeleteSet(set) },
                                showRir = showRir,
                                loadIncrementKg = loadIncrementKg
                            )
                        }
                        Spacer(modifier = Modifier.height(if (isCompactMode) 4.dp else 8.dp))

                        // Timer de repos affiché directement sous la série concernée
                        if (set.id == activeRestTimerSetId) {
                            restTimerContent()
                            Spacer(modifier = Modifier.height(if (isCompactMode) 4.dp else 8.dp))
                        }
                    }
                }

                // Bouton ajouter série
                TextButton(
                    onClick = onAddSet,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = if (isCompactMode) Modifier.size(16.dp) else Modifier)
                    if (!isCompactMode) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ajouter une série")
                    }
                }
            }
        }
    }

    // Dialog de confirmation suppression
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Supprimer l'exercice ?") },
            text = { Text("Cette action supprimera ${exerciseWithSets.exercise.name} et toutes ses séries.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteExercise()
                    }
                ) {
                    Text("Supprimer", color = Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

/**
 * Bandeau de suggestion de progression : objectif de charge, raison et
 * rappel de la dernière séance du même type. Un appui déplie l'explication.
 */
@Composable
private fun ProgressionSuggestionPanel(
    suggestion: LoadSuggestion,
    onApply: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val accent = when (suggestion.trend) {
        ProgressionTrend.PROGRESS -> Completed
        ProgressionTrend.STAGNATION, ProgressionTrend.RETURN -> InProgress
        ProgressionTrend.REGRESSION -> Error
        else -> OnSurfaceVariant
    }
    val icon = when (suggestion.trend) {
        ProgressionTrend.PROGRESS -> Icons.Default.TrendingUp
        ProgressionTrend.STAGNATION -> Icons.Default.HorizontalRule
        ProgressionTrend.REGRESSION -> Icons.Default.TrendingDown
        ProgressionTrend.RETURN -> Icons.Default.Refresh
        else -> Icons.Default.Remove
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.12f))
            .clickable { expanded = !expanded }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append("Objectif : ")
                        if (suggestion.suggestedWeight > 0f) {
                            append(formatKg(suggestion.suggestedWeight)).append(" kg")
                            suggestion.suggestedReps?.takeIf { it > 0 }?.let { append(" × $it") }
                        } else {
                            // Exercice au poids du corps : objectif exprimé en répétitions
                            append(suggestion.suggestedReps?.takeIf { it > 0 }?.let { "$it reps" } ?: "—")
                        }
                        append("  •  ")
                        append(suggestion.reason)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
                suggestion.lastSessionSummary?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceVariant,
                        maxLines = if (expanded) 3 else 1
                    )
                }
            }
            if (onApply != null) {
                TextButton(
                    onClick = onApply,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Appliquer", style = MaterialTheme.typography.labelMedium, color = Primary)
                }
            }
        }

        if (expanded) {
            suggestion.detail?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = OnSurface)
            }
            if (!suggestion.usedRir) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Astuce : renseigne la colonne RIR (reps encore en réserve) pour affiner la suggestion.",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceVariant
                )
            }
            if (!suggestion.sameSessionType) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Aucune séance du même type avec cet exercice : référence prise sur une autre séance.",
                    style = MaterialTheme.typography.labelSmall,
                    color = InProgress
                )
            }
        }
    }
}

/** En-tête des colonnes d'une liste de séries */
@Composable
private fun SetRowHeader(showRir: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeaderLabel("Série", Modifier.width(SET_NUMBER_SIZE))
        Spacer(modifier = Modifier.width(COLUMN_SPACING))
        HeaderLabel("Poids", Modifier.weight(WEIGHT_COLUMN_WEIGHT))
        Spacer(modifier = Modifier.width(COLUMN_SPACING))
        HeaderLabel("Reps", Modifier.weight(REPS_COLUMN_WEIGHT))
        Spacer(modifier = Modifier.width(COLUMN_SPACING))
        HeaderLabel("Mio", Modifier.weight(SMALL_COLUMN_WEIGHT))
        if (showRir) {
            Spacer(modifier = Modifier.width(COLUMN_SPACING))
            HeaderLabel("RIR", Modifier.weight(SMALL_COLUMN_WEIGHT))
        }
        Spacer(modifier = Modifier.width(CHECKBOX_SIZE))
    }
}

@Composable
private fun HeaderLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = OnSurfaceVariant,
        modifier = modifier,
        textAlign = TextAlign.Center
    )
}

private val SET_NUMBER_SIZE = 30.dp
private val CHECKBOX_SIZE = 40.dp
private val COLUMN_SPACING = 4.dp
private const val WEIGHT_COLUMN_WEIGHT = 1.6f
private const val REPS_COLUMN_WEIGHT = 0.9f
private const val SMALL_COLUMN_WEIGHT = 0.7f

/**
 * Ligne représentant une série.
 *
 * Le poids se règle indifféremment avec les boutons +/- (pas configuré dans les
 * paramètres) ou en tapant la valeur au clavier. Un appui sur le numéro de série
 * ouvre l'édition détaillée (RIR, mioreps, suppression).
 */
@Composable
fun SetRow(
    set: ExerciseSet,
    onSetUpdated: (ExerciseSet) -> Unit,
    onSetCompleted: (Boolean) -> Unit,
    onDelete: () -> Unit,
    showRir: Boolean = true,
    loadIncrementKg: Float = 1.25f,
    modifier: Modifier = Modifier
) {
    var showEditDialog by remember { mutableStateOf(false) }
    val backgroundColor = if (set.isCompleted) Completed.copy(alpha = 0.2f) else SurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Numéro de série : ouvre l'édition détaillée
        Box(
            modifier = Modifier
                .size(SET_NUMBER_SIZE)
                .clip(CircleShape)
                .background(if (set.isCompleted) Completed else Primary)
                .clickable { showEditDialog = true },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${set.setNumber}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium
            )
        }

        Spacer(modifier = Modifier.width(COLUMN_SPACING))

        // Poids : boutons +/- et saisie clavier
        WeightInputWithButtons(
            value = set.weight,
            onValueChange = { onSetUpdated(set.copy(weight = it)) },
            increment = loadIncrementKg,
            modifier = Modifier.weight(WEIGHT_COLUMN_WEIGHT)
        )

        Spacer(modifier = Modifier.width(COLUMN_SPACING))

        // Répétitions
        IntField(
            value = set.reps.takeIf { it > 0 },
            onValueChange = { onSetUpdated(set.copy(reps = it ?: 0)) },
            placeholder = "reps",
            maxDigits = 3,
            modifier = Modifier.weight(REPS_COLUMN_WEIGHT)
        )

        Spacer(modifier = Modifier.width(COLUMN_SPACING))

        // Mioreps (optionnel)
        IntField(
            value = set.miorep?.takeIf { it > 0 },
            onValueChange = { onSetUpdated(set.copy(miorep = it)) },
            placeholder = "—",
            maxDigits = 2,
            modifier = Modifier.weight(SMALL_COLUMN_WEIGHT)
        )

        // RIR (répétitions encore en réserve)
        if (showRir) {
            Spacer(modifier = Modifier.width(COLUMN_SPACING))
            IntField(
                value = set.rir,
                onValueChange = { onSetUpdated(set.copy(rir = it?.coerceAtMost(10))) },
                placeholder = "—",
                maxDigits = 2,
                modifier = Modifier.weight(SMALL_COLUMN_WEIGHT)
            )
        }

        // Checkbox de validation
        Checkbox(
            checked = set.isCompleted,
            onCheckedChange = onSetCompleted,
            modifier = Modifier.size(CHECKBOX_SIZE),
            colors = CheckboxDefaults.colors(
                checkedColor = Completed,
                uncheckedColor = OnSurfaceVariant
            )
        )
    }

    if (showEditDialog) {
        SetEditDialog(
            set = set,
            loadIncrementKg = loadIncrementKg,
            onSetUpdated = onSetUpdated,
            onDelete = {
                showEditDialog = false
                onDelete()
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

/**
 * Ligne compacte pour les séries dans les supersets.
 * Faute de place quand deux exercices sont côte à côte, les boutons +/- et le RIR
 * passent par l'édition détaillée (appui sur le numéro de série).
 */
@Composable
fun CompactSetRow(
    set: ExerciseSet,
    onSetUpdated: (ExerciseSet) -> Unit,
    onSetCompleted: (Boolean) -> Unit,
    onDelete: () -> Unit,
    loadIncrementKg: Float = 1.25f,
    modifier: Modifier = Modifier
) {
    var showEditDialog by remember { mutableStateOf(false) }
    val backgroundColor = if (set.isCompleted) Completed.copy(alpha = 0.2f) else SurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Numéro de série : ouvre l'édition détaillée
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (set.isCompleted) Completed else Primary)
                .clickable { showEditDialog = true },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${set.setNumber}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall
            )
        }

        // Poids
        WeightField(
            value = set.weight,
            onValueChange = { onSetUpdated(set.copy(weight = it)) },
            placeholder = "kg",
            height = 26.dp,
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )

        // Reps
        IntField(
            value = set.reps.takeIf { it > 0 },
            onValueChange = { onSetUpdated(set.copy(reps = it ?: 0)) },
            placeholder = "reps",
            maxDigits = 3,
            height = 26.dp,
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )

        // Checkbox
        Checkbox(
            checked = set.isCompleted,
            onCheckedChange = onSetCompleted,
            modifier = Modifier.size(24.dp),
            colors = CheckboxDefaults.colors(
                checkedColor = Completed,
                uncheckedColor = OnSurfaceVariant
            )
        )
    }

    if (showEditDialog) {
        SetEditDialog(
            set = set,
            loadIncrementKg = loadIncrementKg,
            onSetUpdated = onSetUpdated,
            onDelete = {
                showEditDialog = false
                onDelete()
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

/**
 * Édition détaillée d'une série : poids (+/- ou clavier), reps, mioreps, RIR.
 *
 * Le dialogue travaille sur un brouillon local : les appuis rapides sur +/- ne
 * se perdent pas en attendant l'écriture en base.
 */
@Composable
fun SetEditDialog(
    set: ExerciseSet,
    loadIncrementKg: Float,
    onSetUpdated: (ExerciseSet) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(set.id) { mutableStateOf(set) }
    val update: (ExerciseSet) -> Unit = { updated ->
        draft = updated
        onSetUpdated(updated)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = { Text("Série ${draft.setNumber}", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                // Poids
                Text("Poids (kg)", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton(Icons.Default.Remove, "Diminuer le poids") {
                        update(draft.copy(weight = roundWeight((draft.weight - loadIncrementKg).coerceAtLeast(0f))))
                    }
                    WeightField(
                        value = draft.weight,
                        onValueChange = { update(draft.copy(weight = it)) },
                        placeholder = "kg",
                        height = 40.dp,
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    StepButton(Icons.Default.Add, "Augmenter le poids") {
                        update(draft.copy(weight = roundWeight(draft.weight + loadIncrementKg)))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Reps
                Text("Répétitions", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton(Icons.Default.Remove, "Moins de reps") {
                        if (draft.reps > 0) update(draft.copy(reps = draft.reps - 1))
                    }
                    IntField(
                        value = draft.reps.takeIf { it > 0 },
                        onValueChange = { update(draft.copy(reps = it ?: 0)) },
                        placeholder = "reps",
                        maxDigits = 3,
                        height = 40.dp,
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    StepButton(Icons.Default.Add, "Plus de reps") {
                        update(draft.copy(reps = draft.reps + 1))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Mioreps
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Mioreps",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IntField(
                        value = draft.miorep?.takeIf { it > 0 },
                        onValueChange = { update(draft.copy(miorep = it)) },
                        placeholder = "—",
                        maxDigits = 2,
                        height = 36.dp,
                        modifier = Modifier.width(72.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // RIR
                Text(
                    "RIR — reps encore en réserve",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 1, 2, 3, 4).forEach { value ->
                        val selected = draft.rir == value
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Primary else SurfaceVariant)
                                .clickable { update(draft.copy(rir = if (selected) null else value)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$value",
                                color = if (selected) Color.White else OnSurface,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "0 = échec technique, 3+ = grosse marge. Base du calcul de progression.",
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Terminé", color = Primary) }
        },
        dismissButton = {
            TextButton(onClick = onDelete) { Text("Supprimer", color = Error) }
        }
    )
}

@Composable
private fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Primary.copy(alpha = 0.15f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp), tint = Primary)
    }
}

/**
 * Poids réglable au clavier **ou** avec les boutons +/-.
 *
 * Les boutons agissent sur la valeur affichée (état local) : plusieurs appuis
 * rapides s'additionnent tous, l'écriture en base étant regroupée ensuite.
 */
@Composable
fun WeightInputWithButtons(
    value: Float,
    onValueChange: (Float) -> Unit,
    increment: Float,
    modifier: Modifier = Modifier,
    fieldHeight: Dp = 32.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium
) {
    var text by remember { mutableStateOf(weightToText(value)) }

    // Resynchroniser uniquement si la valeur a changé ailleurs (suggestion appliquée…)
    LaunchedEffect(value) {
        if (parseWeight(text) != value) text = weightToText(value)
    }

    val step: (Float) -> Unit = { delta ->
        val next = roundWeight((parseWeight(text) + delta).coerceAtLeast(0f))
        text = weightToText(next)
        onValueChange(next)
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable { step(-increment) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Diminuer", modifier = Modifier.size(16.dp), tint = Primary)
        }

        NumberTextField(
            text = text,
            onTextChange = { raw ->
                val sanitized = sanitizeWeight(raw)
                text = sanitized
                onValueChange(parseWeight(sanitized))
            },
            placeholder = "kg",
            keyboardType = KeyboardType.Decimal,
            height = fieldHeight,
            textStyle = textStyle,
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable { step(increment) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = "Augmenter", modifier = Modifier.size(16.dp), tint = Primary)
        }
    }
}

// ────────────────────────────────────────────────────────────────
// Champs numériques
// ────────────────────────────────────────────────────────────────

/**
 * Champ de saisie du poids.
 *
 * Le texte tapé reste intact pendant la frappe : « 12. » ou « 12,5 » ne sont plus
 * écrasés au caractère suivant. Le champ se resynchronise seulement quand la
 * valeur change réellement ailleurs.
 */
@Composable
fun WeightField(
    value: Float,
    onValueChange: (Float) -> Unit,
    placeholder: String = "kg",
    height: Dp = 32.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf(weightToText(value)) }

    LaunchedEffect(value) {
        if (parseWeight(text) != value) text = weightToText(value)
    }

    NumberTextField(
        text = text,
        onTextChange = { raw ->
            val sanitized = sanitizeWeight(raw)
            text = sanitized
            onValueChange(parseWeight(sanitized))
        },
        placeholder = placeholder,
        keyboardType = KeyboardType.Decimal,
        height = height,
        textStyle = textStyle,
        modifier = modifier
    )
}

/** Champ de saisie entier (reps, mioreps, RIR). null = vide. */
@Composable
fun IntField(
    value: Int?,
    onValueChange: (Int?) -> Unit,
    placeholder: String,
    maxDigits: Int = 3,
    height: Dp = 32.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf(value?.toString() ?: "") }

    LaunchedEffect(value) {
        if (text.toIntOrNull() != value) text = value?.toString() ?: ""
    }

    NumberTextField(
        text = text,
        onTextChange = { raw ->
            val sanitized = raw.filter { it.isDigit() }.take(maxDigits)
            text = sanitized
            onValueChange(sanitized.toIntOrNull())
        },
        placeholder = placeholder,
        keyboardType = KeyboardType.Number,
        height = height,
        textStyle = textStyle,
        modifier = modifier
    )
}

@Composable
private fun NumberTextField(
    text: String,
    onTextChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    height: Dp,
    textStyle: TextStyle,
    modifier: Modifier = Modifier
) {
    var hasFocus by remember { mutableStateOf(false) }

    BasicTextField(
        value = text,
        onValueChange = onTextChange,
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(Background)
            .onFocusChanged { hasFocus = it.isFocused }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        textStyle = textStyle.copy(
            color = if (hasFocus) Primary else OnSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        cursorBrush = SolidColor(Primary),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.Center) {
                if (text.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                }
                innerTextField()
            }
        }
    )
}

/** Affichage d'un poids dans un champ : 0 devient vide. */
private fun weightToText(value: Float): String = if (value <= 0f) "" else formatKg(value)

/** Ne garde que des chiffres et un seul séparateur décimal (2 décimales max). */
private fun sanitizeWeight(raw: String): String {
    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
    val parts = filtered.split('.')
    val result = when {
        parts.size > 2 -> parts[0] + "." + parts.drop(1).joinToString("")
        parts.size == 2 -> parts[0] + "." + parts[1].take(2)
        else -> filtered
    }
    return result.take(7)
}

/** « 12. » ou « » sont des saisies en cours : elles valent la partie déjà tapée. */
private fun parseWeight(text: String): Float =
    text.trimEnd('.').takeIf { it.isNotEmpty() }?.toFloatOrNull() ?: 0f

/** Évite les 61.249998 après plusieurs incréments successifs. */
private fun roundWeight(value: Float): Float = (value * 100).roundToInt() / 100f

/**
 * Bouton pour ajouter un exercice
 */
@Composable
fun AddExerciseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Primary
        )
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Ajouter un exercice", style = MaterialTheme.typography.titleMedium)
    }
}
