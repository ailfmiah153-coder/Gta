package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.audio.VoiceCommsEngine
import com.example.data.AiMissionDirector
import com.example.data.LosSantoshRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.ui.AuthScreen
import com.example.ui.GameScreen
import com.example.ui.GameViewModel
import com.example.ui.LobbiesScreen
import com.example.ui.MainMenuScreen
import com.example.ui.MissionsScreen
import com.example.ui.theme.LosSantoshTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_MENU = "menu"
private const val ROUTE_LOBBIES = "lobbies"
private const val ROUTE_MISSIONS = "missions"
private const val ROUTE_GAME = "game"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before UI, ViewModels, or any Firebase call
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            LosSantoshTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedLosSantoshApp(
                currentUserId = user.uid,
                displayName = user.displayName ?: "Driver"
            )
        }
    }
}

@Composable
private fun AuthenticatedLosSantoshApp(
    currentUserId: String,
    displayName: String
) {
    val gameViewModel: GameViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GameViewModel(
                    repository = LosSantoshRepository(db),
                    aiDirector = AiMissionDirector(),
                    voiceEngine = VoiceCommsEngine(app.applicationContext),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ROUTE_GAME
    ) {
        composable(ROUTE_GAME) {
            GameScreen(
                viewModel = gameViewModel,
                onOpenMissions = {
                    navController.navigate(ROUTE_MISSIONS) { launchSingleTop = true }
                },
                onOpenLobbies = {
                    navController.navigate(ROUTE_LOBBIES) { launchSingleTop = true }
                },
                onOpenHub = {
                    navController.navigate(ROUTE_MENU) { launchSingleTop = true }
                }
            )
        }

        composable(ROUTE_MENU) {
            MainMenuScreen(
                viewModel = gameViewModel,
                onLaunchSolo = {
                    gameViewModel.stopMultiplayerSession(leaveFirestoreLobby = true)
                    navController.navigate(ROUTE_GAME) {
                        popUpTo(ROUTE_GAME) { inclusive = true }
                    }
                },
                onOpenMultiplayer = {
                    navController.navigate(ROUTE_LOBBIES) { launchSingleTop = true }
                },
                onOpenMissions = {
                    navController.navigate(ROUTE_MISSIONS) { launchSingleTop = true }
                }
            )
        }

        composable(ROUTE_LOBBIES) {
            LobbiesScreen(
                viewModel = gameViewModel,
                onBack = { navController.popBackStack() },
                onEnterLobbyWorld = {
                    navController.navigate(ROUTE_GAME) {
                        popUpTo(ROUTE_GAME) { inclusive = true }
                    }
                }
            )
        }

        composable(ROUTE_MISSIONS) {
            MissionsScreen(
                viewModel = gameViewModel,
                onBack = { navController.popBackStack() },
                onLaunchMission = { mission ->
                    gameViewModel.startMission(mission)
                    navController.navigate(ROUTE_GAME) {
                        popUpTo(ROUTE_GAME) { inclusive = true }
                    }
                }
            )
        }
    }
}
