package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ScreenRoute
import com.example.ui.DrivingScreen
import com.example.ui.GameViewModel
import com.example.ui.GarageScreen
import com.example.ui.LevelSelectScreen
import com.example.ui.MainMenuScreen
import com.example.ui.theme.CarbonBlack
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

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
                            onToggleSound = { viewModel.toggleSound() }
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
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.audioEngine.engineActive = false
        viewModel.audioEngine.hornActive = false
        viewModel.audioEngine.slipAmount = 0f
    }
}
