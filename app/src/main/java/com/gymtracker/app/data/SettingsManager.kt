package com.gymtracker.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.gymtracker.app.util.normalizeForSearch

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gym_settings")

/**
 * Couleurs de thème disponibles
 */
enum class ThemeColor(val displayName: String) {
    GREEN("Vert"),
    BLUE("Bleu"),
    PURPLE("Violet"),
    PINK("Rose"),
    ORANGE("Orange"),
    RED("Rouge"),
    TEAL("Turquoise")
}

/**
 * Gestionnaire des préférences de l'application
 */
class SettingsManager(private val context: Context) {

    companion object {
        private val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        private val THEME_COLOR = stringPreferencesKey("theme_color")
        private val COMMON_EXERCISES = stringPreferencesKey("common_exercises")
        private val WELCOME_TEXT = stringPreferencesKey("welcome_text")
        private val WELCOME_IMAGE_URI = stringPreferencesKey("welcome_image_uri")
        private val CUSTOM_MUSCLE_GROUPS = stringPreferencesKey("custom_muscle_groups")
        private val WEEKLY_SESSIONS_GOAL = intPreferencesKey("weekly_sessions_goal")
        private val WEEKLY_MINUTES_GOAL = intPreferencesKey("weekly_minutes_goal")
        private val LOAD_INCREMENT_KG = floatPreferencesKey("load_increment_kg")
        private val STALE_WORKOUT_HOURS = intPreferencesKey("stale_workout_hours")
        private val TRACK_RIR = booleanPreferencesKey("track_rir")
        private val TRACK_MIOREP = booleanPreferencesKey("track_miorep")
        private val SHOW_SUGGESTIONS = booleanPreferencesKey("show_suggestions")
        private val SHOW_PR_CELEBRATION = booleanPreferencesKey("show_pr_celebration")
        private val SHOW_WEEKLY_GOALS = booleanPreferencesKey("show_weekly_goals")
        private val REST_TIMER_ENABLED = booleanPreferencesKey("rest_timer_enabled")
        private val REST_TIMER_SOUND = booleanPreferencesKey("rest_timer_sound")
        private val REST_TIMER_VIBRATION = booleanPreferencesKey("rest_timer_vibration")
        private val DEFAULT_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        private val LAST_TEMPLATE_FOLDER_ID = longPreferencesKey("last_template_folder_id")
        private val PLATE_CALCULATOR_ENABLED = booleanPreferencesKey("plate_calculator_enabled")
        private val BAR_WEIGHT_KG = floatPreferencesKey("bar_weight_kg")

        /** Durées proposées pour le repos par défaut (secondes) */
        val REST_DURATION_CHOICES = listOf(60, 90, 120, 180, 240)

        // Map mutable pour les mappings personnalisés (chargés au démarrage)
        private val customMuscleGroupMappings = mutableMapOf<String, MuscleGroup>()

        // Texte d'accueil par défaut
        const val DEFAULT_WELCOME_TEXT = "let's gooooooo"

        // Exercices proposés en raccourci dans « Nouvel exercice »
        // (personnalisables dans Réglages → Exercices par défaut)
        val DEFAULT_EXERCISES = listOf(
            "Développé couché",
            "Développé incliné",
            "Squat",
            "Soulevé de terre",
            "Tractions",
            "Tirage vertical",
            "Rowing barre",
            "Développé épaules",
            "Élévations latérales",
            "Curl biceps",
            "Extension triceps",
            "Dips",
            "Leg press",
            "Leg extension",
            "Leg curl",
            "Hip thrust",
            "Crunch"
        )

        // Groupes musculaires
        enum class MuscleGroup(val displayName: String) {
            CHEST("Pectoraux"),
            BACK("Dos"),
            SHOULDERS("Épaules"),
            BICEPS("Biceps"),
            TRICEPS("Triceps"),
            LEGS("Jambes"),
            ABS("Abdominaux"),
            OTHER("Autre")
        }

        /**
         * Catalogue des exercices, rangés par groupe musculaire. C'est la seule
         * source : la liste complète (autocomplétion) et le classement par
         * groupe (statistiques) en sont dérivés.
         */
        val EXERCISE_CATALOG: Map<MuscleGroup, List<String>> = linkedMapOf(
            MuscleGroup.CHEST to listOf(
                "Développé couché",
                "Développé couché haltères",
                "Développé couché machine",
                "Développé couché Smith",
                "Développé incliné",
                "Développé incliné haltères",
                "Développé incliné machine",
                "Développé incliné Smith",
                "Développé décliné",
                "Développé décliné haltères",
                "Chest press",
                "Écarté couché",
                "Écarté incliné",
                "Écarté poulie",
                "Écarté poulie basse",
                "Écarté poulie haute",
                "Écarté machine",
                "Pec deck",
                "Poulie vis-à-vis",
                "Pompes",
                "Pompes déclinées",
                "Pompes lestées",
                "Dips",
                "Dips pectoraux",
                "Dips lestés",
                "Svend press"
            ),
            MuscleGroup.BACK to listOf(
                "Tractions",
                "Tractions lestées",
                "Tractions supination",
                "Tractions prise neutre",
                "Tractions assistées",
                "Tirage vertical",
                "Tirage vertical prise serrée",
                "Tirage vertical prise neutre",
                "Tirage vertical unilatéral",
                "Tirage horizontal",
                "Tirage horizontal unilatéral",
                "Tirage poitrine",
                "Tirage bras tendus",
                "Rowing barre",
                "Rowing haltère",
                "Rowing T-bar",
                "Rowing machine",
                "Rowing poulie basse",
                "Rowing Pendlay",
                "Rowing poitrine appuyée",
                "Seal row",
                "Meadows row",
                "Pullover",
                "Pullover poulie",
                "Soulevé de terre",
                "Soulevé de terre sumo",
                "Rack pull",
                "Good morning",
                "Banc lombaires",
                "Extensions lombaires",
                "Hyperextensions",
                "Shrugs",
                "Shrugs haltères"
            ),
            MuscleGroup.SHOULDERS to listOf(
                "Développé épaules",
                "Développé militaire",
                "Développé militaire haltères",
                "Développé épaules machine",
                "Développé Arnold",
                "Landmine press",
                "Élévations latérales",
                "Élévations latérales poulie",
                "Élévations latérales machine",
                "Élévations latérales unilatérales",
                "Élévations frontales",
                "Élévations frontales poulie",
                "Oiseau",
                "Oiseau poulie",
                "Pec deck inversé",
                "Face pull",
                "Rowing menton",
                "Y-raise"
            ),
            MuscleGroup.BICEPS to listOf(
                "Curl biceps",
                "Curl biceps barre",
                "Curl biceps haltères",
                "Curl barre EZ",
                "Curl marteau",
                "Curl marteau corde",
                "Curl pupitre",
                "Curl pupitre machine",
                "Curl incliné",
                "Curl concentration",
                "Curl poulie basse",
                "Curl poulie haute",
                "Bayesian curl",
                "Curl araignée",
                "Curl Zottman",
                "Curl inversé",
                "Drag curl",
                "Curl 21"
            ),
            MuscleGroup.TRICEPS to listOf(
                "Extension triceps",
                "Extension triceps poulie",
                "Extension triceps corde",
                "Extension unilatérale poulie",
                "Pushdown barre",
                "Pushdown corde",
                "Extension nuque",
                "Extension nuque poulie",
                "Extension nuque haltère",
                "Barre au front",
                "Barre au front haltères",
                "Skull crusher",
                "Développé couché prise serrée",
                "JM press",
                "Dips triceps",
                "Dips machine",
                "Kickback",
                "Kickback poulie"
            ),
            MuscleGroup.LEGS to listOf(
                "Squat",
                "Back squat",
                "Squat barre devant",
                "Squat goblet",
                "Squat bulgare",
                "Squat Smith",
                "Squat pendule",
                "Hack squat",
                "Belt squat",
                "Sissy squat",
                "Leg press",
                "Presse à cuisses",
                "Presse 45°",
                "Fentes",
                "Fentes marchées",
                "Fentes arrière",
                "Step-up",
                "Leg extension",
                "Leg curl",
                "Leg curl assis",
                "Leg curl allongé",
                "Nordic curl",
                "Soulevé de terre jambes tendues",
                "Soulevé de terre roumain",
                "Hip thrust",
                "Hip thrust machine",
                "Pont fessier",
                "Kickback fessiers poulie",
                "Abducteurs machine",
                "Adducteurs machine",
                "Mollets debout",
                "Mollets assis",
                "Presse mollets"
            ),
            MuscleGroup.ABS to listOf(
                "Crunch",
                "Crunch poulie",
                "Crunch machine",
                "Crunch inversé",
                "Crunch décliné",
                "Sit-up",
                "Relevé de jambes",
                "Relevé de jambes suspendu",
                "Relevé de genoux",
                "Planche",
                "Gainage latéral",
                "Russian twist",
                "Ab wheel",
                "Dead bug",
                "Pallof press",
                "Woodchopper"
            ),
            MuscleGroup.OTHER to listOf(
                "Curl poignets",
                "Curl poignets inversé",
                "Farmer walk",
                "Kettlebell swing",
                "Clean and jerk",
                "Snatch",
                "Burpees",
                "Rameur",
                "Vélo",
                "Tapis de course",
                "Elliptique",
                "Corde à sauter"
            )
        )

        // Liste complète, dans l'ordre du catalogue
        val ALL_EXERCISES: List<String> = EXERCISE_CATALOG.values.flatten().distinct()

        // Mapping exercice -> groupe musculaire (premier groupe rencontré)
        val EXERCISE_TO_MUSCLE_GROUP: Map<String, MuscleGroup> = buildMap {
            EXERCISE_CATALOG.forEach { (group, names) -> names.forEach { putIfAbsent(it, group) } }
        }

        // Même mapping, indexé par nom normalisé (sans accents ni majuscules)
        private val NORMALIZED_MUSCLE_GROUPS: Map<String, MuscleGroup> =
            EXERCISE_TO_MUSCLE_GROUP.mapKeys { it.key.normalizeForSearch() }

        /**
         * Récupère le groupe musculaire d'un exercice
         */
        fun getMuscleGroup(exerciseName: String): MuscleGroup {
            // Cherche d'abord dans les mappings personnalisés
            customMuscleGroupMappings[exerciseName]?.let { return it }

            // Correspondance exacte, puis à la casse et aux accents près
            EXERCISE_TO_MUSCLE_GROUP[exerciseName]?.let { return it }
            val key = exerciseName.normalizeForSearch()
            NORMALIZED_MUSCLE_GROUPS[key]?.let { return it }

            // Nom du catalogue contenu dans le nom : « Tractions lestées assistées »
            // → « Tractions lestées ». Le plus long gagne, pour que « Leg curl
            // allongé » reste aux jambes au lieu de partir avec un « curl » biceps.
            NORMALIZED_MUSCLE_GROUPS.entries
                .filter { key.contains(it.key) }
                .maxByOrNull { it.key.length }
                ?.let { return it.value }

            // Nom partiel d'un exercice du catalogue : « Développé » → « Développé couché »
            if (key.length >= 4) {
                NORMALIZED_MUSCLE_GROUPS.entries.firstOrNull { it.key.contains(key) }?.let { return it.value }
            }

            // Détection par mots-clés
            fun has(vararg words: String) = words.any { key.contains(it) }
            return when {
                has("lombaire") -> MuscleGroup.BACK
                has("pec", "developpe couche", "ecarte", "dips", "chest") -> MuscleGroup.CHEST
                has("traction", "rowing", "tirage", "dos", "shrug", "pull") -> MuscleGroup.BACK
                has("epaule", "lateral", "militaire", "oiseau", "deltoide") -> MuscleGroup.SHOULDERS
                has("bicep", "curl") -> MuscleGroup.BICEPS
                has("tricep", "extension", "pushdown", "kickback") -> MuscleGroup.TRICEPS
                has("squat", "leg", "jambe", "fente", "mollet", "hip thrust", "fessier", "adducteur", "abducteur", "presse") -> MuscleGroup.LEGS
                has("abdo", "crunch", "planche", "gainage", "oblique") -> MuscleGroup.ABS
                else -> MuscleGroup.OTHER
            }
        }

        /**
         * Définit un mapping personnalisé pour un exercice
         */
        fun setCustomMuscleGroup(exerciseName: String, muscleGroup: MuscleGroup) {
            customMuscleGroupMappings[exerciseName] = muscleGroup
        }

        /**
         * Charge les mappings personnalisés depuis une chaîne
         */
        fun loadCustomMappings(data: String) {
            customMuscleGroupMappings.clear()
            if (data.isNotBlank()) {
                data.split("|||").forEach { entry ->
                    val parts = entry.split(":::")
                    if (parts.size == 2) {
                        try {
                            customMuscleGroupMappings[parts[0]] = MuscleGroup.valueOf(parts[1])
                        } catch (e: Exception) { /* ignorer */ }
                    }
                }
            }
        }

        /**
         * Sérialise les mappings personnalisés
         */
        fun serializeCustomMappings(): String {
            return customMuscleGroupMappings.entries.joinToString("|||") { "${it.key}:::${it.value.name}" }
        }
    }

