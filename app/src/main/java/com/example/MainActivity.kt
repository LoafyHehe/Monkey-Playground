package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AvatarScreen
import com.example.ui.EditorScreen
import com.example.ui.MainMenuScreen
import com.example.ui.SandboxScreen
import com.example.ui.SaveLoadDialog
import com.example.ui.SettingsDialog
import com.example.ui.StoreScreen
import com.example.ui.WorldsScreen
import com.example.ui.theme.MonkeyPlaygroundTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive game mode: hide system bars gracefully on swipe
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            MonkeyPlaygroundTheme {
                val vm: GameViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                when (uiState.currentScreen) {
                    AppScreen.MAIN_MENU -> MainMenuScreen(
                        uiState = uiState,
                        onPlaySandbox = { vm.launchWorld(uiState.activeWorldId) },
                        onLaunchWorld = { id -> vm.launchWorld(id) },
                        onNavigate = { screen -> vm.navigateTo(screen) },
                        onOpenSettings = { vm.toggleSettingsDialog(true) }
                    )
                    AppScreen.SANDBOX -> SandboxScreen(
                        viewModel = vm,
                        uiState = uiState,
                        onExitToMenu = { vm.navigateTo(AppScreen.MAIN_MENU) }
                    )
                    AppScreen.WORLDS -> WorldsScreen(
                        worlds = uiState.worlds,
                        activeWorldId = uiState.activeWorldId,
                        onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        onSelectAndPlay = { id -> vm.launchWorld(id) },
                        onCreateWorld = { name, theme -> vm.createCustomWorld(name, theme) },
                        onRenameWorld = { id, newName -> vm.renameWorld(id, newName) },
                        onDuplicateWorld = { id -> vm.duplicateWorld(id) },
                        onDeleteWorld = { id -> vm.deleteWorld(id) }
                    )
                    AppScreen.STORE -> StoreScreen(
                        items = uiState.allCatalogItems,
                        favorites = uiState.favoriteItemIds,
                        onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        onToggleFavorite = { id -> vm.toggleFavoriteItem(id) },
                        onSpawnInSandbox = { item ->
                            vm.launchWorld(uiState.activeWorldId)
                            vm.spawnCatalogItem(item)
                        }
                    )
                    AppScreen.EDITOR -> EditorScreen(
                        onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        onCreateItem = { name, isMonkey, primary, accent, scale ->
                            vm.addCustomEditorItem(name, isMonkey, primary, accent, scale)
                        }
                    )
                    AppScreen.AVATAR -> AvatarScreen(
                        current = uiState.avatarConfig,
                        onBack = { vm.navigateTo(AppScreen.MAIN_MENU) },
                        onSave = { config -> vm.updateAvatar(config) }
                    )
                }

                val context = LocalContext.current

                if (uiState.showSettingsDialog) {
                    SettingsDialog(
                        uiState = uiState,
                        onDismiss = { vm.toggleSettingsDialog(false) },
                        onGravityChange = { vm.setGravityMultiplier(it) },
                        onToggleGrid = { vm.toggleGrid() },
                        onToggleJoints = { vm.toggleJointsOverlay() },
                        onToggleXray = { vm.toggleXrayAnatomy() },
                        onToggleWater = { vm.toggleWater() },
                        onWaterLevelChange = { vm.setWaterLevelRatio(it) },
                        onToggleSound = { vm.toggleSound() },
                        onBloodIntensityChange = { vm.setBloodIntensity(it) }
                    )
                }

                if (uiState.showSaveLoadDialog) {
                    SaveLoadDialog(
                        savedSlots = uiState.savedSlotNames,
                        onDismiss = { vm.toggleSaveLoadDialog(false) },
                        onSave = { name -> vm.saveCurrentScene(context, name) },
                        onLoad = { name -> vm.loadSavedScene(context, name) },
                        onDelete = { name -> vm.deleteSavedScene(context, name) }
                    )
                }
            }
        }
    }
}
