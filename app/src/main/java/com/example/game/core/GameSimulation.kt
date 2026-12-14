package com.example.game.core

import com.example.game.audio.SoundCue
import com.example.game.audio.SoundEngine
import com.example.game.core.systems.ArmorHitResult
import com.example.game.core.systems.BallisticsSystem
import com.example.game.core.systems.CombatDamageSystem
import com.example.game.core.systems.VehiclePhysicsSystem
import com.example.game.save.GameSettings
import com.example.game.vehicles.VehicleCatalog
import com.example.game.vehicles.VehicleSpec
import com.example.game.weapons.EffectiveWeaponStats
import com.example.game.weapons.OpticType
import com.example.game.weapons.WeaponCatalog
import com.example.game.weapons.WeaponCategory
import com.example.game.weapons.WeaponFinish
import com.example.game.weapons.WeaponSpec
import com.example.game.world.BuildingArchStyle
import com.example.game.world.CampaignMission
import com.example.game.world.FortificationKind
import com.example.game.world.InteriorWorldSystem
import com.example.game.world.MapCatalog
import com.example.game.world.MapDefinition
import com.example.game.world.isEnterable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class SoldierStance(val eyeHeight: Float, val speedScale: Float) {
    STANDING(1.65f, 1.0f),
    CROUCH(1.08f, 0.62f),
    PRONE(0.42f, 0.34f),
    SWIMMING(1.10f, 0.52f)
}

data class SoldierEntity(
    val id: Int,
    val name: String,
    val team: Int, // 0 = Allies, 1 = Axis
    val squadId: Int,
    val isPlayer: Boolean,
    var faction: Faction,
    var combatClass: CombatClass,
    var combatRole: CombatRole,
    var primaryWeaponId: String,
    var secondaryWeaponId: String,
    var activeSlot: Int = 0, // 0=Primary, 1=Secondary, 2=Melee, 3=Gadget
    val position: Vec3 = Vec3(),
    val velocity: Vec3 = Vec3(),
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var alive: Boolean = true,
    var isDowned: Boolean = false,
    var downedTimerSec: Float = 0f,
    var respawnTimerSec: Float = 0f,
    var reviveProgress: Float = 0f,
    var stance: SoldierStance = SoldierStance.STANDING,
    var isSprinting: Boolean = false,
    var isAds: Boolean = false,
    var leanAmount: Float = 0f,
    var isBipodMounted: Boolean = false,
    var isParachuting: Boolean = false,
    var diveOxygen: Float = 8f,
    var magAmmo: Int = 30,
    var reserveAmmo: Int = 150,
    var secondaryMag: Int = 7,
    var secondaryReserve: Int = 35,
    var grenades: Int = 2,
    var smokeGrenades: Int = 1,
    var gadgetCharges: Int = 2,
    var fireCooldownSec: Float = 0f,
    var isReloading: Boolean = false,
    var reloadTimerSec: Float = 0f,
    var recoilPitch: Float = 0f,
    var recoilYaw: Float = 0f,
    var walkPhase: Float = 0f,
    var hitFlashTimer: Float = 0f,
    var suppression: Float = 0f,
    var spottedTimer: Float = 0f,
    var inVehicleId: Int = -1,
    var seatIndex: Int = 0,
    var kills: Int = 0,
    var deaths: Int = 0,
    var assists: Int = 0,
    var revives: Int = 0,
    var captures: Int = 0,
    var vehiclesDestroyed: Int = 0,
    var score: Int = 0,
    var aiTargetPos: Vec3 = Vec3(),
    var aiThinkTimer: Float = 0f,
    var aiTargetEnemyId: Int = -1,
    var aiTargetVehicleId: Int = -1,
    val aiLastKnownEnemyPos: Vec3 = Vec3(),
    var aiLastKnownEnemyTimer: Float = 0f,
    var lastHitAttackerId: Int = -1,
    var lastHitTimerSec: Float = 0f,
    var uniformStyle: Int = 0,
    var helmetStyle: Int = 0,
    var facePaint: Int = 0,
    var backpackStyle: Int = 0,
    // Smooth animation state & blends
    var adsBlend: Float = 0f,
    var sprintBlend: Float = 0f,
    var crouchBlend: Float = 0f, // 0 = stand, 0.5 = crouch, 1 = prone
    var jumpAirBlend: Float = 0f,
    var landAnimTimer: Float = 0f,
    var switchAnimTimer: Float = 0f,
    var deathAnimTimer: Float = 0f,
    var deathRollDir: Float = 1f,
    var boltCycleTimer: Float = 0f,
    var reloadTotalSec: Float = 1.8f,
    var isTacticalReload: Boolean = false,
    var fireAnimTimer: Float = 0f,
    var meleeAnimTimer: Float = 0f,
    var throwAnimTimer: Float = 0f,
    var reviveAnimTimer: Float = 0f,
    var primarySpecIds: Set<String> = emptySet(),
    var secondarySpecIds: Set<String> = emptySet()
) {
    fun currentWeaponId(): String = when (activeSlot) {
        0 -> primaryWeaponId
        1 -> secondaryWeaponId
        2 -> "combat_knife"
        else -> if (combatClass == CombatClass.ASSAULT) "panzerfaust" else secondaryWeaponId
    }

    fun currentWeapon(): WeaponSpec = WeaponCatalog.byId(currentWeaponId())

    fun currentSpecIds(): Set<String> = when (activeSlot) {
        0 -> primarySpecIds
        1 -> secondarySpecIds
        else -> emptySet()
    }

    fun currentEffectiveWeapon(): EffectiveWeaponStats =
        WeaponCatalog.computeEffectiveStats(currentWeapon(), currentSpecIds())
}

data class VehicleEntity(
    val id: Int,
    val spec: VehicleSpec,
    var team: Int, // -1 neutral, 0 Allies, 1 Axis
    val position: Vec3 = Vec3(),
    val velocity: Vec3 = Vec3(),
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var rollDeg: Float = 0f,
    var turretYawDeg: Float = 0f,
    var barrelPitchDeg: Float = 0f,
    var hp: Float = spec.maxHp,
    var alive: Boolean = true,
    var ammo: Int = spec.ammoCapacity,
    var reloadTimer: Float = 0f,
    var secondaryCooldown: Float = 0f,
    var engineDamaged: Boolean = false,
    var trackDamaged: Boolean = false,
    var turretDamaged: Boolean = false,
    var onFire: Boolean = false,
    var propellerSpin: Float = 0f,
    var wheelSpinDeg: Float = 0f,
    var steerAngleDeg: Float = 0f,
    var suspensionBounce: Float = 0f,
    var gearDeployBlend: Float = if (spec.category.isPlane()) 0f else 1f,
    var throttleFrac: Float = 0.72f,
    var cannonRecoil: Float = 0f,
    var respawnTimer: Float = 0f,
    val driverSeatSoldierIds: MutableList<Int> = mutableListOf()
)

data class ProjectileEntity(
    var active: Boolean = false,
    var ownerId: Int = -1,
    var team: Int = 0,
    val position: Vec3 = Vec3(),
    val velocity: Vec3 = Vec3(),
    var damage: Float = 25f,
    var splashRadius: Float = 0f,
    var gravityScale: Float = 0.5f,
    var lifeSec: Float = 2.0f,
    var isExplosive: Boolean = false,
    var isHeadshotCapable: Boolean = true,
    var weaponId: String = "stg_44",
    var remainingPenetration: Float = 0f,
    var lastPenetratedStructureId: String? = null,
    var lastPenetratedBoxIndex: Int = -1
)

enum class ParticleKind {
    FIREBALL,
    SMOKE_PLUME,
    SPARK,
    DEBRIS_CHUNK,
    SHELL_CASING,
    MUZZLE_FLASH,
    WATER_SPLASH,
    DUST_PUFF,
    SHOCKWAVE_RING
}

enum class MapPropType {
    ROCK_BOULDER,
    SUPPLY_CRATE,
    FUEL_BARREL,
    CZECH_HEDGEHOG,
    TIMBER_FENCE,
    SHRUB_BUSH
}

data class MapPropInstance(
    val type: MapPropType,
    val position: Vec3,
    val yawDeg: Float,
    val scale: Float = 1f
)

data class ParticleEntity(
    var active: Boolean = false,
    var kind: ParticleKind = ParticleKind.DUST_PUFF,
    val position: Vec3 = Vec3(),
    val velocity: Vec3 = Vec3(),
    var r: Float = 1f,
    var g: Float = 0.7f,
    var b: Float = 0.3f,
    var scale: Float = 0.3f,
    var endScale: Float = 0.3f,
    var spinDeg: Float = 0f,
    var spinSpeed: Float = 0f,
    var gravityScale: Float = 1f,
    var lifeSec: Float = 0.5f,
    var maxLifeSec: Float = 0.5f
)

data class ObjectiveState(
    val code: String,
    val nameEs: String,
    val nameEn: String,
    val position: Vec3,
    val radius: Float,
    var ownerTeam: Int = -1, // -1 neutral, 0 Allies, 1 Axis
    var captureProgress: Float = 0f, // -1 Axis .. 0 Neutral .. +1 Allies
    var activeInSector: Boolean = true
)

data class StructureState(
    val id: String,
    val style: com.example.game.world.BuildingArchStyle,
    val position: Vec3,
    val size: Vec3,
    val rotationDeg: Float,
    val destructible: Boolean,
    var hp: Float = 320f,
    var damaged: Boolean = false
)

data class FortificationState(
    val id: String,
    val kind: FortificationKind,
    val position: Vec3,
    val rotationDeg: Float,
    var builtProgress: Float = 0f, // 0..1
    var hp: Float = kind.maxHp,
    var ownerTeam: Int = -1
) {
    val isBuilt: Boolean get() = builtProgress >= 1f && hp > 0f
}

data class SupplyDropState(
    val id: Int,
    val position: Vec3,
    val isAmmo: Boolean,
    val isMed: Boolean,
    var lifeSec: Float = 30f
)

data class CraterState(
    val position: Vec3,
    val radius: Float
)

data class SmokeCloudState(
    val position: Vec3,
    val radius: Float = 7.5f,
    var lifeSec: Float = 14f,
    var puffTimer: Float = 0f
)

