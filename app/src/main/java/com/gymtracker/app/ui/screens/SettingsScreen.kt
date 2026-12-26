package com.gymtracker.app.ui.screens

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.data.ThemeColor
import com.gymtracker.app.data.model.ExportData
import com.gymtracker.app.data.model.TemplateExportData
import com.gymtracker.app.data.repository.GymRepository
import com.gymtracker.app.ui.theme.*
import com.gymtracker.app.ui.components.TypoCorrectionPrompt
import com.gymtracker.app.util.ExerciseNameCheck
import com.gymtracker.app.util.ExerciseNames
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settingsManager: SettingsManager,
    repository: GymRepository,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isDarkTheme by settingsManager.isDarkTheme.collectAsState(initial = true)
    val themeColor by settingsManager.themeColor.collectAsState(initial = ThemeColor.GREEN)
    val commonExercises by settingsManager.commonExercises.collectAsState(initial = SettingsManager.DEFAULT_EXERCISES)
    val welcomeText by settingsManager.welcomeText.collectAsState(initial = SettingsManager.DEFAULT_WELCOME_TEXT)
    val welcomeImageUri by settingsManager.welcomeImageUri.collectAsState(initial = null)
    val weeklySessionsGoal by settingsManager.weeklySessionsGoal.collectAsState(initial = 4)
    val weeklyMinutesGoal by settingsManager.weeklyMinutesGoal.collectAsState(initial = 120)
    val loadIncrementKg by settingsManager.loadIncrementKg.collectAsState(initial = 1.25f)
    val staleWorkoutHours by settingsManager.staleWorkoutHours.collectAsState(initial = 6)
    val trackRir by settingsManager.trackRir.collectAsState(initial = true)
    val trackMiorep by settingsManager.trackMiorep.collectAsState(initial = true)
    val showSuggestions by settingsManager.showSuggestions.collectAsState(initial = true)
    val showPrCelebration by settingsManager.showPrCelebration.collectAsState(initial = true)
    val plateCalculatorEnabled by settingsManager.plateCalculatorEnabled.collectAsState(initial = true)
    val barWeightKg by settingsManager.barWeightKg.collectAsState(initial = 20f)
    val showWeeklyGoals by settingsManager.showWeeklyGoals.collectAsState(initial = true)
    val restTimerEnabled by settingsManager.restTimerEnabled.collectAsState(initial = true)
    val restTimerSound by settingsManager.restTimerSound.collectAsState(initial = true)
    val restTimerVibration by settingsManager.restTimerVibration.collectAsState(initial = true)
    val defaultRestSeconds by settingsManager.defaultRestSeconds.collectAsState(initial = 180)

    var showAddExerciseDialog by remember { mutableStateOf(false) }
    var exerciseToRemove by remember { mutableStateOf<String?>(null) }
    var showDeleteDataDialog by remember { mutableStateOf(false) }
    var showImportResultDialog by remember { mutableStateOf<String?>(null) }
    var showWelcomeTextDialog by remember { mutableStateOf(false) }

    // Launcher pour sélectionner le fichier d'import
    val importDataLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                val result = importData(context, repository, it)
                showImportResultDialog = result
            }
        }
    }

    val importTemplatesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            scope.launch {
                val result = importTemplates(context, repository, it)
                showImportResultDialog = result
            }
        }
    }

    // Launcher pour sélectionner l'image d'accueil
    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // Prendre les permissions persistantes pour l'URI
            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Ignorer si les permissions persistantes ne sont pas disponibles
            }
            scope.launch {
                settingsManager.setWelcomeImageUri(it.toString())
                onShowSnackbar("Image d'accueil mise à jour")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Réglages", style = MaterialTheme.typography.headlineSmall) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Background,
                    titleContentColor = OnBackground
                )
            )
        },
        containerColor = Background
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            // Section Export/Sauvegarde
            item {
                SettingsSection(title = "Sauvegarde") {
                    SettingsItem(
                        icon = Icons.Default.Upload,
                        title = "Exporter les données",
                        subtitle = "Historique, séances et performances",
                        onClick = {
                            scope.launch {
                                exportData(context, repository, onShowSnackbar)
                            }
                        }
                    )

                    Divider(color = SurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    SettingsItem(
                        icon = Icons.Default.Download,
                        title = "Importer les données",
                        subtitle = "Restaurer depuis un fichier JSON",
                        onClick = {
                            importDataLauncher.launch("application/json")
                        }
                    )

                    Divider(color = SurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        "Templates de séances",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    exportTemplates(context, repository, onShowSnackbar)
                                }
                            }
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exporter")
                        }

                        TextButton(
                            onClick = { importTemplatesLauncher.launch("application/json") }
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importer")
                        }
                    }
                }
            }

            // Section Apparence
            item {
                SettingsSection(title = "Apparence") {
                    // Thème sombre/clair
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                contentDescription = null,
                                tint = Primary
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    "Thème sombre",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    if (isDarkTheme) "Activé" else "Désactivé",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = { newValue ->
                                scope.launch {
                                    settingsManager.setDarkTheme(newValue)
                                    updateThemeMode(newValue)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Primary,
                                checkedTrackColor = Primary.copy(alpha = 0.5f)
                            )
                        )
                    }

                    Divider(color = SurfaceVariant)

                    // Couleur du thème
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = null,
                                tint = Primary
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                "Couleur principale",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(ThemeColor.entries.toList()) { color ->
                                ColorOption(
                                    color = color,
                                    isSelected = themeColor == color,
                                    dark = isDarkTheme,
                                    onClick = {
                                        scope.launch {
                                            settingsManager.setThemeColor(color)
                                            updatePrimaryColor(color)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Section Personnalisation
            item {
                SettingsSection(title = "Personnalisation") {
                    // Texte d'accueil
                    SettingsItem(
                        icon = Icons.Default.TextFields,
                        title = "Texte d'accueil",
                        subtitle = welcomeText,
                        onClick = { showWelcomeTextDialog = true }
                    )

                    Divider(color = SurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))

                    // Image d'accueil
                    SettingsItem(
                        icon = Icons.Default.Image,
                        title = "Image d'accueil",
                        subtitle = if (welcomeImageUri != null) "Image personnalisée" else "Icône par défaut",
                        onClick = { imageLauncher.launch("image/*") }
                    )

                    if (welcomeImageUri != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                scope.launch {
                                    settingsManager.setWelcomeImageUri(null)
                                    onShowSnackbar("Image d'accueil supprimée")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = null,
                                tint = Error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Supprimer l'image", color = Error)
                        }
                    }
                }
            }

            // Section Séance : ce qui s'affiche pendant l'entraînement
            item {
                SettingsSection(title = "Séance") {
                    SettingsSwitchRow(
                        icon = Icons.Default.Speed,
                        title = "Suivre le RIR",
                        subtitle = "Reps encore en réserve sous chaque série, reprises d'une séance à l'autre",
                        checked = trackRir,
                        onCheckedChange = { scope.launch { settingsManager.setTrackRir(it) } }
                    )

                    Divider(color = SurfaceVariant)

                    SettingsSwitchRow(
                        icon = Icons.Default.Bolt,
                        title = "Suivre les mioreps",
                        subtitle = "Champ mio sous chaque série (1 miorep = 1/3 de rep)",
                        checked = trackMiorep,
                        onCheckedChange = { scope.launch { settingsManager.setTrackMiorep(it) } }
                    )

                    Divider(color = SurfaceVariant)

                    SettingsSwitchRow(
                        icon = Icons.Default.TrendingUp,
                        title = "Suggestions de progression",
                        subtitle = "Objectif de charge proposé sur chaque exercice",
                        checked = showSuggestions,
                        onCheckedChange = { scope.launch { settingsManager.setShowSuggestions(it) } }
                    )

                    Divider(color = SurfaceVariant)

                    SettingsSwitchRow(
                        icon = Icons.Default.EmojiEvents,
                        title = "Célébrer les records",
                        subtitle = "Bannière quand un record de charge ou de 1RM est battu",
                        checked = showPrCelebration,
                        onCheckedChange = { scope.launch { settingsManager.setShowPrCelebration(it) } }
                    )

                    Divider(color = SurfaceVariant)

                    SettingsSwitchRow(
                        icon = Icons.Default.Calculate,
                        title = "Calculateur de disques",
                        subtitle = "Bouton sur chaque exercice : quels disques mettre (20, 15, 10, 5, 2,5, 1,25 kg)",
                        checked = plateCalculatorEnabled,
                        onCheckedChange = { scope.launch { settingsManager.setPlateCalculatorEnabled(it) } }
                    )

                    if (plateCalculatorEnabled) {
                        Column(modifier = Modifier.fillMaxWidth().padding(start = 36.dp, bottom = 8.dp)) {
                            Text("Barre par défaut", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                com.gymtracker.app.util.PlateCalculator.BAR_CHOICES.forEach { bar ->
                                    FilterChip(
                                        selected = barWeightKg == bar,
                                        onClick = { scope.launch { settingsManager.setBarWeightKg(bar) } },
                                        label = { Text(com.gymtracker.app.ui.components.barLabel(bar)) }
                                    )
                                }
                            }
                        }
                    }

                    Divider(color = SurfaceVariant)

                    // Incrément de charge
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Incrément de charge", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text("Pas des boutons +/- et des suggestions", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val increments = listOf(0.5f, 1f, 1.25f, 2.5f, 5f)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            increments.forEach { inc ->
                                val label = if (inc == inc.toInt().toFloat()) "+${inc.toInt()} kg" else "+$inc kg"
                                FilterChip(
                                    selected = loadIncrementKg == inc,
                                    onClick = { scope.launch { settingsManager.setLoadIncrementKg(inc) } },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Primary,
                                        selectedLabelColor = OnPrimary
                                    )
                                )
                            }
                        }
                    }

                    Divider(color = SurfaceVariant)

                    // Seuil séance abandonnée
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Alerte séance abandonnée", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text("Dialogue si la séance dure plus de…", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                                }
                            }
                            Text("${staleWorkoutHours}h", style = MaterialTheme.typography.titleMedium, color = Primary, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = staleWorkoutHours.toFloat(),
                            onValueChange = { scope.launch { settingsManager.setStaleWorkoutHours(it.toInt()) } },
                            valueRange = 1f..24f,
                            steps = 22,
                            colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("1h", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                            Text("24h", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                        }
                    }
                }
            }

            // Section Timer de repos
            item {
                SettingsSection(title = "Timer de repos") {
                    SettingsSwitchRow(
                        icon = Icons.Default.Timer,
                        title = "Lancer le timer",
                        subtitle = "Décompte de repos quand une série est validée",
                        checked = restTimerEnabled,
                        onCheckedChange = { scope.launch { settingsManager.setRestTimerEnabled(it) } }
                    )

                    // Les options du timer n'ont de sens que s'il est actif
                    if (restTimerEnabled) {
                        Divider(color = SurfaceVariant)

                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.HourglassBottom, contentDescription = null, tint = Primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Repos par défaut", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        "Proposé quand tu ajoutes un exercice ou un exercice de template",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SettingsManager.REST_DURATION_CHOICES.forEach { seconds ->
                                    FilterChip(
                                        selected = defaultRestSeconds == seconds,
                                        onClick = { scope.launch { settingsManager.setDefaultRestSeconds(seconds) } },
                                        label = { Text(formatRestDuration(seconds)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Primary,
                                            selectedLabelColor = OnPrimary
                                        )
                                    )
                                }
                            }
                        }

                        Divider(color = SurfaceVariant)

                        SettingsSwitchRow(
                            icon = Icons.Default.VolumeUp,
                            title = "Son à la fin",
                            subtitle = "Sonnerie quand le repos est terminé",
                            checked = restTimerSound,
                            onCheckedChange = { scope.launch { settingsManager.setRestTimerSound(it) } }
                        )

                        Divider(color = SurfaceVariant)

                        SettingsSwitchRow(
                            icon = Icons.Default.Vibration,
                            title = "Vibration à la fin",
                            subtitle = "Le téléphone vibre quand le repos est terminé",
                            checked = restTimerVibration,
                            onCheckedChange = { scope.launch { settingsManager.setRestTimerVibration(it) } }
                        )
                    }
                }
            }

            // Section Objectifs
            item {
                SettingsSection(title = "Objectifs") {
                    SettingsSwitchRow(
                        icon = Icons.Default.Flag,
                        title = "Objectifs de la semaine",
                        subtitle = "Carte de progression hebdomadaire sur l'accueil",
                        checked = showWeeklyGoals,
                        onCheckedChange = { scope.launch { settingsManager.setShowWeeklyGoals(it) } }
                    )

                    if (showWeeklyGoals) {
                        Divider(color = SurfaceVariant)

                        // Objectif séances/semaine
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Séances / semaine", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                }
                                Text("$weeklySessionsGoal", style = MaterialTheme.typography.titleMedium, color = Primary, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = weeklySessionsGoal.toFloat(),
                                onValueChange = { scope.launch { settingsManager.setWeeklySessionsGoal(it.toInt()) } },
                                valueRange = 1f..7f,
                                steps = 5,
                                colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("1", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                Text("7", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                            }
                        }

                        Divider(color = SurfaceVariant)

                        // Objectif minutes/semaine
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = Primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Temps / semaine", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                }
                                Text("$weeklyMinutesGoal min", style = MaterialTheme.typography.titleMedium, color = Primary, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = weeklyMinutesGoal.toFloat(),
                                onValueChange = { scope.launch { settingsManager.setWeeklyMinutesGoal((it / 15).toInt() * 15) } },
                                valueRange = 30f..360f,
                                colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("30 min", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                Text("6h", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Section Exercices par défaut
            item {
                SettingsSection(title = "Exercices par défaut") {
                    Text(
                        "Ces exercices sont proposés lors de l'ajout d'un nouvel exercice",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    commonExercises.forEach { exercise ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                exercise,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(
                                onClick = { exerciseToRemove = exercise }
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Supprimer",
                                    tint = OnSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { showAddExerciseDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ajouter un exercice")
                    }
                }
            }

            // Section Zone dangereuse
            item {
                SettingsSection(title = "Zone dangereuse") {
                    SettingsItem(
                        icon = Icons.Default.DeleteForever,
                        title = "Supprimer toutes les données",
                        subtitle = "Cette action est irréversible",
                        onClick = { showDeleteDataDialog = true }
                    )
                }
            }

            // Info version
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "gros biscoto mdr v1.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = OnSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Dialog ajouter exercice avec autocomplétion
    if (showAddExerciseDialog) {
        var newExercise by remember { mutableStateOf("") }
        var expanded by remember { mutableStateOf(false) }
        var typoSuggestion by remember { mutableStateOf<String?>(null) }

        // Suggestions tolérantes aux fautes, sans ceux déjà dans la liste
        val filteredExercises = remember(newExercise, commonExercises) {
            ExerciseNames.suggest(
                query = newExercise,
                favorites = emptyList(),
                history = emptyList(),
                catalog = SettingsManager.ALL_EXERCISES,
                exclude = commonExercises + newExercise
            ).map { it.name }
        }
        val addExercise: (String) -> Unit = { name ->
            scope.launch { settingsManager.addCommonExercise(name) }
            showAddExerciseDialog = false
        }
        val submit: () -> Unit = {
            val typed = newExercise.trim()
            when (val check = ExerciseNames.check(typed, commonExercises + SettingsManager.ALL_EXERCISES)) {
                is ExerciseNameCheck.Known -> addExercise(check.canonical)
                is ExerciseNameCheck.LikelyTypo -> {
                    typoSuggestion = check.suggestion
                    expanded = false
                }
                ExerciseNameCheck.New -> addExercise(typed)
            }
        }

        AlertDialog(
            onDismissRequest = { showAddExerciseDialog = false },
            title = { Text("Ajouter un exercice") },
            text = {
                Column {
                    ExposedDropdownMenuBox(
                        expanded = expanded && filteredExercises.isNotEmpty() && newExercise.isNotEmpty(),
                        onExpandedChange = { expanded = it }
                    ) {
                        OutlinedTextField(
                            value = newExercise,
                            onValueChange = {
                                newExercise = it
                                expanded = true
                                typoSuggestion = null
                            },
                            label = { Text("Nom de l'exercice") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )

                        ExposedDropdownMenu(
                            expanded = expanded && filteredExercises.isNotEmpty() && newExercise.isNotEmpty(),
                            onDismissRequest = { expanded = false }
                        ) {
                            filteredExercises.forEach { suggestion ->
                                DropdownMenuItem(
                                    text = { Text(suggestion) },
                                    onClick = {
                                        newExercise = suggestion
                                        expanded = false
                                        typoSuggestion = null
                                    }
                                )
                            }
                        }
                    }

                    typoSuggestion?.let { suggestion ->
                        Spacer(modifier = Modifier.height(8.dp))
                        TypoCorrectionPrompt(
                            typed = newExercise.trim(),
                            suggestion = suggestion,
                            onUseSuggestion = { addExercise(suggestion) },
                            onKeepTyped = { addExercise(newExercise.trim()) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = submit,
                    enabled = newExercise.isNotBlank() && typoSuggestion == null
                ) {
                    Text("Ajouter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddExerciseDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialog confirmation suppression exercice
    exerciseToRemove?.let { exercise ->
        AlertDialog(
            onDismissRequest = { exerciseToRemove = null },
            title = { Text("Supprimer l'exercice ?") },
            text = { Text("\"$exercise\" ne sera plus proposé par défaut.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            settingsManager.removeCommonExercise(exercise)
                        }
                        exerciseToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Error)
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { exerciseToRemove = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialog confirmation suppression de toutes les données
    if (showDeleteDataDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDataDialog = false },
            title = { Text("Supprimer toutes les données ?") },
            text = {
                Text(
                    "Cette action supprimera définitivement :\n" +
                    "• Tout l'historique des séances\n" +
                    "• Tous les templates\n" +
                    "• Toutes les performances\n\n" +
                    "Cette action est IRRÉVERSIBLE."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            repository.deleteAllData()
                            onShowSnackbar("Toutes les données ont été supprimées")
                        }
                        showDeleteDataDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Error)
                ) {
                    Text("Supprimer tout")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDataDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialog résultat import
    showImportResultDialog?.let { result ->
        AlertDialog(
            onDismissRequest = { showImportResultDialog = null },
            title = { Text("Import terminé") },
            text = { Text(result) },
            confirmButton = {
                Button(onClick = { showImportResultDialog = null }) {
                    Text("OK")
                }
            }
        )
    }

    // Dialog modification texte d'accueil
    if (showWelcomeTextDialog) {
        var newWelcomeText by remember { mutableStateOf(welcomeText) }

        AlertDialog(
            onDismissRequest = { showWelcomeTextDialog = false },
            title = { Text("Modifier le texte d'accueil") },
            text = {
                OutlinedTextField(
                    value = newWelcomeText,
                    onValueChange = { newWelcomeText = it },
                    label = { Text("Texte d'accueil") },
                    placeholder = { Text(SettingsManager.DEFAULT_WELCOME_TEXT) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            settingsManager.setWelcomeText(newWelcomeText.trim())
                            onShowSnackbar("Texte d'accueil mis à jour")
                        }
                        showWelcomeTextDialog = false
                    }
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWelcomeTextDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

/** Ligne de réglage on/off : icône, titre, explication, interrupteur. */
@Composable
private fun SettingsSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (checked) Primary else OnSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Primary,
                checkedTrackColor = Primary.copy(alpha = 0.5f)
            )
        )
    }
}

/** 90 -> « 1 min 30 », 120 -> « 2 min » */
private fun formatRestDuration(seconds: Int): String {
    val minutes = seconds / 60
    val rest = seconds % 60
    return when {
        minutes == 0 -> "${rest} s"
        rest == 0 -> "$minutes min"
        else -> "$minutes min $rest"
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Primary
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = OnSurfaceVariant
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = OnSurfaceVariant
        )
    }
}

@Composable
private fun ColorOption(
    color: ThemeColor,
    isSelected: Boolean,
    dark: Boolean,
    onClick: () -> Unit
) {
    // La pastille montre l'accent tel qu'il apparaîtra dans l'app (ton dérivé
    // pour le thème courant), pas la teinte de base brute
    val palette = remember(color, dark) { PaletteBuilder.build(ThemeColors.base(color), dark) }
    val colorValue = palette.primary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colorValue)
                .then(
                    if (isSelected) {
                        Modifier.border(3.dp, OnSurface, CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Sélectionné",
                    tint = palette.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            color.displayName,
            style = MaterialTheme.typography.bodySmall,
            color = if (isSelected) Primary else OnSurfaceVariant
        )
    }
}

private suspend fun exportData(
    context: Context,
    repository: GymRepository,
    onShowSnackbar: (String) -> Unit
) {
    try {
        val exportData = repository.exportAllData()
        val gson = GsonBuilder().setPrettyPrinting().create()
        val json = gson.toJson(exportData)

        val dateFormat = SimpleDateFormat("dd-MM-yy-HH'h'mm", Locale.getDefault())
        val fileName = "${dateFormat.format(Date())}.json"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

            uri?.let {
                resolver.openOutputStream(it)?.use { outputStream ->
                    outputStream.write(json.toByteArray())
                }

                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)

                onShowSnackbar("Export enregistré dans Téléchargements : $fileName")
            } ?: run {
                onShowSnackbar("Erreur : impossible de créer le fichier")
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName)
            FileOutputStream(file).use { it.write(json.toByteArray()) }
            onShowSnackbar("Export enregistré dans Téléchargements : $fileName")
        }
    } catch (e: Exception) {
        onShowSnackbar("Erreur lors de l'export : ${e.message}")
    }
}

private suspend fun importData(
    context: Context,
    repository: GymRepository,
    uri: Uri
): String {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val json = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
        inputStream?.close()

        if (json.isBlank()) {
            return "Erreur : fichier vide"
        }

        val gson = Gson()
        val exportData = gson.fromJson(json, ExportData::class.java)

        val importedCount = repository.importData(exportData)

        "Import réussi !\n• ${importedCount.first} séance(s) importée(s)\n• ${importedCount.second} exercice(s) importé(s)"
    } catch (e: Exception) {
        "Erreur lors de l'import : ${e.message}"
    }
}

private suspend fun exportTemplates(
    context: Context,
    repository: GymRepository,
    onShowSnackbar: (String) -> Unit
) {
    try {
        val exportData = repository.exportTemplatesData()
        val gson = GsonBuilder().setPrettyPrinting().create()
        val json = gson.toJson(exportData)

        val dateFormat = SimpleDateFormat("dd-MM-yy-HH'h'mm", Locale.getDefault())
        val fileName = "templates-${dateFormat.format(Date())}.json"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

            uri?.let {
                resolver.openOutputStream(it)?.use { outputStream ->
                    outputStream.write(json.toByteArray())
                }

                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)

                onShowSnackbar("Templates exportés : $fileName")
            } ?: run {
                onShowSnackbar("Erreur : impossible de créer le fichier")
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName)
            FileOutputStream(file).use { it.write(json.toByteArray()) }
            onShowSnackbar("Templates exportés : $fileName")
        }
    } catch (e: Exception) {
        onShowSnackbar("Erreur export templates : ${e.message}")
    }
}

private suspend fun importTemplates(
    context: Context,
    repository: GymRepository,
    uri: Uri
): String {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val json = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
        inputStream?.close()

        if (json.isBlank()) {
            return "Erreur : fichier vide"
        }

        val gson = Gson()
        val exportData = gson.fromJson(json, TemplateExportData::class.java)
        val importedCount = repository.importTemplatesData(exportData)

        "Import templates réussi !\n• ${importedCount.first} template(s) importé(s)\n• ${importedCount.second} exercice(s) importé(s)"
    } catch (e: Exception) {
        "Erreur import templates : ${e.message}"
    }
}

