package com.gymtracker.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymtracker.app.data.model.SessionTemplate
import com.gymtracker.app.data.model.TemplateExercise
import com.gymtracker.app.data.model.TemplateFolder
import com.gymtracker.app.data.model.TemplateWithExercises
import com.gymtracker.app.ui.theme.*
import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.ui.components.TypoCorrectionPrompt
import com.gymtracker.app.ui.components.FolderNameDialog
import com.gymtracker.app.ui.components.MoveToFolderDialog
import com.gymtracker.app.ui.components.TemplateFolderCard
import com.gymtracker.app.util.ExerciseNameCheck
import com.gymtracker.app.util.ExerciseNames
import com.gymtracker.app.ui.viewmodel.TemplateViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateScreen(
    viewModel: TemplateViewModel,
    defaultRestSeconds: Int = 180,
    commonExercises: List<String> = SettingsManager.DEFAULT_EXERCISES,
    modifier: Modifier = Modifier
) {
    val templates by viewModel.allTemplatesWithExercises.collectAsState(initial = emptyList())
    val editingTemplateId by viewModel.editingTemplateId.collectAsState()
    val editingExercises by viewModel.editingTemplateExercises.collectAsState(initial = emptyList())
    val exerciseNames by viewModel.exerciseNames.collectAsState(initial = emptyList())
    val folders by viewModel.folders.collectAsState()
    val openFolderId by viewModel.openFolderId.collectAsState()
    val openFolder = folders.find { it.id == openFolderId }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<TemplateFolder?>(null) }
    var folderToDelete by remember { mutableStateOf<TemplateFolder?>(null) }
    var templateToMove by remember { mutableStateOf<SessionTemplate?>(null) }

    var showCreateTemplateDialog by remember { mutableStateOf(false) }
    var showAddExerciseDialog by remember { mutableStateOf(false) }
    var templateToDelete by remember { mutableStateOf<SessionTemplate?>(null) }

    // Couleurs pour les groupes de superset
    val supersetColors = SupersetColors

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            editingTemplateId != null -> "Édition de la séance"
                            openFolder != null -> openFolder.name
                            else -> "Mes séances"
                        },
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    if (editingTemplateId != null) {
                        IconButton(onClick = { viewModel.selectTemplateForEditing(null) }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Retour")
                        }
                    } else if (openFolder != null) {
                        IconButton(onClick = { viewModel.openFolder(null) }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Tous les dossiers")
                        }
                    }
                },
                actions = {
                    if (editingTemplateId == null) {
                        if (openFolder != null) {
                            IconButton(onClick = { folderToRename = openFolder }) {
                                Icon(Icons.Default.Edit, contentDescription = "Renommer le dossier")
                            }
                            IconButton(onClick = { folderToDelete = openFolder }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Supprimer le dossier",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        } else {
                            IconButton(onClick = { showCreateFolderDialog = true }) {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = "Nouveau dossier", tint = Primary)
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Background,
                    titleContentColor = OnBackground
                )
            )
        },
        floatingActionButton = {
            if (editingTemplateId == null) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateTemplateDialog = true },
                    containerColor = Primary,
                    contentColor = OnPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Nouvelle Séance")
                }
            } else {
                ExtendedFloatingActionButton(
                    onClick = { showAddExerciseDialog = true },
                    containerColor = Primary,
                    contentColor = OnPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ajouter Exercice")
                }
            }
        },
        containerColor = Background
    ) { paddingValues ->

        if (editingTemplateId == null) {
            // Séances du dossier ouvert (ou de la racine) + dossiers à la racine
            val visibleTemplates = templates.filter { it.template.folderId == openFolder?.id }
            val visibleFolders = if (openFolder == null) folders else emptyList()

            if (openFolder == null && templates.isEmpty() && folders.isEmpty()) {
                EmptyTemplatesView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 16.dp)
                ) {
                    items(visibleFolders, key = { "folder-${it.id}" }) { folder ->
                        TemplateFolderCard(
                            folder = folder,
                            templateCount = templates.count { it.template.folderId == folder.id },
                            onClick = { viewModel.openFolder(folder.id) }
                        )
                    }

                    if (openFolder != null && visibleTemplates.isEmpty()) {
                        item {
                            Text(
                                text = "Dossier vide\nCrée une séance avec le bouton +\nou déplace une séance existante ici",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp)
                            )
                        }
                    }

                    items(visibleTemplates, key = { it.template.id }) { templateWithExercises ->
                        TemplateCard(
                            templateWithExercises = templateWithExercises,
                            onClick = { viewModel.selectTemplateForEditing(templateWithExercises.template.id) },
                            onMove = { templateToMove = templateWithExercises.template },
                            onDelete = { templateToDelete = templateWithExercises.template }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        } else {
            // Édition d'un template
            val currentTemplate = templates.find { it.template.id == editingTemplateId }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                // Nom du template
                item {
                    currentTemplate?.let { template ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = template.template.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (template.template.description.isNotEmpty()) {
                                    Text(
                                        text = template.template.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = OnSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${template.exercises.size} exercice(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Liste des exercices
                if (editingExercises.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Surface.copy(alpha = 0.5f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Aucun exercice\nAppuyez sur + pour en ajouter",
                                    textAlign = TextAlign.Center,
                                    color = OnSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Trouver le groupe superset actif (le dernier groupe qui a des exercices)
                    val activeSupersetsGroups = editingExercises
                        .mapNotNull { it.supersetGroupId }
                        .distinct()
                        .sorted()

                    // Le groupe actif est le dernier groupe qui n'a qu'un seul exercice (en attente d'un partenaire)
                    // ou null s'il n'y a pas de groupe en attente
                    val lastGroupWithOneExercise = activeSupersetsGroups.lastOrNull { groupId ->
                        editingExercises.count { it.supersetGroupId == groupId } == 1
                    }

                    val sortedExercises = editingExercises.sortedBy { it.orderIndex }

                    itemsIndexed(sortedExercises, key = { _, ex -> ex.id }) { index, exercise ->
                        val supersetColor = exercise.supersetGroupId?.let { groupId ->
                            supersetColors.getOrNull((groupId - 1) % supersetColors.size)
                        }

                        // Compter combien d'exercices sont dans le même groupe
                        val exercisesInSameGroup = exercise.supersetGroupId?.let { groupId ->
                            editingExercises.count { it.supersetGroupId == groupId }
                        } ?: 0

                        TemplateExerciseCard(
                            exercise = exercise,
                            onDelete = { viewModel.deleteTemplateExercise(exercise) },
                            onUpdateSetsCount = { newCount ->
                                viewModel.updateTemplateExercise(exercise.copy(defaultSetsCount = newCount))
                            },
                            onUpdateRestTime = { newRestTime ->
                                viewModel.updateTemplateExercise(exercise.copy(restTimeSeconds = newRestTime))
                            },
                            onToggleSuperset = {
                                val newGroupId = if (exercise.supersetGroupId != null) {
                                    // Déjà dans un superset -> le retirer
                                    null
                                } else {
                                    // Pas dans un superset -> rejoindre le groupe en attente ou créer un nouveau
                                    if (lastGroupWithOneExercise != null) {
                                        // Rejoindre le groupe existant qui attend un partenaire
                                        lastGroupWithOneExercise
                                    } else {
                                        // Créer un nouveau groupe
                                        val maxGroup = editingExercises.mapNotNull { it.supersetGroupId }.maxOrNull() ?: 0
                                        maxGroup + 1
                                    }
                                }
                                viewModel.updateTemplateExercise(exercise.copy(supersetGroupId = newGroupId))
                            },
                            onMoveUp = if (index > 0) {
                                {
                                    val previousExercise = sortedExercises[index - 1]
                                    viewModel.swapExerciseOrder(exercise, previousExercise)
                                }
                            } else null,
                            onMoveDown = if (index < sortedExercises.size - 1) {
                                {
                                    val nextExercise = sortedExercises[index + 1]
                                    viewModel.swapExerciseOrder(exercise, nextExercise)
                                }
                            } else null,
                            supersetGroupId = exercise.supersetGroupId,
                            supersetColor = supersetColor,
                            supersetMemberCount = exercisesInSameGroup
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    // Dialog création de template
    if (showCreateTemplateDialog) {
        CreateTemplateDialog(
            onDismiss = { showCreateTemplateDialog = false },
            onConfirm = { name, description ->
                viewModel.createTemplate(name, description)
                showCreateTemplateDialog = false
            }
        )
    }

    // Dialog ajout d'exercice
    if (showAddExerciseDialog) {
        AddTemplateExerciseDialog(
            onDismiss = { showAddExerciseDialog = false },
            onConfirm = { name, setsCount, restTimeSeconds ->
                viewModel.addExerciseToTemplate(name, setsCount, restTimeSeconds)
                showAddExerciseDialog = false
            },
            existingExerciseNames = exerciseNames,
            commonExercises = commonExercises,
            defaultRestSeconds = defaultRestSeconds
        )
    }

    // Dialogs dossiers
    if (showCreateFolderDialog) {
        FolderNameDialog(
            title = "Nouveau dossier",
            confirmLabel = "Créer",
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                viewModel.createFolder(name)
                showCreateFolderDialog = false
            }
        )
    }

    folderToRename?.let { folder ->
        FolderNameDialog(
            title = "Renommer le dossier",
            confirmLabel = "Renommer",
            initialName = folder.name,
            onDismiss = { folderToRename = null },
            onConfirm = { name ->
                viewModel.renameFolder(folder, name)
                folderToRename = null
            }
        )
    }

    folderToDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToDelete = null },
            title = { Text("Supprimer le dossier ?") },
            text = { Text("Le dossier \"${folder.name}\" sera supprimé. Ses séances sont conservées et remises dans « Mes séances ».") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteFolder(folder)
                        folderToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToDelete = null }) { Text("Annuler") }
            }
        )
    }

    templateToMove?.let { template ->
        MoveToFolderDialog(
            templateName = template.name,
            folders = folders,
            currentFolderId = template.folderId,
            onDismiss = { templateToMove = null },
            onMove = { folderId ->
                viewModel.moveTemplateToFolder(template, folderId)
                templateToMove = null
            }
        )
    }

    // Dialog confirmation suppression
    templateToDelete?.let { template ->
        AlertDialog(
            onDismissRequest = { templateToDelete = null },
            title = { Text("Supprimer la séance ?") },
            text = { Text("La séance \"${template.name}\" sera définitivement supprimée.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTemplate(template)
                        templateToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { templateToDelete = null }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun EmptyTemplatesView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = Primary
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Aucune séance",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Créez des séances types\npour gagner du temps",
                style = MaterialTheme.typography.bodyLarge,
                color = OnSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplateCard(
    templateWithExercises: TemplateWithExercises,
    onClick: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = templateWithExercises.template.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (templateWithExercises.template.description.isNotEmpty()) {
                    Text(
                        text = templateWithExercises.template.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${templateWithExercises.exercises.size} exercice(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = Primary
                )

                if (templateWithExercises.exercises.isNotEmpty()) {
                    Text(
                        text = templateWithExercises.exercises.take(3).joinToString(", ") { it.name } +
                                if (templateWithExercises.exercises.size > 3) "..." else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant
                    )
                }
            }

            Row {
                IconButton(onClick = onMove) {
                    Icon(
                        Icons.Default.DriveFileMove,
                        contentDescription = "Déplacer vers un dossier",
                        tint = OnSurfaceVariant
                    )
                }
                IconButton(onClick = onClick) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Éditer",
                        tint = Primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Supprimer",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateExerciseCard(
    exercise: TemplateExercise,
    onDelete: () -> Unit,
    onUpdateSetsCount: (Int) -> Unit,
    onUpdateRestTime: (Int) -> Unit,
    onToggleSuperset: () -> Unit = {},
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    supersetGroupId: Int? = null,
    supersetColor: Color? = null,
    supersetMemberCount: Int = 0
) {
    val isWaitingForPartner = supersetGroupId != null && supersetMemberCount == 1
    val isLinked = supersetGroupId != null && supersetMemberCount >= 2

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = if (supersetGroupId != null && supersetColor != null) {
            BorderStroke(2.dp, if (isWaitingForPartner) supersetColor.copy(alpha = 0.5f) else supersetColor)
        } else null
    ) {
        Column {
            // Indicateur de superset
            if (supersetGroupId != null && supersetColor != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(supersetColor.copy(alpha = if (isWaitingForPartner) 0.1f else 0.2f))
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (isLinked) Icons.Default.Link else Icons.Default.HourglassEmpty,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = supersetColor
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isWaitingForPartner) {
                            "Superset $supersetGroupId - En attente d'un exercice..."
                        } else {
                            "Superset $supersetGroupId ($supersetMemberCount exercices)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = supersetColor
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Boutons de réordonnancement à gauche
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    IconButton(
                        onClick = { onMoveUp?.invoke() },
                        enabled = onMoveUp != null,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowUp,
                            contentDescription = "Monter",
                            tint = if (onMoveUp != null) Primary else OnSurfaceVariant.copy(alpha = 0.3f)
                        )
                    }
                    IconButton(
                        onClick = { onMoveDown?.invoke() },
                        enabled = onMoveDown != null,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = "Descendre",
                            tint = if (onMoveDown != null) Primary else OnSurfaceVariant.copy(alpha = 0.3f)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Séries:",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant
                        )

                        IconButton(
                            onClick = { if (exercise.defaultSetsCount > 1) onUpdateSetsCount(exercise.defaultSetsCount - 1) },
                            modifier = Modifier.size(32.dp),
                            enabled = exercise.defaultSetsCount > 1
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = "Moins",
                                modifier = Modifier.size(16.dp),
                                tint = if (exercise.defaultSetsCount > 1) OnSurfaceVariant else OnSurfaceVariant.copy(alpha = 0.3f)
                            )
                        }

                        Text(
                            text = "${exercise.defaultSetsCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(24.dp),
                            textAlign = TextAlign.Center
                        )

                        IconButton(
                            onClick = { onUpdateSetsCount(exercise.defaultSetsCount + 1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Plus", modifier = Modifier.size(16.dp))
                        }
                    }

                    // Temps de repos
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = OnSurfaceVariant
                        )
                        Text(
                            text = "Repos:",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSurfaceVariant
                        )

                        IconButton(
                            onClick = { if (exercise.restTimeSeconds > 15) onUpdateRestTime(exercise.restTimeSeconds - 15) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Moins", modifier = Modifier.size(16.dp))
                        }

                        Text(
                            text = "${exercise.restTimeSeconds}s",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )

                        IconButton(
                            onClick = { onUpdateRestTime(exercise.restTimeSeconds + 15) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Plus", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Bouton superset
                    IconButton(onClick = onToggleSuperset) {
                        Icon(
                            if (supersetGroupId != null) Icons.Default.LinkOff else Icons.Default.Link,
                            contentDescription = if (supersetGroupId != null) "Retirer du superset" else "Ajouter au superset",
                            tint = if (supersetGroupId != null) supersetColor ?: Primary else OnSurfaceVariant
                        )
                    }

                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTemplateDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle Séance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la séance") },
                    placeholder = { Text("Ex: Push, Pull, Legs...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optionnel)") },
                    placeholder = { Text("Ex: Séance pectoraux, épaules, triceps") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), description.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text("Créer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTemplateExerciseDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, setsCount: Int, restTimeSeconds: Int) -> Unit,
    existingExerciseNames: List<String>,
    commonExercises: List<String> = SettingsManager.DEFAULT_EXERCISES,
    defaultRestSeconds: Int = 180
) {
    var name by remember { mutableStateOf("") }
    var setsCount by remember { mutableStateOf("3") }
    var restTimeSeconds by remember { mutableStateOf(defaultRestSeconds.toString()) }
    var expanded by remember { mutableStateOf(false) }
    // Nom connu proposé quand le nom saisi ressemble à une faute de frappe
    var typoSuggestion by remember { mutableStateOf<String?>(null) }

    val knownNames = remember(existingExerciseNames, commonExercises) {
        existingExerciseNames + commonExercises + SettingsManager.ALL_EXERCISES
    }
    val confirmWith: (String) -> Unit = { exerciseName ->
        onConfirm(exerciseName, setsCount.toIntOrNull() ?: 3, restTimeSeconds.toIntOrNull() ?: defaultRestSeconds)
    }
    val submit: () -> Unit = {
        val typed = name.trim()
        when (val check = ExerciseNames.check(typed, knownNames)) {
            is ExerciseNameCheck.Known -> confirmWith(check.canonical)
            is ExerciseNameCheck.LikelyTypo -> {
                typoSuggestion = check.suggestion
                expanded = false
            }
            ExerciseNameCheck.New -> confirmWith(typed)
        }
    }

    // Suggestions tolérantes aux fautes : favoris, puis historique, puis catalogue
    val suggestions = remember(name, existingExerciseNames, commonExercises) {
        ExerciseNames.suggest(
            query = name,
            favorites = commonExercises,
            history = existingExerciseNames,
            catalog = SettingsManager.ALL_EXERCISES,
            exclude = listOf(name)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter un exercice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded && suggestions.isNotEmpty(),
                    onExpandedChange = { expanded = it }
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            expanded = true
                            typoSuggestion = null
                        },
                        label = { Text("Nom de l'exercice") },
                        placeholder = { Text("Ex: Développé couché") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )

                    ExposedDropdownMenu(
                        expanded = expanded && suggestions.isNotEmpty(),
                        onDismissRequest = { expanded = false }
                    ) {
                        suggestions.forEach { suggestion ->
                            val group = SettingsManager.getMuscleGroup(suggestion.name)
                            DropdownMenuItem(
                                text = { Text(suggestion.name) },
                                leadingIcon = {
                                    Icon(
                                        if (suggestion.fromHistory) Icons.Default.History else Icons.Default.FitnessCenter,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (group != SettingsManager.Companion.MuscleGroup.OTHER) {
                                        Text(
                                            group.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    name = suggestion.name
                                    expanded = false
                                    typoSuggestion = null
                                }
                            )
                        }
                    }
                }

                // Faute de frappe probable : on demande avant de créer un doublon
                typoSuggestion?.let { suggestion ->
                    TypoCorrectionPrompt(
                        typed = name.trim(),
                        suggestion = suggestion,
                        onUseSuggestion = { confirmWith(suggestion) },
                        onKeepTyped = { confirmWith(name.trim()) }
                    )
                }

                OutlinedTextField(
                    value = setsCount,
                    onValueChange = {
                        if (it.isEmpty() || it.toIntOrNull() != null) {
                            setsCount = it
                        }
                    },
                    label = { Text("Nombre de séries") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = restTimeSeconds,
                    onValueChange = {
                        restTimeSeconds = it.filter { c -> c.isDigit() }.take(3)
                    },
                    label = { Text("Temps de repos (secondes)") },
                    placeholder = { Text("$defaultRestSeconds") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Default.Timer, contentDescription = null)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                enabled = name.isNotBlank() && typoSuggestion == null
            ) {
                Text("Ajouter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
