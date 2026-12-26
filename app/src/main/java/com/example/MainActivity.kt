package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.parkcar.ui.AppScreen
import com.example.parkcar.ui.GameViewModel
import com.example.parkcar.ui.screens.AcademyScreen
import com.example.parkcar.ui.screens.GamePlayScreen
import com.example.parkcar.ui.screens.MainMenuScreen
import com.example.parkcar.ui.screens.MapEditorScreen
import com.example.parkcar.ui.screens.SettingsOverlay
import com.example.parkcar.ui.screens.StagesMapScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParkCarTheme

class MainActivity : ComponentActivity() {

    private val vm: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            ParkCarTheme {
                val ui by vm.ui.collectAsState()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianBg
                ) {
                    when (ui.screen) {
                        AppScreen.MENU -> {
                            MainMenuScreen(
                                settings = ui.settings,
                                totalStars = ui.levelStars.values.sum(),
                                maxStars = ui.levels.size * 3,
                                onPlayNow = {
                                    val nextLv = ui.levels.firstOrNull { (ui.levelStars[it.id] ?: 0) == 0 } ?: ui.levels.first()
                                    vm.startLevel(nextLv)
                                },
                                onOpenStages = { vm.navigateTo(AppScreen.STAGES) },
                                onOpenAcademy = { vm.navigateTo(AppScreen.ACADEMY) },
                                onOpenEditor = { vm.navigateTo(AppScreen.EDITOR) },
                                onOpenSettings = { vm.setSettingsOpen(true) },
                                onUpdateSettings = { vm.updateSettings(it) }
                            )
                            if (ui.settingsOpen) {
                                SettingsOverlay(
                                    settings = ui.settings,
                                    onUpdate = { vm.updateSettings(it) },
                                    onDismiss = { vm.setSettingsOpen(false) }
                                )
                            }
                        }
                        AppScreen.STAGES -> {
                            StagesMapScreen(
                                levels = ui.levels,
                                customMaps = ui.customMaps,
                                stars = ui.levelStars,
                                playerCarLengthM = ui.settings.vehicleType.lengthM,
                                onSelectLevel = { vm.startLevel(it) },
                                onDeleteCustom = { vm.deleteCustomMap(it) },
                                onBack = { vm.navigateTo(AppScreen.MENU) }
                            )
                        }
                        AppScreen.ACADEMY -> {
                            AcademyScreen(
                                levels = ui.levels,
                                seals = ui.academySeals,
                                onStartLesson = { lv, method, demo ->
                                    vm.startLevel(lv, academyMethod = method, autoAnalyze = demo)
                                },
                                onBack = { vm.navigateTo(AppScreen.MENU) }
                            )
                        }
                        AppScreen.EDITOR -> {
                            MapEditorScreen(
                                settings = ui.settings,
                                onTestPlay = { vm.startLevel(it) },
                                onSaveMap = { vm.saveCustomMap(it) },
                                onCheckSolvable = { lv, cb -> vm.testSolvable(lv, cb) },
                                onExportJson = { vm.exportLevelJson(it) },
                                onImportJson = { vm.importLevelJson(it) },
                                onBack = { vm.navigateTo(AppScreen.MENU) }
                            )
                        }
                        AppScreen.PLAY -> {
                            GamePlayScreen(
                                ui = ui,
                                vm = vm,
                                onExitToMenu = { vm.navigateTo(AppScreen.MENU) }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val ctrl = WindowCompat.getInsetsController(window, window.decorView)
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
    }
}