data class KillFeedEntry(
    val killerName: String,
    val weaponName: String,
    val victimName: String,
    val isHeadshot: Boolean,
    val killerTeam: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

data class PlayerInputState(
    var moveX: Float = 0f,
    var moveY: Float = 0f,
    var lookDeltaX: Float = 0f,
    var lookDeltaY: Float = 0f,
    var firing: Boolean = false,
    var adsHeld: Boolean = false,
    var sprintHeld: Boolean = false,
    var jumpPressed: Boolean = false,
    var crouchToggled: Boolean = false,
    var proneToggled: Boolean = false,
    var reloadPressed: Boolean = false,
    var interactPressed: Boolean = false,
    var buildHeld: Boolean = false,
    var reviveHeld: Boolean = false,
    var repairHeld: Boolean = false,
    var grenadePressed: Boolean = false,
    var smokePressed: Boolean = false,
    var gadgetPressed: Boolean = false,
    var meleePressed: Boolean = false,
    var switchWeaponPressed: Boolean = false,
    var switchSeatPressed: Boolean = false,
    var pingPressed: Boolean = false,
    var leanDir: Float = 0f,
    // Vehicle / Plane overrides
    var throttle: Float = 0f,
    var pitchInput: Float = 0f,
    var rollInput: Float = 0f
)

data class VehicleCustomizationConfig(
    val paintId: String = "olive",
    val wearLevel: Float = 0.30f,
    val exteriorKitIndex: Int = 0
)

data class MatchConfig(
    val mapId: String = "vardheim",
    val mode: GameMode = GameMode.CONQUEST,
    val difficulty: BotDifficulty = BotDifficulty.NORMAL,
    val botCountPerTeam: Int = 7,
    val durationSec: Int = 360,
    val vehiclesEnabled: Boolean = true,
    val playerFaction: Faction = Faction.UK,
    val playerClass: CombatClass = CombatClass.ASSAULT,
    val playerRole: CombatRole = CombatRole.GRENADIER,
    val playerPrimaryId: String = "stg_44",
    val playerSecondaryId: String = "m1911",
    val playerOptic: OpticType = OpticType.IRON_SIGHTS,
    val playerWeaponFinish: WeaponFinish = WeaponFinish.FACTORY_BLUED,
    val weaponSpecializations: Map<String, Set<String>> = emptyMap(),
    val vehicleCustomizations: Map<String, VehicleCustomizationConfig> = emptyMap(),
    val campaignMission: CampaignMission? = null,
    val operationTitle: String? = null,
    val operationDay: Int = 1,
    val operationCarryTickets: Int = 0,
    val isTrainingRange: Boolean = false
)

data class HudSquadMember(
    val id: Int,
    val name: String,
    val alive: Boolean,
    val isDowned: Boolean
)

data class HudMinimapBlip(
    val team: Int,
    val x: Float,
    val z: Float,
    val spottedTimer: Float
)

data class HudScoreboardRow(
    val name: String,
    val team: Int,
    val isPlayer: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val captures: Int,
    val score: Int,
    val alive: Boolean
)

data class HudSnapshot(
    val playerHp: Float = 100f,
    val playerMaxHp: Float = 100f,
    val magAmmo: Int = 30,
    val reserveAmmo: Int = 150,
    val grenades: Int = 2,
    val smokeGrenades: Int = 1,
    val weaponName: String = "StG-44",
    val combatClass: CombatClass = CombatClass.ASSAULT,
    val stance: SoldierStance = SoldierStance.STANDING,
    val isAds: Boolean = false,
    val isReloading: Boolean = false,
    val isDowned: Boolean = false,
    val downedTimerSec: Float = 0f,
    val respawnTimerSec: Float = 0f,
    val isDead: Boolean = false,
    val alliesTickets: Int = 250,
    val axisTickets: Int = 250,
    val remainingTimeSec: Int = 360,
    val yawDeg: Float = 0f,
    val objectives: List<ObjectiveState> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val hitmarkerTimer: Float = 0f,
    val hitmarkerKill: Boolean = false,
    val damageFlashTimer: Float = 0f,
    val suppression: Float = 0f,
    val squadPoints: Int = 0,
    val currentSquadOrder: SquadOrder = SquadOrder.ATTACK,
    val activeVehicle: VehicleSpec? = null,
    val vehicleHp: Float = 0f,
    val vehicleAmmo: Int = 0,
    val contextPromptEs: String? = null,
    val contextPromptEn: String? = null,
    val playerKills: Int = 0,
    val playerDeaths: Int = 0,
    val playerAssists: Int = 0,
    val playerRevives: Int = 0,
    val playerCaptures: Int = 0,
    val playerScore: Int = 0,
    val matchEnded: Boolean = false,
    val winnerTeam: Int = -1,
    val ringRadius: Float = 200f,
    val squadMembers: List<HudSquadMember> = emptyList(),
    val allSoldiersForMinimap: List<HudMinimapBlip> = emptyList(),
    val playerPos: Vec3 = Vec3(),
    val mapHalfSize: Float = 110f,
    val radioAlertEs: String? = null,
    val radioAlertEn: String? = null,
    val hitmarkerHeadshot: Boolean = false,
    val hitmarkerArmor: Boolean = false,
    val gadgetCharges: Int = 2,
    val activeSlot: Int = 0,
    val activeObjectiveCode: String? = null,
    val activeObjectiveProgress: Float = 0f,
    val activeObjectiveOwner: Int = -1,
    val vehicleEngineDamaged: Boolean = false,
    val vehicleTrackDamaged: Boolean = false,
    val vehicleTurretDamaged: Boolean = false,
    val vehicleOnFire: Boolean = false,
    val playerVehiclesDestroyed: Int = 0,
    val mode: GameMode = GameMode.CONQUEST,
    val scoreboard: List<HudScoreboardRow> = emptyList(),
    val isBipodMounted: Boolean = false,
    val leanAmount: Float = 0f,
    val vehicleSpeedKmh: Int = 0,
    val vehicleAltitudeM: Int = 0,
    val playerKillstreak: Int = 0,
    val bestKillstreak: Int = 0
)

class GameSimulation(
    val config: MatchConfig,
    private val soundEngine: SoundEngine,
    @Volatile var settings: GameSettings
) {
    val map: MapDefinition = MapCatalog.byId(config.mapId)
    val soldiers = mutableListOf<SoldierEntity>()
    val vehicles = mutableListOf<VehicleEntity>()
    val projectiles = Array(96) { ProjectileEntity() }
    val particles = Array(220) { ParticleEntity() }
    val objectives = mutableListOf<ObjectiveState>()
    val structures = mutableListOf<StructureState>()
    val fortifications = mutableListOf<FortificationState>()
    val supplyDrops = mutableListOf<SupplyDropState>()
    val craters = mutableListOf<CraterState>()
    val smokeClouds = mutableListOf<SmokeCloudState>()
    val treePositions = mutableListOf<Vec3>()
    val mapProps = mutableListOf<MapPropInstance>()
    val killFeed = mutableListOf<KillFeedEntry>()

    var alliesTickets = (240 + config.operationCarryTickets).coerceAtLeast(100)
    var axisTickets = 240
    var remainingTimeSec = config.durationSec.toFloat()
    var squadPoints = 400
    var currentSquadOrder = SquadOrder.ATTACK
    var activeSectorIndex = 0
    var activeFrontlineIdx = 0
    var fireRingRadius = map.mapHalfSize * 1.15f
    var matchEnded = false
    @Volatile var isPaused: Boolean = false
    var winnerTeam = -1

    var hitmarkerTimer = 0f
    var hitmarkerKill = false
    var hitmarkerHeadshot = false
    var hitmarkerArmor = false
    var damageFlashTimer = 0f
    var radioAlertEs: String? = null
    var radioAlertEn: String? = null
    var radioAlertTimer = 0f
    var playerKillstreak = 0
    var bestPlayerKillstreak = 0
    private var multiKillCount = 0
    private var multiKillTimerSec = 0f

    private var nextDropId = 1
    private var nextVehicleId = 100
    private var fortResupplyTimer = 0f
    private val aiController = BotAiController()
    private val ballisticsSystem = BallisticsSystem()
    val input = PlayerInputState()

    // Pre-allocated scratch vectors for single-threaded simulation step hot loops
    private val tmpVecA = Vec3()
    private val tmpVecB = Vec3()

    val player: SoldierEntity get() = soldiers.first { it.isPlayer }

    init {
        buildWorldFromMap()
    }

    private fun buildWorldFromMap() {
        // 1. Objectives
        val midIdx = (map.objectives.size / 2).coerceAtLeast(0)
        if (config.mode == GameMode.FRONTLINES) {
            activeFrontlineIdx = midIdx
        }
        map.objectives.forEachIndexed { idx, bp ->
            val groundY = map.terrainHeightAt(bp.position.x, bp.position.z).coerceAtLeast(map.waterLevel + 0.3f)
            val active = when (config.mode) {
                GameMode.BREAKTHROUGH -> idx <= 1
                GameMode.FRONTLINES -> idx == midIdx
                else -> true
            }
            val owner = when (config.mode) {
                GameMode.BREAKTHROUGH -> 1
                GameMode.FRONTLINES -> when {
                    idx < midIdx -> 0
                    idx > midIdx -> 1
                    else -> -1
                }
                else -> -1
            }
            objectives += ObjectiveState(
                code = bp.code,
                nameEs = bp.nameEs,
                nameEn = bp.nameEn,
                position = Vec3(bp.position.x, groundY, bp.position.z),
                radius = bp.radius,
                ownerTeam = owner,
                captureProgress = when (owner) {
                    0 -> 1f
                    1 -> -1f
                    else -> 0f
                },
                activeInSector = active
            )
        }

        // 2. Structures (align BRIDGE_SPAN decks flush with riverbanks / ravines)
        map.structures.forEach { bp ->
            val gy = if (bp.style == BuildingArchStyle.BRIDGE_SPAN) {
                val rad = Math.toRadians(bp.rotationDeg.toDouble()).toFloat()
                val hs = bp.size.x * 0.5f + 1.5f
                val ax = bp.position.x + cos(rad) * hs
                val az = bp.position.z - sin(rad) * hs
                val bx = bp.position.x - cos(rad) * hs
                val bz = bp.position.z + sin(rad) * hs
                val bankTop = maxOf(
                    map.terrainHeightAt(ax, az),
                    map.terrainHeightAt(bx, bz),
                    map.waterLevel + 1.4f
                )
                bankTop - (bp.size.y * 0.4f + 0.375f)
            } else {
                map.terrainHeightAt(bp.position.x, bp.position.z).coerceAtLeast(map.waterLevel)
            }
            structures += StructureState(
                id = bp.id,
                style = bp.style,
                position = Vec3(bp.position.x, gy, bp.position.z),
                size = bp.size,
                rotationDeg = bp.rotationDeg,
                destructible = bp.destructible
            )
        }

        // 3. Fortification Build Spots
        map.fortificationSpots.forEach { bp ->
            val gy = map.terrainHeightAt(bp.position.x, bp.position.z).coerceAtLeast(map.waterLevel)
            fortifications += FortificationState(
                id = bp.id,
                kind = bp.kind,
                position = Vec3(bp.position.x, gy, bp.position.z),
                rotationDeg = bp.rotationDeg
            )
        }

        // 4. Trees & Battlefield Environmental Props (deterministic spread avoiding objectives/structures)
        val rng = Random(map.index * 9973)
        val count = (map.treeDensity * settings.vegetationDensity).toInt().coerceAtLeast(4)
        repeat(count) {
            val tx = (rng.nextFloat() * 2f - 1f) * (map.mapHalfSize * 0.85f)
            val tz = (rng.nextFloat() * 2f - 1f) * (map.mapHalfSize * 0.85f)
            val ty = map.terrainHeightAt(tx, tz)
            if (ty > map.waterLevel + 0.4f && objectives.none { it.position.horizontalDistTo(Vec3(tx, ty, tz)) < 14f }) {
                treePositions += Vec3(tx, ty, tz)
            }
        }
        val propCount = (28 * settings.vegetationDensity).toInt().coerceIn(8, 42)
        val propPool = when (map.id) {
            "sahara", "glass_canyon" -> listOf(MapPropType.ROCK_BOULDER, MapPropType.FUEL_BARREL, MapPropType.SUPPLY_CRATE, MapPropType.CZECH_HEDGEHOG)
            "furnace_harbor", "meridian" -> listOf(MapPropType.SUPPLY_CRATE, MapPropType.FUEL_BARREL, MapPropType.CZECH_HEDGEHOG, MapPropType.TIMBER_FENCE)
            else -> listOf(MapPropType.ROCK_BOULDER, MapPropType.SHRUB_BUSH, MapPropType.TIMBER_FENCE, MapPropType.SUPPLY_CRATE, MapPropType.CZECH_HEDGEHOG)
        }
        repeat(propCount) { idx ->
            val px = (rng.nextFloat() * 2f - 1f) * (map.mapHalfSize * 0.80f)
            val pz = (rng.nextFloat() * 2f - 1f) * (map.mapHalfSize * 0.80f)
            val py = map.terrainHeightAt(px, pz)
            if (py > map.waterLevel + 0.25f && objectives.none { it.position.horizontalDistTo(Vec3(px, py, pz)) < 8f }) {
                mapProps += MapPropInstance(
                    type = propPool[idx % propPool.size],
                    position = Vec3(px, py, pz),
                    yawDeg = rng.nextFloat() * 360f,
                    scale = 0.82f + rng.nextFloat() * 0.48f
                )
            }
        }

        // 5. Vehicles
        if (config.vehiclesEnabled && config.mode.hasVehicles) {
            val maxV = settings.graphicsProfile.maxActiveVehicles
            map.vehicleSpawns.take(maxV).forEachIndexed { i, sp ->
                val spec = VehicleCatalog.byId(sp.vehicleId)
                val py = if (spec.category.isPlane()) sp.position.y.coerceAtLeast(36f)
                else max(map.terrainHeightAt(sp.position.x, sp.position.z), map.waterLevel)
                vehicles += VehicleEntity(
                    id = i + 1,
                    spec = spec,
                    team = sp.ownerIndex,
                    position = Vec3(sp.position.x, py, sp.position.z),
                    yawDeg = sp.rotationDeg
                )
            }
        }

        // 6. Player + Squad + Bots
        val maxTeamBots = (settings.graphicsProfile.maxActiveBots / 2).coerceIn(1, config.botCountPerTeam.coerceAtLeast(1))
        val alliesFaction = config.playerFaction
        val axisFaction = if (alliesFaction.side == TeamSide.ALLIES) map.defenderFaction else Faction.UK

        val pPrimary = WeaponCatalog.byId(config.playerPrimaryId)
        val pSec = WeaponCatalog.byId(config.playerSecondaryId)
        val pPrimarySpecs = WeaponCatalog.validateSpecializations(config.weaponSpecializations[pPrimary.id] ?: emptySet())
        val pSecSpecs = WeaponCatalog.validateSpecializations(config.weaponSpecializations[pSec.id] ?: emptySet())
        val effPrimary = WeaponCatalog.computeEffectiveStats(pPrimary, pPrimarySpecs)
        val effSec = WeaponCatalog.computeEffectiveStats(pSec, pSecSpecs)
        val startY = spawnAltitudeFor(map.alliesSpawn.x, map.alliesSpawn.z)
        soldiers += SoldierEntity(
            id = 1,
            name = "Tú (Líder)",
            team = 0,
            squadId = 1,
            isPlayer = true,
            faction = alliesFaction,
            combatClass = config.playerClass,
            combatRole = config.playerRole,
            primaryWeaponId = pPrimary.id,
            secondaryWeaponId = pSec.id,
            position = Vec3(map.alliesSpawn.x, startY, map.alliesSpawn.z),
            magAmmo = effPrimary.magSize,
            reserveAmmo = effPrimary.magSize * pPrimary.reserveMags,
            secondaryMag = effSec.magSize,
            secondaryReserve = effSec.magSize * pSec.reserveMags,
            grenades = if (config.playerRole == CombatRole.GRENADIER) 3 else 2,
            isParachuting = config.mode == GameMode.AIRBORNE,
            primarySpecIds = pPrimarySpecs,
            secondarySpecIds = pSecSpecs
        )

        val alliedClasses = listOf(CombatClass.MEDIC, CombatClass.SUPPORT, CombatClass.RECON, CombatClass.ASSAULT)
        val alliedNames = listOf("Vance", "Miller", "Hayes", "Carter", "Reed", "Evans", "Brooks", "Cole", "Walker", "Scott", "Grant", "Price")
        val axisNames = listOf("Keller", "Weber", "Richter", "Bauer", "Vogel", "Hoffmann", "Takahashi", "Sato", "Tanaka", "Kraus", "Meyer", "Schulz")

        var nextId = 2
        // Allied bots (first 3 join player's Squad 1!)
        for (i in 0 until maxTeamBots) {
            val c = alliedClasses[i % alliedClasses.size]
            val w = WeaponCatalog.byId(c.defaultPrimaryId)
            val sw = WeaponCatalog.byId(c.defaultSecondaryId)
            val ox = map.alliesSpawn.x + ((i % 4) - 1.5f) * 4.5f
            val oz = map.alliesSpawn.z + ((i / 4) - 0.5f) * 4.5f
            soldiers += SoldierEntity(
                id = nextId++,
                name = alliedNames[i % alliedNames.size],
                team = 0,
                squadId = if (i < 3) 1 else 2,
                isPlayer = false,
                faction = alliesFaction,
                combatClass = c,
                combatRole = CombatRole.entries.first { it.parentClass == c },
                primaryWeaponId = w.id,
                secondaryWeaponId = sw.id,
                position = Vec3(ox, spawnAltitudeFor(ox, oz), oz),
                magAmmo = w.magSize,
                reserveAmmo = w.magSize * w.reserveMags,
                secondaryMag = sw.magSize,
                secondaryReserve = sw.magSize * sw.reserveMags,
                isParachuting = config.mode == GameMode.AIRBORNE
            )
        }

        // Axis bots
        val enemyTotal = if (config.mode == GameMode.COOP) maxTeamBots + 2 else maxTeamBots
        for (i in 0 until enemyTotal) {
            val c = alliedClasses[i % alliedClasses.size]
            val w = WeaponCatalog.byId(c.defaultPrimaryId)
            val sw = WeaponCatalog.byId(c.defaultSecondaryId)
            val ox = map.axisSpawn.x + ((i % 4) - 1.5f) * 4.5f
            val oz = map.axisSpawn.z + ((i / 4) - 0.5f) * 4.5f
            soldiers += SoldierEntity(
                id = nextId++,
                name = axisNames[i % axisNames.size],
                team = 1,
                squadId = 10 + (i / 4),
                isPlayer = false,
                faction = axisFaction,
                combatClass = c,
                combatRole = CombatRole.entries.first { it.parentClass == c },
                primaryWeaponId = w.id,
                secondaryWeaponId = sw.id,
                position = Vec3(ox, spawnAltitudeFor(ox, oz), oz),
                yawDeg = 180f,
                magAmmo = w.magSize,
                reserveAmmo = w.magSize * w.reserveMags,
                secondaryMag = sw.magSize,
                secondaryReserve = sw.magSize * sw.reserveMags
            )
        }

        if (config.mode == GameMode.FINAL_STAND || config.mode == GameMode.SURVIVAL) {
            alliesTickets = soldiers.count { it.team == 0 }
            axisTickets = soldiers.count { it.team == 1 }
        }
        if (config.operationTitle != null) {
            val bonusTxt = if (config.operationCarryTickets >= 0) "+${config.operationCarryTickets}" else "${config.operationCarryTickets}"
            radioAlertEs = "DÍA ${config.operationDay} · ${config.operationTitle} ($bonusTxt tickets)"
            radioAlertEn = "DAY ${config.operationDay} · ${config.operationTitle} ($bonusTxt tickets)"
            radioAlertTimer = 5f
        }
    }

    private fun spawnAltitudeFor(x: Float, z: Float): Float {
        val base = max(map.terrainHeightAt(x, z), map.waterLevel)
        return if (config.mode == GameMode.AIRBORNE) base + 38f else base
    }

    fun step(dtRaw: Float) {
        if (isPaused || matchEnded) return
        val dt = dtRaw.coerceIn(0.001f, 0.05f)

        remainingTimeSec = (remainingTimeSec - dt).coerceAtLeast(0f)
        if (hitmarkerTimer > 0f) hitmarkerTimer = (hitmarkerTimer - dt).coerceAtLeast(0f)
        if (damageFlashTimer > 0f) damageFlashTimer = (damageFlashTimer - dt).coerceAtLeast(0f)
        if (radioAlertTimer > 0f) {
            radioAlertTimer -= dt
            if (radioAlertTimer <= 0f) {
                radioAlertEs = null; radioAlertEn = null
            }
        }
        if (multiKillTimerSec > 0f) {
            multiKillTimerSec -= dt
            if (multiKillTimerSec <= 0f) multiKillCount = 0
        }

        // Shrinking ring for Final Stand & Survival
        if (config.mode == GameMode.FINAL_STAND || config.mode == GameMode.SURVIVAL) {
            fireRingRadius = (fireRingRadius - dt * 0.45f).coerceAtLeast(18f)
            alliesTickets = soldiers.count { it.team == 0 && (it.alive || it.isDowned) }
            axisTickets = soldiers.count { it.team == 1 && (it.alive || it.isDowned) }
        }

        // Firing Range training support: keep player supplied & protected
        if (config.isTrainingRange) {
            val p = player
            if (p.hp < p.maxHp) p.hp = (p.hp + 35f * dt).coerceAtMost(p.maxHp)
            val effW = p.currentEffectiveWeapon()
            if (p.reserveAmmo < effW.magSize * 2) p.reserveAmmo = effW.magSize * 5
            if (p.grenades < 2) p.grenades = 2
            if (p.smokeGrenades < 2) p.smokeGrenades = 2
            if (p.gadgetCharges < 2) p.gadgetCharges = 2
        }

        // Update active smoke screens
        updateSmokeClouds(dt)

        // Update player input & actions
        updatePlayer(dt)

        // Update AI soldiers
        for (s in soldiers) {
            if (!s.isPlayer) {
                if (config.isTrainingRange && s.team == 1) {
                    // Range targets stay at posts so player can practice recoil/scopes safely
                    s.aiThinkTimer = 1f
                } else {
                    aiController.updateBot(this, s, dt)
                }
            }
            updateSoldierPhysicsAndTimers(s, dt)
        }

        // Update vehicles & respawns
        updateVehicles(dt)

        // Update projectiles & ballistics
        updateProjectiles(dt)

        // Update particles
        updateParticles(dt)

        // Update supply drops & active fortifications
        updateSupplyDrops(dt)
        updateFortifications(dt)

        // Update objective captures & ticket bleed
        updateObjectivesAndTickets(dt)

        // Check win conditions
        checkVictoryConditions()
    }

    private fun updatePlayer(dt: Float) {
        val p = player
        if (!p.alive || p.isDowned) {
            if (p.isDowned) {
                p.downedTimerSec -= dt
                if (p.downedTimerSec <= 0f) finishKill(p, -1, "Desangrado", false)
            }
            input.clearOneShotFlags()
            return
        }

        val sens = settings.lookSensitivity * (if (p.isAds) settings.adsSensitivity else 1f)
        p.yawDeg = ((p.yawDeg - input.lookDeltaX * 0.22f * sens) % 360f + 360f) % 360f
        p.pitchDeg = (p.pitchDeg - input.lookDeltaY * 0.20f * sens).coerceIn(-82f, 82f)
        input.lookDeltaX = 0f
        input.lookDeltaY = 0f

        // Inside vehicle?
        if (p.inVehicleId > 0) {
            val v = vehicles.firstOrNull { it.id == p.inVehicleId && it.alive }
            if (v == null || input.interactPressed) {
                exitVehicle(p)
                input.clearOneShotFlags()
                return
            }
            if (input.switchSeatPressed && v.spec.seats > 1) {
                p.seatIndex = (p.seatIndex + 1) % v.spec.seats
                soundEngine.play(SoundCue.UI_CLICK)
            }
            controlVehicleWithPlayer(v, p, dt)
            input.clearOneShotFlags()
            return
        }

        // Stance & leaning
        if (input.crouchToggled) {
            p.stance = if (p.stance == SoldierStance.CROUCH) SoldierStance.STANDING else SoldierStance.CROUCH
        }
        if (input.proneToggled) {
            p.stance = if (p.stance == SoldierStance.PRONE) SoldierStance.STANDING else SoldierStance.PRONE
        }
        p.isAds = input.adsHeld && !input.sprintHeld
        p.isSprinting = input.sprintHeld && input.moveY > 0.2f && !p.isAds
        if (p.isSprinting) input.leanDir = 0f
        p.leanAmount += (input.leanDir.coerceIn(-1f, 1f) - p.leanAmount) * min(1f, dt * 14f)

        if (input.switchWeaponPressed) {
            p.activeSlot = (p.activeSlot + 1) % 3
            p.isReloading = false
            p.switchAnimTimer = 0.34f
            p.boltCycleTimer = 0f
            soundEngine.play(SoundCue.UI_CLICK)
        }

        // Movement vector relative to yaw
        val rad = Math.toRadians(p.yawDeg.toDouble()).toFloat()
        val fwdX = sin(rad); val fwdZ = cos(rad)
        val rightX = -cos(rad); val rightZ = sin(rad)
        val moveVecX = fwdX * input.moveY + rightX * input.moveX
        val moveVecZ = fwdZ * input.moveY + rightZ * input.moveX

        val effMoveMult = p.currentEffectiveWeapon().moveSpeedMult
        val baseSpeed = 5.4f * p.combatClass.speedMult * p.stance.speedScale * effMoveMult * (if (p.isSprinting) 1.48f else 1f) * (if (p.isAds) 0.72f else 1f)
        val targetVx = moveVecX * baseSpeed
        val targetVz = moveVecZ * baseSpeed
        p.velocity.x += (targetVx - p.velocity.x) * min(1f, dt * 11f)
        p.velocity.z += (targetVz - p.velocity.z) * min(1f, dt * 11f)

        val groundY = max(surfaceHeightAt(p.position.x, p.position.z, p.position.y), map.waterLevel - 1.2f)
        val onGround = p.position.y <= groundY + 0.08f
        if (input.jumpPressed && (onGround || p.stance == SoldierStance.SWIMMING)) {
            p.velocity.y = 6.2f
            p.jumpAirBlend = 1f
            p.stance = SoldierStance.STANDING
        }

        // Context Interact (Enter Vehicle / Pick up supply)
        if (input.interactPressed) {
            val nearV = vehicles.filter { it.alive && it.position.distTo(p.position) < 6.5f }
                .minByOrNull { it.position.distTo(p.position) }
            if (nearV != null && (nearV.team == -1 || nearV.team == p.team || nearV.driverSeatSoldierIds.isEmpty())) {
                enterVehicle(p, nearV)
            }
        }

        // Build fortifications
        if (input.buildHeld) {
            val spot = fortifications.firstOrNull { !it.isBuilt && it.position.distTo(p.position) < 4.5f }
            if (spot != null) {
                val rate = 0.45f * p.combatClass.buildSpeedMult * (if (p.combatRole == CombatRole.ENGINEER) 1.5f else 1f)
                spot.builtProgress = (spot.builtProgress + dt * rate).coerceAtMost(1f)
                spot.ownerTeam = p.team
                spot.hp = spot.kind.maxHp
                if (Random.nextFloat() < dt * 3f) soundEngine.play(SoundCue.BUILD_HAMMER)
                if (spot.isBuilt) {
                    p.score += 65
                    squadPoints += 65
                }
            }
        }

        // Revive downed ally
        if (input.reviveHeld) {
            val downedAlly = soldiers.firstOrNull { !it.isPlayer && it.team == p.team && it.isDowned && it.position.distTo(p.position) < 3.8f }
            if (downedAlly != null) {
                p.reviveAnimTimer = 0.2f
                downedAlly.reviveProgress += dt * p.combatClass.reviveSpeedMult
                if (downedAlly.reviveProgress >= 1.8f) {
                    downedAlly.isDowned = false
                    downedAlly.alive = true
                    downedAlly.hp = if (p.combatClass == CombatClass.MEDIC) 100f else 60f
                    downedAlly.reviveProgress = 0f
                    p.revives++
                    p.score += 100
                    squadPoints += 100
                    soundEngine.play(SoundCue.REVIVE_SYRINGE)
                }
            }
        }

        // Repair damaged friendly vehicle
        if (input.repairHeld) {
            val damagedV = vehicles.firstOrNull { it.alive && it.team == p.team && it.hp < it.spec.maxHp && it.position.distTo(p.position) < 6f }
            if (damagedV != null) {
                val repairRate = 28f * (if (p.combatRole == CombatRole.ENGINEER) 1.5f else 1f)
                damagedV.hp = (damagedV.hp + repairRate * dt).coerceAtMost(damagedV.spec.maxHp)
                damagedV.engineDamaged = false
                damagedV.trackDamaged = false
                damagedV.turretDamaged = false
                damagedV.onFire = false
                if (Random.nextFloat() < dt * 3f) soundEngine.play(SoundCue.BUILD_HAMMER)
            }
        }

        // Grenade / Smoke / Class Gadget / Melee / Reload / Fire
        if (input.grenadePressed && p.grenades > 0) {
            p.grenades--
            throwGrenade(p, isSmoke = false)
        }
        if (input.smokePressed && p.smokeGrenades > 0) {
            p.smokeGrenades--
            throwGrenade(p, isSmoke = true)
        }
        if (input.gadgetPressed && p.gadgetCharges > 0) {
            useClassGadget(p)
        }
        if (input.meleePressed) {
            performMelee(p)
        }
        if (input.reloadPressed) {
            startReload(p)
        }
        if (input.pingPressed) {
            spotForwardTarget()
        }

        // Aim Assist & Optional Auto-Fire
        var autoFireTriggered = false
        if (settings.aimAssistEnabled || settings.autoFireEnabled) {
            val wSpec = p.currentWeapon()
            val maxRange = (wSpec.effectiveRangeM * 1.15f).coerceAtLeast(18f)
            val eye = tmpVecA.apply { set(p.position.x, p.position.y + p.stance.eyeHeight, p.position.z) }
            val enemyAim = tmpVecB
            var bestAngle = Float.MAX_VALUE
            var bestYawDiff = 0f
            var bestPitchDiff = 0f
            var bestDist = Float.MAX_VALUE
            for (enemy in soldiers) {
                if (!enemy.alive || enemy.isDowned || enemy.team == p.team || enemy.inVehicleId > 0) continue
                val ex = enemy.position.x - eye.x
                val ez = enemy.position.z - eye.z
                val ey = (enemy.position.y + enemy.stance.eyeHeight * 0.85f) - eye.y
                val hDist = sqrt(ex * ex + ez * ez).coerceAtLeast(0.05f)
                val dist = sqrt(ex * ex + ey * ey + ez * ez)
                if (dist > maxRange) continue
                val tYaw = Math.toDegrees(atan2(ex.toDouble(), ez.toDouble())).toFloat()
                val tPitch = Math.toDegrees(atan2(ey.toDouble(), hDist.toDouble())).toFloat()
                val yDiff = ((tYaw - p.yawDeg + 540f) % 360f) - 180f
                val pDiff = tPitch - p.pitchDeg
                val ang = sqrt(yDiff * yDiff + pDiff * pDiff)
                if (ang < 6.0f && ang < bestAngle) {
                    enemyAim.set(enemy.position.x, enemy.position.y + enemy.stance.eyeHeight * 0.85f, enemy.position.z)
                    if (hasClearLineOfSight(eye, enemyAim)) {
                        bestAngle = ang
                        bestYawDiff = yDiff
                        bestPitchDiff = pDiff
                        bestDist = dist
                    }
                }
            }
            if (bestAngle < 5.5f && settings.aimAssistEnabled && p.isAds) {
                val pull = (dt * 7.5f).coerceAtMost(0.45f)
                p.yawDeg = (p.yawDeg + bestYawDiff * pull + 360f) % 360f
                p.pitchDeg = (p.pitchDeg + bestPitchDiff * pull).coerceIn(-82f, 82f)
            }
            if (settings.autoFireEnabled && !input.firing && wSpec.category != WeaponCategory.MELEE &&
                bestAngle < 3.2f && bestDist <= wSpec.effectiveRangeM) {
                autoFireTriggered = true
            }
        }

        if (input.firing || autoFireTriggered) {
            tryFireWeapon(p)
        }

        input.clearOneShotFlags()
    }

    private fun PlayerInputState.clearOneShotFlags() {
        jumpPressed = false
        crouchToggled = false
        proneToggled = false
        reloadPressed = false
        interactPressed = false
        grenadePressed = false
        smokePressed = false
        gadgetPressed = false
        meleePressed = false
        switchWeaponPressed = false
        switchSeatPressed = false
        pingPressed = false
    }

    private fun controlVehicleWithPlayer(v: VehicleEntity, p: SoldierEntity, dt: Float) {
        val spec = v.spec
        p.position.copyFrom(v.position)

        if (spec.category.isPlane()) {
            val speedMult = if (v.engineDamaged) 0.65f else 1f
            v.throttleFrac = (0.65f + input.throttle * 0.35f + input.moveY * 0.25f).coerceIn(0.22f, 1.0f)
            val fwdSpeed = (16f + v.throttleFrac * 30f) * speedMult
            val minGroundAlt = max(surfaceHeightAt(v.position.x, v.position.z), map.waterLevel) + 1.0f
            val onRunway = v.position.y <= minGroundAlt + 0.35f
            val airLiftReady = fwdSpeed > 22f
            v.yawDeg = (v.yawDeg - input.moveX * spec.turnRateDeg * dt) % 360f
            val rawPitchRate = (input.moveY + input.pitchInput) * 42f * dt
            v.pitchDeg = if (onRunway && !airLiftReady) 2f else (v.pitchDeg + rawPitchRate).coerceIn(-55f, 55f)
            v.rollDeg = if (onRunway) (-input.moveX * 6f) else (-input.moveX * 38f).coerceIn(-55f, 55f)

            val yawR = Math.toRadians(v.yawDeg.toDouble()).toFloat()
            val pitchR = Math.toRadians(v.pitchDeg.toDouble()).toFloat()
            v.velocity.set(
                sin(yawR) * cos(pitchR) * fwdSpeed,
                if (onRunway && v.pitchDeg <= 3f) 0f else sin(pitchR) * fwdSpeed,
                cos(yawR) * cos(pitchR) * fwdSpeed
            )
            p.yawDeg = v.yawDeg
            p.pitchDeg = v.pitchDeg

            if (input.firing) {
                firePlaneGuns(v, p)
            }
            if (input.grenadePressed) {
                dropPlaneBomb(v, p)
            }
        } else {
            // Ground Tank / Transport / Boat / Stationary
            val trackMult = if (v.trackDamaged) 0.45f else 1f
            val engineMult = if (v.engineDamaged) 0.6f else 1f
            val targetSteer = (-input.moveX * 28f).coerceIn(-30f, 30f)
            v.steerAngleDeg += (targetSteer - v.steerAngleDeg) * min(1f, dt * 10f)
            if (spec.maxSpeed > 0f) {
                v.yawDeg = (v.yawDeg - input.moveX * spec.turnRateDeg * trackMult * dt) % 360f
                val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
                val speed = input.moveY * spec.maxSpeed * trackMult * engineMult
                v.velocity.x = sin(yr) * speed
                v.velocity.z = cos(yr) * speed
                v.suspensionBounce = (v.suspensionBounce + input.moveY * dt * 1.4f).coerceIn(-1f, 1f)
            }
            val turretRate = if (v.turretDamaged) 95f else 720f
            val targetYawDiff = ((p.yawDeg - v.turretYawDeg + 540f) % 360f) - 180f
            if (v.turretDamaged) {
                val maxStep = turretRate * dt
                val clampedDiff = targetYawDiff.coerceIn(-maxStep, maxStep)
                v.turretYawDeg = (v.turretYawDeg + clampedDiff + 360f) % 360f
            } else {
                v.turretYawDeg = p.yawDeg
            }
            v.barrelPitchDeg = p.pitchDeg.coerceIn(-12f, 32f)

            if (input.firing) {
                fireVehicleWeapon(v, p)
            }
        }
    }

    internal fun firePlaneGuns(v: VehicleEntity, gunner: SoldierEntity): Boolean {
        val spec = v.spec
        if (!v.alive || !spec.category.isPlane() || v.secondaryCooldown > 0f) return false
        v.secondaryCooldown = 60f / spec.secondaryRpm.coerceAtLeast(180)
        val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(v.pitchDeg.toDouble()).toFloat()
        val cosPr = cos(pr)
        val dirX = sin(yr) * cosPr
        val dirY = sin(pr)
        val dirZ = cos(yr) * cosPr
        tmpVecA.set(v.position.x + dirX * 3.6f, v.position.y + dirY * 3.6f, v.position.z + dirZ * 3.6f)
        tmpVecB.set(dirX * 195f, dirY * 195f, dirZ * 195f)
        spawnProjectile(gunner.id, gunner.team, tmpVecA, tmpVecB, spec.mainDamage.coerceAtMost(34f), 1.5f, 0.18f, false, spec.id)
        soundEngine.play(SoundCue.LMG_SHOT, distanceMeters = v.position.distTo(player.position))
        spawnMuzzleFlash(tmpVecA, scale = 0.45f)
        return true
    }

    internal fun dropPlaneBomb(v: VehicleEntity, gunner: SoldierEntity): Boolean {
        val spec = v.spec
        if (!v.alive || !spec.category.isPlane() || v.ammo <= 0 || v.reloadTimer > 0f) return false
        v.ammo--
        v.reloadTimer = 3.6f
        tmpVecA.set(v.position.x, v.position.y - 1.5f, v.position.z)
        tmpVecB.set(v.velocity.x * 0.6f, -6f, v.velocity.z * 0.6f)
        spawnProjectile(gunner.id, gunner.team, tmpVecA, tmpVecB, spec.mainDamage, spec.splashRadius, 1.4f, true, spec.id)
        soundEngine.play(SoundCue.EXPLOSION, distanceMeters = v.position.distTo(player.position))
        return true
    }

    internal fun fireVehicleWeapon(v: VehicleEntity, gunner: SoldierEntity): Boolean {
        val spec = v.spec
        if (!v.alive || spec.category.isPlane() || spec.mainDamage <= 0f || v.ammo <= 0) return false
        val yr = Math.toRadians(v.turretYawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(v.barrelPitchDeg.toDouble()).toFloat()
        val cosPr = cos(pr)
        val dirX = sin(yr) * cosPr
        val dirY = sin(pr)
        val dirZ = cos(yr) * cosPr
        val distToPlayer = v.position.distTo(player.position)

        return if (spec.category.isTank() || spec.id == "at_pak40") {
            if (v.reloadTimer > 0f) return false
            v.ammo--
            v.reloadTimer = spec.reloadSec
            v.cannonRecoil = 1.0f
            v.suspensionBounce = -1.0f
            val muzzleLen = (spec.length * 0.68f).coerceAtLeast(1.8f)
            tmpVecA.set(
                v.position.x + dirX * muzzleLen,
                v.position.y + spec.height * 0.72f + dirY * muzzleLen,
                v.position.z + dirZ * muzzleLen
            )
            tmpVecB.set(dirX * 135f, dirY * 135f, dirZ * 135f)
            spawnProjectile(gunner.id, gunner.team, tmpVecA, tmpVecB, spec.mainDamage, spec.splashRadius, 0.45f, true, spec.id)
            soundEngine.play(SoundCue.TANK_CANNON, distanceMeters = distToPlayer)
            spawnMuzzleFlash(tmpVecA, scale = 0.85f)
            spawnExplosionParticles(tmpVecA, 5, 0.75f, 0.72f, 0.68f)
            true
        } else if (spec.id == "aa_flak38") {
            if (v.secondaryCooldown > 0f) return false
            v.ammo--
            v.secondaryCooldown = spec.reloadSec.coerceAtLeast(0.35f)
            v.cannonRecoil = 0.55f
            tmpVecA.set(
                v.position.x + dirX * 2.1f,
                v.position.y + spec.height * 0.82f + dirY * 2.1f,
                v.position.z + dirZ * 2.1f
            )
            tmpVecB.set(dirX * 165f, dirY * 165f, dirZ * 165f)
            spawnProjectile(gunner.id, gunner.team, tmpVecA, tmpVecB, spec.mainDamage, spec.splashRadius, 0.25f, true, spec.id)
            soundEngine.play(SoundCue.TANK_CANNON, distanceMeters = distToPlayer)
            spawnMuzzleFlash(tmpVecA, scale = 0.58f)
            true
        } else {
            if (v.secondaryCooldown > 0f) return false
            v.ammo--
            v.secondaryCooldown = 60f / spec.secondaryRpm.coerceAtLeast(120)
            tmpVecA.set(
                v.position.x + dirX * 2.2f,
                v.position.y + spec.height * 0.85f + dirY * 2.2f,
                v.position.z + dirZ * 2.2f
            )
            tmpVecB.set(dirX * 150f, dirY * 150f, dirZ * 150f)
            spawnProjectile(gunner.id, gunner.team, tmpVecA, tmpVecB, spec.mainDamage, spec.splashRadius, 0.4f, false, spec.id)
            soundEngine.play(SoundCue.LMG_SHOT, distanceMeters = distToPlayer)
            spawnMuzzleFlash(tmpVecA, scale = 0.36f)
            true
        }
    }

    fun enterVehicle(s: SoldierEntity, v: VehicleEntity) {
        if (!v.alive || v.driverSeatSoldierIds.size >= v.spec.seats) return
        s.inVehicleId = v.id
        s.seatIndex = v.driverSeatSoldierIds.size
        s.isAds = false
        s.isSprinting = false
        s.isReloading = false
        s.leanAmount = 0f
        s.isBipodMounted = false
        if (s.isPlayer) input.leanDir = 0f
        s.stance = SoldierStance.STANDING
        v.driverSeatSoldierIds.add(s.id)
        v.team = s.team
        s.position.copyFrom(v.position)
        if (s.isPlayer) soundEngine.play(SoundCue.UI_CLICK)
    }

    fun exitVehicle(s: SoldierEntity) {
        val v = vehicles.firstOrNull { it.id == s.inVehicleId }
        v?.driverSeatSoldierIds?.remove(s.id)
        if (v != null && v.driverSeatSoldierIds.isEmpty()) v.team = -1
        s.inVehicleId = -1
        s.seatIndex = 0
        if (v != null) {
            val yr = Math.toRadians((v.yawDeg + 90f).toDouble()).toFloat()
            s.position.set(v.position.x + sin(yr) * 3.4f, max(map.terrainHeightAt(v.position.x, v.position.z), v.position.y), v.position.z + cos(yr) * 3.4f)
            if (v.spec.category.isPlane() && s.position.y > map.terrainHeightAt(s.position.x, s.position.z) + 8f) {
                s.isParachuting = true
            }
        }
    }

    private fun updateSoldierPhysicsAndTimers(s: SoldierEntity, dt: Float) {
        if (s.hitFlashTimer > 0f) s.hitFlashTimer = (s.hitFlashTimer - dt).coerceAtLeast(0f)
        if (s.spottedTimer > 0f) s.spottedTimer = (s.spottedTimer - dt).coerceAtLeast(0f)
        if (s.lastHitTimerSec > 0f) {
            s.lastHitTimerSec = (s.lastHitTimerSec - dt).coerceAtLeast(0f)
            if (s.lastHitTimerSec <= 0f) s.lastHitAttackerId = -1
        }
        if (s.suppression > 0f) s.suppression = (s.suppression - dt * 0.35f).coerceAtLeast(0f)
        if (s.fireCooldownSec > 0f) s.fireCooldownSec = (s.fireCooldownSec - dt).coerceAtLeast(0f)
        if (s.fireAnimTimer > 0f) s.fireAnimTimer = (s.fireAnimTimer - dt).coerceAtLeast(0f)
        if (s.meleeAnimTimer > 0f) s.meleeAnimTimer = (s.meleeAnimTimer - dt).coerceAtLeast(0f)
        if (s.throwAnimTimer > 0f) s.throwAnimTimer = (s.throwAnimTimer - dt).coerceAtLeast(0f)
        if (s.reviveAnimTimer > 0f) s.reviveAnimTimer = (s.reviveAnimTimer - dt).coerceAtLeast(0f)
        if (s.landAnimTimer > 0f) s.landAnimTimer = (s.landAnimTimer - dt).coerceAtLeast(0f)
        if (s.switchAnimTimer > 0f) s.switchAnimTimer = (s.switchAnimTimer - dt).coerceAtLeast(0f)
        if (s.boltCycleTimer > 0f) s.boltCycleTimer = (s.boltCycleTimer - dt).coerceAtLeast(0f)
        val adsRate = 14f * (0.22f / s.currentEffectiveWeapon().adsTimeSec).coerceIn(0.6f, 1.85f)
        s.adsBlend += ((if (s.isAds) 1f else 0f) - s.adsBlend) * min(1f, dt * adsRate)
        s.sprintBlend += ((if (s.isSprinting) 1f else 0f) - s.sprintBlend) * min(1f, dt * 12f)
        val targetCrouch = when (s.stance) {
            SoldierStance.PRONE -> 1.0f
            SoldierStance.CROUCH -> 0.5f
            else -> 0.0f
        }
        s.crouchBlend += (targetCrouch - s.crouchBlend) * min(1f, dt * 11f)
        s.recoilPitch *= (1f - min(1f, dt * 10f))
        s.recoilYaw *= (1f - min(1f, dt * 10f))

        if (!s.alive) {
            s.deathAnimTimer += dt
            if (config.mode != GameMode.FINAL_STAND && config.mode != GameMode.SURVIVAL) {
                s.respawnTimerSec -= dt
                if (s.respawnTimerSec <= 0f) {
                    respawnSoldier(s)
                }
            }
            return
        }

        if (s.isDowned) {
            if (!s.isPlayer) {
                s.downedTimerSec -= dt
                if (s.downedTimerSec <= 0f) finishKill(s, -1, "Desangrado", false)
            }
            return
        }

        if (s.isReloading) {
            s.reloadTimerSec -= dt
            if (s.reloadTimerSec <= 0f) {
                completeReload(s)
            }
        }

        if (s.inVehicleId > 0) return

        // Gravity, airborne, interior decks/stairs & landing absorption + parachute
        val groundY = surfaceHeightAt(s.position.x, s.position.z, s.position.y)
        val inWater = groundY < map.waterLevel - 0.3f && s.position.y <= map.waterLevel + 0.2f
        if (inWater) {
            s.stance = SoldierStance.SWIMMING
            s.position.y += (map.waterLevel - 0.35f - s.position.y) * min(1f, dt * 6f)
            s.velocity.y = 0f
            s.jumpAirBlend = 0f
        } else {
            if (s.stance == SoldierStance.SWIMMING) s.stance = SoldierStance.STANDING
            // Smooth stair/plinth step-up when climbing slopes or interior staircases
            if (groundY > s.position.y && groundY - s.position.y <= 0.55f && s.velocity.y <= 0.5f) {
                s.position.y = groundY
                s.velocity.y = 0f
                s.jumpAirBlend = 0f
            } else {
                val wasAirborne = s.position.y > groundY + 0.14f || s.jumpAirBlend > 0.2f
                val gravity = if (s.isParachuting) -2.8f else -17.5f
                s.velocity.y += gravity * dt
                if (s.isParachuting && s.velocity.y < -4.2f) s.velocity.y = -4.2f
                val fallSpeed = -s.velocity.y
                s.position.y += s.velocity.y * dt
                if (s.position.y <= groundY) {
                    s.position.y = groundY
                    if (wasAirborne && fallSpeed > 2.2f) {
                        s.landAnimTimer = 0.28f
                    }
                    s.velocity.y = 0f
                    s.isParachuting = false
                    s.jumpAirBlend += (0f - s.jumpAirBlend) * min(1f, dt * 16f)
                } else {
                    s.jumpAirBlend += (1f - s.jumpAirBlend) * min(1f, dt * 12f)
                }
            }
        }

        // Horizontal movement with smooth X/Z axis-separated wall sliding through doorways & corridors
        val nx = (s.position.x + s.velocity.x * dt).coerceIn(-map.mapHalfSize + 4f, map.mapHalfSize - 4f)
        val nz = (s.position.z + s.velocity.z * dt).coerceIn(-map.mapHalfSize + 4f, map.mapHalfSize - 4f)
        val colRadius = 0.40f
        if (!collidesWithStructure(nx, s.position.y, nz, colRadius)) {
            s.position.x = nx
            s.position.z = nz
        } else {
            var moved = false
            if (!collidesWithStructure(nx, s.position.y, s.position.z, colRadius)) {
                s.position.x = nx
                moved = true
            } else {
                s.velocity.x = 0f
            }
            if (!collidesWithStructure(s.position.x, s.position.y, nz, colRadius)) {
                s.position.z = nz
                moved = true
            } else {
                s.velocity.z = 0f
            }
            if (!moved) {
                s.velocity.x = 0f; s.velocity.z = 0f
            }
        }

        val horizSpeed = sqrt(s.velocity.x * s.velocity.x + s.velocity.z * s.velocity.z)
        if (horizSpeed > 0.35f && s.jumpAirBlend < 0.3f) {
            // Synchronized stride cadence (~1.58 rad per meter) so feet never slide on ground
            s.walkPhase += dt * horizSpeed * 1.58f
        }

        // Bipod auto-mount for LMG/MMG and Sniper rifles when prone or braced behind fortifications/windows
        val curWeaponCat = s.currentWeapon().category
        val canUseBipod = curWeaponCat == WeaponCategory.LMG_MMG || curWeaponCat == WeaponCategory.SNIPER
        if (canUseBipod && !s.isSprinting && s.jumpAirBlend < 0.2f && horizSpeed < 1.2f) {
            var bracedCover = s.stance == SoldierStance.PRONE
            if (!bracedCover && s.stance == SoldierStance.CROUCH) {
                for (i in fortifications.indices) {
                    val fort = fortifications[i]
                    if (fort.isBuilt && fort.position.horizontalDistTo(s.position) <= 2.6f) {
                        bracedCover = true
                        break
                    }
                }
                if (!bracedCover) {
                    for (i in structures.indices) {
                        val st = structures[i]
                        if (!st.damaged && st.style.isEnterable() && InteriorWorldSystem.isInsideFootprint(st, s.position.x, s.position.z, 0.2f)) {
                            bracedCover = true
                            break
                        }
                    }
                }
            }
            s.isBipodMounted = bracedCover
        } else {
            s.isBipodMounted = false
        }

        // Passive health regen (capped at 75 HP unless healed by Medic)
        if (s.hp < 75f && s.hitFlashTimer <= 0f) {
            val regenRate = if (s.combatRole == CombatRole.GRENADIER) 4.2f else 2.2f
            s.hp = (s.hp + regenRate * dt).coerceAtMost(75f)
        }

        // Fire ring damage in Final Stand / Survival
        if (config.mode == GameMode.FINAL_STAND || config.mode == GameMode.SURVIVAL) {
            val distFromCenter = sqrt(s.position.x * s.position.x + s.position.z * s.position.z)
            if (distFromCenter > fireRingRadius) {
                applyDamage(s, 9f * dt, -1, "Anillo de Fuego", false)
            }
        }
    }

    fun surfaceHeightAt(x: Float, z: Float, currentY: Float = 0f): Float {
        var top = map.terrainHeightAt(x, z)
        for (st in structures) {
            val sh = InteriorWorldSystem.surfaceHeightAt(st, x, z, currentY)
            if (sh != null && sh > top) top = sh
        }
        return top
    }

    private fun collidesWithStructure(x: Float, y: Float, z: Float, radius: Float): Boolean {
        for (st in structures) {
            if (InteriorWorldSystem.collidesBody(st, x, y, z, radius)) return true
        }
        return false
    }

    private fun updateVehicles(dt: Float) {
        for (v in vehicles) {
            if (!v.alive) {
                v.respawnTimer -= dt
                if (v.respawnTimer <= 0f) {
                    v.alive = true
                    v.hp = v.spec.maxHp
                    v.ammo = v.spec.ammoCapacity
                    v.engineDamaged = false; v.trackDamaged = false; v.turretDamaged = false; v.onFire = false
                }
                continue
            }
            if (v.reloadTimer > 0f) v.reloadTimer = (v.reloadTimer - dt).coerceAtLeast(0f)
            if (v.secondaryCooldown > 0f) v.secondaryCooldown = (v.secondaryCooldown - dt).coerceAtLeast(0f)
            if (v.cannonRecoil > 0f) v.cannonRecoil = (v.cannonRecoil - dt * 2.8f).coerceAtLeast(0f)
            if (v.onFire) {
                v.hp -= 8f * dt
                if (Random.nextFloat() < dt * 7f) {
                    spawnParticle(
                        ParticleKind.SMOKE_PLUME,
                        v.position + Vec3((Random.nextFloat() - 0.5f) * 1.2f, v.spec.height * 0.7f, (Random.nextFloat() - 0.5f) * 1.2f),
                        Vec3((Random.nextFloat() - 0.5f) * 1.2f, 2.5f + Random.nextFloat() * 1.8f, (Random.nextFloat() - 0.5f) * 1.2f),
                        0.18f, 0.17f, 0.16f, 0.55f, 1.35f, 0f, -0.35f, 1.2f
                    )
                }
                if (v.hp <= 0f) destroyVehicle(v, -1)
            }

            if (v.spec.category.isPlane()) {
                val propRpm = 720f + v.throttleFrac * 620f
                v.propellerSpin = (v.propellerSpin + dt * propRpm) % 360f
                if (v.driverSeatSoldierIds.isEmpty()) {
                    // AI cruise orbit over battlefield
                    v.yawDeg = (v.yawDeg + dt * 16f) % 360f
                    val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
                    v.velocity.set(sin(yr) * 26f, 0f, cos(yr) * 26f)
                    v.rollDeg = -18f
                    v.throttleFrac = 0.72f
                    val minCruiseY = max(surfaceHeightAt(v.position.x, v.position.z), map.waterLevel) + 32f
                    if (v.position.y < minCruiseY) v.position.y += (minCruiseY - v.position.y) * min(1f, dt * 1.8f)
                }
                v.position.x += v.velocity.x * dt
                v.position.y += v.velocity.y * dt
                v.position.z += v.velocity.z * dt
                val groundBase = max(surfaceHeightAt(v.position.x, v.position.z), map.waterLevel)
                val runwayAlt = groundBase + 1.0f
                val altAGL = (v.position.y - groundBase).coerceAtLeast(0f)
                val targetGear = if (altAGL < 7.5f) 1f else 0f
                v.gearDeployBlend += (targetGear - v.gearDeployBlend) * min(1f, dt * 3.2f)
                if (v.position.y < runwayAlt) {
                    v.position.y = runwayAlt
                    v.pitchDeg = max(0f, v.pitchDeg)
                    v.rollDeg *= 0.85f
                }
                if (settings.graphicsProfile.maxParticles > 36 && v.throttleFrac > 0.72f && altAGL > 10f && Random.nextFloat() < dt * 10f) {
                    tmpVecA.set(v.position.x, v.position.y, v.position.z)
                    tmpVecB.set(-v.velocity.x * 0.08f, 0.35f, -v.velocity.z * 0.08f)
                    spawnParticle(ParticleKind.SMOKE_PLUME, tmpVecA, tmpVecB, 0.76f, 0.78f, 0.82f, 0.35f, 0.95f, 0f, -0.05f, 0.45f)
                }
                if (abs(v.position.x) > map.mapHalfSize + 35f || abs(v.position.z) > map.mapHalfSize + 35f) {
                    v.yawDeg = (v.yawDeg + 180f) % 360f
                    v.position.x = v.position.x.coerceIn(-map.mapHalfSize, map.mapHalfSize)
                    v.position.z = v.position.z.coerceIn(-map.mapHalfSize, map.mapHalfSize)
                }
            } else if (v.spec.maxSpeed > 0f) {
                val nx = (v.position.x + v.velocity.x * dt).coerceIn(-map.mapHalfSize + 6f, map.mapHalfSize - 6f)
                val nz = (v.position.z + v.velocity.z * dt).coerceIn(-map.mapHalfSize + 6f, map.mapHalfSize - 6f)
                v.position.x = nx
                v.position.z = nz
                VehiclePhysicsSystem.resolveStructureCollisions(v, structures)
                v.position.x = v.position.x.coerceIn(-map.mapHalfSize + 6f, map.mapHalfSize - 6f)
                v.position.z = v.position.z.coerceIn(-map.mapHalfSize + 6f, map.mapHalfSize - 6f)

                val gy = surfaceHeightAt(v.position.x, v.position.z, v.position.y)
                v.position.y = if (v.spec.category.isNaval()) max(gy, map.waterLevel - 0.15f) else max(gy, map.waterLevel - 0.4f)

                val vSpeed = sqrt(v.velocity.x * v.velocity.x + v.velocity.z * v.velocity.z)
                v.suspensionBounce += (0f - v.suspensionBounce) * min(1f, dt * 7f)
                if (v.driverSeatSoldierIds.isEmpty()) {
                    v.steerAngleDeg += (0f - v.steerAngleDeg) * min(1f, dt * 6f)
                }

                if (!v.spec.category.isNaval()) {
                    val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
                    val fwdX = sin(yr); val fwdZ = cos(yr)
                    val leftX = cos(yr); val leftZ = -sin(yr)
                    val halfL = (v.spec.length * 0.4f).coerceAtLeast(1.0f)
                    val halfW = (v.spec.width * 0.4f).coerceAtLeast(0.8f)
                    val frontY = surfaceHeightAt(v.position.x + fwdX * halfL, v.position.z + fwdZ * halfL, v.position.y)
                    val backY = surfaceHeightAt(v.position.x - fwdX * halfL, v.position.z - fwdZ * halfL, v.position.y)
                    val leftY = surfaceHeightAt(v.position.x + leftX * halfW, v.position.z + leftZ * halfW, v.position.y)
                    val rightY = surfaceHeightAt(v.position.x - leftX * halfW, v.position.z - leftZ * halfW, v.position.y)
                    val bouncePitch = v.suspensionBounce * 3.8f + (if (vSpeed > 1.5f) sin(v.wheelSpinDeg * 0.08f) * 0.9f else 0f)
                    val targetPitch = (Math.toDegrees(atan2((frontY - backY).toDouble(), (halfL * 2f).toDouble())).toFloat() + bouncePitch).coerceIn(-28f, 28f)
                    val targetRoll = Math.toDegrees(atan2((leftY - rightY).toDouble(), (halfW * 2f).toDouble())).toFloat().coerceIn(-24f, 24f)
                    val blend = min(1f, dt * 8f)
                    v.pitchDeg += (targetPitch - v.pitchDeg) * blend
                    v.rollDeg += (targetRoll - v.rollDeg) * blend

                    // Subtle exhaust puffs while engine drives vehicle
                    if (vSpeed > 2.2f && settings.graphicsProfile.maxParticles > 36 && Random.nextFloat() < dt * 8f) {
                        tmpVecA.set(
                            v.position.x - fwdX * (v.spec.length * 0.48f),
                            v.position.y + v.spec.height * 0.38f,
                            v.position.z - fwdZ * (v.spec.length * 0.48f)
                        )
                        tmpVecB.set(-fwdX * 1.4f + (Random.nextFloat() - 0.5f) * 0.4f, 0.9f, -fwdZ * 1.4f + (Random.nextFloat() - 0.5f) * 0.4f)
                        spawnParticle(
                            ParticleKind.SMOKE_PLUME,
                            tmpVecA,
                            tmpVecB,
                            0.42f, 0.44f, 0.46f, 0.22f, 0.58f, 0f, -0.15f, 0.48f
                        )
                    }
                }

                v.wheelSpinDeg = (v.wheelSpinDeg + vSpeed * dt * 130f) % 360f
                v.velocity.x *= (1f - min(1f, dt * 4f))
                v.velocity.z *= (1f - min(1f, dt * 4f))
            }
        }
        VehiclePhysicsSystem.resolveVehicleCollisions(vehicles)
        for (i in vehicles.indices) {
            val v = vehicles[i]
            if (v.alive && !v.spec.category.isPlane() && v.spec.maxSpeed > 0f) {
                VehiclePhysicsSystem.resolveStructureCollisions(v, structures)
            }
        }
    }

    fun tryFireWeapon(s: SoldierEntity) {
        if (!s.alive || s.isDowned || s.isReloading || s.fireCooldownSec > 0f) return
        val eff = s.currentEffectiveWeapon()
        val spec = eff.base

        if (spec.category == WeaponCategory.MELEE) {
            performMelee(s)
            return
        }

        val usesSecondary = s.activeSlot == 1
        val curAmmo = if (usesSecondary) s.secondaryMag else s.magAmmo
        if (curAmmo <= 0) {
            startReload(s)
            return
        }

        if (usesSecondary) s.secondaryMag-- else s.magAmmo--
        s.fireCooldownSec = 60f / eff.rpm.coerceAtLeast(30)
        s.fireAnimTimer = 0.14f
        if (spec.meshStyle == com.example.game.weapons.WeaponMeshStyle.BOLT_SNIPER ||
            spec.meshStyle == com.example.game.weapons.WeaponMeshStyle.SHOTGUN_PUMP
        ) {
            s.boltCycleTimer = (s.fireCooldownSec * 0.88f).coerceIn(0.32f, 0.85f)
        }

        val yr = Math.toRadians(s.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(s.pitchDeg.toDouble()).toFloat()
        val cosPr = cos(pr)
        val baseDirX = sin(yr) * cosPr
        val baseDirY = sin(pr)
        val baseDirZ = cos(yr) * cosPr
        val bipodSpreadMult = if (s.isBipodMounted) 0.42f else 1f
        val spreadDeg = (if (s.isAds) eff.adsSpreadDeg else eff.hipSpreadDeg) * bipodSpreadMult
        val rightX = -cos(yr); val rightZ = sin(yr)
        val eyeX = s.position.x + rightX * (s.leanAmount * 0.42f)
        val eyeY = s.position.y + s.stance.eyeHeight
        val eyeZ = s.position.z + rightZ * (s.leanAmount * 0.42f)

        repeat(spec.pellets) {
            val sx = ((Random.nextFloat() - 0.5f) * spreadDeg * 0.01745f)
            val sy = ((Random.nextFloat() - 0.5f) * spreadDeg * 0.01745f)
            var dx = baseDirX + sx
            var dy = baseDirY + sy
            var dz = baseDirZ - sx * 0.5f
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
            dx /= len; dy /= len; dz /= len
            tmpVecA.set(eyeX + dx * 0.7f, eyeY + dy * 0.7f, eyeZ + dz * 0.7f)
            tmpVecB.set(dx * spec.muzzleVelocity, dy * spec.muzzleVelocity, dz * spec.muzzleVelocity)
            spawnProjectile(
                ownerId = s.id,
                team = s.team,
                pos = tmpVecA,
                vel = tmpVecB,
                damage = eff.damage,
                splashRadius = if (spec.category == WeaponCategory.EXPLOSIVE) 4.5f else 0f,
                gravity = spec.bulletDrop,
                isExplosive = spec.category == WeaponCategory.EXPLOSIVE,
                weaponId = spec.id
            )
        }

        // Muzzle flash & brass shell casing ejection for nearby units
        if (s.position.distTo(player.position) < 42f) {
            if (!s.isPlayer) {
                tmpVecA.set(eyeX + baseDirX * 0.85f, eyeY + baseDirY * 0.85f - 0.12f, eyeZ + baseDirZ * 0.85f)
                spawnMuzzleFlash(tmpVecA, scale = 0.42f)
            }
            if (spec.category != WeaponCategory.EXPLOSIVE && settings.graphicsProfile.maxParticles > 36) {
                val rightX = -cos(yr); val rightZ = sin(yr)
                tmpVecA.set(
                    eyeX + baseDirX * 0.35f + rightX * 0.22f,
                    eyeY + baseDirY * 0.35f - 0.15f,
                    eyeZ + baseDirZ * 0.35f + rightZ * 0.22f
                )
                tmpVecB.set(
                    rightX * 2.4f + (Random.nextFloat() - 0.5f) * 0.6f,
                    1.8f + Random.nextFloat() * 0.8f,
                    rightZ * 2.4f
                )
                spawnParticle(
                    ParticleKind.SHELL_CASING,
                    tmpVecA,
                    tmpVecB,
                    0.88f, 0.72f, 0.26f, 0.9f, 0.85f, 520f, 1.4f, 0.55f
                )
            }
        }

        // Recoil
        val stanceRecoil = if (s.stance == SoldierStance.PRONE) 0.58f else if (s.stance == SoldierStance.CROUCH) 0.80f else 1f
        val bipodRecoilMult = if (s.isBipodMounted) 0.35f else 1f
        val totalRecoilMult = stanceRecoil * bipodRecoilMult
        s.recoilPitch += eff.verticalRecoil * totalRecoilMult
        s.recoilYaw += (Random.nextFloat() - 0.5f) * 2f * eff.horizontalRecoil * totalRecoilMult
        if (s.isPlayer) {
            s.pitchDeg = (s.pitchDeg + eff.verticalRecoil * 0.35f * totalRecoilMult).coerceIn(-82f, 82f)
            s.yawDeg = (s.yawDeg + (Random.nextFloat() - 0.5f) * eff.horizontalRecoil * 0.45f * bipodRecoilMult) % 360f
        }

        val distToPlayer = s.position.distTo(player.position)
        val cue = when (spec.category) {
            WeaponCategory.SMG -> SoundCue.SMG_SHOT
            WeaponCategory.LMG_MMG -> SoundCue.LMG_SHOT
            WeaponCategory.SNIPER -> SoundCue.SNIPER_SHOT
            WeaponCategory.SHOTGUN -> SoundCue.SHOTGUN_BLAST
            WeaponCategory.PISTOL -> SoundCue.PISTOL_SHOT
            WeaponCategory.EXPLOSIVE -> SoundCue.TANK_CANNON
            else -> SoundCue.RIFLE_SHOT
        }
        soundEngine.play(cue, distanceMeters = distToPlayer)

        if (curAmmo - 1 == 0) startReload(s)
    }

    fun startReload(s: SoldierEntity) {
        if (s.isReloading) return
        val eff = s.currentEffectiveWeapon()
        if (eff.base.category == WeaponCategory.MELEE) return
        val isSec = s.activeSlot == 1
        val cur = if (isSec) s.secondaryMag else s.magAmmo
        val res = if (isSec) s.secondaryReserve else s.reserveAmmo
        if (cur >= eff.magSize || res <= 0) return

        s.isReloading = true
        s.isTacticalReload = cur > 0
        s.reloadTotalSec = if (cur > 0) eff.tacticalReloadSec else eff.reloadSec
        s.reloadTimerSec = s.reloadTotalSec
        if (s.isPlayer) soundEngine.play(SoundCue.RELOAD_CLACK)
    }

    private fun completeReload(s: SoldierEntity) {
        s.isReloading = false
        val eff = s.currentEffectiveWeapon()
        val isSec = s.activeSlot == 1
        val cur = if (isSec) s.secondaryMag else s.magAmmo
        val res = if (isSec) s.secondaryReserve else s.reserveAmmo
        val chamberBonus = if (cur > 0 && eff.magSize > 2) 1 else 0
        val needed = (eff.magSize + chamberBonus - cur).coerceAtLeast(0)
        val loaded = min(needed, res)
        if (isSec) {
            s.secondaryMag += loaded
            s.secondaryReserve -= loaded
        } else {
            s.magAmmo += loaded
            s.reserveAmmo -= loaded
        }
    }

    fun throwGrenade(s: SoldierEntity, isSmoke: Boolean) {
        s.throwAnimTimer = 0.28f
        val yr = Math.toRadians(s.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians((s.pitchDeg + 14f).toDouble()).toFloat()
        val dir = Vec3(sin(yr) * cos(pr), sin(pr), cos(yr) * cos(pr)).normalized()
        val eye = Vec3(s.position.x, s.position.y + s.stance.eyeHeight, s.position.z)
        spawnProjectile(
            ownerId = s.id,
            team = s.team,
            pos = eye + dir * 0.6f,
            vel = dir * 22f,
            damage = if (isSmoke) 0f else 115f,
            splashRadius = if (isSmoke) 8f else 6.5f,
            gravity = 1.15f,
            isExplosive = true,
            weaponId = if (isSmoke) "smoke_grenade" else "frag_grenade"
        )
    }

    fun useClassGadget(s: SoldierEntity) {
        if (s.gadgetCharges <= 0) return
        s.gadgetCharges--
        when (s.combatClass) {
            CombatClass.ASSAULT -> {
                val rocket = WeaponCatalog.byId("panzerfaust")
                val yr = Math.toRadians(s.yawDeg.toDouble()).toFloat()
                val pr = Math.toRadians(s.pitchDeg.toDouble()).toFloat()
                val dir = Vec3(sin(yr) * cos(pr), sin(pr), cos(yr) * cos(pr)).normalized()
                val eyePos = Vec3(s.position.x, s.position.y + s.stance.eyeHeight, s.position.z)
                val muzzle = eyePos + dir * 0.75f
                spawnProjectile(
                    ownerId = s.id,
                    team = s.team,
                    pos = muzzle,
                    vel = dir * rocket.muzzleVelocity,
                    damage = rocket.damage,
                    splashRadius = 5.2f,
                    gravity = rocket.bulletDrop,
                    isExplosive = true,
                    weaponId = rocket.id
                )
                s.fireAnimTimer = 0.22f
                s.fireCooldownSec = 0.45f
                spawnMuzzleFlash(muzzle, scale = 0.7f)
                soundEngine.play(SoundCue.TANK_CANNON, distanceMeters = s.position.distTo(player.position))
            }
            CombatClass.MEDIC -> {
                s.hp = (s.hp + 45f).coerceAtMost(s.maxHp)
                supplyDrops += SupplyDropState(nextDropId++, Vec3(s.position.x, s.position.y, s.position.z), isAmmo = false, isMed = true)
                if (s.isPlayer) soundEngine.play(SoundCue.REVIVE_SYRINGE)
            }
            CombatClass.SUPPORT -> {
                s.reserveAmmo += 90
                supplyDrops += SupplyDropState(nextDropId++, Vec3(s.position.x, s.position.y, s.position.z), isAmmo = true, isMed = false)
                if (s.isPlayer) soundEngine.play(SoundCue.RELOAD_CLACK)
            }
            CombatClass.RECON -> {
                // Spotting flare marks enemies in 45m radius
                for (enemy in soldiers) {
                    if (enemy.alive && enemy.team != s.team && enemy.position.distTo(s.position) < 48f) {
                        enemy.spottedTimer = 9f
                    }
                }
                if (s.isPlayer) {
                    s.score += 35
                    soundEngine.play(SoundCue.RADIO_CHIRP)
                }
            }
        }
    }

    fun performMelee(s: SoldierEntity) {
        s.meleeAnimTimer = 0.30f
        val target = soldiers.firstOrNull { it.alive && it.team != s.team && it.position.distTo(s.position) < 2.8f }
        if (target != null) {
            applyDamage(target, 75f, s.id, "Cuchillo", false)
        }
    }

    fun issueSquadOrder(order: SquadOrder) {
        currentSquadOrder = order
        soundEngine.play(SoundCue.RADIO_CHIRP, isVoice = true)
        radioAlertEs = "Orden de escuadra: ${order.nameEs}"
        radioAlertEn = "Squad order: ${order.nameEn}"
        radioAlertTimer = 3.5f
    }

    fun spotForwardTarget(): Boolean {
        val p = player
        val yr = Math.toRadians(p.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(p.pitchDeg.toDouble()).toFloat()
        val dirX = sin(yr) * cos(pr)
        val dirY = sin(pr)
        val dirZ = cos(yr) * cos(pr)
        tmpVecA.set(p.position.x, p.position.y + p.stance.eyeHeight, p.position.z)

        var bestEnemy: SoldierEntity? = null
        var bestDist = 96f
        for (i in soldiers.indices) {
            val cand = soldiers[i]
            if (!cand.alive || cand.isDowned || cand.team == p.team || cand.inVehicleId > 0) continue
            val dx = cand.position.x - tmpVecA.x
            val dy = (cand.position.y + cand.stance.eyeHeight * 0.7f) - tmpVecA.y
            val dz = cand.position.z - tmpVecA.z
            val d = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.5f)
            if (d > bestDist) continue
            val dot = (dx * dirX + dy * dirY + dz * dirZ) / d
            if (dot > 0.90f) {
                tmpVecB.set(cand.position.x, cand.position.y + cand.stance.eyeHeight * 0.7f, cand.position.z)
                if (hasClearLineOfSight(tmpVecA, tmpVecB)) {
                    bestDist = d
                    bestEnemy = cand
                }
            }
        }
        soundEngine.play(SoundCue.RADIO_CHIRP, isVoice = true)
        if (bestEnemy != null) {
            val newlySpotted = bestEnemy.spottedTimer <= 0f
            bestEnemy.spottedTimer = 10f
            if (newlySpotted) {
                p.score += 25
                squadPoints += 25
            }
            radioAlertEs = "Enemigo avistado (${bestEnemy.combatClass.nameEs})"
            radioAlertEn = "Enemy spotted (${bestEnemy.combatClass.nameEn})"
            radioAlertTimer = 3.2f
            return true
        }
        radioAlertEs = "Sector marcado para la escuadra"
        radioAlertEn = "Sector pinged for squad"
        radioAlertTimer = 2.6f
        return false
    }

    fun callReinforcement(type: SquadReinforcement) {
        if (squadPoints < type.cost) return
        squadPoints -= type.cost
        soundEngine.play(SoundCue.RADIO_CHIRP, isVoice = true)
        val p = player
        val yr = Math.toRadians(p.yawDeg.toDouble()).toFloat()
        val targetPos = Vec3(
            (p.position.x + sin(yr) * 18f).coerceIn(-map.mapHalfSize + 8f, map.mapHalfSize - 8f),
            0f,
            (p.position.z + cos(yr) * 18f).coerceIn(-map.mapHalfSize + 8f, map.mapHalfSize - 8f)
        )
        targetPos.y = map.terrainHeightAt(targetPos.x, targetPos.z)

        when (type) {
            SquadReinforcement.SUPPLY_DROP -> {
                supplyDrops += SupplyDropState(nextDropId++, targetPos, isAmmo = true, isMed = true, lifeSec = 45f)
                radioAlertEs = "Suministros aéreos en camino"
                radioAlertEn = "Air supply drop inbound"
            }
            SquadReinforcement.TRANSPORT_JEEP -> {
                val spec = VehicleCatalog.byId("willys_jeep")
                vehicles += VehicleEntity(nextVehicleId++, spec, 0, position = targetPos, yawDeg = p.yawDeg)
                radioAlertEs = "Vehículo de transporte desplegado"
                radioAlertEn = "Transport vehicle deployed"
            }
            SquadReinforcement.ARMOR_SUPPORT -> {
                val spec = VehicleCatalog.byId("sherman_m4")
                vehicles += VehicleEntity(nextVehicleId++, spec, 0, position = targetPos, yawDeg = p.yawDeg)
                radioAlertEs = "Tanque de apoyo desplegado"
                radioAlertEn = "Heavy tank support deployed"
            }
            SquadReinforcement.ARTILLERY_BARRAGE -> {
                repeat(6) { idx ->
                    val bx = targetPos.x + (Random.nextFloat() - 0.5f) * 18f
                    val bz = targetPos.z + (Random.nextFloat() - 0.5f) * 18f
                    val by = map.terrainHeightAt(bx, bz)
                    explodeAt(Vec3(bx, by, bz), 140f, 9f, p.id, "Artillería")
                }
                radioAlertEs = "¡Bombardeo de artillería sobre el sector!"
                radioAlertEn = "Artillery barrage on target!"
            }
        }
        radioAlertTimer = 4f
    }

    private fun spawnProjectile(
        ownerId: Int, team: Int, pos: Vec3, vel: Vec3,
        damage: Float, splashRadius: Float, gravity: Float,
        isExplosive: Boolean, weaponId: String
    ) {
        ballisticsSystem.spawnProjectile(this, ownerId, team, pos, vel, damage, splashRadius, gravity, isExplosive, weaponId)
    }

    private fun updateProjectiles(dt: Float) {
        ballisticsSystem.updateProjectiles(this, soundEngine, dt)
    }

    private fun explodeAt(center: Vec3, damage: Float, radius: Float, attackerId: Int, weaponName: String) {
        ballisticsSystem.explodeAt(this, soundEngine, center, damage, radius, attackerId, weaponName)
    }

    internal fun hasClearLineOfSight(from: Vec3, to: Vec3): Boolean {
        for (st in structures) {
            if (st.damaged || st.style == BuildingArchStyle.BRIDGE_SPAN) continue
            if (InteriorWorldSystem.segmentHitsStructure(st, from, to)) {
                return false
            }
        }
        if (smokeClouds.isNotEmpty()) {
            val sx = to.x - from.x
            val sy = to.y - from.y
            val sz = to.z - from.z
            val segLenSq = sx * sx + sy * sy + sz * sz
            if (segLenSq > 0.01f) {
                for (i in smokeClouds.indices) {
                    val sc = smokeClouds[i]
                    if (sc.lifeSec <= 0f) continue
                    val t = (((sc.position.x - from.x) * sx + (sc.position.y - from.y) * sy + (sc.position.z - from.z) * sz) / segLenSq)
                        .coerceIn(0f, 1f)
                    val cx = from.x + sx * t - sc.position.x
                    val cy = from.y + sy * t - (sc.position.y + 1.2f)
                    val cz = from.z + sz * t - sc.position.z
                    if (cx * cx + cy * cy + cz * cz <= sc.radius * sc.radius) {
                        return false
                    }
                }
            }
        }
        return true
    }

    internal fun damageVehicle(
        v: VehicleEntity,
        amount: Float,
        attackerId: Int,
        weaponId: String,
        armorHit: ArmorHitResult? = null
    ) {
        val attacker = soldiers.firstOrNull { it.id == attackerId }
        val roleBonus = if (attacker?.combatRole == CombatRole.TANK_BUSTER) 1.25f else 1.0f
        v.hp -= amount * roleBonus
        if (attacker?.isPlayer == true) {
            hitmarkerTimer = 0.24f
            hitmarkerKill = v.hp <= 0f
            hitmarkerHeadshot = false
            hitmarkerArmor = true
            soundEngine.play(SoundCue.HITMARKER)
        }
        if (armorHit != null && amount > 12f) {
            if (Random.nextFloat() < armorHit.engineCritChance * (amount / 65f).coerceIn(0.2f, 1.2f)) v.engineDamaged = true
            if (Random.nextFloat() < armorHit.trackCritChance * (amount / 55f).coerceIn(0.2f, 1.2f)) v.trackDamaged = true
            if (Random.nextFloat() < armorHit.turretCritChance * (amount / 60f).coerceIn(0.2f, 1.2f)) v.turretDamaged = true
            if (v.hp < v.spec.maxHp * 0.55f && Random.nextFloat() < armorHit.fireChance) v.onFire = true
        }
        if (v.hp < v.spec.maxHp * 0.45f) {
            v.engineDamaged = true
            if (Random.nextFloat() < 0.4f) v.trackDamaged = true
        }
        if (v.hp < v.spec.maxHp * 0.2f) v.onFire = true

        if (v.hp <= 0f) {
            destroyVehicle(v, attackerId, weaponId)
        }
    }

    private fun destroyVehicle(v: VehicleEntity, attackerId: Int, weaponName: String = "Explosión") {
        v.alive = false
        v.respawnTimer = 28f
        tmpVecA.set(v.position.x, v.position.y + 0.9f, v.position.z)
        spawnMultiStageExplosion(tmpVecA, power = 1.45f, isSmokeOnly = false)
        if (craters.size >= 24) craters.removeAt(0)
        craters += CraterState(v.position.copy(), (v.spec.width * 1.15f).coerceIn(2.2f, 4.4f))
        soundEngine.play(SoundCue.EXPLOSION, distanceMeters = v.position.distTo(player.position))

        val occupants = v.driverSeatSoldierIds.toList()
        v.driverSeatSoldierIds.clear()
        for (oid in occupants) {
            soldiers.firstOrNull { it.id == oid }?.let { occ ->
                occ.inVehicleId = -1
                finishKill(occ, attackerId, weaponName, false)
            }
        }
        soldiers.firstOrNull { it.id == attackerId }?.let { atk ->
            if (v.team != atk.team) {
                atk.vehiclesDestroyed++
            }
            atk.score += 180
            if (atk.isPlayer) squadPoints += 180
        }
    }

    fun applyDamage(victim: SoldierEntity, amount: Float, attackerId: Int, weaponName: String, isHeadshot: Boolean) {
        if (!victim.alive || victim.isDowned) return
        if (config.isTrainingRange && victim.isPlayer) return
        victim.hp -= amount
        victim.hitFlashTimer = 0.25f
        if (victim.isPlayer) damageFlashTimer = 0.35f

        val attacker = soldiers.firstOrNull { it.id == attackerId }
        if (attacker != null && attacker.team != victim.team && victim.hp > 0f) {
            if (victim.lastHitAttackerId == -1 || victim.lastHitTimerSec <= 0f || victim.lastHitAttackerId == attacker.id) {
                victim.lastHitAttackerId = attacker.id
            }
            victim.lastHitTimerSec = 10f
        }
        if (attacker?.isPlayer == true) {
            hitmarkerTimer = 0.24f
            hitmarkerKill = victim.hp <= 0f
            hitmarkerHeadshot = isHeadshot
            hitmarkerArmor = false
            soundEngine.play(if (isHeadshot) SoundCue.HEADSHOT_PING else SoundCue.HITMARKER)
            if (attacker.combatRole == CombatRole.SNIPER || attacker.combatRole == CombatRole.TANK_BUSTER) {
                victim.spottedTimer = 6f
            }
        }

        if (victim.hp <= 0f) {
            if (!isHeadshot && config.mode != GameMode.TDM && !config.isTrainingRange && Random.nextFloat() < 0.65f) {
                victim.isDowned = true
                victim.downedTimerSec = 10f
                victim.hp = 1f
            } else {
                finishKill(victim, attackerId, weaponName, isHeadshot)
            }
        }
    }

    private fun finishKill(victim: SoldierEntity, attackerId: Int, weaponName: String, isHeadshot: Boolean) {
        victim.alive = false
        victim.isDowned = false
        victim.deathAnimTimer = 0f
        victim.deathRollDir = if (victim.id % 2 == 0) 1f else -1f
        victim.velocity.set(0f, 0f, 0f)
        victim.deaths++
        victim.respawnTimerSec = when {
            config.isTrainingRange -> 1.5f
            victim.isPlayer -> 4.5f
            else -> 6.0f
        }
        if (victim.inVehicleId > 0) exitVehicle(victim)

        if (!config.isTrainingRange) {
            if (victim.team == 0) alliesTickets = (alliesTickets - 1).coerceAtLeast(0)
            else axisTickets = (axisTickets - 1).coerceAtLeast(0)
        }

        if (victim.isPlayer) {
            playerKillstreak = 0
            multiKillCount = 0
            multiKillTimerSec = 0f
        }
        val attacker = soldiers.firstOrNull { it.id == attackerId }
        if (attacker != null && attacker.team != victim.team) {
            attacker.kills++
            attacker.score += if (isHeadshot) 130 else 100
            if (attacker.isPlayer || attacker.squadId == 1) squadPoints += 90
            if (attacker.isPlayer) {
                playerKillstreak++
                if (playerKillstreak > bestPlayerKillstreak) bestPlayerKillstreak = playerKillstreak
                multiKillCount++
                multiKillTimerSec = 3.0f
                if (multiKillCount == 2) {
                    attacker.score += 35
                    radioAlertEs = "¡Baja doble! (+35)"
                    radioAlertEn = "Double Kill! (+35)"
                    radioAlertTimer = 2.6f
                } else if (multiKillCount >= 3) {
                    attacker.score += 55
                    radioAlertEs = "¡Multibaja x$multiKillCount! (+55)"
                    radioAlertEn = "Multi-Kill x$multiKillCount! (+55)"
                    radioAlertTimer = 2.8f
                } else if (playerKillstreak == 3 || playerKillstreak == 5 || playerKillstreak >= 8) {
                    attacker.score += 50
                    radioAlertEs = "¡Racha de $playerKillstreak bajas! (+50)"
                    radioAlertEn = "$playerKillstreak-Kill Streak! (+50)"
                    radioAlertTimer = 3.0f
                }
            }
        }
        if (victim.lastHitAttackerId != -1 && victim.lastHitAttackerId != attackerId && victim.lastHitTimerSec > 0f) {
            val assistSoldier = soldiers.firstOrNull { it.id == victim.lastHitAttackerId }
            if (assistSoldier != null && assistSoldier.team != victim.team) {
                assistSoldier.assists++
                assistSoldier.score += 40
                if (assistSoldier.isPlayer || assistSoldier.squadId == 1) squadPoints += 40
            }
        }
        victim.lastHitAttackerId = -1
        victim.lastHitTimerSec = 0f
        killFeed.add(
            0,
            KillFeedEntry(
                killerName = attacker?.name ?: "Combate",
                weaponName = weaponName,
                victimName = victim.name,
                isHeadshot = isHeadshot,
                killerTeam = attacker?.team ?: 0
            )
        )
        if (killFeed.size > 5) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun respawnSoldier(s: SoldierEntity) {
        s.alive = true
        s.isDowned = false
        s.deathAnimTimer = 0f
        s.jumpAirBlend = 0f
        s.landAnimTimer = 0f
        s.switchAnimTimer = 0.30f
        s.boltCycleTimer = 0f
        s.hp = s.maxHp
        s.reviveProgress = 0f
        s.isReloading = false
        s.isAds = false
        s.isSprinting = false
        s.stance = SoldierStance.STANDING
        s.activeSlot = 0
        val primary = WeaponCatalog.byId(s.primaryWeaponId)
        val effPrimary = WeaponCatalog.computeEffectiveStats(primary, s.primarySpecIds)
        s.magAmmo = effPrimary.magSize
        s.reserveAmmo = effPrimary.magSize * primary.reserveMags
        s.grenades = 2
        s.gadgetCharges = 2
        s.aiTargetEnemyId = -1
        s.aiTargetVehicleId = -1

        val baseSpawn = if (s.team == 0) {
            // Squad spawn near alive teammate or captured flag if valid
            val squadMate = soldiers.firstOrNull { it.team == 0 && it.squadId == s.squadId && it.alive && !it.isDowned && it.id != s.id }
            squadMate?.position ?: objectives.firstOrNull { it.ownerTeam == 0 }?.position ?: map.alliesSpawn
        } else {
            objectives.firstOrNull { it.ownerTeam == 1 }?.position ?: map.axisSpawn
        }
        val jx = (Random.nextFloat() - 0.5f) * 8f
        val jz = (Random.nextFloat() - 0.5f) * 8f
        val sx = (baseSpawn.x + jx).coerceIn(-map.mapHalfSize + 8f, map.mapHalfSize - 8f)
        val sz = (baseSpawn.z + jz).coerceIn(-map.mapHalfSize + 8f, map.mapHalfSize - 8f)
        s.position.set(sx, spawnAltitudeFor(sx, sz), sz)
        s.isParachuting = config.mode == GameMode.AIRBORNE
    }

    private fun updateSupplyDrops(dt: Float) {
        val it = supplyDrops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.lifeSec -= dt
            if (d.lifeSec <= 0f) {
                it.remove(); continue
            }
            for (s in soldiers) {
                if (s.alive && !s.isDowned && s.position.distTo(d.position) < 3.5f) {
                    if (d.isMed && s.hp < s.maxHp) s.hp = (s.hp + 25f * dt).coerceAtMost(s.maxHp)
                    if (d.isAmmo) {
                        val w = WeaponCatalog.byId(s.primaryWeaponId)
                        val effW = WeaponCatalog.computeEffectiveStats(w, s.primarySpecIds)
                        if (s.reserveAmmo < effW.magSize * 4) s.reserveAmmo += (effW.magSize / 2).coerceAtLeast(5)
                    }
                }
            }
        }
    }

    private fun updateFortifications(dt: Float) {
        fortResupplyTimer += dt
        val ammoPulse = fortResupplyTimer >= 1.0f
        if (ammoPulse) fortResupplyTimer = 0f

        for (i in fortifications.indices) {
            val fort = fortifications[i]
            if (!fort.isBuilt) continue
            when (fort.kind) {
                FortificationKind.MED_STATION -> {
                    for (j in soldiers.indices) {
                        val s = soldiers[j]
                        if (!s.alive || s.isDowned || s.inVehicleId > 0) continue
                        if (fort.ownerTeam != -1 && s.team != fort.ownerTeam) continue
                        if (s.hp < s.maxHp && s.position.horizontalDistTo(fort.position) < 4.5f) {
                            s.hp = (s.hp + 22f * dt).coerceAtMost(s.maxHp)
                        }
                    }
                }
                FortificationKind.AMMO_STATION -> {
                    if (!ammoPulse) continue
                    for (j in soldiers.indices) {
                        val s = soldiers[j]
                        if (!s.alive || s.isDowned || s.inVehicleId > 0) continue
                        if (fort.ownerTeam != -1 && s.team != fort.ownerTeam) continue
                        if (s.position.horizontalDistTo(fort.position) < 4.5f) {
                            val effW = s.currentEffectiveWeapon()
                            val cap = effW.magSize * 4
                            if (s.reserveAmmo < cap) {
                                s.reserveAmmo = (s.reserveAmmo + (effW.magSize / 2).coerceAtLeast(5)).coerceAtMost(cap)
                            }
                            if (s.gadgetCharges < 2) s.gadgetCharges++
                            if (s.grenades < 2) s.grenades++
                        }
                    }
                }
                FortificationKind.BARBED_WIRE -> {
                    for (j in soldiers.indices) {
                        val s = soldiers[j]
                        if (!s.alive || s.isDowned || s.inVehicleId > 0) continue
                        if (fort.ownerTeam != -1 && s.team == fort.ownerTeam) continue
                        if (s.position.horizontalDistTo(fort.position) < 2.6f) {
                            s.velocity.x *= 0.65f
                            s.velocity.z *= 0.65f
                            if (s.velocity.length() > 1.8f) {
                                s.hp = (s.hp - 4f * dt).coerceAtLeast(10f)
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private fun updateSmokeClouds(dt: Float) {
        val it = smokeClouds.iterator()
        while (it.hasNext()) {
            val sc = it.next()
            sc.lifeSec -= dt
            if (sc.lifeSec <= 0f) {
                it.remove()
                continue
            }
            sc.puffTimer -= dt
            if (sc.puffTimer <= 0f) {
                sc.puffTimer = 0.45f
                tmpVecA.set(
                    sc.position.x + (Random.nextFloat() - 0.5f) * sc.radius * 0.7f,
                    sc.position.y + 0.4f,
                    sc.position.z + (Random.nextFloat() - 0.5f) * sc.radius * 0.7f
                )
                tmpVecB.set((Random.nextFloat() - 0.5f) * 0.6f, 0.8f + Random.nextFloat() * 0.7f, (Random.nextFloat() - 0.5f) * 0.6f)
                spawnParticle(ParticleKind.SMOKE_PLUME, tmpVecA, tmpVecB, 0.74f, 0.76f, 0.79f, 1.3f, 3.0f, 15f, -0.10f, 1.4f)
            }
        }
    }

    private fun updateObjectivesAndTickets(dt: Float) {
        if (config.mode == GameMode.TDM || config.mode == GameMode.FINAL_STAND || config.mode == GameMode.SURVIVAL || config.isTrainingRange) return

        var alliesFlags = 0
        var axisFlags = 0

        for (obj in objectives) {
            if (!obj.activeInSector) continue
            var alliesNear = 0
            var axisNear = 0
            for (s in soldiers) {
                if (s.alive && !s.isDowned && s.position.horizontalDistTo(obj.position) <= obj.radius) {
                    if (s.team == 0) alliesNear++ else axisNear++
                }
            }
            val diff = alliesNear - axisNear
            if (diff != 0) {
                val prevOwner = obj.ownerTeam
                val capSpeed = if (config.mode == GameMode.FRONTLINES || config.mode == GameMode.OPERATIONS) 0.18f else 0.14f
                obj.captureProgress = (obj.captureProgress + diff * capSpeed * dt).coerceIn(-1f, 1f)
                if (obj.captureProgress >= 1f && obj.ownerTeam != 0) {
                    obj.ownerTeam = 0
                    for (s in soldiers) {
                        if (s.team == 0 && s.alive && s.position.horizontalDistTo(obj.position) <= obj.radius) {
                            s.captures++
                            s.score += 150
                            if (s.isPlayer) squadPoints += 150
                        }
                    }
                    if (prevOwner != 0) {
                        radioAlertEs = "Sector ${obj.code} asegurado"
                        radioAlertEn = "Objective ${obj.code} captured"
                        radioAlertTimer = 3.5f
                    }
                } else if (obj.captureProgress <= -1f && obj.ownerTeam != 1) {
                    obj.ownerTeam = 1
                }
            }
            if (obj.ownerTeam == 0) alliesFlags++ else if (obj.ownerTeam == 1) axisFlags++
        }

        // Frontlines dynamic tug-of-war sector advancement
        if (config.mode == GameMode.FRONTLINES && objectives.isNotEmpty()) {
            val cur = objectives.getOrNull(activeFrontlineIdx)
            if (cur != null) {
                if (cur.ownerTeam == 0) {
                    if (activeFrontlineIdx < objectives.lastIndex) {
                        cur.activeInSector = false
                        activeFrontlineIdx++
                        val next = objectives[activeFrontlineIdx]
                        next.activeInSector = true
                        next.ownerTeam = -1
                        next.captureProgress = 0f
                        alliesTickets += 20
                        radioAlertEs = "¡Línea de frente avanzada hacia ${next.code}!"
                        radioAlertEn = "Frontline pushed forward to ${next.code}!"
                        radioAlertTimer = 4f
                    }
                } else if (cur.ownerTeam == 1) {
                    if (activeFrontlineIdx > 0) {
                        cur.activeInSector = false
                        activeFrontlineIdx--
                        val prev = objectives[activeFrontlineIdx]
                        prev.activeInSector = true
                        prev.ownerTeam = -1
                        prev.captureProgress = 0f
                        axisTickets += 20
                        radioAlertEs = "¡Retrocediendo para defender ${prev.code}!"
                        radioAlertEn = "Falling back to defend ${prev.code}!"
                        radioAlertTimer = 4f
                    }
                }
            }
        }

        // Ticket bleed
        if (alliesFlags > axisFlags && Random.nextFloat() < dt * (alliesFlags - axisFlags) * 0.85f) {
            axisTickets = (axisTickets - 1).coerceAtLeast(0)
        } else if (axisFlags > alliesFlags && Random.nextFloat() < dt * (axisFlags - alliesFlags) * 0.85f) {
            alliesTickets = (alliesTickets - 1).coerceAtLeast(0)
        }

        // Unlock next Breakthrough sector if current ones captured
        if (config.mode == GameMode.BREAKTHROUGH) {
            val activeAll = objectives.filter { it.activeInSector }
            if (activeAll.isNotEmpty() && activeAll.all { it.ownerTeam == 0 }) {
                val nextIdx = objectives.indexOfFirst { !it.activeInSector }
                if (nextIdx >= 0) {
                    objectives[nextIdx].activeInSector = true
                    if (nextIdx + 1 < objectives.size) objectives[nextIdx + 1].activeInSector = true
                    alliesTickets += 60
                    radioAlertEs = "¡Sector capturado! Avanzando al siguiente sector"
                    radioAlertEn = "Sector secured! Advancing to next sector"
                    radioAlertTimer = 4f
                }
            }
        }
    }

    private fun checkVictoryConditions() {
        if (config.isTrainingRange) {
            if (remainingTimeSec <= 0f) {
                matchEnded = true; winnerTeam = 0
            }
            return
        }
        if (config.mode == GameMode.FINAL_STAND || config.mode == GameMode.SURVIVAL) {
            val alliesLeft = soldiers.any { it.team == 0 && (it.alive || it.isDowned) }
            val axisLeft = soldiers.any { it.team == 1 && (it.alive || it.isDowned) }
            if (!alliesLeft) {
                matchEnded = true; winnerTeam = 1
                return
            } else if (!axisLeft) {
                matchEnded = true; winnerTeam = 0
                return
            }
        }
        if (alliesTickets <= 0) {
            matchEnded = true; winnerTeam = 1
        } else if (axisTickets <= 0) {
            matchEnded = true; winnerTeam = 0
        } else if ((config.mode == GameMode.BREAKTHROUGH || config.mode == GameMode.FRONTLINES) &&
            objectives.isNotEmpty() && objectives.all { it.ownerTeam == 0 }
        ) {
            matchEnded = true; winnerTeam = 0
        } else if (config.mode == GameMode.FRONTLINES && objectives.isNotEmpty() && objectives.all { it.ownerTeam == 1 }) {
            matchEnded = true; winnerTeam = 1
        } else if (remainingTimeSec <= 0f) {
            matchEnded = true
            winnerTeam = if (alliesTickets >= axisTickets) 0 else 1
        }
    }

    private fun spawnParticle(
        kind: ParticleKind,
        pos: Vec3,
        vel: Vec3,
        r: Float, g: Float, b: Float,
        startScale: Float,
        endScale: Float,
        spinSpeed: Float,
        gravityScale: Float,
        lifeSec: Float
    ) {
        val cap = settings.graphicsProfile.maxParticles
        var activeCount = 0
        var freeSlot: ParticleEntity? = null
        for (p in particles) {
            if (p.active) activeCount++ else if (freeSlot == null) freeSlot = p
        }
        if (activeCount >= cap || freeSlot == null) return
        freeSlot.active = true
        freeSlot.kind = kind
        freeSlot.position.copyFrom(pos)
        freeSlot.velocity.copyFrom(vel)
        freeSlot.r = r; freeSlot.g = g; freeSlot.b = b
        freeSlot.scale = startScale
        freeSlot.endScale = endScale
        freeSlot.spinDeg = Random.nextFloat() * 360f
        freeSlot.spinSpeed = spinSpeed
        freeSlot.gravityScale = gravityScale
        freeSlot.maxLifeSec = lifeSec
        freeSlot.lifeSec = lifeSec
    }

    private fun spawnMuzzleFlash(pos: Vec3, scale: Float) {
        spawnParticle(ParticleKind.MUZZLE_FLASH, pos, Vec3(), 1.0f, 0.84f, 0.42f, scale, scale * 0.4f, 0f, 0f, 0.08f)
    }

    internal fun spawnArmorSparks(pos: Vec3, count: Int) {
        repeat(count) {
            spawnParticle(
                ParticleKind.SPARK,
                pos,
                Vec3((Random.nextFloat() - 0.5f) * 9f, 2f + Random.nextFloat() * 5f, (Random.nextFloat() - 0.5f) * 9f),
                1.0f, 0.78f, 0.25f, 0.25f, 0.08f, 320f, 1.1f, 0.28f + Random.nextFloat() * 0.18f
            )
        }
    }

    internal fun spawnDustImpact(pos: Vec3, r: Float, g: Float, b: Float) {
        repeat(3) {
            spawnParticle(
                ParticleKind.DUST_PUFF,
                pos + Vec3(0f, 0.15f, 0f),
                Vec3((Random.nextFloat() - 0.5f) * 2.5f, 1.4f + Random.nextFloat() * 1.6f, (Random.nextFloat() - 0.5f) * 2.5f),
                r, g, b, 0.22f, 0.65f, 60f, 0.15f, 0.45f
            )
        }
    }

    internal fun spawnWaterSplash(pos: Vec3) {
        spawnParticle(ParticleKind.SHOCKWAVE_RING, pos + Vec3(0f, 0.08f, 0f), Vec3(), 0.78f, 0.90f, 0.96f, 0.4f, 1.8f, 0f, 0f, 0.42f)
        repeat(4) {
            spawnParticle(
                ParticleKind.WATER_SPLASH,
                pos,
                Vec3((Random.nextFloat() - 0.5f) * 3f, 4.2f + Random.nextFloat() * 3.5f, (Random.nextFloat() - 0.5f) * 3f),
                0.76f, 0.89f, 0.95f, 0.28f, 0.52f, 90f, 1.3f, 0.48f
            )
        }
    }

    internal fun spawnMultiStageExplosion(center: Vec3, power: Float, isSmokeOnly: Boolean = false) {
        if (isSmokeOnly) {
            repeat(16) {
                spawnParticle(
                    ParticleKind.SMOKE_PLUME,
                    center + Vec3((Random.nextFloat() - 0.5f) * 3.5f, 0.3f, (Random.nextFloat() - 0.5f) * 3.5f),
                    Vec3((Random.nextFloat() - 0.5f) * 1.6f, 1.1f + Random.nextFloat() * 1.4f, (Random.nextFloat() - 0.5f) * 1.6f),
                    0.82f, 0.85f, 0.88f, 0.9f, 2.8f * power, 40f, -0.18f, 3.6f + Random.nextFloat() * 1.5f
                )
            }
            return
        }

        // Stage 1: Shockwave ring + bright core fireball
        spawnParticle(ParticleKind.SHOCKWAVE_RING, center + Vec3(0f, 0.15f, 0f), Vec3(), 1.0f, 0.78f, 0.38f, 0.5f, 4.8f * power, 0f, 0f, 0.35f)
        repeat(4) {
            spawnParticle(
                ParticleKind.FIREBALL,
                center + Vec3((Random.nextFloat() - 0.5f) * 1.2f, 0.4f, (Random.nextFloat() - 0.5f) * 1.2f),
                Vec3((Random.nextFloat() - 0.5f) * 2.5f, 2.5f + Random.nextFloat() * 3.5f, (Random.nextFloat() - 0.5f) * 2.5f),
                1.0f, 0.58f, 0.14f, 0.7f * power, 2.1f * power, 140f, -0.25f, 0.46f
            )
        }
        // Stage 2: Tumbling debris fragments + hot sparks
        repeat(6) {
            spawnParticle(
                ParticleKind.DEBRIS_CHUNK,
                center + Vec3(0f, 0.3f, 0f),
                Vec3((Random.nextFloat() - 0.5f) * 12f * power, 5f + Random.nextFloat() * 8f * power, (Random.nextFloat() - 0.5f) * 12f * power),
                0.34f, 0.30f, 0.26f, 0.42f * power, 0.28f * power, 420f, 1.4f, 0.95f
            )
            spawnParticle(
                ParticleKind.SPARK,
                center + Vec3(0f, 0.4f, 0f),
                Vec3((Random.nextFloat() - 0.5f) * 14f * power, 4f + Random.nextFloat() * 7f, (Random.nextFloat() - 0.5f) * 14f * power),
                1.0f, 0.80f, 0.26f, 0.35f, 0.10f, 380f, 0.9f, 0.38f
            )
        }
        // Stage 3: Rising dark smoke plumes + lingering dust
        repeat(5) {
            spawnParticle(
                ParticleKind.SMOKE_PLUME,
                center + Vec3((Random.nextFloat() - 0.5f) * 2f, 0.6f, (Random.nextFloat() - 0.5f) * 2f),
                Vec3((Random.nextFloat() - 0.5f) * 1.8f, 2.4f + Random.nextFloat() * 2.5f, (Random.nextFloat() - 0.5f) * 1.8f),
                0.24f, 0.23f, 0.22f, 0.8f * power, 2.5f * power, 35f, -0.32f, 1.55f
            )
        }
    }

    private fun spawnExplosionParticles(pos: Vec3, count: Int, r: Float, g: Float, b: Float) {
        repeat(count) {
            spawnParticle(
                ParticleKind.DUST_PUFF,
                pos,
                Vec3((Random.nextFloat() - 0.5f) * 6f, 1.5f + Random.nextFloat() * 4f, (Random.nextFloat() - 0.5f) * 6f),
                r, g, b, 0.32f, 0.95f, 90f, 0.45f, 0.65f
            )
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.lifeSec -= dt
            if (p.lifeSec <= 0f) {
                p.active = false; continue
            }
            p.velocity.y -= 9.8f * p.gravityScale * dt
            p.position.x += p.velocity.x * dt
            p.position.y += p.velocity.y * dt
            p.position.z += p.velocity.z * dt
            p.spinDeg = (p.spinDeg + p.spinSpeed * dt) % 360f
        }
    }

    fun getContextPrompt(): Pair<String?, String?> {
        val p = player
        if (!p.alive || p.isDowned) return null to null
        if (p.inVehicleId > 0) {
            return "Salir del vehículo" to "Exit vehicle"
        }
        val downedAlly = soldiers.firstOrNull { !it.isPlayer && it.team == p.team && it.isDowned && it.position.distTo(p.position) < 3.8f }
        if (downedAlly != null) return "Mantén REVIVIR (${downedAlly.name})" to "Hold REVIVE (${downedAlly.name})"

        val fort = fortifications.firstOrNull { !it.isBuilt && it.position.distTo(p.position) < 4.5f }
        if (fort != null) return "Mantén CONSTRUIR ${fort.kind.nameEs}" to "Hold BUILD ${fort.kind.nameEn}"

        val v = vehicles.firstOrNull { it.alive && it.position.distTo(p.position) < 6.5f }
        if (v != null) {
            return if (v.team == p.team && v.hp < v.spec.maxHp) {
                "Entrar / Mantén REPARAR ${v.spec.name}" to "Enter / Hold REPAIR ${v.spec.name}"
            } else {
                "Entrar en ${v.spec.name}" to "Enter ${v.spec.name}"
            }
        }
        return null to null
    }

    fun buildHudSnapshot(): HudSnapshot {
        val p = player
        val v = if (p.inVehicleId > 0) vehicles.firstOrNull { it.id == p.inVehicleId } else null
        val (promptEs, promptEn) = getContextPrompt()
        val wSpec = p.currentWeapon()
        val activeObj = objectives.firstOrNull {
            it.activeInSector && p.position.horizontalDistTo(it.position) <= it.radius
        }
        return HudSnapshot(
            playerHp = p.hp,
            playerMaxHp = p.maxHp,
            magAmmo = if (p.activeSlot == 1) p.secondaryMag else p.magAmmo,
            reserveAmmo = if (p.activeSlot == 1) p.secondaryReserve else p.reserveAmmo,
            grenades = p.grenades,
            smokeGrenades = p.smokeGrenades,
            weaponName = wSpec.name,
            combatClass = p.combatClass,
            stance = p.stance,
            isAds = p.isAds,
            isReloading = p.isReloading,
            isDowned = p.isDowned,
            downedTimerSec = p.downedTimerSec,
            respawnTimerSec = p.respawnTimerSec,
            isDead = !p.alive,
            alliesTickets = alliesTickets,
            axisTickets = axisTickets,
            remainingTimeSec = remainingTimeSec.toInt(),
            yawDeg = p.yawDeg,
            objectives = objectives.map { it.copy() },
            killFeed = killFeed.toList(),
            hitmarkerTimer = hitmarkerTimer,
            hitmarkerKill = hitmarkerKill,
            damageFlashTimer = damageFlashTimer,
            suppression = p.suppression,
            squadPoints = squadPoints,
            currentSquadOrder = currentSquadOrder,
            activeVehicle = v?.spec,
            vehicleHp = v?.hp ?: 0f,
            vehicleAmmo = v?.ammo ?: 0,
            contextPromptEs = promptEs,
            contextPromptEn = promptEn,
            playerKills = p.kills,
            playerDeaths = p.deaths,
            playerAssists = p.assists,
            playerRevives = p.revives,
            playerCaptures = p.captures,
            playerScore = p.score,
            matchEnded = matchEnded,
            winnerTeam = winnerTeam,
            ringRadius = fireRingRadius,
            squadMembers = soldiers.filter { it.team == 0 && it.squadId == 1 }
                .map { HudSquadMember(id = it.id, name = it.name, alive = it.alive, isDowned = it.isDowned) },
            allSoldiersForMinimap = soldiers.filter { it.alive }
                .map { HudMinimapBlip(team = it.team, x = it.position.x, z = it.position.z, spottedTimer = it.spottedTimer) },
            playerPos = p.position.copy(),
            mapHalfSize = map.mapHalfSize,
            radioAlertEs = radioAlertEs,
            radioAlertEn = radioAlertEn,
            hitmarkerHeadshot = hitmarkerHeadshot,
            hitmarkerArmor = hitmarkerArmor,
            gadgetCharges = p.gadgetCharges,
            activeSlot = p.activeSlot,
            activeObjectiveCode = activeObj?.code,
            activeObjectiveProgress = activeObj?.captureProgress ?: 0f,
            activeObjectiveOwner = activeObj?.ownerTeam ?: -1,
            vehicleEngineDamaged = v?.engineDamaged ?: false,
            vehicleTrackDamaged = v?.trackDamaged ?: false,
            vehicleTurretDamaged = v?.turretDamaged ?: false,
            vehicleOnFire = v?.onFire ?: false,
            playerVehiclesDestroyed = p.vehiclesDestroyed,
            mode = config.mode,
                    scoreboard = soldiers
                .sortedByDescending { it.score }
                .take(12)
                .map { s ->
                    HudScoreboardRow(
                        name = s.name,
                        team = s.team,
                        isPlayer = s.isPlayer,
                        kills = s.kills,
                        deaths = s.deaths,
                        assists = s.assists,
                        captures = s.captures,
                        score = s.score,
                        alive = s.alive
                    )
                },
            isBipodMounted = p.isBipodMounted,
            leanAmount = p.leanAmount,
            vehicleSpeedKmh = if (v != null) (v.velocity.length() * 3.6f).toInt() else 0,
            vehicleAltitudeM = if (v != null) (v.position.y - map.terrainHeightAt(v.position.x, v.position.z)).coerceAtLeast(0f).toInt() else 0,
            playerKillstreak = playerKillstreak,
            bestKillstreak = bestPlayerKillstreak
        )
    }
}
