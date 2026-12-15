package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.audio.SoundEngine
import com.example.model.CatalogItem
import com.example.model.DefaultWorlds
import com.example.model.GameCatalog
import com.example.model.InventoryCategory
import com.example.model.ItemShape
import com.example.model.WorldEntry
import com.example.model.WorldThemeType
import com.example.physics.BloodIntensity
import com.example.physics.BodyInspectionInfo
import com.example.physics.JointKind
import com.example.physics.PhysicsWorld
import com.example.physics.SandboxPersistence
import com.example.physics.SandboxTool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.PI

enum class AppScreen {
    MAIN_MENU,
    SANDBOX,
    WORLDS,
    STORE,
    EDITOR,
    AVATAR
}

data class MonkeyAvatarConfig(
    val name: String = "PLAYER MONKEY",
    val furColor: Long = 0xFF69B824,
    val bellyColor: Long = 0xFFC8E69A,
    val eyeColor: Long = 0xFF15181A,
    val scale: Float = 1.0f
)

data class SandboxUiState(
    val currentScreen: AppScreen = AppScreen.MAIN_MENU,
    val worlds: List<WorldEntry> = DefaultWorlds.presets,
    val activeWorldId: String = DefaultWorlds.presets.first().id,
    val recentWorldIds: List<String> = listOf("empty_room", "industrial_lab", "test_chamber"),
    val latestActivityText: String = "READY IN EMPTY ROOM",
    val avatarConfig: MonkeyAvatarConfig = MonkeyAvatarConfig(),
    val customCatalogItems: List<CatalogItem> = emptyList(),
    val favoriteItemIds: Set<String> = setOf("monkey_basic", "prop_wood_box", "exp_barrel"),
    val recentItemIds: List<String> = listOf("monkey_basic", "prop_wood_box", "dummy_basic"),
    val selectedCategory: InventoryCategory = InventoryCategory.MONKEYS,
    val searchQuery: String = "",
    val isInventoryExpanded: Boolean = true,
    val showFavoritesOnly: Boolean = false,
    val isPaused: Boolean = false,
    val timeScale: Float = 1f,
    val activeTool: SandboxTool = SandboxTool.GRAB,
    val selectedBodyIds: Set<Int> = emptySet(),
    val pendingConnectBodyId: Int? = null,
    val inspectionInfo: BodyInspectionInfo? = null,
    val followSelected: Boolean = false,
    val screenshotMode: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showSaveLoadDialog: Boolean = false,
    val savedSlotNames: List<String> = emptyList(),
    val showGrid: Boolean = true,
    val showJointsOverlay: Boolean = false,
    val showXrayAnatomy: Boolean = false,
    val bloodIntensity: BloodIntensity = BloodIntensity.NORMAL,
    val gravityMultiplier: Float = 1f,
    val waterEnabled: Boolean = false,
    val waterLevelRatio: Float = 0.34f,
    val soundEnabled: Boolean = true,
    val cameraX: Float = PhysicsWorld.WORLD_WIDTH * 0.5f,
    val cameraY: Float = PhysicsWorld.FLOOR_Y - 240f,
    val cameraZoom: Float = 1.0f,
    val bodyCount: Int = 0,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val physicsTickVersion: Long = 0L
) {
    val activeWorld: WorldEntry
        get() = worlds.firstOrNull { it.id == activeWorldId } ?: worlds.first()

    val allCatalogItems: List<CatalogItem>
        get() = customCatalogItems + GameCatalog.items
}

class GameViewModel : ViewModel() {
    val physicsWorld = PhysicsWorld()
    private val soundEngine = SoundEngine()

    private val _uiState = MutableStateFlow(SandboxUiState())
    val uiState: StateFlow<SandboxUiState> = _uiState.asStateFlow()

    var focusWorldX: Float = PhysicsWorld.WORLD_WIDTH * 0.5f
    var focusWorldY: Float = PhysicsWorld.FLOOR_Y - 260f

    init {
        seedInitialScene()
    }

    private fun seedInitialScene() {
        val basicMonkey = GameCatalog.items.first { it.id == "monkey_basic" }
        val woodBox = GameCatalog.items.first { it.id == "prop_wood_box" }
        physicsWorld.spawnItem(basicMonkey, PhysicsWorld.WORLD_WIDTH * 0.5f - 80f, PhysicsWorld.FLOOR_Y - 190f)
        physicsWorld.spawnItem(woodBox, PhysicsWorld.WORLD_WIDTH * 0.5f + 90f, PhysicsWorld.FLOOR_Y - 90f)
        syncPhysicsMeta()
    }

