package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ScreenRoute
import com.example.firebase.CloudSyncRepository
import com.example.ui.AuthScreen
import com.example.ui.DrivingScreen
import com.example.ui.GameViewModel
import com.example.ui.GarageScreen
import com.example.ui.LevelSelectScreen
import com.example.ui.MainMenuScreen
import com.example.ui.authStateFlow
import com.example.ui.signOut
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        try {
            window.attributes = window.attributes.apply {
                preferredRefreshRate = 60f
            }
        } catch (_: Exception) {
        }
        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = CarbonBlack) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedGameHost(
                currentUserId = user.uid,
                displayName = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "Sürücü"
            )
        }
    }
}

@Composable
private fun AuthenticatedGameHost(
    currentUserId: String,
    displayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GameViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                } as Application
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val cloudRepo = CloudSyncRepository(db)
                GameViewModel(
                    application = app,
                    cloudRepo = cloudRepo,
                    cloudUserId = currentUserId,
                    cloudDisplayName = displayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = uiState.currentRoute != ScreenRoute.MENU) {
        viewModel.navigateBack()
    }

    when (uiState.currentRoute) {
        ScreenRoute.MENU -> MainMenuScreen(
            uiState = uiState,
            onOpenLevels = { viewModel.navigateTo(ScreenRoute.LEVEL_SELECT) },
            onStartFreeRoam = { viewModel.startFreeRoam() },
            onSwitchMap = { viewModel.switchFreeRoamMap(it) },
            onOpenDailyReward = { viewModel.openDailyRewardDialog() },
            onClaimDailyReward = { viewModel.claimDailyReward() },
            onDismissDailyReward = { viewModel.dismissDailyRewardDialog() },
            onStartDrift = { viewModel.startDriftArena() },
            onOpenGarage = { viewModel.navigateTo(ScreenRoute.GARAGE) },
            onToggleSound = { viewModel.toggleSound() },
            onSignOut = {
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    beforeSignOut = { viewModel.prepareSignOut() }
                )
            }
        )
        ScreenRoute.LEVEL_SELECT -> LevelSelectScreen(
            uiState = uiState,
            levels = viewModel.parkingLevels,
            onSelectLevel = { viewModel.startParkingLevel(it) },
            onBack = { viewModel.navigateBack() }
        )
        ScreenRoute.GARAGE -> GarageScreen(
            uiState = uiState,
            viewModel = viewModel,
            audioEngine = viewModel.audioEngine,
            onBack = { viewModel.navigateBack() }
        )
        ScreenRoute.DRIVING -> DrivingScreen(
            uiState = uiState,
            level = uiState.activeLevel,
            viewModel = viewModel,
            audioEngine = viewModel.audioEngine,
            onExit = { viewModel.navigateBack() },
            onNextLevel = { viewModel.startParkingLevel(it) }
        )
    }
}