    // Thème sombre
    val isDarkTheme: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[IS_DARK_THEME] ?: true
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[IS_DARK_THEME] = isDark
        }
    }

    // Couleur du thème
    val themeColor: Flow<ThemeColor> = context.dataStore.data.map { preferences ->
        val colorName = preferences[THEME_COLOR] ?: ThemeColor.GREEN.name
        try {
            ThemeColor.valueOf(colorName)
        } catch (e: Exception) {
            ThemeColor.GREEN
        }
    }

    suspend fun setThemeColor(color: ThemeColor) {
        context.dataStore.edit { preferences ->
            preferences[THEME_COLOR] = color.name
        }
    }

    // Exercices courants personnalisés
    val commonExercises: Flow<List<String>> = context.dataStore.data.map { preferences ->
        val exercisesJson = preferences[COMMON_EXERCISES]
        if (exercisesJson != null) {
            exercisesJson.split("|||").filter { it.isNotBlank() }
        } else {
            DEFAULT_EXERCISES
        }
    }

    suspend fun setCommonExercises(exercises: List<String>) {
        context.dataStore.edit { preferences ->
            preferences[COMMON_EXERCISES] = exercises.joinToString("|||")
        }
    }

    suspend fun addCommonExercise(exercise: String) {
        context.dataStore.edit { preferences ->
            val current = preferences[COMMON_EXERCISES]?.split("|||")?.filter { it.isNotBlank() }
                ?: DEFAULT_EXERCISES
            if (!current.contains(exercise)) {
                preferences[COMMON_EXERCISES] = (current + exercise).joinToString("|||")
            }
        }
    }

    suspend fun removeCommonExercise(exercise: String) {
        context.dataStore.edit { preferences ->
            val current = preferences[COMMON_EXERCISES]?.split("|||")?.filter { it.isNotBlank() }
                ?: DEFAULT_EXERCISES
            preferences[COMMON_EXERCISES] = current.filter { it != exercise }.joinToString("|||")
        }
    }

    // Texte d'accueil personnalisé
    val welcomeText: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[WELCOME_TEXT] ?: DEFAULT_WELCOME_TEXT
    }

    suspend fun setWelcomeText(text: String) {
        context.dataStore.edit { preferences ->
            preferences[WELCOME_TEXT] = text.ifBlank { DEFAULT_WELCOME_TEXT }
        }
    }

    // Image d'accueil personnalisée (URI stocké en string)
    val welcomeImageUri: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[WELCOME_IMAGE_URI]
    }

    suspend fun setWelcomeImageUri(uri: String?) {
        context.dataStore.edit { preferences ->
            if (uri != null) {
                preferences[WELCOME_IMAGE_URI] = uri
            } else {
                preferences.remove(WELCOME_IMAGE_URI)
            }
        }
    }

    // Objectif hebdomadaire : nombre de séances
    val weeklySessionsGoal: Flow<Int> = context.dataStore.data.map { it[WEEKLY_SESSIONS_GOAL] ?: 4 }
    suspend fun setWeeklySessionsGoal(value: Int) {
        context.dataStore.edit { it[WEEKLY_SESSIONS_GOAL] = value.coerceIn(1, 7) }
    }

    // Objectif hebdomadaire : minutes d'entraînement
    val weeklyMinutesGoal: Flow<Int> = context.dataStore.data.map { it[WEEKLY_MINUTES_GOAL] ?: 120 }
    suspend fun setWeeklyMinutesGoal(value: Int) {
        context.dataStore.edit { it[WEEKLY_MINUTES_GOAL] = value.coerceIn(15, 600) }
    }

    // Incrément de charge par défaut (kg)
    val loadIncrementKg: Flow<Float> = context.dataStore.data.map { it[LOAD_INCREMENT_KG] ?: 1.25f }
    suspend fun setLoadIncrementKg(value: Float) {
        context.dataStore.edit { it[LOAD_INCREMENT_KG] = value }
    }

    // Seuil de détection séance abandonnée (heures)
    val staleWorkoutHours: Flow<Int> = context.dataStore.data.map { it[STALE_WORKOUT_HOURS] ?: 6 }
    suspend fun setStaleWorkoutHours(value: Int) {
        context.dataStore.edit { it[STALE_WORKOUT_HOURS] = value.coerceIn(1, 24) }
    }

    // Suivi du RIR (reps en reserve) : affiche la colonne RIR dans les series
    val trackRir: Flow<Boolean> = context.dataStore.data.map { it[TRACK_RIR] ?: true }
    suspend fun setTrackRir(value: Boolean) {
        context.dataStore.edit { it[TRACK_RIR] = value }
    }

    // Suivi des mioreps : affiche le champ mio dans les series
    val trackMiorep: Flow<Boolean> = context.dataStore.data.map { it[TRACK_MIOREP] ?: true }
    suspend fun setTrackMiorep(value: Boolean) {
        context.dataStore.edit { it[TRACK_MIOREP] = value }
    }

    // ── Personnalisation de la séance ─────────────────────────────────
    // Chaque fonction peut être coupée indépendamment : l'app reste utilisable
    // en mode « simple » (poids, reps, validation) pour qui n'en veut pas plus.

    // Bandeau d'objectif / suggestion de progression sur chaque exercice
    val showSuggestions: Flow<Boolean> = context.dataStore.data.map { it[SHOW_SUGGESTIONS] ?: true }
    suspend fun setShowSuggestions(value: Boolean) {
        context.dataStore.edit { it[SHOW_SUGGESTIONS] = value }
    }

    // Bannière de célébration quand un record est battu
    val showPrCelebration: Flow<Boolean> = context.dataStore.data.map { it[SHOW_PR_CELEBRATION] ?: true }
    suspend fun setShowPrCelebration(value: Boolean) {
        context.dataStore.edit { it[SHOW_PR_CELEBRATION] = value }
    }

    // Carte des objectifs hebdomadaires sur l'écran d'accueil
    val showWeeklyGoals: Flow<Boolean> = context.dataStore.data.map { it[SHOW_WEEKLY_GOALS] ?: true }
    suspend fun setShowWeeklyGoals(value: Boolean) {
        context.dataStore.edit { it[SHOW_WEEKLY_GOALS] = value }
    }

    // ── Timer de repos ────────────────────────────────────────────────

    // Lancer le timer en validant une série
    val restTimerEnabled: Flow<Boolean> = context.dataStore.data.map { it[REST_TIMER_ENABLED] ?: true }
    suspend fun setRestTimerEnabled(value: Boolean) {
        context.dataStore.edit { it[REST_TIMER_ENABLED] = value }
    }

    // Sonnerie à la fin du repos
    val restTimerSound: Flow<Boolean> = context.dataStore.data.map { it[REST_TIMER_SOUND] ?: true }
    suspend fun setRestTimerSound(value: Boolean) {
        context.dataStore.edit { it[REST_TIMER_SOUND] = value }
    }

    // Vibration à la fin du repos
    val restTimerVibration: Flow<Boolean> = context.dataStore.data.map { it[REST_TIMER_VIBRATION] ?: true }
    suspend fun setRestTimerVibration(value: Boolean) {
        context.dataStore.edit { it[REST_TIMER_VIBRATION] = value }
    }

    // Calculateur de disques (bouton sur chaque exercice) et barre par défaut
    val plateCalculatorEnabled: Flow<Boolean> = context.dataStore.data.map { it[PLATE_CALCULATOR_ENABLED] ?: true }
    suspend fun setPlateCalculatorEnabled(value: Boolean) {
        context.dataStore.edit { it[PLATE_CALCULATOR_ENABLED] = value }
    }

    val barWeightKg: Flow<Float> = context.dataStore.data.map { it[BAR_WEIGHT_KG] ?: 20f }
    suspend fun setBarWeightKg(value: Float) {
        context.dataStore.edit { it[BAR_WEIGHT_KG] = value }
    }

    /** Dernier dossier de séances ouvert (null = racine), rouvert automatiquement */
    val lastTemplateFolderId: Flow<Long?> = context.dataStore.data.map { it[LAST_TEMPLATE_FOLDER_ID] }
    suspend fun setLastTemplateFolderId(folderId: Long?) {
        context.dataStore.edit { prefs ->
            if (folderId == null) prefs.remove(LAST_TEMPLATE_FOLDER_ID)
            else prefs[LAST_TEMPLATE_FOLDER_ID] = folderId
        }
    }

    // Repos proposé quand on ajoute un exercice (secondes)
    val defaultRestSeconds: Flow<Int> = context.dataStore.data.map { it[DEFAULT_REST_SECONDS] ?: 180 }
    suspend fun setDefaultRestSeconds(value: Int) {
        context.dataStore.edit { it[DEFAULT_REST_SECONDS] = value.coerceIn(15, 600) }
    }

    // Mappings personnalisés exercice -> groupe musculaire
    val customMuscleGroups: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[CUSTOM_MUSCLE_GROUPS] ?: ""
    }

    suspend fun loadCustomMuscleGroupMappings() {
        context.dataStore.data.collect { preferences ->
            val data = preferences[CUSTOM_MUSCLE_GROUPS] ?: ""
            Companion.loadCustomMappings(data)
        }
    }

    suspend fun setExerciseMuscleGroup(exerciseName: String, muscleGroup: Companion.MuscleGroup) {
        Companion.setCustomMuscleGroup(exerciseName, muscleGroup)
        context.dataStore.edit { preferences ->
            preferences[CUSTOM_MUSCLE_GROUPS] = Companion.serializeCustomMappings()
        }
    }
}
