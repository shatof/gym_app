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
import com.gymtracker.app.data.model.SetEdit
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
    onSetEdited: (ExerciseSet, SetEdit) -> Unit, // (série, champ modifié)
    onSetCompleted: (Long, Boolean) -> Unit,
    onDeleteSet: (ExerciseSet) -> Unit,
    onRestTimerStart: (Long, Int) -> Unit = { _, _ -> }, // (setId, secondes)
    onRestTimerStop: (Long) -> Unit = {},                // setId décoché
    supersetColor: Color? = null, // Couleur du superset si applicable
    isCompactMode: Boolean = false, // Mode compact pour affichage superset côte à côte
    loadSuggestion: LoadSuggestion? = null, // Suggestion issue des séances du même type
    showRir: Boolean = true, // Afficher le sélecteur de RIR
    showMiorep: Boolean = true, // Afficher le champ mioreps
    loadIncrementKg: Float = 1.25f, // Pas des boutons +/-
    onApplySuggestion: ((Float, Int?) -> Unit)? = null, // Appliquer la charge suggérée
    activeRestTimerSetId: Long? = null, // Série sous laquelle afficher le timer de repos
    restTimerContent: @Composable () -> Unit = {}, // Timer de repos, rendu sous la série active
    showPlateCalculator: Boolean = false, // Bouton calculateur de disques (réglable)
    defaultBarWeightKg: Float = 20f,      // Barre présélectionnée dans le calculateur
    modifier: Modifier = Modifier
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPlatesDialog by remember { mutableStateOf(false) }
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

                    if (showPlateCalculator) {
                        IconButton(
                            onClick = { showPlatesDialog = true },
                            modifier = if (isCompactMode) Modifier.size(32.dp) else Modifier
                        ) {
                            Icon(
                                Icons.Default.Calculate,
                                contentDescription = "Calculateur de disques",
                                tint = OnSurfaceVariant,
                                modifier = if (isCompactMode) Modifier.size(18.dp) else Modifier
                            )
                        }
                    }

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
                        showRirHint = showRir,
                        onApply = onApplySuggestion?.let { apply ->
                            { apply(loadSuggestion.suggestedWeight, loadSuggestion.suggestedReps) }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactMode) 8.dp else 12.dp))

                // En-tête des colonnes (simplifié en mode compact)
                if (!isCompactMode) {
                    SetRowHeader()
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
                                onEdit = { edit -> onSetEdited(set, edit) },
                                onSetCompleted = onCompleted,
                                onDelete = { onDeleteSet(set) },
                                showRir = showRir,
                                showMiorep = showMiorep,
                                loadIncrementKg = loadIncrementKg
                            )
                        } else {
                            SetRow(
                                set = set,
                                onEdit = { edit -> onSetEdited(set, edit) },
                                onSetCompleted = onCompleted,
                                onDelete = { onDeleteSet(set) },
                                showRir = showRir,
                                showMiorep = showMiorep,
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
    if (showPlatesDialog) {
        // Charge de la prochaine série à faire (sinon la dernière série)
        val sets = exerciseWithSets.sets.sortedBy { it.setNumber }
        val weight = (sets.firstOrNull { !it.isCompleted } ?: sets.lastOrNull())?.weight ?: 0f
        PlateCalculatorDialog(
            exerciseName = exerciseWithSets.exercise.name,
            initialWeight = weight,
            defaultBar = defaultBarWeightKg,
            onDismiss = { showPlatesDialog = false }
        )
    }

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
    showRirHint: Boolean,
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
                // Espaces insécables : une valeur ne se sépare jamais de son unité
                Text(
                    text = buildString {
                        append("Objectif\u00A0: ")
                        if (suggestion.suggestedWeight > 0f) {
                            append(formatKg(suggestion.suggestedWeight)).append("\u00A0kg")
                            suggestion.suggestedReps?.takeIf { it > 0 }?.let { append("\u00A0×\u00A0$it") }
                        } else {
                            // Exercice au poids du corps : objectif exprimé en répétitions
                            append(suggestion.suggestedReps?.takeIf { it > 0 }?.let { "$it\u00A0reps" } ?: "—")
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = accent
                )
                Text(
                    text = suggestion.reason.replace(" kg", "\u00A0kg").replace(" %", "\u00A0%"),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                // La dernière performance est l'info la plus utile en séance :
                // deux lignes repliée, sans troncature muette
                suggestion.lastSessionSummary?.let {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceVariant,
                        maxLines = if (expanded) 4 else 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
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
            if (showRirHint && !suggestion.usedRir) {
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
private fun SetRowHeader(modifier: Modifier = Modifier) {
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
        Spacer(modifier = Modifier.width(CHECKBOX_SIZE + COLUMN_SPACING))
    }
}

@Composable
private fun HeaderLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = OnSurfaceVariant,
        modifier = modifier,
        textAlign = TextAlign.Center,
        // « Série » est plus large que le rond du numéro : on déborde
        // légèrement plutôt que de couper le mot en « Séri / e »
        maxLines = 1,
        softWrap = false,
        overflow = androidx.compose.ui.text.style.TextOverflow.Visible
    )
}

private val SET_NUMBER_SIZE = 30.dp
private val CHECKBOX_SIZE = 40.dp
private val COLUMN_SPACING = 4.dp
private val STEP_BUTTON_SIZE = 26.dp
private val SUB_ROW_HEIGHT = 24.dp

// Le poids a besoin d'un peu plus de place que les reps (décimales)
private const val WEIGHT_COLUMN_WEIGHT = 1.25f
private const val REPS_COLUMN_WEIGHT = 1f

/**
 * Ligne représentant une série, sur deux niveaux pour éviter l'empilement de
 * champs minuscules :
 *
 *  - niveau principal : poids et répétitions, chacun réglable avec ses boutons
 *    +/- ou au clavier, puis la validation ;
 *  - sous-ligne facultative : mioreps et RIR, saisis moins souvent.
 *
 * Un appui sur le numéro de série ouvre l'édition détaillée (et la suppression).
 */
@Composable
fun SetRow(
    set: ExerciseSet,
    onEdit: (SetEdit) -> Unit,
    onSetCompleted: (Boolean) -> Unit,
    onDelete: () -> Unit,
    showRir: Boolean = true,
    showMiorep: Boolean = true,
    loadIncrementKg: Float = 1.25f,
    modifier: Modifier = Modifier
) {
    var showEditDialog by remember { mutableStateOf(false) }
    val backgroundColor = if (set.isCompleted) Completed.copy(alpha = 0.2f) else SurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        // ── Niveau principal : poids, reps, validation ──
        Row(verticalAlignment = Alignment.CenterVertically) {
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
                    color = if (set.isCompleted) OnCompleted else OnPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.width(COLUMN_SPACING))

            // Poids : boutons +/- ou saisie clavier
            WeightInputWithButtons(
                value = set.weight,
                onValueChange = { onEdit(SetEdit.Weight(it)) },
                increment = loadIncrementKg,
                modifier = Modifier.weight(WEIGHT_COLUMN_WEIGHT)
            )

            Spacer(modifier = Modifier.width(COLUMN_SPACING))

            // Répétitions : boutons +/- ou saisie clavier
            RepsInputWithButtons(
                value = set.reps,
                onValueChange = { onEdit(SetEdit.Reps(it)) },
                modifier = Modifier.weight(REPS_COLUMN_WEIGHT)
            )

            Spacer(modifier = Modifier.width(COLUMN_SPACING))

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

        // ── Sous-ligne : mioreps et RIR ──
        if (showMiorep || showRir) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = SET_NUMBER_SIZE + COLUMN_SPACING),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showMiorep) {
                    Text(
                        "mio",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceVariant
                    )
                    IntField(
                        value = set.miorep?.takeIf { it > 0 },
                        onValueChange = { onEdit(SetEdit.Miorep(it)) },
                        placeholder = "—",
                        maxDigits = 2,
                        height = SUB_ROW_HEIGHT,
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.width(40.dp)
                    )
                }

                if (showRir) {
                    Text(
                        "RIR",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceVariant
                    )
                    RirChips(
                        value = set.rir,
                        onValueChange = { onEdit(SetEdit.Rir(it)) },
                        height = SUB_ROW_HEIGHT,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }

    if (showEditDialog) {
        SetEditDialog(
            set = set,
            loadIncrementKg = loadIncrementKg,
            onEdit = onEdit,
            showRir = showRir,
            showMiorep = showMiorep,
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
    onEdit: (SetEdit) -> Unit,
    onSetCompleted: (Boolean) -> Unit,
    onDelete: () -> Unit,
    showRir: Boolean = true,
    showMiorep: Boolean = true,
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
                color = if (set.isCompleted) OnCompleted else OnPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall
            )
        }

        // Poids
        WeightField(
            value = set.weight,
            onValueChange = { onEdit(SetEdit.Weight(it)) },
            placeholder = "kg",
            height = 26.dp,
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )

        // Reps
        IntField(
            value = set.reps.takeIf { it > 0 },
            onValueChange = { onEdit(SetEdit.Reps(it ?: 0)) },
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
            onEdit = onEdit,
            showRir = showRir,
            showMiorep = showMiorep,
            onDelete = {
                showEditDialog = false
                onDelete()
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

/**
 * Édition détaillée d'une série : poids (+/- ou clavier), reps, et selon les
 * réglages mioreps et RIR.
 *
 * Le dialogue affiche un brouillon local : les appuis rapides sur +/- ne se
 * perdent pas en attendant l'écriture en base.
 */
@Composable
fun SetEditDialog(
    set: ExerciseSet,
    loadIncrementKg: Float,
    onEdit: (SetEdit) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    showRir: Boolean = true,
    showMiorep: Boolean = true
) {
    var draft by remember(set.id) { mutableStateOf(set) }
    val update: (SetEdit) -> Unit = { edit ->
        draft = edit.applyTo(draft)
        onEdit(edit)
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
                    DialogStepButton(Icons.Default.Remove, "Diminuer le poids") {
                        update(SetEdit.Weight(roundWeight((draft.weight - loadIncrementKg).coerceAtLeast(0f))))
                    }
                    WeightField(
                        value = draft.weight,
                        onValueChange = { update(SetEdit.Weight(it)) },
                        placeholder = "kg",
                        height = 40.dp,
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    DialogStepButton(Icons.Default.Add, "Augmenter le poids") {
                        update(SetEdit.Weight(roundWeight(draft.weight + loadIncrementKg)))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Reps
                Text("Répétitions", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DialogStepButton(Icons.Default.Remove, "Moins de reps") {
                        if (draft.reps > 0) update(SetEdit.Reps(draft.reps - 1))
                    }
                    IntField(
                        value = draft.reps.takeIf { it > 0 },
                        onValueChange = { update(SetEdit.Reps(it ?: 0)) },
                        placeholder = "reps",
                        maxDigits = 3,
                        height = 40.dp,
                        textStyle = MaterialTheme.typography.titleMedium,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    DialogStepButton(Icons.Default.Add, "Plus de reps") {
                        update(SetEdit.Reps(draft.reps + 1))
                    }
                }

                // Mioreps
                if (showMiorep) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Mioreps",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IntField(
                            value = draft.miorep?.takeIf { it > 0 },
                            onValueChange = { update(SetEdit.Miorep(it)) },
                            placeholder = "—",
                            maxDigits = 2,
                            height = 36.dp,
                            modifier = Modifier.width(72.dp)
                        )
                    }
                }

                // RIR
                if (showRir) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "RIR — reps encore en réserve",
                        style = MaterialTheme.typography.labelMedium,
                        color = OnSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    RirChips(
                        value = draft.rir,
                        onValueChange = { update(SetEdit.Rir(it)) },
                        height = 36.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "0 = échec technique, 3+ = grosse marge. Base du calcul de progression.",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSurfaceVariant
                    )
                }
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
private fun DialogStepButton(icon: ImageVector, description: String, onClick: () -> Unit) {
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

    StepperField(
        modifier = modifier,
        onDecrement = { step(-increment) },
        decrementLabel = "Diminuer le poids",
        onIncrement = { step(increment) },
        incrementLabel = "Augmenter le poids"
    ) {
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
    }
}

/**
 * Répétitions réglables au clavier **ou** avec les boutons +/-.
 * Même principe que le poids : l'état local encaisse les appuis rapides.
 */
@Composable
fun RepsInputWithButtons(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fieldHeight: Dp = 32.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium
) {
    var text by remember { mutableStateOf(repsToText(value)) }

    LaunchedEffect(value) {
        if (parseReps(text) != value) text = repsToText(value)
    }

    val step: (Int) -> Unit = { delta ->
        val next = (parseReps(text) + delta).coerceIn(0, 999)
        text = repsToText(next)
        onValueChange(next)
    }

    StepperField(
        modifier = modifier,
        onDecrement = { step(-1) },
        decrementLabel = "Une répétition de moins",
        onIncrement = { step(1) },
        incrementLabel = "Une répétition de plus"
    ) {
        NumberTextField(
            text = text,
            onTextChange = { raw ->
                val sanitized = raw.filter { it.isDigit() }.take(3)
                text = sanitized
                onValueChange(parseReps(sanitized))
            },
            placeholder = "reps",
            keyboardType = KeyboardType.Number,
            height = fieldHeight,
            textStyle = textStyle,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Champ encadré par un bouton - et un bouton +. */
@Composable
private fun StepperField(
    onDecrement: () -> Unit,
    decrementLabel: String,
    onIncrement: () -> Unit,
    incrementLabel: String,
    modifier: Modifier = Modifier,
    field: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepIcon(Icons.Default.Remove, decrementLabel, onDecrement)
        field()
        StepIcon(Icons.Default.Add, incrementLabel, onIncrement)
    }
}

@Composable
private fun StepIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(STEP_BUTTON_SIZE)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp), tint = Primary)
    }
}

/**
 * Sélecteur de RIR : un appui pour choisir, un appui sur la valeur active
 * pour l'effacer. Plus rapide qu'un champ texte entre deux séries.
 */
@Composable
fun RirChips(
    value: Int?,
    onValueChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 32.dp
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        (0..4).forEach { level ->
            val selected = value == level
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) Primary else FieldWell)
                    .clickable { onValueChange(if (selected) null else level) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$level",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) OnPrimary else OnSurfaceVariant,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
            }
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
            .background(FieldWell)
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

/** Affichage d'un nombre de reps : 0 devient vide. */
private fun repsToText(value: Int): String = if (value <= 0) "" else value.toString()

private fun parseReps(text: String): Int = text.toIntOrNull() ?: 0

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
