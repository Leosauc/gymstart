package com.example.gymstart.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.gymstart.auth.ui.LoginScreen
import com.example.gymstart.exercises.ui.ExerciseDetailScreen
import com.example.gymstart.exercises.ui.ExerciseListScreen
import com.example.gymstart.posture.camera.RecordScreen
import com.example.gymstart.posture.ui.AnalysisReportScreen
import com.example.gymstart.profile.ui.OnboardingScreen
import com.example.gymstart.profile.ui.SettingsScreen
import com.example.gymstart.progress.photos.ui.PhotoCaptureScreen
import com.example.gymstart.progress.photos.ui.ProgressPhotosScreen
import com.example.gymstart.progress.ui.HistoryScreen
import com.example.gymstart.progress.ui.ProgressScreen
import com.example.gymstart.routines.ui.RoutineScreen
import com.example.gymstart.sync.ui.OfflineBanner
import com.example.gymstart.sync.ui.SyncStatusViewModel
import com.example.gymstart.workout.ui.ActiveWorkoutScreen

object Routes {
    // Raíz
    const val LOGIN = "login"
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"

    // Dentro de MAIN
    const val ROUTINE = "routine"
    const val EXERCISES = "exercises"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val EDIT_PROFILE = "edit_profile"
    const val EXERCISE_DETAIL = "exercise/{exerciseId}"
    const val WORKOUT = "workout/{routineId}/{dayIndex}"
    const val RECORD = "posture/record/{exerciseId}"
    const val ANALYSIS = "posture/analysis/{exerciseId}/{video}"

    const val HISTORY = "history"
    const val PHOTOS = "progress/photos"
    const val PHOTO_CAPTURE = "progress/photos/capture"

    fun exercise(id: String) = "exercise/$id"
    fun workout(routineId: String, dayIndex: Int) = "workout/$routineId/$dayIndex"
    fun record(exerciseId: String) = "posture/record/$exerciseId"
    fun analysis(exerciseId: String, video: String) = "posture/analysis/$exerciseId/$video"
}

/**
 * Grafo raíz: decide entre login, cuestionario o la app principal según el usuario y su perfil.
 * Cada destino tiene sus propios ViewModels, que se limpian al salir (p. ej. al cerrar sesión).
 */
@Composable
fun AppNavGraph(startViewModel: AppStartViewModel = hiltViewModel()) {
    val start by startViewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()

    if (start == StartState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val target = when (start) {
        StartState.LoggedOut, StartState.Loading -> Routes.LOGIN
        is StartState.NeedsOnboarding -> Routes.ONBOARDING
        is StartState.Ready -> Routes.MAIN
    }

    NavHost(nav, startDestination = target) {
        composable(Routes.LOGIN) { LoginScreen() }
        // Al guardar el perfil, StartState pasa a Ready y se navega solo.
        composable(Routes.ONBOARDING) { OnboardingScreen(onFinished = {}) }
        composable(Routes.MAIN) { MainScaffold() }
    }

    LaunchedEffect(target) {
        if (nav.currentDestination?.route != target) {
            nav.navigate(target) { popUpTo(0) { inclusive = true } }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.ROUTINE, "Rutina", Icons.Filled.Home),
    Tab(Routes.EXERCISES, "Ejercicios", Icons.AutoMirrored.Filled.List),
    Tab(Routes.PROGRESS, "Progreso", Icons.Filled.Star),
    Tab(Routes.SETTINGS, "Ajustes", Icons.Filled.Settings),
)

@Composable
private fun MainScaffold() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = tabs.any { it.route == current }
    val syncViewModel: SyncStatusViewModel = hiltViewModel()
    val sync by syncViewModel.status.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { if (!sync.online) OfflineBanner(sync.isGuest) },
        bottomBar = {
            if (showBar) NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = { nav.navigateToTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.ROUTINE, modifier = Modifier.padding(padding)) {
            composable(Routes.ROUTINE) {
                RoutineScreen(
                    onStartWorkout = { routineId, day -> nav.navigate(Routes.workout(routineId, day)) },
                    onExerciseClick = { nav.navigate(Routes.exercise(it)) },
                )
            }
            composable(Routes.EXERCISES) {
                ExerciseListScreen(onExerciseClick = { nav.navigate(Routes.exercise(it)) })
            }
            composable(Routes.PROGRESS) {
                ProgressScreen(
                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                    onOpenPhotos = { nav.navigate(Routes.PHOTOS) },
                )
            }
            composable(Routes.PHOTOS) { ProgressPhotosScreen(onTakePhoto = { nav.navigate(Routes.PHOTO_CAPTURE) }) }
            composable(Routes.PHOTO_CAPTURE) { PhotoCaptureScreen(onSaved = { nav.popBackStack() }) }
            composable(Routes.HISTORY) { HistoryScreen(showSyncState = !sync.isGuest) }
            composable(Routes.SETTINGS) {
                SettingsScreen(syncStatus = sync, onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) })
            }
            composable(Routes.EDIT_PROFILE) {
                OnboardingScreen(onFinished = { nav.popBackStack() })
            }
            composable(
                Routes.EXERCISE_DETAIL,
                arguments = listOf(navArgument("exerciseId") { type = NavType.StringType }),
            ) {
                ExerciseDetailScreen(onAnalyzeTechnique = { nav.navigate(Routes.record(it)) })
            }
            composable(
                Routes.WORKOUT,
                arguments = listOf(
                    navArgument("routineId") { type = NavType.StringType },
                    navArgument("dayIndex") { type = NavType.IntType },
                ),
            ) {
                ActiveWorkoutScreen(onClose = { nav.popBackStack() })
            }
            composable(
                Routes.RECORD,
                arguments = listOf(navArgument("exerciseId") { type = NavType.StringType }),
            ) {
                RecordScreen(onRecorded = { exerciseId, video ->
                    nav.navigate(Routes.analysis(exerciseId, video)) {
                        popUpTo(Routes.RECORD) { inclusive = true }
                    }
                })
            }
            composable(
                Routes.ANALYSIS,
                arguments = listOf(
                    navArgument("exerciseId") { type = NavType.StringType },
                    navArgument("video") { type = NavType.StringType },
                ),
            ) {
                AnalysisReportScreen()
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
