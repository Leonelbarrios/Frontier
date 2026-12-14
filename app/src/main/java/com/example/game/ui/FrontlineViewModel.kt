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
import com.example.game.core.VehicleCustomizationConfig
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
    val operationDayIndex: Int = 0,
    val vehiclesDestroyed: Int = 0,
    val previousRank: Int = 1,
    val newRank: Int = 1,
    val bestKillstreak: Int = 0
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
    private var quickDeployMapCursor = 0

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
        val cls = CombatClass.entries.firstOrNull { it.id == s.combatClassId } ?: CombatClass.ASSAULT
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == s.primaryWeaponId }
        val finish = WeaponFinish.entries.firstOrNull { it.id == wc?.finishId } ?: WeaponFinish.FACTORY_BLUED
        val optic = OpticType.entries.firstOrNull { it.id == wc?.opticId } ?: OpticType.IRON_SIGHTS
        updateViewer {
            it.copy(
                faction = faction,
                combatClass = cls,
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
            if (screen != AppScreen.LOADING_MAP && screen != AppScreen.POST_MATCH) {
                activeSim = null
                glRenderer.simulation = null
            }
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
        val quickMaps = listOf("meridian", "vardheim", "sahara", "furnace_harbor", "red_monastery", "iron_meadow")
        val chosenMap = quickMaps[quickDeployMapCursor % quickMaps.size]
        quickDeployMapCursor++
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
                mapId = chosenMap,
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
                playerOptic = optic,
                isTrainingRange = true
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

    private fun enrichMatchConfig(raw: MatchConfig): MatchConfig {
        val specsMap = if (raw.weaponSpecializations.isNotEmpty()) {
            raw.weaponSpecializations
        } else {
            weaponCustomizations.value.associate { wc ->
                wc.weaponId to WeaponCatalog.validateSpecializations(wc.activeSpecs())
            }.filterValues { it.isNotEmpty() }
        }
        val vehMap = if (raw.vehicleCustomizations.isNotEmpty()) {
            raw.vehicleCustomizations
        } else {
            vehicleCustomizations.value.associate { vc ->
                vc.vehicleId to VehicleCustomizationConfig(
                    paintId = vc.paintId,
                    wearLevel = vc.wearLevel,
                    exteriorKitIndex = vc.exteriorKitIndex
                )
            }
        }
        val wc = weaponCustomizations.value.firstOrNull { it.weaponId == raw.playerPrimaryId }
        val resolvedOptic = if (raw.playerOptic == OpticType.IRON_SIGHTS && wc != null) {
            OpticType.entries.firstOrNull { it.id == wc.opticId } ?: raw.playerOptic
        } else raw.playerOptic
        val resolvedFinish = if (raw.playerWeaponFinish == WeaponFinish.FACTORY_BLUED && wc != null) {
            WeaponFinish.entries.firstOrNull { it.id == wc.finishId } ?: raw.playerWeaponFinish
        } else raw.playerWeaponFinish

        return raw.copy(
            playerOptic = resolvedOptic,
            playerWeaponFinish = resolvedFinish,
            weaponSpecializations = specsMap,
            vehicleCustomizations = vehMap
        )
    }

    fun startMatch(config: MatchConfig) {
        val enriched = enrichMatchConfig(config)
        soundEngine.play(SoundCue.UI_CLICK)
        matchFinalized = false
        _postMatch.value = null
        _currentScreen.value = AppScreen.LOADING_MAP
        glRenderer.sceneMode = RenderSceneMode.MAIN_MENU_DIORAMA

        viewModelScope.launch {
            _loadingState.value = LoadingState(enriched, 0.12f, "Calculando topografía del mapa...", "Building terrain heightfield...")
            delay(180)
            _loadingState.value = LoadingState(enriched, 0.36f, "Cargando estructuras y fortificaciones...", "Loading structures & fortifications...")
            val sim = withContext(Dispatchers.Default) {
                GameSimulation(enriched, soundEngine, settings.value)
            }
            delay(180)
            _loadingState.value = LoadingState(enriched, 0.65f, "Desplegando vehículos y escuadras IA...", "Deploying vehicles & AI squads...")
            delay(180)
            _loadingState.value = LoadingState(enriched, 0.90f, "Sintetizando audio espacial...", "Warming spatial audio bank...")
            delay(160)
            activeSim = sim
            glRenderer.simulation = sim
            _hudSnapshot.value = sim.buildHudSnapshot()
            _loadingState.value = LoadingState(enriched, 1.0f, "Despliegue listo", "Ready for deployment", isReady = true)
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
        p.primarySpecIds = WeaponCatalog.validateSpecializations(
            weaponCustomizations.value.firstOrNull { it.weaponId == p.primaryWeaponId }?.activeSpecs().orEmpty()
        )
        p.secondarySpecIds = WeaponCatalog.validateSpecializations(
            weaponCustomizations.value.firstOrNull { it.weaponId == p.secondaryWeaponId }?.activeSpecs().orEmpty()
        )
        p.activeSlot = 0
        p.isReloading = false
        val w = WeaponCatalog.byId(p.primaryWeaponId)
        val sec = WeaponCatalog.byId(p.secondaryWeaponId)
        val effW = WeaponCatalog.computeEffectiveStats(w, p.primarySpecIds)
        val effSec = WeaponCatalog.computeEffectiveStats(sec, p.secondarySpecIds)
        p.magAmmo = effW.magSize
        p.reserveAmmo = effW.magSize * w.reserveMags
        p.secondaryMag = effSec.magSize
        p.secondaryReserve = effSec.magSize * sec.reserveMags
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
        activeSim = null
        glRenderer.simulation = null
        glView.queueEvent { glRenderer.clearCaches() }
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
        val mapId = sim.config.mapId
        val modeId = sim.config.mode.id
        val combatClass = sim.player.combatClass
        val primaryWeaponId = sim.player.primaryWeaponId
        val activeVehicleId = snap.activeVehicle?.id
        val campaignMissionId = sim.config.campaignMission?.id
        val victory = snap.winnerTeam == 0
        val curProf = profile.value
        val prevXp = curProf?.totalXp ?: 0L
        val earnedXp = (snap.playerScore + if (victory) 250 else 90).toLong()
        val prevRank = curProf?.rank ?: 1
        val nextRank = ((prevXp + earnedXp) / 500L).toInt() + 1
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
            operationDayIndex = activeOperationDayIdx,
            vehiclesDestroyed = snap.playerVehiclesDestroyed,
            previousRank = prevRank,
            newRank = nextRank,
            bestKillstreak = snap.bestKillstreak
        )
        _postMatch.value = summary
        activeSim = null
        glRenderer.simulation = null
        glRenderer.sceneMode = RenderSceneMode.MAIN_MENU_DIORAMA
        glView.queueEvent { glRenderer.releaseMatchResources() }
        viewModelScope.launch {
            repo.recordMatchResult(
                mapId = mapId,
                modeId = modeId,
                combatClass = combatClass,
                weaponId = primaryWeaponId,
                vehicleId = activeVehicleId,
                victory = victory,
                kills = snap.playerKills,
                deaths = snap.playerDeaths,
                assists = snap.playerAssists,
                revives = snap.playerRevives,
                captures = snap.playerCaptures,
                vehiclesDestroyed = snap.playerVehiclesDestroyed,
                score = snap.playerScore,
                campaignMissionId = campaignMissionId
            )
            navigate(AppScreen.POST_MATCH)
        }
    }
}