    fun navigateTo(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen, screenshotMode = false) }
    }

    fun launchWorld(worldId: String) {
        val target = _uiState.value.worlds.firstOrNull { it.id == worldId } ?: return
        physicsWorld.gravity = 980f * target.gravityMultiplier
        _uiState.update { state ->
            val updatedRecents = (listOf(worldId) + state.recentWorldIds.filter { it != worldId }).take(5)
            state.copy(
                activeWorldId = worldId,
                recentWorldIds = updatedRecents,
                currentScreen = AppScreen.SANDBOX,
                gravityMultiplier = target.gravityMultiplier,
                latestActivityText = "PLAYED ${target.name}",
                isPaused = false
            )
        }
    }

    fun createCustomWorld(name: String, theme: WorldThemeType) {
        val template = DefaultWorlds.presets.firstOrNull { it.theme == theme } ?: DefaultWorlds.presets.first()
        val id = "custom_${System.currentTimeMillis()}"
        val entry = template.copy(
            id = id,
            name = name.trim().ifEmpty { "CUSTOM SANDBOX" }.uppercase(),
            isCustom = true,
            lastPlayedEpochMs = System.currentTimeMillis()
        )
        _uiState.update { it.copy(worlds = it.worlds + entry) }
    }

    fun renameWorld(worldId: String, newName: String) {
        val clean = newName.trim().uppercase()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                worlds = state.worlds.map { if (it.id == worldId) it.copy(name = clean) else it }
            )
        }
    }

    fun duplicateWorld(worldId: String) {
        val source = _uiState.value.worlds.firstOrNull { it.id == worldId } ?: return
        val copy = source.copy(
            id = "dup_${System.currentTimeMillis()}",
            name = "${source.name} COPY",
            isCustom = true
        )
        _uiState.update { it.copy(worlds = it.worlds + copy) }
    }

    fun deleteWorld(worldId: String) {
        _uiState.update { state ->
            val target = state.worlds.firstOrNull { it.id == worldId } ?: return@update state
            if (!target.isCustom || state.worlds.size <= 1) return@update state
            val remaining = state.worlds.filterNot { it.id == worldId }
            val nextActive = if (state.activeWorldId == worldId) remaining.first().id else state.activeWorldId
            state.copy(
                worlds = remaining,
                activeWorldId = nextActive,
                recentWorldIds = state.recentWorldIds.filterNot { it == worldId }
            )
        }
    }

    fun updateAvatar(config: MonkeyAvatarConfig) {
        val avatarItem = CatalogItem(
            id = "monkey_avatar_custom",
            name = config.name.ifBlank { "PLAYER MONKEY" }.uppercase(),
            category = InventoryCategory.MONKEYS,
            subGroup = "CUSTOM",
            shape = ItemShape.MONKEY_RAGDOLL,
            width = 56f * config.scale,
            height = 150f * config.scale,
            mass = 14f * config.scale,
            restitution = 0.15f,
            friction = 0.6f,
            primaryColor = config.furColor,
            accentColor = config.bellyColor,
            isLiving = true,
            characterScale = config.scale
        )
        _uiState.update { state ->
            val filtered = state.customCatalogItems.filterNot { it.id == "monkey_avatar_custom" }
            state.copy(
                avatarConfig = config,
                customCatalogItems = listOf(avatarItem) + filtered,
                latestActivityText = "UPDATED AVATAR: ${avatarItem.name}"
            )
        }
    }

    fun addCustomEditorItem(name: String, isMonkey: Boolean, primaryColor: Long, accentColor: Long, scale: Float) {
        val cleanName = name.trim().ifEmpty { if (isMonkey) "CUSTOM MONKEY" else "CUSTOM BLOCK" }.uppercase()
        val id = "editor_${System.currentTimeMillis()}"
        val item = if (isMonkey) {
            CatalogItem(
                id = id,
                name = cleanName,
                category = InventoryCategory.MONKEYS,
                subGroup = "CUSTOM",
                shape = ItemShape.MONKEY_RAGDOLL,
                width = 56f * scale,
                height = 150f * scale,
                mass = 14f * scale,
                restitution = 0.16f,
                friction = 0.6f,
                primaryColor = primaryColor,
                accentColor = accentColor,
                isLiving = true,
                characterScale = scale
            )
        } else {
            CatalogItem(
                id = id,
                name = cleanName,
                category = InventoryCategory.PROPS,
                subGroup = "CUSTOM",
                shape = ItemShape.METAL_CRATE,
                width = 76f * scale,
                height = 76f * scale,
                mass = 18f * scale,
                restitution = 0.2f,
                friction = 0.55f,
                primaryColor = primaryColor,
                accentColor = accentColor,
                isLiving = false
            )
        }
        _uiState.update { state ->
            state.copy(
                customCatalogItems = listOf(item) + state.customCatalogItems,
                latestActivityText = "CREATED $cleanName IN EDITOR"
            )
        }
    }

    fun selectCategory(category: InventoryCategory) {
        _uiState.update { it.copy(selectedCategory = category, isInventoryExpanded = true, showFavoritesOnly = false) }
    }

    fun toggleInventoryExpanded() {
        _uiState.update { it.copy(isInventoryExpanded = !it.isInventoryExpanded) }
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly, isInventoryExpanded = true) }
    }

    fun toggleFavoriteItem(itemId: String) {
        _uiState.update { state ->
            val next = if (itemId in state.favoriteItemIds) state.favoriteItemIds - itemId else state.favoriteItemIds + itemId
            state.copy(favoriteItemIds = next)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun spawnCatalogItem(item: CatalogItem, worldX: Float? = null, worldY: Float? = null) {
        val state = _uiState.value
        val sx = worldX ?: state.cameraX
        val sy = worldY ?: (state.cameraY - 60f).coerceAtMost(PhysicsWorld.FLOOR_Y - 140f)
        val spawnedIds = physicsWorld.spawnItem(item, sx, sy)
        if (spawnedIds.isNotEmpty()) {
            _uiState.update { s ->
                val recents = (listOf(item.id) + s.recentItemIds.filter { it != item.id }).take(8)
                s.copy(
                    recentItemIds = recents,
                    selectedBodyIds = spawnedIds.toSet(),
                    latestActivityText = "SPAWNED ${item.name}",
                    bodyCount = physicsWorld.bodies.size,
                    canUndo = physicsWorld.canUndo,
                    canRedo = physicsWorld.canRedo
                )
            }
        }
    }

    fun setActiveTool(tool: SandboxTool) {
        _uiState.update {
            it.copy(
                activeTool = tool,
                pendingConnectBodyId = null,
                inspectionInfo = if (tool == SandboxTool.INSPECT) it.inspectionInfo else null
            )
        }
    }

    fun togglePause() {
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun setTimeScale(scale: Float) {
        _uiState.update { it.copy(timeScale = scale, isPaused = scale == 0f) }
    }

    fun toggleSettingsDialog(show: Boolean? = null) {
        _uiState.update { it.copy(showSettingsDialog = show ?: !it.showSettingsDialog) }
    }

    fun toggleSaveLoadDialog(show: Boolean? = null) {
        _uiState.update { it.copy(showSaveLoadDialog = show ?: !it.showSaveLoadDialog) }
    }

    fun refreshSavedSlots(context: Context) {
        val slots = SandboxPersistence.listSlots(context.filesDir)
        _uiState.update { it.copy(savedSlotNames = slots) }
    }

    fun saveCurrentScene(context: Context, slotName: String) {
        val state = _uiState.value
        val serialized = SandboxPersistence.serializeScene(state.activeWorldId, physicsWorld)
        val savedName = SandboxPersistence.saveToFile(context.filesDir, slotName, serialized)
        val slots = SandboxPersistence.listSlots(context.filesDir)
        _uiState.update {
            it.copy(
                savedSlotNames = slots,
                latestActivityText = "SAVED SCENE: $savedName"
            )
        }
    }

    fun loadSavedScene(context: Context, slotName: String) {
        val raw = SandboxPersistence.loadFromFile(context.filesDir, slotName) ?: return
        val loadedWorldId = SandboxPersistence.deserializeScene(raw, physicsWorld) ?: return
        val waterRatio = ((PhysicsWorld.FLOOR_Y - physicsWorld.waterSurfaceY) / 640f).coerceIn(0.1f, 0.78f)
        _uiState.update { state ->
            val resolvedWorldId = if (state.worlds.any { it.id == loadedWorldId }) loadedWorldId else state.activeWorldId
            state.copy(
                activeWorldId = resolvedWorldId,
                waterEnabled = physicsWorld.waterEnabled,
                waterLevelRatio = waterRatio,
                gravityMultiplier = (physicsWorld.gravity / 980f).coerceIn(0f, 2.5f),
                selectedBodyIds = emptySet(),
                inspectionInfo = null,
                pendingConnectBodyId = null,
                showSaveLoadDialog = false,
                latestActivityText = "LOADED SCENE: $slotName"
            )
        }
        syncPhysicsMeta()
    }

    fun deleteSavedScene(context: Context, slotName: String) {
        SandboxPersistence.deleteSlot(context.filesDir, slotName)
        refreshSavedSlots(context)
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleJointsOverlay() {
        _uiState.update { it.copy(showJointsOverlay = !it.showJointsOverlay) }
    }

    fun toggleXrayAnatomy() {
        _uiState.update { it.copy(showXrayAnatomy = !it.showXrayAnatomy) }
    }

    fun toggleWater() {
        val next = !physicsWorld.waterEnabled
        physicsWorld.waterEnabled = next
        _uiState.update { it.copy(waterEnabled = next) }
    }

    fun setWaterLevelRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0.1f, 0.78f)
        physicsWorld.waterSurfaceY = PhysicsWorld.FLOOR_Y - clamped * 640f
        _uiState.update { it.copy(waterLevelRatio = clamped) }
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        soundEngine.enabled = next
        _uiState.update { it.copy(soundEnabled = next) }
    }

    fun setBloodIntensity(intensity: BloodIntensity) {
        physicsWorld.bloodIntensity = intensity
        _uiState.update { it.copy(bloodIntensity = intensity) }
    }

    fun cleanBlood() {
        physicsWorld.cleanBlood()
        _uiState.update { it.copy(physicsTickVersion = it.physicsTickVersion + 1L) }
    }

    fun setGravityMultiplier(mult: Float) {
        physicsWorld.gravity = 980f * mult
        _uiState.update { it.copy(gravityMultiplier = mult) }
    }

    fun toggleFollowSelected() {
        _uiState.update { it.copy(followSelected = !it.followSelected) }
    }

    fun toggleScreenshotMode() {
        _uiState.update { it.copy(screenshotMode = !it.screenshotMode) }
    }

    fun panCamera(dxWorld: Float, dyWorld: Float) {
        _uiState.update { state ->
            state.copy(
                cameraX = (state.cameraX + dxWorld).coerceIn(100f, PhysicsWorld.WORLD_WIDTH - 100f),
                cameraY = (state.cameraY + dyWorld).coerceIn(120f, PhysicsWorld.FLOOR_Y + 80f),
                followSelected = false
            )
        }
    }

    fun zoomCamera(factor: Float) {
        _uiState.update { state ->
            state.copy(cameraZoom = (state.cameraZoom * factor).coerceIn(0.45f, 2.4f))
        }
    }

    fun resetCamera() {
        _uiState.update {
            it.copy(
                cameraX = PhysicsWorld.WORLD_WIDTH * 0.5f,
                cameraY = PhysicsWorld.FLOOR_Y - 240f,
                cameraZoom = 1.0f,
                followSelected = false
            )
        }
    }

    fun stepSimulation(dt: Float) {
        val state = _uiState.value
        val effectiveTimeScale = if (state.isPaused) 0f else state.timeScale
        physicsWorld.step(dt, effectiveTimeScale, focusWorldX, focusWorldY)
        flushSoundEvents()

        if (state.followSelected && state.selectedBodyIds.isNotEmpty()) {
            val targetId = state.selectedBodyIds.first()
            val body = physicsWorld.bodies.firstOrNull { it.id == targetId }
            if (body != null) {
                _uiState.update { s ->
                    s.copy(
                        cameraX = s.cameraX + (body.x - s.cameraX) * 0.15f,
                        cameraY = s.cameraY + (body.y - s.cameraY) * 0.15f,
                        physicsTickVersion = s.physicsTickVersion + 1L,
                        inspectionInfo = if (s.activeTool == SandboxTool.INSPECT) physicsWorld.getBodyInspection(targetId) else s.inspectionInfo
                    )
                }
                return
            }
        }

        _uiState.update { s ->
            val inspectTarget = s.selectedBodyIds.firstOrNull()
            s.copy(
                physicsTickVersion = s.physicsTickVersion + 1L,
                inspectionInfo = if (s.activeTool == SandboxTool.INSPECT && inspectTarget != null) {
                    physicsWorld.getBodyInspection(inspectTarget)
                } else {
                    s.inspectionInfo
                }
            )
        }
    }

    fun handleCanvasTap(worldX: Float, worldY: Float, multiSelect: Boolean = false) {
        val hit = physicsWorld.hitTest(worldX, worldY)
        val state = _uiState.value

        when (state.activeTool) {
            SandboxTool.GRAB, SandboxTool.SELECT -> {
                if (hit == null) {
                    _uiState.update { it.copy(selectedBodyIds = emptySet(), inspectionInfo = null) }
                } else {
                    val targetIds = setOf(hit.id)
                    _uiState.update { s ->
                        val nextSel = if (multiSelect) {
                            if (hit.id in s.selectedBodyIds) s.selectedBodyIds - hit.id else s.selectedBodyIds + hit.id
                        } else {
                            targetIds
                        }
                        s.copy(selectedBodyIds = nextSel)
                    }
                }
            }
            SandboxTool.ACTIVATE -> {
                physicsWorld.activateAt(worldX, worldY)
                if (hit != null && hit in physicsWorld.bodies) {
                    _uiState.update { it.copy(selectedBodyIds = setOf(hit.id)) }
                } else {
                    _uiState.update { it.copy(selectedBodyIds = emptySet()) }
                }
                syncPhysicsMeta()
            }
            SandboxTool.IGNITE -> {
                physicsWorld.igniteAt(worldX, worldY)
                if (hit != null) _uiState.update { it.copy(selectedBodyIds = setOf(hit.id)) }
                syncPhysicsMeta()
            }
            SandboxTool.SHOCK -> {
                physicsWorld.shockAt(worldX, worldY)
                if (hit != null) _uiState.update { it.copy(selectedBodyIds = setOf(hit.id)) }
                syncPhysicsMeta()
            }
            SandboxTool.KNIFE -> {
                physicsWorld.slashAt(worldX, worldY)
                if (hit != null) _uiState.update { it.copy(selectedBodyIds = setOf(hit.id)) }
                syncPhysicsMeta()
            }
            SandboxTool.SYRINGE -> {
                physicsWorld.injectSyringeAt(worldX, worldY)
                if (hit != null) _uiState.update { it.copy(selectedBodyIds = setOf(hit.id)) }
                syncPhysicsMeta()
            }
            SandboxTool.HEAL -> {
                physicsWorld.healAt(worldX, worldY)
                if (hit != null) _uiState.update { it.copy(selectedBodyIds = setOf(hit.id)) }
                syncPhysicsMeta()
            }
            SandboxTool.FREEZE -> {
                if (hit != null) {
                    val targetIds = setOf(hit.id)
                    physicsWorld.toggleFreeze(targetIds)
                    _uiState.update { it.copy(selectedBodyIds = targetIds) }
                    syncPhysicsMeta()
                }
            }
            SandboxTool.ROPE, SandboxTool.CHAIN, SandboxTool.WELD -> {
                if (hit != null) {
                    val first = state.pendingConnectBodyId
                    if (first == null) {
                        _uiState.update { it.copy(pendingConnectBodyId = hit.id, selectedBodyIds = setOf(hit.id)) }
                    } else if (first != hit.id) {
                        val kind = when (state.activeTool) {
                            SandboxTool.ROPE -> JointKind.ROPE
                            SandboxTool.CHAIN -> JointKind.CHAIN
                            else -> JointKind.WELD
                        }
                        physicsWorld.connectBodies(first, hit.id, kind)
                        _uiState.update { it.copy(pendingConnectBodyId = null, selectedBodyIds = setOf(hit.id)) }
                        syncPhysicsMeta()
                    }
                } else {
                    _uiState.update { it.copy(pendingConnectBodyId = null) }
                }
            }
            SandboxTool.CLONE -> {
                if (hit != null) {
                    val targetIds = if (hit.isLiving) physicsWorld.getBodiesInGroup(hit.groupId) else setOf(hit.id)
                    val cloned = physicsWorld.duplicateBodies(targetIds)
                    _uiState.update { it.copy(selectedBodyIds = cloned) }
                    syncPhysicsMeta()
                }
            }
            SandboxTool.DELETE -> {
                if (hit != null) {
                    val targetIds = setOf(hit.id)
                    physicsWorld.deleteBodies(targetIds)
                    _uiState.update { it.copy(selectedBodyIds = it.selectedBodyIds - targetIds) }
                    syncPhysicsMeta()
                }
            }
            SandboxTool.INSPECT -> {
                if (hit != null) {
                    _uiState.update {
                        it.copy(
                            selectedBodyIds = setOf(hit.id),
                            inspectionInfo = physicsWorld.getBodyInspection(hit.id)
                        )
                    }
                } else {
                    _uiState.update { it.copy(inspectionInfo = null) }
                }
            }
            SandboxTool.ROTATE -> {
                if (hit != null) {
                    val targetIds = setOf(hit.id)
                    physicsWorld.saveUndoSnapshot()
                    physicsWorld.rotateBodies(targetIds, (PI / 8.0).toFloat())
                    _uiState.update { it.copy(selectedBodyIds = targetIds) }
                    syncPhysicsMeta()
                }
            }
            SandboxTool.RESIZE -> {
                if (hit != null) {
                    val targetIds = if (hit.isLiving) physicsWorld.getBodiesInGroup(hit.groupId) else setOf(hit.id)
                    physicsWorld.saveUndoSnapshot()
                    physicsWorld.resizeBodies(targetIds, 1.15f)
                    _uiState.update { it.copy(selectedBodyIds = targetIds) }
                    syncPhysicsMeta()
                }
            }
        }
    }

    fun selectWholeCharacter() {
        val sel = _uiState.value.selectedBodyIds
        if (sel.isEmpty()) return
        val first = physicsWorld.bodies.firstOrNull { it.id in sel } ?: return
        val groupIds = physicsWorld.getBodiesInGroup(first.groupId)
        _uiState.update { it.copy(selectedBodyIds = groupIds) }
    }

    fun rotateSelected(deltaDeg: Float) {
        val ids = _uiState.value.selectedBodyIds
        if (ids.isEmpty()) return
        physicsWorld.saveUndoSnapshot()
        physicsWorld.rotateBodies(ids, deltaDeg * (PI.toFloat() / 180f))
        syncPhysicsMeta()
    }

    fun resizeSelected(factor: Float) {
        val ids = _uiState.value.selectedBodyIds
        if (ids.isEmpty()) return
        physicsWorld.saveUndoSnapshot()
        physicsWorld.resizeBodies(ids, factor)
        syncPhysicsMeta()
    }

    fun freezeSelected() {
        val ids = _uiState.value.selectedBodyIds
        if (ids.isEmpty()) return
        physicsWorld.toggleFreeze(ids)
        syncPhysicsMeta()
    }

    fun duplicateSelected() {
        val ids = _uiState.value.selectedBodyIds
        if (ids.isEmpty()) return
        val created = physicsWorld.duplicateBodies(ids)
        _uiState.update { it.copy(selectedBodyIds = created) }
        syncPhysicsMeta()
    }

    fun deleteSelected() {
        val ids = _uiState.value.selectedBodyIds
        if (ids.isEmpty()) return
        physicsWorld.deleteBodies(ids)
        _uiState.update { it.copy(selectedBodyIds = emptySet(), inspectionInfo = null) }
        syncPhysicsMeta()
    }

    fun activateSelected() {
        val ids = _uiState.value.selectedBodyIds
        if (ids.isEmpty()) return
        physicsWorld.activateBodies(ids)
        val remaining = ids.filter { id -> physicsWorld.bodies.any { it.id == id } }.toSet()
        _uiState.update { it.copy(selectedBodyIds = remaining) }
        syncPhysicsMeta()
    }

    fun undo() {
        if (physicsWorld.undo()) {
            _uiState.update { it.copy(selectedBodyIds = emptySet(), inspectionInfo = null) }
            syncPhysicsMeta()
        }
    }

    fun redo() {
        if (physicsWorld.redo()) {
            _uiState.update { it.copy(selectedBodyIds = emptySet(), inspectionInfo = null) }
            syncPhysicsMeta()
        }
    }

    fun clearEverything() {
        physicsWorld.clearEverything()
        _uiState.update { it.copy(selectedBodyIds = emptySet(), inspectionInfo = null, pendingConnectBodyId = null) }
        syncPhysicsMeta()
    }

    fun clearLiving() {
        physicsWorld.clearLiving()
        _uiState.update { it.copy(selectedBodyIds = emptySet(), inspectionInfo = null) }
        syncPhysicsMeta()
    }

    private fun flushSoundEvents() {
        val events = physicsWorld.drainSoundEvents()
        for (ev in events) {
            soundEngine.play(ev)
        }
    }

    fun syncPhysicsMeta() {
        flushSoundEvents()
        _uiState.update {
            it.copy(
                bodyCount = physicsWorld.bodies.size,
                canUndo = physicsWorld.canUndo,
                canRedo = physicsWorld.canRedo
            )
        }
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }
}
