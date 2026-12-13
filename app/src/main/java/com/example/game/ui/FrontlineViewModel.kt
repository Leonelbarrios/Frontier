package com.example.game.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.SoundCue
import com.example.game.audio.SoundEngine
import com.example.game.core.AppLanguage
import com.example.game.core.BotDifficulty
import com.example.game.core.CombatClass
import com.example.game.core.CombatRole
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.GameSimulation
import com.example.game.core.GraphicsProfile
import com.example.game.core.HardwareCapabilities
import com.example.game.core.HardwareDetector
import com.example.game.core.HudSnapshot
import com.example.game.core.MatchConfig
import com.example.game.core.SquadOrder
import com.example.game.core.SquadReinforcement
import com.example.game.render.FrontlineGLRenderer
import com.example.game.render.FrontlineGLView
import com.example.game.render.RenderDiagnostics
import com.example.game.render.RenderSceneMode
import com.example.game.render.ViewerPreviewConfig
import com.example.game.save.FrontlineRepository
import com.example.game.save.GameSettings
import com.example.game.save.MatchHistoryEntity
import com.example.game.save.PlayerProfileEntity
import com.example.game.save.SoldierRecordEntity
import com.example.game.save.VehicleCustomizationEntity
import com.example.game.save.WeaponCustomizationEntity
import com.example.game.vehicles.VehiclePaint
import com.example.game.weapons.OpticType
import com.example.game.weapons.WeaponCatalog
import com.example.game.weapons.WeaponFinish
import com.example.game.world.CampaignCatalog
import com.example.game.world.CampaignMission
import com.example.game.world.GrandOperationArc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    FIRST_BOOT,
    MAIN_MENU,
    PLAY_SETUP,
    CAMPAIGN,
    OPERATIONS,
    MULTIPLAYER,
    COOP,
    COMPANY,
    ARMORY,
    VEHICLE_HANGAR,
    PROGRESSION,
    SETTINGS,
    HUD_EDITOR,
    LOADING_MAP,
    IN_GAME,
    POST_MATCH
}

data class LoadingState(
    val config: MatchConfig = MatchConfig(),
    val progress: Float = 0f,
    val stageEs: String = "Preparando terreno...",
    val stageEn: String = "Preparing terrain...",
    val isReady: Boolean = false
)

data class PostMatchSummary(
    val config: MatchConfig,
    val victory: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val revives: Int,
    val captures: Int,
    val score: Int,
    val alliesTickets: Int,
    val axisTickets: Int,
    val activeOperation: GrandOperationArc? = null,
    val operationDayIndex: Int = 0
)

class FrontlineViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = FrontlineRepository(application)
    val soundEngine = SoundEngine()
    val hardware: HardwareCapabilities = HardwareDetector.detect(application)

    val settings: StateFlow<GameSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    val profile: StateFlow<PlayerProfileEntity?> = repo.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val soldiers: StateFlow<List<SoldierRecordEntity>> = repo.soldiersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weaponCustomizations: StateFlow<List<WeaponCustomizationEntity>> = repo.weaponCustomizationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vehicleCustomizations: StateFlow<List<VehicleCustomizationEntity>> = repo.vehicleCustomizationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val matchHistory: StateFlow<List<MatchHistoryEntity>> = repo.matchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentScreen = MutableStateFlow(AppScreen.MAIN_MENU)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _hudSnapshot = MutableStateFlow(HudSnapshot())
    val hudSnapshot: StateFlow<HudSnapshot> = _hudSnapshot.asStateFlow()

    private val _diagnostics = MutableStateFlow(RenderDiagnostics())
    val diagnostics: StateFlow<RenderDiagnostics> = _diagnostics.asStateFlow()

    private val _loadingState = MutableStateFlow(LoadingState())
    val loadingState: StateFlow<LoadingState> = _loadingState.asStateFlow()

    private val _postMatch = MutableStateFlow<PostMatchSummary?>(null)
    val postMatch: StateFlow<PostMatchSummary?> = _postMatch.asStateFlow()

    private val _viewerConfig = MutableStateFlow(ViewerPreviewConfig())
    val viewerConfig: StateFlow<ViewerPreviewConfig> = _viewerConfig.asStateFlow()

    private val _thirdPerson = MutableStateFlow(false)
    val thirdPerson: StateFlow<Boolean> = _thirdPerson.asStateFlow()

    private val _selectedOperation = MutableStateFlow<GrandOperationArc?>(null)
    private var activeOperationDayIdx = 0
    private var activeSim: GameSimulation? = null
    private var matchFinalized = false

    val glRenderer = FrontlineGLRenderer(
        onHudSnapshot = { snap ->
            _hudSnapshot.value = snap
            if (snap.matchEnded && !matchFinalized) {
                matchFinalized = true
                onMatchFinished(snap)
            }
        },
        onDiagnostics = { diag -> _diagnostics.value = diag },
        onResolutionScaleAdjust = { scale -> glView.applyDynamicScale(scale) }
    )

    val glView: FrontlineGLView = FrontlineGLView(application, glRenderer)

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
            repo.profileFlow.collect { prof ->
                if (prof != null && !prof.firstBootCompleted && _currentScreen.value == AppScreen.MAIN_MENU) {
                    _currentScreen.value = AppScreen.FIRST_BOOT
                }
                syncActiveSoldierToViewer()
            }
        }
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.updateSettings(s)
                glRenderer.settings = s
                glView.applyDynamicScale(s.resolutionScale)
            }
        }
    }

    fun activeSoldier(): SoldierRecordEntity? {
        val prof = profile.value
        val list = soldiers.value
        return list.firstOrNull { it.id == prof?.activeSoldierId } ?: list.firstOrNull()
    }

    private fun syncActiveSoldierToViewer() {
        val s = activeSoldier() ?: return
        val faction = Faction.entries.firstOrNull { it.id == s.factionId } ?: Faction.UK
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == s.primaryWeaponId }
        val finish = WeaponFinish.entries.firstOrNull { it.id == wc?.finishId } ?: WeaponFinish.FACTORY_BLUED
        val optic = OpticType.entries.firstOrNull { it.id == wc?.opticId } ?: OpticType.IRON_SIGHTS
        updateViewer {
            it.copy(
                faction = faction,
                uniformStyle = s.uniformStyle,
                helmetStyle = s.helmetStyle,
                facePaint = s.facePaintIndex,
                backpackStyle = s.backpackStyle,
                weaponId = s.primaryWeaponId,
                weaponFinish = finish,
                weaponOptic = optic
            )
        }
    }

    fun navigate(screen: AppScreen) {
        soundEngine.play(SoundCue.UI_CLICK)
        _currentScreen.value = screen
        glRenderer.sceneMode = when (screen) {
            AppScreen.COMPANY -> RenderSceneMode.COMPANY_VIEWER
            AppScreen.ARMORY -> RenderSceneMode.ARMORY_VIEWER
            AppScreen.VEHICLE_HANGAR -> RenderSceneMode.VEHICLE_VIEWER
            AppScreen.IN_GAME -> RenderSceneMode.ACTIVE_MATCH
            else -> RenderSceneMode.MAIN_MENU_DIORAMA
        }
        if (screen != AppScreen.IN_GAME) {
            syncActiveSoldierToViewer()
        }
    }

    fun updateViewer(transform: (ViewerPreviewConfig) -> ViewerPreviewConfig) {
        val next = transform(_viewerConfig.value)
        _viewerConfig.value = next
        glRenderer.viewerConfig = next
    }

    fun completeFirstBoot(callsign: String, lang: AppLanguage, gfx: GraphicsProfile, fingerPreset: Int, volume: Float) {
        viewModelScope.launch {
            repo.updateSettings({ cur ->
                cur.copy(
                    language = lang,
                    graphicsProfile = gfx,
                    resolutionScale = gfx.renderScale,
                    shadowsEnabled = gfx.shadowsEnabled,
                    drawDistance = gfx.drawDistance,
                    vegetationDensity = gfx.vegetationDensity,
                    targetFps = gfx.targetFps,
                    dynamicResolution = gfx.dynamicResolution,
                    fingerLayoutPreset = fingerPreset,
                    masterVolume = volume
                )
            }, settings.value)
            repo.completeFirstBoot(callsign)
            navigate(AppScreen.MAIN_MENU)
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            repo.updateSettings(transform, settings.value)
        }
    }

    fun applyGraphicsProfile(profile: GraphicsProfile) {
        viewModelScope.launch {
            repo.applyGraphicsProfile(profile)
        }
    }

    fun saveSoldier(soldier: SoldierRecordEntity, setAsActive: Boolean = true) {
        viewModelScope.launch {
            val id = repo.saveSoldier(soldier)
            if (setAsActive && id > 0) repo.setActiveSoldier(id)
            syncActiveSoldierToViewer()
        }
    }

    fun setActiveSoldier(id: Int) {
        viewModelScope.launch {
            repo.setActiveSoldier(id)
            syncActiveSoldierToViewer()
        }
    }

    fun deleteSoldier(id: Int) {
        viewModelScope.launch { repo.deleteSoldier(id) }
    }

    fun saveWeaponCustomization(cust: WeaponCustomizationEntity) {
        viewModelScope.launch {
            repo.saveWeaponCustomization(cust)
            syncActiveSoldierToViewer()
        }
    }

    fun unlockWeapon(weaponId: String, cost: Int) {
        viewModelScope.launch { repo.unlockWeapon(weaponId, cost) }
    }

    fun saveVehicleCustomization(cust: VehicleCustomizationEntity) {
        viewModelScope.launch { repo.saveVehicleCustomization(cust) }
    }

    fun unlockVehicle(vehicleId: String, cost: Int) {
        viewModelScope.launch { repo.unlockVehicle(vehicleId, cost) }
    }

    fun launchQuickDeploy() {
        val s = activeSoldier()
        val f = Faction.entries.firstOrNull { it.id == s?.factionId } ?: Faction.UK
        val c = CombatClass.entries.firstOrNull { it.id == s?.combatClassId } ?: CombatClass.ASSAULT
        val r = CombatRole.entries.firstOrNull { it.id == s?.combatRoleId } ?: CombatRole.GRENADIER
        val primary = s?.primaryWeaponId ?: c.defaultPrimaryId
        val secondary = s?.secondaryWeaponId ?: c.defaultSecondaryId
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == primary }
        val optic = OpticType.entries.firstOrNull { it.id == wc?.opticId } ?: OpticType.IRON_SIGHTS
        startMatch(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 6,
                durationSec = 420,
                vehiclesEnabled = true,
                playerFaction = f,
                playerClass = c,
                playerRole = r,
                playerPrimaryId = primary,
                playerSecondaryId = secondary,
                playerOptic = optic
            )
        )
    }

    fun launchFiringRange() {
        val s = activeSoldier()
        val c = CombatClass.entries.firstOrNull { it.id == s?.combatClassId } ?: CombatClass.ASSAULT
        val primary = s?.primaryWeaponId ?: c.defaultPrimaryId
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == primary }
        val optic = OpticType.entries.firstOrNull { it.id == wc?.opticId } ?: OpticType.IRON_SIGHTS
        startMatch(
            MatchConfig(
                mapId = "iron_meadow",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.EASY,
                botCountPerTeam = 4,
                durationSec = 600,
                vehiclesEnabled = true,
                playerFaction = Faction.UK,
                playerClass = c,
                playerRole = CombatRole.entries.first { it.parentClass == c },
                playerPrimaryId = primary,
                playerSecondaryId = s?.secondaryWeaponId ?: c.defaultSecondaryId,
                playerOptic = optic
            )
        )
    }

    fun launchCampaignMission(mission: CampaignMission) {
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == mission.playerClass.defaultPrimaryId }
        val optic = OpticType.entries.firstOrNull { it.id == wc?.opticId } ?: OpticType.IRON_SIGHTS
        startMatch(
            MatchConfig(
                mapId = mission.mapId,
                mode = mission.mode,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 6,
                durationSec = 420,
                vehiclesEnabled = mission.mode.hasVehicles,
                playerFaction = Faction.UK,
                playerClass = mission.playerClass,
                playerRole = CombatRole.entries.first { it.parentClass == mission.playerClass },
                playerPrimaryId = mission.playerClass.defaultPrimaryId,
                playerSecondaryId = mission.playerClass.defaultSecondaryId,
                playerOptic = optic,
                campaignMission = mission
            )
        )
    }

    fun launchGrandOperation(op: GrandOperationArc, dayIndex: Int = 0, carryTickets: Int = 0) {
        _selectedOperation.value = op
        activeOperationDayIdx = dayIndex
        val day = op.days[dayIndex]
        val s = activeSoldier()
        val c = CombatClass.entries.firstOrNull { it.id == s?.combatClassId } ?: CombatClass.ASSAULT
        val primary = s?.primaryWeaponId ?: c.defaultPrimaryId
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == primary }
        val optic = OpticType.entries.firstOrNull { it.id == wc?.opticId } ?: OpticType.IRON_SIGHTS
        startMatch(
            MatchConfig(
                mapId = day.mapId,
                mode = day.mode,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 7,
                durationSec = 360,
                vehiclesEnabled = day.mode.hasVehicles,
                playerFaction = Faction.UK,
                playerClass = c,
                playerRole = CombatRole.entries.first { it.parentClass == c },
                playerPrimaryId = primary,
                playerSecondaryId = s?.secondaryWeaponId ?: c.defaultSecondaryId,
                playerOptic = optic,
                operationTitle = op.title(settings.value.language),
                operationDay = day.dayNumber,
                operationCarryTickets = carryTickets
            )
        )
    }

    fun startMatch(config: MatchConfig) {
        soundEngine.play(SoundCue.UI_CLICK)
        matchFinalized = false
        _postMatch.value = null
        _currentScreen.value = AppScreen.LOADING_MAP
        glRenderer.sceneMode = RenderSceneMode.MAIN_MENU_DIORAMA

        viewModelScope.launch {
            _loadingState.value = LoadingState(config, 0.12f, "Calculando topografía del mapa...", "Building terrain heightfield...")
            delay(180)
            _loadingState.value = LoadingState(config, 0.36f, "Cargando estructuras y fortificaciones...", "Loading structures & fortifications...")
            val sim = withContext(Dispatchers.Default) {
                GameSimulation(config, soundEngine, settings.value)
            }
            delay(180)
            _loadingState.value = LoadingState(config, 0.65f, "Desplegando vehículos y escuadras IA...", "Deploying vehicles & AI squads...")
            delay(180)
            _loadingState.value = LoadingState(config, 0.90f, "Sintetizando audio espacial...", "Warming spatial audio bank...")
            delay(160)
            activeSim = sim
            glRenderer.simulation = sim
            _hudSnapshot.value = sim.buildHudSnapshot()
            _loadingState.value = LoadingState(config, 1.0f, "Despliegue listo", "Ready for deployment", isReady = true)
            delay(200)
            navigate(AppScreen.IN_GAME)
        }
    }

    fun simulation(): GameSimulation? = activeSim

    fun toggleThirdPerson() {
        _thirdPerson.value = !_thirdPerson.value
        glRenderer.thirdPersonMode = _thirdPerson.value
    }

    fun changeActiveClassInMatch(newClass: CombatClass) {
        val sim = activeSim ?: return
        val p = sim.player
        p.combatClass = newClass
        p.combatRole = CombatRole.entries.first { it.parentClass == newClass }
        p.primaryWeaponId = newClass.defaultPrimaryId
        p.secondaryWeaponId = newClass.defaultSecondaryId
        p.activeSlot = 0
        p.isReloading = false
        val w = WeaponCatalog.byId(p.primaryWeaponId)
        val sec = WeaponCatalog.byId(p.secondaryWeaponId)
        p.magAmmo = w.magSize
        p.reserveAmmo = w.magSize * w.reserveMags
        p.secondaryMag = sec.magSize
        p.secondaryReserve = sec.magSize * sec.reserveMags
        p.gadgetCharges = 2
        soundEngine.play(SoundCue.RELOAD_CLACK)
    }

    fun issueSquadOrder(order: SquadOrder) {
        activeSim?.issueSquadOrder(order)
    }

    fun callReinforcement(type: SquadReinforcement) {
        activeSim?.callReinforcement(type)
    }

    fun quitMatchToMenu() {
        activeSim = null
        glRenderer.simulation = null
        glView.queueEvent { glRenderer.releaseMatchResources() }
        navigate(AppScreen.MAIN_MENU)
    }

    override fun onCleared() {
        soundEngine.shutdown()
        super.onCleared()
    }

    fun vibrateImpact() {
        if (!settings.value.vibrationEnabled) return
        val vib = getApplication<Application>().getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun onMatchFinished(snap: HudSnapshot) {
        val sim = activeSim ?: return
        val victory = snap.winnerTeam == 0
        val summary = PostMatchSummary(
            config = sim.config,
            victory = victory,
            kills = snap.playerKills,
            deaths = snap.playerDeaths,
            assists = snap.playerAssists,
            revives = snap.playerRevives,
            captures = snap.playerCaptures,
            score = snap.playerScore,
            alliesTickets = snap.alliesTickets,
            axisTickets = snap.axisTickets,
            activeOperation = _selectedOperation.value,
            operationDayIndex = activeOperationDayIdx
        )
        _postMatch.value = summary
        glView.queueEvent { glRenderer.releaseMatchResources() }
        viewModelScope.launch {
            repo.recordMatchResult(
                mapId = sim.config.mapId,
                modeId = sim.config.mode.id,
                combatClass = sim.player.combatClass,
                weaponId = sim.player.primaryWeaponId,
                vehicleId = null,
                victory = victory,
                kills = snap.playerKills,
                deaths = snap.playerDeaths,
                assists = snap.playerAssists,
                revives = snap.playerRevives,
                captures = snap.playerCaptures,
                vehiclesDestroyed = 0,
                score = snap.playerScore,
                campaignMissionId = sim.config.campaignMission?.id
            )
            navigate(AppScreen.POST_MATCH)
        }
    }
}
