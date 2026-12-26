package com.gymtracker.app.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gymtracker.app.GymTrackerApp
import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.data.repository.GymRepository
import com.gymtracker.app.ui.screens.*
import com.gymtracker.app.ui.theme.*
import com.gymtracker.app.ui.viewmodel.ProgressViewModel
import com.gymtracker.app.ui.viewmodel.ProfileViewModel
import com.gymtracker.app.ui.viewmodel.TemplateViewModel
import com.gymtracker.app.ui.viewmodel.WorkoutViewModel
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun GymTrackerNavigation(
    repository: GymRepository
) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager(context) }
    val scope = rememberCoroutineScope()

    // Observer et appliquer les paramètres de thème
    val isDarkTheme by settingsManager.isDarkTheme.collectAsState(initial = true)
    val themeColor by settingsManager.themeColor.collectAsState(initial = com.gymtracker.app.data.ThemeColor.GREEN)
    val defaultRestSeconds by settingsManager.defaultRestSeconds.collectAsState(initial = 180)
    val commonExercises by settingsManager.commonExercises.collectAsState(initial = SettingsManager.DEFAULT_EXERCISES)

    // Appliquer le thème
    LaunchedEffect(isDarkTheme) {
        updateThemeMode(isDarkTheme)
    }

    LaunchedEffect(themeColor) {
        updatePrimaryColor(themeColor)
    }

    // ViewModels partagés
    val workoutViewModel: WorkoutViewModel = viewModel(
        factory = WorkoutViewModel.provideFactory(repository, settingsManager)
    )
    val progressViewModel: ProgressViewModel = viewModel(
        factory = ProgressViewModel.provideFactory(repository)
    )
    val templateViewModel: TemplateViewModel = viewModel(
        factory = TemplateViewModel.provideFactory(repository, settingsManager)
    )
    val profileViewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModel.provideFactory(repository)
    )

    // Collecter les messages UI
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        workoutViewModel.uiMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Undo intelligent — snackbar avec bouton "Annuler"
    LaunchedEffect(Unit) {
        workoutViewModel.undoEvent.collect { message ->
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Annuler",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                workoutViewModel.undoLast()
            }
        }
    }

    // État du pager pour le swipe
    val screens = Screen.items
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { screens.size }
    )

    // Observer les raccourcis Android (long-press icône)
    val app = context.applicationContext as GymTrackerApp
    LaunchedEffect(Unit) {
        app.pendingShortcutAction.collect { action ->
            if (action == null) return@collect
            app.pendingShortcutAction.value = null
            when (action.first) {
                GymTrackerApp.ACTION_FREE_WORKOUT -> {
                    workoutViewModel.startWorkout()
                    scope.launch { pagerState.scrollToPage(0) }
                }
                GymTrackerApp.ACTION_START_TEMPLATE -> {
                    action.second?.let { templateId ->
                        workoutViewModel.startWorkoutFromTemplate(templateId)
                        scope.launch { pagerState.scrollToPage(0) }
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = Surface,
                contentColor = OnSurface
            ) {
                screens.forEachIndexed { index, screen ->
                    NavigationBarItem(
                        icon = {
                            Icon(
                                screen.icon,
                                contentDescription = screen.title
                            )
                        },
                        label = {
                            Text(
                                screen.title,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        },
                        selected = pagerState.currentPage == index,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    page = index,
                                    animationSpec = tween(durationMillis = 300)
                                )
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = OnPrimaryContainer,
                            selectedTextColor = Primary,
                            unselectedIconColor = OnSurfaceVariant,
                            unselectedTextColor = OnSurfaceVariant,
                            indicatorColor = PrimaryContainer
                        )
                    )
                }
            }
        },
        containerColor = Background,
        // Chaque écran gère lui-même la barre d'état via sa barre de titre :
        // le Scaffold extérieur ne doit pas l'ajouter une deuxième fois
        // (c'était le grand vide au-dessus des titres).
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            // La barre de navigation du bas couvre déjà les boutons système :
            // les écrans n'ont plus à réserver cet espace eux-mêmes.
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            key = { screens[it].route }
        ) { page ->
            when (screens[page]) {
                Screen.Workout -> WorkoutScreen(
                    viewModel = workoutViewModel,
                    settingsManager = settingsManager
                )
                Screen.Templates -> TemplateScreen(
                    viewModel = templateViewModel,
                    defaultRestSeconds = defaultRestSeconds,
                    commonExercises = commonExercises
                )
                Screen.History -> HistoryScreen(viewModel = workoutViewModel)
                Screen.Progress -> ProgressScreen(
                    viewModel = progressViewModel,
                    profileViewModel = profileViewModel
                )
                Screen.Settings -> SettingsScreen(
                    settingsManager = settingsManager,
                    repository = repository,
                    onShowSnackbar = { message ->
                        scope.launch {
                            snackbarHostState.showSnackbar(message)
                        }
                    }
                )
            }
        }
    }
}
