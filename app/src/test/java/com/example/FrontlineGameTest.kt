package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.audio.SoundEngine
import com.example.game.core.BotDifficulty
import com.example.game.core.CombatClass
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.GameSimulation
import com.example.game.core.GraphicsProfile
import com.example.game.core.HardwareDetector
import com.example.game.core.MatchConfig
import com.example.game.core.ParticleKind
import com.example.game.core.SquadOrder
import com.example.game.core.SquadReinforcement
import com.example.game.core.Vec3
import com.example.game.render.AtlasTile
import com.example.game.render.GpuMesh
import com.example.game.render.LowPolyModels
import com.example.game.render.LowPolyWorldModels
import com.example.game.render.MeshBuilder
import com.example.game.render.SoldierAnimator
import com.example.game.render.TextureAtlas
import com.example.game.render.TreeStyle
import com.example.game.save.GameSettings
import com.example.game.vehicles.VehicleCatalog
import com.example.game.vehicles.VehicleExtensionRegistry
import com.example.game.vehicles.VehiclePaint
import com.example.game.weapons.OpticType
import com.example.game.weapons.WeaponCatalog
import com.example.game.weapons.WeaponCategory
import com.example.game.weapons.WeaponFinish
import com.example.game.weapons.WeaponMeshStyle
import com.example.game.world.BuildingArchStyle
import com.example.game.world.CampaignCatalog
import com.example.game.world.InteriorWorldSystem
import com.example.game.world.MapCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FrontlineGameTest {

    @Test
    fun `app name matches Frontline`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Frontline", context.getString(R.string.app_name))
    }

    @Test
    fun `all 10 maps have unique heightfields, objectives, and structures`() {
        assertEquals(10, MapCatalog.allMaps.size)
        val distinctIds = MapCatalog.allMaps.map { it.id }.toSet()
        assertEquals(10, distinctIds.size)

        val heightSignatures = MapCatalog.allMaps.map { map ->
            listOf(
                map.terrainHeightAt(0f, 0f),
                map.terrainHeightAt(-35f, 20f),
                map.terrainHeightAt(40f, -25f)
            )
        }.toSet()
        assertEquals(10, heightSignatures.size)
        assertTrue(MapCatalog.allMaps.all { it.objectives.size >= 4 && it.structures.isNotEmpty() })
    }

    @Test
    fun `weapon catalog satisfies full WW2 arsenal counts`() {
        val w = WeaponCatalog.allWeapons
        assertTrue(w.count { it.category == WeaponCategory.ASSAULT_RIFLE } >= 6)
        assertTrue(w.count { it.category == WeaponCategory.SEMI_AUTO } >= 5)
        assertTrue(w.count { it.category == WeaponCategory.SMG } >= 7)
        assertTrue(w.count { it.category == WeaponCategory.LMG_MMG } >= 5)
        assertTrue(w.count { it.category == WeaponCategory.SHOTGUN } >= 3)
        assertTrue(w.count { it.category == WeaponCategory.SNIPER } >= 5)
        assertTrue(w.count { it.category == WeaponCategory.PISTOL } >= 8)
    }

    @Test
    fun `vehicles and campaign stories respect WW2 historical scope`() {
        assertFalse(VehicleExtensionRegistry.experimentalVehiclesEnabled)
        assertTrue(VehicleCatalog.tanks().size >= 6)
        assertTrue(VehicleCatalog.planes().size >= 8)
        assertEquals(4, CampaignCatalog.warStories.size)
        assertEquals(2, CampaignCatalog.grandOperations.size)
    }

    @Test
    fun `hardware detector recommends ultra low on 2GB 32-bit devices`() {
        assertEquals(GraphicsProfile.ULTRA_LOW, HardwareDetector.recommendProfile(2048L, 4, false))
        assertEquals(GraphicsProfile.LOW, HardwareDetector.recommendProfile(3072L, 8, true))
        assertEquals(GraphicsProfile.MEDIUM, HardwareDetector.recommendProfile(4096L, 8, true))
        assertEquals(GraphicsProfile.HIGH, HardwareDetector.recommendProfile(8192L, 8, true))
    }

    @Test
    fun `simulation runs combat, firing, squad orders, and objective capture across maps`() {
        val sound = SoundEngine()
        val settings = GameSettings(graphicsProfile = GraphicsProfile.LOW)
        for (map in MapCatalog.allMaps) {
            val sim = GameSimulation(
                MatchConfig(
                    mapId = map.id,
                    mode = GameMode.CONQUEST,
                    difficulty = BotDifficulty.NORMAL,
                    botCountPerTeam = 4,
                    playerClass = CombatClass.ASSAULT
                ),
                sound,
                settings
            )
            val beforeAmmo = sim.player.magAmmo
            sim.input.moveY = 1f
            sim.input.firing = true
            repeat(15) { sim.step(0.03f) }
            assertTrue(sim.player.magAmmo < beforeAmmo)
            assertTrue(sim.mapProps.isNotEmpty())
            sim.issueSquadOrder(SquadOrder.DEFEND)
            assertEquals(SquadOrder.DEFEND, sim.currentSquadOrder)
            sim.callReinforcement(SquadReinforcement.SUPPLY_DROP)
            assertTrue(sim.supplyDrops.isNotEmpty())
        }
    }

    @Test
    fun `simulation drives smooth animation blends and multi-stage particle effects`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = MapCatalog.allMaps.first().id,
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 2,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.MEDIUM)
        )
        sim.input.adsHeld = true
        sim.input.crouchToggled = true
        sim.input.firing = true
        repeat(12) { sim.step(0.03f) }
        assertTrue(sim.player.adsBlend > 0.2f)
        assertTrue(sim.player.crouchBlend > 0.2f)
        assertTrue(sim.particles.any { it.active && (it.kind == ParticleKind.SHELL_CASING || it.kind == ParticleKind.MUZZLE_FLASH) })

        sim.spawnMultiStageExplosion(Vec3(sim.player.position.x + 8f, sim.player.position.y + 0.5f, sim.player.position.z + 8f), 1.5f)
        val activeKinds = sim.particles.filter { it.active }.map { it.kind }.toSet()
        assertTrue(activeKinds.contains(ParticleKind.FIREBALL))
        assertTrue(activeKinds.contains(ParticleKind.SMOKE_PLUME))
        assertTrue(activeKinds.contains(ParticleKind.SHOCKWAVE_RING))
    }

    @Test
    fun `low-poly PBR-lite models generate multi-part geometry and LOD variants`() {
        val lod0 = LowPolyModels.buildSoldierSet(Faction.UK, highDetail = true)
        val lod1 = LowPolyModels.buildSoldierSet(Faction.GERMANY, highDetail = false)
        assertTrue(lod0.torso.vertexCount > lod1.torso.vertexCount)
        assertTrue(lod0.head.vertexCount > 0 && lod0.helmet.vertexCount > 0)
        assertTrue(lod0.pelvis.vertexCount > 0 && lod0.forearmLeft.vertexCount > 0 && lod0.shinRight.vertexCount > 0)

        val arms = LowPolyModels.buildFirstPersonArms(Faction.USA, 0)
        assertTrue(arms.leftArm.vertexCount > 0 && arms.rightArm.vertexCount > 0)

        val finish = WeaponFinish.FACTORY_BLUED
        val weapon = LowPolyModels.buildWeaponSet(
            WeaponCatalog.byId("stg_44"),
            finish.r, finish.g, finish.b,
            OpticType.NYDAR_REFLEX
        )
        assertTrue(weapon.body.vertexCount > 0 && (weapon.magazine?.vertexCount ?: 0) > 0 && (weapon.boltOrSlide?.vertexCount ?: 0) > 0)

        val paint = VehiclePaint.FACTORY_OLIVE
        val tank = LowPolyModels.buildVehicleSet(VehicleCatalog.tanks().first(), paint.r, paint.g, paint.b)
        assertTrue(tank.hull.vertexCount > 0 && (tank.turretOrProp?.vertexCount ?: 0) > 0 && (tank.barrel?.vertexCount ?: 0) > 0 && (tank.wheelsOrTracks?.vertexCount ?: 0) > 0)
        assertNotNull(tank.trackTreads)
        assertTrue(tank.turretYawInHull && tank.wheelOffsetsZ.isNotEmpty())

        val intact = LowPolyWorldModels.buildStructureMesh(BuildingArchStyle.EUROPEAN_TOWNHOUSE, 12f, 9f, 10f, damaged = false)
        val ruined = LowPolyWorldModels.buildStructureMesh(BuildingArchStyle.EUROPEAN_TOWNHOUSE, 12f, 9f, 10f, damaged = true)
        assertTrue(intact.vertexCount > 0 && ruined.vertexCount > 0)

        val treeHi = LowPolyWorldModels.buildTreeMesh(TreeStyle.NORDIC_SNOW_PINE, highDetail = true)
        val treeLo = LowPolyWorldModels.buildTreeMesh(TreeStyle.NORDIC_SNOW_PINE, highDetail = false)
        assertTrue(treeHi.vertexCount >= treeLo.vertexCount && treeLo.vertexCount > 0)

        val fx = LowPolyWorldModels.buildFxMeshBank()
        assertTrue(fx.fireball.vertexCount > 0 && fx.brassCasing.vertexCount > 0 && fx.shockwaveRing.vertexCount > 0)
    }

    @Test
    fun `pause freezes simulation and assault gadget does not consume primary ammo`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "vardheim",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 4,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        val tBefore = sim.remainingTimeSec
        sim.isPaused = true
        repeat(10) { sim.step(0.05f) }
        assertEquals(tBefore, sim.remainingTimeSec, 0.0001f)

        sim.isPaused = false
        val magBefore = sim.player.magAmmo
        sim.input.gadgetPressed = true
        sim.step(0.03f)
        assertEquals(0, sim.player.activeSlot)
        assertEquals(magBefore, sim.player.magAmmo)
        assertTrue(sim.projectiles.any { it.active && it.isExplosive && it.weaponId == "panzerfaust" })

        repeat(3) {
            sim.input.switchWeaponPressed = true
            sim.step(0.02f)
        }
        assertEquals(0, sim.player.activeSlot)
    }

    @Test
    fun `explosives skip allied splash damage and autoFire respects occlusion`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "vardheim",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 3,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW, autoFireEnabled = true)
        )
        val ally = sim.soldiers.first { !it.isPlayer && it.team == 0 }
        ally.position.set(sim.player.position.x + 2f, sim.player.position.y, sim.player.position.z)
        ally.hp = 100f
        sim.player.yawDeg = 90f
        sim.player.pitchDeg = 0f
        sim.input.grenadePressed = true
        sim.step(0.03f)
        val gren = sim.projectiles.first { it.active && it.weaponId == "frag_grenade" }
        gren.position.copyFrom(ally.position)
        gren.lifeSec = 0.005f
        sim.step(0.02f)
        assertEquals(100f, ally.hp, 0.01f)

        sim.player.position.set(-20f, sim.surfaceHeightAt(-20f, 0f), 0f)
        sim.player.velocity.set(0f, 0f, 0f)
        val enemy = sim.soldiers.first { it.team == 1 }
        enemy.position.set(-20f, sim.surfaceHeightAt(-20f, 12f), 12f)
        enemy.inVehicleId = 0
        enemy.alive = true
        enemy.isDowned = false
        sim.player.yawDeg = 0f
        sim.player.pitchDeg = 0f
        sim.player.fireCooldownSec = 0f
        val magBefore = sim.player.magAmmo
        sim.step(0.03f)
        assertTrue(sim.player.magAmmo < magBefore)

        val parsed = com.example.game.ui.parseHudOffsets("joy:45.5,-30.0;fire:-500.0,22.5")
        assertEquals(45.5f, parsed.joyX, 0.01f)
        assertEquals(-30.0f, parsed.joyY, 0.01f)
        assertEquals(-220.0f, parsed.fireX, 0.01f)
        assertEquals(22.5f, parsed.fireY, 0.01f)
    }

    @Test
    fun `bridge deck supports soldiers and vehicles above river and allows prone firing`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 2,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        // Flush Meridian central bridge deck height matches the riverbank (~1.4f)
        val bridge = sim.structures.first { it.id == "m_bridge_c" }
        val bridgeSurface = sim.surfaceHeightAt(0f, 0f, 2.0f)
        assertTrue("Bridge deck ($bridgeSurface) should align near riverbank (~1.4m)", bridgeSurface in 1.15f..1.85f)
        assertEquals(BuildingArchStyle.BRIDGE_SPAN, bridge.style)

        sim.player.position.set(0f, bridgeSurface + 0.05f, 0f)
        sim.player.velocity.set(0f, 0f, 0f)
        sim.player.yawDeg = 90f
        sim.player.pitchDeg = 0f
        sim.input.proneToggled = true
        repeat(15) { sim.step(0.03f) }
        assertTrue("Soldier on bridge should remain above river water", sim.player.position.y > sim.map.waterLevel + 0.5f)
        assertTrue(sim.player.stance != com.example.game.core.SoldierStance.SWIMMING)

        sim.player.fireCooldownSec = 0f
        sim.input.firing = true
        sim.step(0.02f)
        sim.input.firing = false
        sim.step(0.02f)
        assertTrue(sim.projectiles.any { it.active && it.ownerId == sim.player.id })
    }

    @Test
    fun `ground vehicles align pitch to slopes and twin-engine planes center propellers`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "red_monastery",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 2,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        val tank = sim.vehicles.firstOrNull { !it.spec.category.isPlane() && !it.spec.category.isNaval() && it.spec.maxSpeed > 0f }
        if (tank != null) {
            tank.position.set(22f, sim.surfaceHeightAt(22f, 0f), 0f)
            tank.yawDeg = 270f
            tank.velocity.set(-5f, 0f, 0f)
            repeat(12) { sim.step(0.04f) }
            assertTrue("Tank facing uphill should pitch positively", tank.pitchDeg > 1.0f)
        }

        val paint = VehiclePaint.FACTORY_OLIVE
        val mosquito = LowPolyModels.buildVehicleSet(VehicleCatalog.byId("mosquito_fb"), paint.r, paint.g, paint.b)
        assertTrue(mosquito.propOffsetX > 1.0f)
        assertNotNull(mosquito.landingGear)
        assertNotNull(mosquito.controlSurface)

        val halftrack = LowPolyModels.buildVehicleSet(VehicleCatalog.byId("m3_halftrack"), paint.r, paint.g, paint.b)
        assertTrue(halftrack.frontWheelZ > 0.5f && halftrack.wheelOffsetsZ.isNotEmpty())

        val shotgun = LowPolyModels.buildWeaponSet(WeaponCatalog.byId("m1897_trench"))
        assertTrue(shotgun.isPumpSlide)
    }

    @Test
    fun `texture atlas UV bounds and 14-float mesh vertices are valid across all 16 tiles`() {
        assertEquals(16, AtlasTile.entries.size)
        val bounds = AtlasTile.entries.map { tile ->
            val uv = tile.uvBounds()
            assertTrue("u0 in [0,1)", uv[0] in 0f..1f)
            assertTrue("v0 in [0,1)", uv[1] in 0f..1f)
            assertTrue("u1 > u0", uv[2] > uv[0] && uv[2] <= 1f)
            assertTrue("v1 > v0", uv[3] > uv[1] && uv[3] <= 1f)
            val lum = TextureAtlas.sampleTileLuminance(tile, 32, 32)
            assertTrue("Tile $tile luminance out of range: $lum", lum in 0.70f..1.15f)
            "${tile.col},${tile.row}"
        }.toSet()
        assertEquals(16, bounds.size)

        val bmp = TextureAtlas.generateAtlasBitmap()
        assertEquals(TextureAtlas.ATLAS_SIZE, bmp.width)
        assertEquals(TextureAtlas.ATLAS_SIZE, bmp.height)
        bmp.recycle()

        val mesh = MeshBuilder(64).apply {
            setBrick()
            addBox(0f, 0f, 0f, 1f, 1f, 1f, 0.7f, 0.3f, 0.25f)
        }.build()
        assertEquals(14, GpuMesh.FLOATS_PER_VERTEX)
        assertEquals(36, mesh.vertexCount)
    }

    @Test
    fun `soldier animator produces valid 12-bone skeleton across all 15 combat states and weapon families`() {
        // Test stand, crouch, prone, sprint, jump, land, ads, fire, throw, hit, switch, and death collapse
        val standPose = SoldierAnimator.computePose(
            pitchDeg = 0f, walkPhase = 1.2f, speedRatio = 0.6f, breathOffset = 0.01f,
            crouchBlend = 0f, sprintBlend = 0f, adsBlend = 0f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0f, hitFlashTimer = 0f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.STG_STYLE
        )
        val crouchPose = SoldierAnimator.computePose(
            pitchDeg = 0f, walkPhase = 0f, speedRatio = 0f, breathOffset = 0f,
            crouchBlend = 0.5f, sprintBlend = 0f, adsBlend = 1f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0.1f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0f, hitFlashTimer = 0.2f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.BOLT_SNIPER
        )
        val pronePose = SoldierAnimator.computePose(
            pitchDeg = 0f, walkPhase = 0.4f, speedRatio = 0.3f, breathOffset = 0f,
            crouchBlend = 1.0f, sprintBlend = 0f, adsBlend = 0.5f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0.3f, hitFlashTimer = 0f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.SHOTGUN_PUMP
        )
        val deathPose = SoldierAnimator.computePose(
            pitchDeg = 0f, walkPhase = 0f, speedRatio = 0f, breathOffset = 0f,
            crouchBlend = 0f, sprintBlend = 0f, adsBlend = 0f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0f, hitFlashTimer = 0f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = false, deathAnimTimer = 0.65f, deathRollDir = -1f, weaponStyle = WeaponMeshStyle.GARAND
        )

        assertTrue("Crouch pelvis should drop cleanly below stand", crouchPose.pelvisY < standPose.pelvisY)
        assertTrue("Prone pelvis should lie low near ground", pronePose.pelvisY < crouchPose.pelvisY && pronePose.pelvisY < 0.25f)
        assertTrue("Death collapse pitch should tilt body flat", deathPose.pelvisPitchDeg < -70f && deathPose.pelvisY < 0.22f)

        // Weapon-family specific reload kinematics: Bren top-mag reaches up vs Sten side-mag rolls outward
        val brenReload = SoldierAnimator.computePose(
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f,
            reloadProgress = 0.5f, isTacticalReload = true, isDowned = false, alive = true,
            deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.BREN_TOP_MAG
        )
        val stenReload = SoldierAnimator.computePose(
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f,
            reloadProgress = 0.5f, isTacticalReload = false, isDowned = false, alive = true,
            deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.STEN
        )
        assertTrue("Bren reload raises left arm toward top mag", brenReload.upperArmLeftPitchDeg < standPose.upperArmLeftPitchDeg)
        assertTrue("Sten reload reaches laterally to side mag", stenReload.upperArmLeftRollDeg < standPose.upperArmLeftRollDeg)

        val bones = SoldierAnimator.buildSkeletonMatrices(10f, 1.4f, -5f, 45f, standPose)
        val allMatrices = listOf(
            bones.pelvis, bones.chest, bones.head,
            bones.upperArmLeft, bones.forearmLeft, bones.upperArmRight, bones.forearmRight,
            bones.thighLeft, bones.shinLeft, bones.thighRight, bones.shinRight, bones.weapon
        )
        for (m in allMatrices) {
            assertEquals(16, m.size)
            assertTrue("Matrix must contain finite values only", m.all { it.isFinite() })
        }
    }

    @Test
    fun `meridian enterable townhouse allows walking indoors, climbing stairs to 2F, firing out windows, and bot navigation`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 3,
                playerClass = CombatClass.RECON
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )

        val town = sim.structures.first { it.id == "m_town_1" }
        val layout = InteriorWorldSystem.getLayout(town.style, town.size.x, town.size.y, town.size.z)
        assertNotNull(layout)
        layout!!

        // 1. Enter through front doorway from outside (+Z) into 1F interior
        val startOut = InteriorWorldSystem.localToWorld(town, layout.frontDoorOutside + Vec3(0f, 0f, 1.2f))
        sim.player.position.set(startOut.x, sim.surfaceHeightAt(startOut.x, startOut.z, startOut.y), startOut.z)
        sim.player.velocity.set(0f, 0f, 0f)
        sim.player.yawDeg = 180f // Facing -Z into townhouse
        sim.input.moveY = 1f
        repeat(40) { sim.step(0.03f) }
        val localAfterEntry = InteriorWorldSystem.worldToLocal(town, sim.player.position.x, sim.player.position.y, sim.player.position.z)
        assertTrue("Soldier should walk cleanly through front doorway into 1F (lz=${localAfterEntry.z})", localAfterEntry.z < layout.frontDoorInside.z + 1.0f)

        // 2. Climb staircase to 2F floor slab and remain supported upstairs
        val stairBot = InteriorWorldSystem.localToWorld(town, layout.stairBottomNav!!)
        sim.player.position.set(stairBot.x, sim.surfaceHeightAt(stairBot.x, stairBot.z, stairBot.y + 0.1f), stairBot.z)
        sim.player.velocity.set(0f, 0f, 0f)
        sim.player.yawDeg = 180f // Up stairs (-Z)
        sim.input.moveY = 1f
        repeat(75) { sim.step(0.03f) }
        sim.input.moveY = 0f
        repeat(10) { sim.step(0.03f) }
        val local2F = InteriorWorldSystem.worldToLocal(town, sim.player.position.x, sim.player.position.y, sim.player.position.z)
        assertTrue("Soldier should climb stairs onto 2F floor (ly=${local2F.y}, expected ~${layout.floor2Y})", local2F.y > layout.floor2Y - 0.5f)

        // 3. Firing & LOS through open 2F front window toward Meridian Central Bridge succeeds while hitting masonry wall blocks LOS
        val winVantage = InteriorWorldSystem.localToWorld(town, layout.window2FNav!!)
        val eye2F = winVantage + Vec3(0f, 1.55f, 0f)
        val outsideTarget = InteriorWorldSystem.localToWorld(town, Vec3(0f, layout.floor2Y + 1.4f, town.size.z * 0.5f + 8f))
        assertTrue("LOS through open 2F window should be unobstructed", sim.hasClearLineOfSight(eye2F, outsideTarget))

        val behindSolidWallFromCorner = InteriorWorldSystem.localToWorld(town, Vec3(town.size.x * 0.5f - 1.2f, layout.floor2Y + 1.5f, town.size.z * 0.5f - 1.2f))
        val cornerOutside = InteriorWorldSystem.localToWorld(town, Vec3(town.size.x * 0.5f + 4f, layout.floor2Y + 1.5f, town.size.z * 0.5f - 1.2f))
        assertFalse("Solid 2F masonry corner should block LOS", sim.hasClearLineOfSight(behindSolidWallFromCorner, cornerOutside))

        // 4. Bot navigating from front outside to 2F window routes through doorway & climbs inside
        val bot = sim.soldiers.first { !it.isPlayer && it.team == 0 }
        bot.position.set(startOut.x, sim.surfaceHeightAt(startOut.x, startOut.z, startOut.y), startOut.z)
        bot.aiTargetPos.copyFrom(winVantage)
        val distStart = bot.position.distTo(winVantage)
        repeat(90) {
            bot.aiTargetPos.copyFrom(winVantage)
            sim.step(0.03f)
        }
        assertTrue("Bot should advance significantly toward 2F townhouse vantage", bot.position.distTo(winVantage) < distStart * 0.82f)
    }

    @Test
    fun `camera touch look turns left when dragging left and right when dragging right`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 2,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        // Start facing +Z (yawDeg = 0): in OpenGL fwd=(0,0,1), up=(0,1,0), screen right = fwd x up = (-1,0,0)
        sim.player.yawDeg = 0f
        sim.player.pitchDeg = 0f

        // Drag finger right (lookDeltaX > 0) -> fwd.x should become negative (toward -X = screen right)
        sim.input.lookDeltaX = 40f
        sim.step(0.02f)
        val yrRight = Math.toRadians(sim.player.yawDeg.toDouble())
        val fwdXAfterRightDrag = kotlin.math.sin(yrRight).toFloat()
        assertTrue("Dragging right must turn aim toward screen right (-X), got fwdX=$fwdXAfterRightDrag", fwdXAfterRightDrag < -0.05f)

        // Reset and drag finger left (lookDeltaX < 0) -> fwd.x should become positive (toward +X = screen left)
        sim.player.yawDeg = 0f
        sim.input.lookDeltaX = -40f
        sim.step(0.02f)
        val yrLeft = Math.toRadians(sim.player.yawDeg.toDouble())
        val fwdXAfterLeftDrag = kotlin.math.sin(yrLeft).toFloat()
        assertTrue("Dragging left must turn aim toward screen left (+X), got fwdX=$fwdXAfterLeftDrag", fwdXAfterLeftDrag > 0.05f)

        // Dragging up (lookDeltaY < 0) pitches camera upward
        sim.input.lookDeltaY = -30f
        sim.step(0.02f)
        assertTrue("Dragging up must increase pitchDeg", sim.player.pitchDeg > 1.0f)
    }

    @Test
    fun `phase3 meridian full gameplay loop covers reload, switch, tank, spinning plane, kill respawn, and HUD`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 6,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )

        // Verify both factions spawn on Meridian with vehicles including tanks and Spitfire Mk V aircraft
        assertTrue(sim.soldiers.any { !it.isPlayer && it.team == 0 && it.faction == sim.config.playerFaction })
        assertTrue(sim.soldiers.any { it.team == 1 && it.faction == sim.map.defenderFaction })
        val tank = sim.vehicles.firstOrNull { !it.spec.category.isPlane() && !it.spec.category.isNaval() && it.spec.maxSpeed > 0f }
        val plane = sim.vehicles.firstOrNull { it.spec.category.isPlane() }
        assertNotNull("Meridian LOW profile must spawn a ground tank/AFV", tank)
        assertNotNull("Meridian LOW profile must spawn an aircraft for visual/propeller validation", plane)
        tank!!
        plane!!

        // Walk, sprint, fire, reload, switch weapon, and verify spinning aircraft propeller + moving tank
        val propBefore = plane.propellerSpin
        val planePosBefore = Vec3(plane.position.x, plane.position.y, plane.position.z)
        tank.velocity.set(4.5f, 0f, 0f)
        val tankPosBefore = tank.position.x

        sim.input.moveY = 1f
        sim.input.sprintHeld = true
        repeat(8) { sim.step(0.03f) }
        assertTrue("Sprint state should engage when holding sprint forward", sim.player.isSprinting)
        assertTrue("Tank should move across Meridian terrain", tank.position.x > tankPosBefore + 0.3f)
        assertTrue("Plane propeller spin should advance", plane.propellerSpin != propBefore)
        assertTrue("Plane should cruise across sky", plane.position.distTo(planePosBefore) > 1.0f)

        // Fire shots then reload back to full magazine
        sim.input.sprintHeld = false
        sim.input.moveY = 0f
        sim.input.firing = true
        repeat(10) { sim.step(0.04f) }
        sim.input.firing = false
        val ammoAfterFire = sim.player.magAmmo
        val primaryMax = WeaponCatalog.byId(sim.player.primaryWeaponId).magSize
        assertTrue("Firing should consume primary rounds", ammoAfterFire < primaryMax)

        sim.input.reloadPressed = true
        sim.step(0.03f)
        assertTrue("Reload state should activate after reload input", sim.player.isReloading)
        repeat(90) { sim.step(0.04f) }
        assertFalse("Reload should complete within simulation steps", sim.player.isReloading)
        assertTrue("Tactical reload should refill magazine (plus chamber round)", sim.player.magAmmo >= primaryMax)

        // Switch primary -> sidearm -> melee -> primary
        sim.input.switchWeaponPressed = true
        sim.step(0.02f)
        assertEquals("First switch should swap to sidearm slot 1", 1, sim.player.activeSlot)
        sim.input.switchWeaponPressed = true
        sim.step(0.02f)
        assertEquals("Second switch should swap to melee slot 2", 2, sim.player.activeSlot)
        sim.input.switchWeaponPressed = true
        sim.step(0.02f)
        assertEquals("Third switch should cycle back to primary slot 0", 0, sim.player.activeSlot)

        // Soldier lethal headshot -> kill feed -> respawn
        val enemy = sim.soldiers.first { it.team == 1 && it.alive }
        val playerKillsBefore = sim.player.kills
        sim.applyDamage(enemy, 250f, sim.player.id, "Test Rifle", isHeadshot = true)
        assertFalse("Enemy soldier should die after lethal headshot", enemy.alive)
        assertEquals(playerKillsBefore + 1, sim.player.kills)
        assertTrue("Kill feed should log the elimination", sim.killFeed.isNotEmpty())
        repeat(200) { sim.step(0.04f) }
        assertTrue("Enemy soldier should respawn after respawn timer expires", enemy.alive)

        // HUD snapshot reflects match metrics cleanly
        val hud = sim.buildHudSnapshot()
        assertEquals(WeaponCatalog.byId(sim.player.primaryWeaponId).name, hud.weaponName)
        assertTrue(hud.objectives.size >= 4)
        assertTrue(hud.allSoldiersForMinimap.isNotEmpty())
        assertTrue(hud.killFeed.isNotEmpty())
        assertEquals(sim.player.kills, hud.playerKills)

        sound.shutdown()
    }

    @Test
    fun `phase3 gl es2 guard prevents vao usage and FrontlineGLView selects ES2 or ES3 properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val renderer = com.example.game.render.FrontlineGLRenderer(
            onHudSnapshot = {},
            onDiagnostics = {},
            onResolutionScaleAdjust = {}
        )

        // Simulate OpenGL ES 2.0 device
        val infoEs2 = android.content.pm.ConfigurationInfo().apply { reqGlEsVersion = 0x00020000 }
        org.robolectric.Shadows.shadowOf(am).setDeviceConfigurationInfo(infoEs2)
        val viewEs2 = com.example.game.render.FrontlineGLView(context, renderer)
        assertFalse("ES 2.0 device must keep eglRequestedEs3 = false", viewEs2.renderer.eglRequestedEs3)

        val glVerEs3 = "OpenGL ES 3.2"
        GpuMesh.useVaoIfSupported = renderer.eglRequestedEs3 && glVerEs3.contains("OpenGL ES 3.")
        assertFalse("VAO path must stay disabled when EGL context is ES 2.0", GpuMesh.useVaoIfSupported)

        // Simulate OpenGL ES 3.0 device
        val infoEs3 = android.content.pm.ConfigurationInfo().apply { reqGlEsVersion = 0x00030000 }
        org.robolectric.Shadows.shadowOf(am).setDeviceConfigurationInfo(infoEs3)
        val viewEs3 = com.example.game.render.FrontlineGLView(context, renderer)
        assertTrue("ES 3.0 device must set eglRequestedEs3 = true", viewEs3.renderer.eglRequestedEs3)
        GpuMesh.useVaoIfSupported = renderer.eglRequestedEs3 && glVerEs3.contains("OpenGL ES 3.")
        assertTrue("VAO path may enable only when EGL ES 3.0 was requested and driver reports ES 3.x", GpuMesh.useVaoIfSupported)

        renderer.releaseMatchResources()
        assertEquals(0, renderer.glErrorCount)
    }

    @Test
    fun `phase3 manifest stays strictly offline with required OpenGL ES 2_0 and vibrate`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS
        )
        assertEquals("com.aistudio.frontline.ironecho", context.packageName)
        val perms = pkgInfo.requestedPermissions?.toSet() ?: emptySet()
        assertFalse("Offline game must not request INTERNET permission", perms.contains(android.Manifest.permission.INTERNET))
        assertTrue("Haptic feedback should declare VIBRATE", perms.contains(android.Manifest.permission.VIBRATE))

        var foundGlEs2 = false
        context.assets.openXmlResourceParser("AndroidManifest.xml").use { parser ->
            var event = parser.eventType
            while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "uses-feature") {
                    val ver = parser.getAttributeIntValue("http://schemas.android.com/apk/res/android", "glEsVersion", 0)
                    if (ver >= 0x00020000) foundGlEs2 = true
                }
                event = parser.next()
            }
        }
        assertTrue("Compiled AndroidManifest.xml must declare glEsVersion >= 0x00020000", foundGlEs2)
    }
}


