package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.audio.SoundEngine
import com.example.game.core.AppLanguage
import com.example.game.core.BotDifficulty
import com.example.game.core.CombatClass
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.GameSimulation
import com.example.game.core.GraphicsProfile
import com.example.game.core.HardwareDetector
import com.example.game.core.MapPropType
import com.example.game.core.MatchConfig
import com.example.game.core.ParticleKind
import com.example.game.core.ProgressionCatalog
import com.example.game.core.SquadOrder
import com.example.game.core.SquadReinforcement
import com.example.game.core.Vec3
import com.example.game.render.AtlasTile
import com.example.game.render.GpuMesh
import com.example.game.render.LowPolyModels
import com.example.game.render.LowPolyWorldModels
import com.example.game.render.MeshBuilder
import com.example.game.render.MutableSoldierPose
import com.example.game.render.SoldierAnimator
import com.example.game.render.TextureAtlas
import com.example.game.render.TreeStyle
import com.example.game.save.FrontlineDatabase
import com.example.game.save.FrontlineRepository
import com.example.game.save.GameSettings
import com.example.game.save.VehicleCustomizationEntity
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
import com.example.game.world.FortificationKind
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
        if (bot.inVehicleId > 0) sim.exitVehicle(bot)
        bot.alive = true
        bot.isDowned = false
        bot.position.set(startOut.x, sim.surfaceHeightAt(startOut.x, startOut.z, startOut.y), startOut.z)
        bot.velocity.set(0f, 0f, 0f)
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

    @Test
    fun `phase1 SoldierAnimator computePoseInto matches computePose and reuses skeleton buffers`() {
        val out = com.example.game.render.MutableSoldierPose()
        val ref = SoldierAnimator.computePose(
            pitchDeg = 12f, walkPhase = 1.6f, speedRatio = 0.85f, breathOffset = 0.01f,
            crouchBlend = 0.25f, sprintBlend = 0.4f, adsBlend = 0.5f, jumpAirBlend = 0f,
            landAnimTimer = 0.1f, fireAnimTimer = 0.08f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0.2f, hitFlashTimer = 0.1f,
            reloadProgress = 0.35f, isTacticalReload = true, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.STG_STYLE
        )
        SoldierAnimator.computePoseInto(
            pitchDeg = 12f, walkPhase = 1.6f, speedRatio = 0.85f, breathOffset = 0.01f,
            crouchBlend = 0.25f, sprintBlend = 0.4f, adsBlend = 0.5f, jumpAirBlend = 0f,
            landAnimTimer = 0.1f, fireAnimTimer = 0.08f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0.2f, hitFlashTimer = 0.1f,
            reloadProgress = 0.35f, isTacticalReload = true, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.STG_STYLE,
            out = out
        )
        assertEquals(ref.pelvisY, out.pelvisY, 0.0001f)
        assertEquals(ref.chestPitchDeg, out.chestPitchDeg, 0.0001f)
        assertEquals(ref.upperArmRightPitchDeg, out.upperArmRightPitchDeg, 0.0001f)
        assertEquals(ref.thighLeftPitchDeg, out.thighLeftPitchDeg, 0.0001f)
        assertEquals(ref.weaponYawDeg, out.weaponYawDeg, 0.0001f)

        val bones = com.example.game.render.SoldierBoneMatrices()
        val pelvisRef = bones.pelvis
        val weaponRef = bones.weapon
        SoldierAnimator.buildSkeletonMatrices(2f, 0f, 3f, 30f, out, bones)
        SoldierAnimator.buildSkeletonMatrices(5f, 1f, -2f, 90f, out, bones)
        assertTrue(pelvisRef === bones.pelvis)
        assertTrue(weaponRef === bones.weapon)
        assertTrue(bones.weapon.all { it.isFinite() })
    }

    @Test
    fun `phase1 VehiclePhysicsSystem resolves structure and vehicle collisions while keeping bridges drivable`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "meridian", mode = GameMode.CONQUEST, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        val tank = sim.vehicles.first { !it.spec.category.isPlane() && it.spec.maxSpeed > 0f }
        val town = sim.structures.first { it.id == "m_town_1" }

        // Place tank colliding directly into townhouse wall and verify push-out + velocity cancellation
        tank.position.set(town.position.x + town.size.x * 0.5f + 0.5f, town.position.y, town.position.z)
        tank.velocity.set(-8f, 0f, 0f)
        com.example.game.core.systems.VehiclePhysicsSystem.resolveStructureCollisions(tank, sim.structures)
        assertTrue(
            "Tank should be pushed outside townhouse footprint (x=${tank.position.x})",
            tank.position.x >= town.position.x + town.size.x * 0.5f + tank.spec.width * 0.40f
        )
        assertTrue("Inward velocity toward wall should be cancelled", tank.velocity.x >= -0.05f)

        // Bridge span must NOT block driving across
        val bridge = sim.structures.first { it.id == "m_bridge_c" }
        val bridgeY = sim.surfaceHeightAt(bridge.position.x, bridge.position.z, 2.0f)
        tank.position.set(bridge.position.x, bridgeY, bridge.position.z)
        tank.velocity.set(6f, 0f, 0f)
        com.example.game.core.systems.VehiclePhysicsSystem.resolveStructureCollisions(tank, sim.structures)
        assertEquals(bridge.position.x, tank.position.x, 0.05f)

        // Two overlapping ground vehicles separate weighted by mass
        val vA = com.example.game.core.VehicleEntity(1001, VehicleCatalog.byId("willys_jeep"), 0, position = Vec3(0f, 0f, 0f))
        val vB = com.example.game.core.VehicleEntity(1002, VehicleCatalog.byId("tiger_i"), 1, position = Vec3(0.4f, 0f, 0f))
        com.example.game.core.systems.VehiclePhysicsSystem.resolveVehicleCollisions(listOf(vA, vB))
        assertTrue("Lighter jeep must separate farther than heavy Tiger", kotlin.math.abs(vA.position.x) > kotlin.math.abs(vB.position.x - 0.4f))
        assertTrue(vA.position.distTo(vB.position) > 1.5f)
        sound.shutdown()
    }

    @Test
    fun `phase1 CombatDamageSystem classifies directional armor zones and awards rear and top bonus`() {
        val tankSpec = VehicleCatalog.byId("panzer_iv")
        val tank = com.example.game.core.VehicleEntity(
            id = 500,
            spec = tankSpec,
            team = 1,
            position = Vec3(0f, 0f, 0f),
            yawDeg = 0f,
            turretYawDeg = 0f
        )
        val frontHit = com.example.game.core.systems.CombatDamageSystem.classifyVehicleHit(
            tank,
            Vec3(0f, tankSpec.height * 0.35f, tankSpec.length * 0.5f),
            Vec3(0f, 0f, -90f),
            isExplosive = true,
            weaponPenetration = 0.95f
        )
        val rearHit = com.example.game.core.systems.CombatDamageSystem.classifyVehicleHit(
            tank,
            Vec3(0f, tankSpec.height * 0.35f, -tankSpec.length * 0.5f),
            Vec3(0f, 0f, 90f),
            isExplosive = true,
            weaponPenetration = 0.95f
        )
        val topHit = com.example.game.core.systems.CombatDamageSystem.classifyVehicleHit(
            tank,
            Vec3(0f, tankSpec.height * 0.95f, 0f),
            Vec3(0f, -80f, 10f),
            isExplosive = true,
            weaponPenetration = 0.95f
        )
        val turretHit = com.example.game.core.systems.CombatDamageSystem.classifyVehicleHit(
            tank,
            Vec3(0.4f, tankSpec.height * 0.72f, 0.8f),
            Vec3(0f, 0f, -90f),
            isExplosive = true,
            weaponPenetration = 0.95f
        )

        assertEquals(com.example.game.core.systems.ArmorHitZone.FRONT, frontHit.zone)
        assertEquals(com.example.game.core.systems.ArmorHitZone.REAR, rearHit.zone)
        assertEquals(com.example.game.core.systems.ArmorHitZone.TOP, topHit.zone)
        assertEquals(com.example.game.core.systems.ArmorHitZone.TURRET, turretHit.zone)
        assertTrue("Rear armor hit must deal more damage than front glacis", rearHit.damageMultiplier > frontHit.damageMultiplier)
        assertTrue("Top armor hit must deal more damage than front glacis", topHit.damageMultiplier > frontHit.damageMultiplier)
        assertTrue("Rear hit should have higher engine crit risk", rearHit.engineCritChance > frontHit.engineCritChance)
        assertTrue("Turret hit should have higher turret crit risk", turretHit.turretCritChance > frontHit.turretCritChance)
    }

    @Test
    fun `phase1 material penetration passes timber cover with attenuation while concrete blocks rifles`() {
        val woodMat = com.example.game.world.SurfaceMaterial.WOOD
        val concreteMat = com.example.game.world.SurfaceMaterial.CONCRETE
        assertTrue(woodMat.penetrationResistance < concreteMat.penetrationResistance)

        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "vardheim", mode = GameMode.CONQUEST, botCountPerTeam = 2, playerPrimaryId = "lee_enfield"),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        // Build a synthetic timber barrier between player and an enemy soldier
        sim.structures.clear()
        sim.structures += com.example.game.core.StructureState(
            id = "test_timber_wall",
            style = BuildingArchStyle.NORDIC_WOOD_CABIN,
            position = Vec3(0f, sim.map.terrainHeightAt(0f, 10f), 10f),
            size = Vec3(8f, 4f, 4f),
            rotationDeg = 0f,
            destructible = false
        )
        val enemy = sim.soldiers.first { it.team == 1 }
        val ey = sim.surfaceHeightAt(0f, 14f)
        enemy.position.set(0f, ey, 14f)
        enemy.hp = 100f
        enemy.alive = true
        enemy.isDowned = false

        val py = sim.surfaceHeightAt(0f, 5f)
        sim.player.position.set(0f, py, 5f)
        sim.player.yawDeg = 0f
        sim.player.pitchDeg = 0f
        sim.input.adsHeld = true
        sim.player.isAds = true
        sim.player.adsBlend = 1f
        sim.input.firing = true
        repeat(6) { sim.step(0.02f) }
        sim.input.firing = false
        repeat(15) { sim.step(0.02f) }
        assertTrue("High-penetration rifle bullet should penetrate timber fort and damage enemy (hp=${enemy.hp})", enemy.hp < 100f)

        // Now place a thick stone/concrete pillbox in front and reset enemy HP
        sim.structures.clear()
        sim.structures += com.example.game.core.StructureState(
            id = "test_concrete_bunker",
            style = BuildingArchStyle.CONCRETE_PILLBOX,
            position = Vec3(0f, sim.map.terrainHeightAt(0f, 10f), 10f),
            size = Vec3(8f, 4f, 4f),
            rotationDeg = 0f,
            destructible = false
        )
        enemy.hp = 100f
        enemy.alive = true
        sim.player.fireCooldownSec = 0f
        sim.input.firing = true
        repeat(4) { sim.step(0.02f) }
        sim.input.firing = false
        repeat(15) { sim.step(0.02f) }
        assertEquals("Concrete bunker must stop rifle rounds cleanly", 100f, enemy.hp, 0.01f)
        sound.shutdown()
    }

    @Test
    fun `phase1 bot vision cone enforces FOV, proximity sense, and memory decay`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "iron_meadow", mode = GameMode.CONQUEST, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()
        val bot = sim.soldiers.first { !it.isPlayer && it.team == 0 }
        val enemy = sim.soldiers.first { it.team == 1 }
        // Move all other enemies far away
        for (s in sim.soldiers) {
            if (s.team == 1 && s.id != enemy.id) {
                s.position.set(500f, sim.surfaceHeightAt(500f, 500f), 500f)
            }
        }

        // Place enemy 20m directly BEHIND bot (outside 130 deg vision cone and beyond 4.5m proximity)
        val by = sim.surfaceHeightAt(0f, 0f)
        bot.position.set(0f, by, 0f)
        bot.yawDeg = 0f // facing +Z
        bot.aiThinkTimer = 0f
        bot.aiTargetEnemyId = -1
        bot.aiLastKnownEnemyTimer = 0f
        enemy.position.set(0f, sim.surfaceHeightAt(0f, -20f), -20f)
        sim.step(0.03f)
        assertEquals("Enemy 20m behind bot must not be detected outside vision cone", -1, bot.aiTargetEnemyId)

        // Move enemy 20m IN FRONT of bot inside vision cone -> bot acquires target and sets memory
        enemy.position.set(0f, sim.surfaceHeightAt(0f, 20f), 20f)
        bot.aiThinkTimer = 0f
        sim.step(0.03f)
        assertEquals("Enemy in front inside cone must be acquired", enemy.id, bot.aiTargetEnemyId)
        assertTrue("Last known enemy memory timer must populate", bot.aiLastKnownEnemyTimer > 1.0f)

        // Close proximity sense (< 4.5m) detects unoccluded enemy even behind bot
        bot.aiTargetEnemyId = -1
        bot.aiLastKnownEnemyTimer = 0f
        enemy.position.set(0f, sim.surfaceHeightAt(0f, -3f), -3f)
        bot.aiThinkTimer = 0f
        sim.step(0.03f)
        assertEquals("Close proximity <= 4.5m must detect unoccluded enemy", enemy.id, bot.aiTargetEnemyId)
        sound.shutdown()
    }

    @Test
    fun `phase1 bot in armed ground vehicle rotates turret, fires at visible enemy, and stops when out of ammo`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "iron_meadow", mode = GameMode.CONQUEST, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()
        val tank = sim.vehicles.first { it.spec.category.isTank() }
        val bot = sim.soldiers.first { !it.isPlayer && it.team == 0 }
        val enemy = sim.soldiers.first { it.team == 1 }

        val ty = sim.surfaceHeightAt(0f, 0f)
        tank.position.set(0f, ty, 0f)
        tank.yawDeg = 0f
        tank.turretYawDeg = 0f
        tank.reloadTimer = 0f
        tank.ammo = 5
        sim.enterVehicle(bot, tank)

        // Place enemy 25m to the East (+X = 90 deg)
        enemy.position.set(25f, sim.surfaceHeightAt(25f, 0f), 0f)
        enemy.alive = true
        enemy.isDowned = false

        val ammoBefore = tank.ammo
        repeat(45) { sim.step(0.04f) }
        assertTrue("Tank turret should rotate toward enemy at 90 deg (turretYaw=${tank.turretYawDeg})", tank.turretYawDeg in 55f..125f)
        assertTrue("Bot gunner should fire tank weapon and consume ammo", tank.ammo < ammoBefore)

        // Deplete ammo and verify bot cannot fire phantom shells
        tank.ammo = 0
        tank.reloadTimer = 0f
        sim.projectiles.forEach { it.active = false }
        repeat(20) { sim.step(0.04f) }
        assertEquals(0, tank.ammo)
        assertFalse("Empty tank must not spawn vehicle shells", sim.projectiles.any { it.active && it.weaponId == tank.spec.id })
        sound.shutdown()
    }

    @Test
    fun `phase1 weapon specializations and vehicle kits wire through simulation and renderer cache`() {
        // Tier exclusivity in WeaponCatalog
        val s1 = WeaponCatalog.toggleSpecialization(emptySet(), "spec_quick_aim")
        val s2 = WeaponCatalog.toggleSpecialization(s1, "spec_polished_action") // same tier 1 -> replaces spec_quick_aim
        assertEquals(setOf("spec_polished_action"), s2)
        val s3 = WeaponCatalog.toggleSpecialization(s2, "spec_extended_mag") // tier 3 -> both remain
        assertEquals(setOf("spec_polished_action", "spec_extended_mag"), s3)

        // Applied inside GameSimulation
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(
                mapId = "vardheim",
                playerClass = CombatClass.ASSAULT,
                playerPrimaryId = "stg_44",
                weaponSpecializations = mapOf("stg_44" to setOf("spec_quick_aim", "spec_light_bolt", "spec_extended_mag")),
                vehicleCustomizations = mapOf(
                    "sherman_m4" to com.example.game.core.VehicleCustomizationConfig(
                        paintId = VehiclePaint.WINTER_CAMO.id,
                        wearLevel = 0.75f,
                        exteriorKitIndex = 2
                    )
                )
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        val baseStg = WeaponCatalog.byId("stg_44")
        val effStg = sim.player.currentEffectiveWeapon()
        assertTrue("Extended mag specialization must increase magSize", effStg.magSize > baseStg.magSize)
        assertEquals(effStg.magSize, sim.player.magAmmo)
        assertTrue("Light bolt specialization must boost RPM", effStg.rpm > baseStg.rpm)

        // Vehicle kit geometry differentiation + quantized cache key
        val sherman = VehicleCatalog.byId("sherman_m4")
        val kit0 = LowPolyModels.buildVehicleSet(sherman, 0.4f, 0.4f, 0.3f, wearLevel = 0.1f, exteriorKitIndex = 0)
        val kit2 = LowPolyModels.buildVehicleSet(sherman, 0.4f, 0.4f, 0.3f, wearLevel = 0.8f, exteriorKitIndex = 2)
        assertTrue("Kit 2 armor + stowage must add geometry over Kit 0", kit2.hull.vertexCount > kit0.hull.vertexCount)

        val keyA = com.example.game.render.FrontlineGLRenderer.vehicleCacheKey("sherman_m4", "winter", 0.74f, 2)
        val keyB = com.example.game.render.FrontlineGLRenderer.vehicleCacheKey("sherman_m4", "winter", 0.76f, 2)
        assertEquals("Quantized wear cache keys must coalesce nearby slider values", keyA, keyB)
        sound.shutdown()
    }

    @Test
    fun `phase1 HUD presets, floating joystick clamping, safe gyro input, and immutable HudSnapshot work cleanly`() {
        val p2 = com.example.game.ui.resolveHudLayout(GameSettings(fingerLayoutPreset = 2, hudButtonSpacing = 1.0f))
        val p3 = com.example.game.ui.resolveHudLayout(GameSettings(fingerLayoutPreset = 3, hudButtonSpacing = 1.25f))
        val p4 = com.example.game.ui.resolveHudLayout(GameSettings(fingerLayoutPreset = 4, hudButtonSpacing = 0.75f))
        assertFalse(p2.hasClawTopLeftFire)
        assertTrue(p3.hasClawTopLeftFire && !p3.hasClawTopRightAds)
        assertTrue(p4.hasClawTopLeftFire && p4.hasClawTopRightAds)
        assertTrue(p3.buttonSpacingDp > p2.buttonSpacingDp && p4.buttonSpacingDp < p2.buttonSpacingDp)

        val (mx, my) = com.example.game.ui.computeJoystickMove(200f, -150f, 95f)
        assertEquals(1f, mx, 0.001f)
        assertEquals(1f, my, 0.001f)

        val context = ApplicationProvider.getApplicationContext<Context>()
        // Must not crash when checking gyroscope availability in Robolectric / sensorless devices
        com.example.game.ui.hasGyroscopeSensor(context)

        val input = com.example.game.core.PlayerInputState()
        com.example.game.ui.applyGyroDelta(0.005f, 0.005f, 0.016f, 1.0f, input)
        assertEquals(0f, input.lookDeltaX, 0.0001f)
        com.example.game.ui.applyGyroDelta(0.5f, -0.8f, 0.02f, 1.0f, input)
        assertTrue("Gyro rotation should accumulate look deltas above deadzone", input.lookDeltaX != 0f && input.lookDeltaY != 0f)
    }

    @Test
    fun `phase2 soldier animator adds pelvis weight shift, sprint cadence, breathing, and zero-alloc parity`() {
        val walkPose = SoldierAnimator.computePose(
            pitchDeg = 5f, walkPhase = 1.4f, speedRatio = 0.85f, breathOffset = 0.01f,
            crouchBlend = 0f, sprintBlend = 0f, adsBlend = 0f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0f, hitFlashTimer = 0f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.STG_STYLE
        )
        assertTrue("Walking stride must shift pelvis laterally", kotlin.math.abs(walkPose.pelvisRollDeg) > 0.5f)
        assertTrue("Chest roll must counter-balance pelvis weight shift", walkPose.chestRollDeg * walkPose.pelvisRollDeg < 0f)

        val sprintPose = SoldierAnimator.computePose(
            pitchDeg = 0f, walkPhase = 1.1f, speedRatio = 1.2f, breathOffset = 0f,
            crouchBlend = 0f, sprintBlend = 1.0f, adsBlend = 0f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0f, hitFlashTimer = 0f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.GARAND
        )
        assertTrue("Sprint cadence must shift pelvis forward slightly", sprintPose.pelvisZ > 0f)

        // Verify computePoseInto parity with computePose across stance permutations
        val reusable = MutableSoldierPose()
        SoldierAnimator.computePoseInto(
            pitchDeg = 0f, walkPhase = 1.1f, speedRatio = 1.2f, breathOffset = 0f,
            crouchBlend = 0f, sprintBlend = 1.0f, adsBlend = 0f, jumpAirBlend = 0f,
            landAnimTimer = 0f, fireAnimTimer = 0f, meleeAnimTimer = 0f, throwAnimTimer = 0f,
            switchAnimTimer = 0f, boltCycleTimer = 0f, hitFlashTimer = 0f,
            reloadProgress = 0f, isTacticalReload = false, isDowned = false,
            alive = true, deathAnimTimer = 0f, deathRollDir = 1f, weaponStyle = WeaponMeshStyle.GARAND,
            out = reusable
        )
        assertEquals(sprintPose, reusable.toImmutable())
    }

    @Test
    fun `phase2 premium soldiers, first-person arms, and detailed weapons build valid finite geometry`() {
        for (faction in Faction.entries) {
            for (combatClass in CombatClass.entries) {
                val hi = LowPolyModels.buildSoldierSet(faction, 0, 0, 0, 0, highDetail = true, combatClass = combatClass)
                assertTrue(hi.pelvis.vertexCount > 0 && hi.chest.vertexCount > 0 && hi.head.vertexCount > 0)
                assertTrue(hi.helmet.vertexCount > 0 && hi.forearmLeft.vertexCount > 0 && hi.shinRight.vertexCount > 0)
            }
            val arms = LowPolyModels.buildFirstPersonArms(faction, 1)
            assertTrue("First-person left arm must have wrist/hand geometry", arms.leftArm.vertexCount > 40)
            assertTrue("First-person right arm must have wrist/hand geometry", arms.rightArm.vertexCount > 40)
        }

        val weaponIds = listOf("stg_44", "m1_garand", "mg42", "kar98k", "webley_mk6", "panzerfaust", "bren_mk2", "combat_knife")
        for (id in weaponIds) {
            val spec = WeaponCatalog.byId(id)
            val wSet = LowPolyModels.buildWeaponSet(spec, 0.24f, 0.25f, 0.27f, OpticType.ZF4_3X)
            assertTrue("Weapon $id body must have detailed geometry", wSet.body.vertexCount >= 36)
        }
    }

    @Test
    fun `phase2 vehicles, architecture, trees, fortifications, and sky water meshes build cleanly`() {
        val vehicleIds = listOf("sherman_m4", "panzer_iv", "spitfire_mk5", "mosquito_fb", "ketter_moto", "sdkfz_251", "m3_halftrack", "willys_jeep", "lcvp_boat", "at_pak40")
        for (id in vehicleIds) {
            val spec = VehicleCatalog.byId(id)
            val vSet = LowPolyModels.buildVehicleSet(spec, 0.35f, 0.38f, 0.30f, wearLevel = 0.4f, exteriorKitIndex = 1)
            assertTrue("Vehicle $id hull must have detailed multi-part mesh", vSet.hull.vertexCount > 36)
            if (id == "ketter_moto") {
                assertEquals("Motorcycle wheels must stay centered inline", 0f, vSet.wheelOffsetX, 0.001f)
            }
        }

        val sky = LowPolyWorldModels.buildSkyDomeMesh(
            0.2f, 0.4f, 0.7f, 0.7f, 0.75f, 0.8f,
            sunDir = Vec3(0.55f, 0.75f, 0.35f), sunR = 1.0f, sunG = 0.9f, sunB = 0.7f
        )
        assertTrue(sky.vertexCount > 100)

        val meridian = MapCatalog.byId("meridian")
        val terrain = LowPolyWorldModels.buildTerrainMesh(meridian, gridStep = 24)
        assertTrue(terrain.vertexCount > 200)

        for (style in BuildingArchStyle.entries) {
            val intact = LowPolyWorldModels.buildStructureMesh(style, 10f, 7f, 10f, damaged = false)
            val ruined = LowPolyWorldModels.buildStructureMesh(style, 10f, 7f, 10f, damaged = true)
            assertTrue("Structure $style intact must be populated", intact.vertexCount > 24)
            assertTrue("Structure $style ruined must be populated", ruined.vertexCount > 24)
        }
        for (ts in TreeStyle.entries) {
            assertTrue(LowPolyWorldModels.buildTreeMesh(ts, highDetail = true).vertexCount > 40)
            assertTrue(LowPolyWorldModels.buildTreeMesh(ts, highDetail = false).vertexCount > 20)
        }
        for (fk in FortificationKind.entries) {
            assertTrue(LowPolyWorldModels.buildFortificationMesh(fk).vertexCount > 24)
        }
        for (mp in MapPropType.entries) {
            assertTrue(LowPolyWorldModels.buildPropMesh(mp, meridian).vertexCount > 18)
        }
    }

    @Test
    fun `phase3 vertex shader is strict GLSL ES 1_00 and meridian scene covers all combat elements within particle bounds`() {
        val shader = com.example.game.render.ShaderProgram()
        assertFalse(
            "GLSL ES 1.00 vertex shader must not use mat3(mat4) constructor",
            shader.vertexShaderCode.contains("mat3(")
        )
        assertTrue(
            "Vertex shader must transform normals via mat4 * vec4(aNormal, 0.0)",
            shader.vertexShaderCode.contains("uModelMatrix * vec4(aNormal, 0.0)")
        )

        val sound = SoundEngine()
        val settings = GameSettings(graphicsProfile = GraphicsProfile.LOW)
        val sim = GameSimulation(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.CONQUEST,
                difficulty = BotDifficulty.NORMAL,
                botCountPerTeam = 6,
                playerClass = CombatClass.ASSAULT
            ),
            sound,
            settings
        )

        // Meridian scene checklist: 2F building, bridge over river, vegetation, props, tank, plane
        val town = sim.structures.first { it.id == "m_town_1" }
        val layout = InteriorWorldSystem.getLayout(town.style, town.size.x, town.size.y, town.size.z)
        assertNotNull("Meridian townhouse must have multi-floor interior layout", layout)
        assertNotNull("Meridian townhouse must include 2F staircase", layout!!.stair)
        assertTrue(sim.structures.any { it.style == BuildingArchStyle.BRIDGE_SPAN })
        assertTrue("Meridian must populate trees", sim.treePositions.isNotEmpty())
        assertTrue("Meridian must populate props", sim.mapProps.isNotEmpty())

        // Walk -> Crouch -> Prone stance transitions
        sim.input.crouchToggled = true
        repeat(10) { sim.step(0.03f) }
        assertEquals(com.example.game.core.SoldierStance.CROUCH, sim.player.stance)
        sim.input.proneToggled = true
        repeat(12) { sim.step(0.03f) }
        assertEquals(com.example.game.core.SoldierStance.PRONE, sim.player.stance)

        // Multi-stage explosion + smoke + dust particles bounded by profile cap
        sim.spawnMultiStageExplosion(Vec3(0f, 2f, 0f), power = 1.2f, isSmokeOnly = false)
        sim.spawnMultiStageExplosion(Vec3(4f, 2f, 4f), power = 1.0f, isSmokeOnly = true)
        val activeParticles = sim.particles.count { it.active }
        assertTrue("Explosion & smoke must activate particles", activeParticles > 8)
        assertTrue(
            "Active particles ($activeParticles) must stay within profile limit (${settings.graphicsProfile.maxParticles})",
            activeParticles <= settings.graphicsProfile.maxParticles
        )

        // Renderer releaseMatchResources & clearCaches execute safely without GL errors
        val renderer = com.example.game.render.FrontlineGLRenderer({}, {}, {})
        renderer.simulation = sim
        renderer.releaseMatchResources()
        renderer.clearCaches()
        assertEquals(0, renderer.glErrorCount)
        sound.shutdown()
    }

    @Test
    fun `phase4 tank vs tank targeting, fire bailout, and assault anti-armor AI work cleanly`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "iron_meadow", mode = GameMode.CONQUEST, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()

        val tanks = sim.vehicles.filter { it.spec.category.isTank() }
        assertTrue("Iron Meadow should have at least 2 tanks", tanks.size >= 2)
        val allyTank = tanks[0]
        val enemyTank = tanks[1]
        val allyBot = sim.soldiers.first { !it.isPlayer && it.team == 0 }

        allyTank.position.set(0f, sim.surfaceHeightAt(0f, 0f), 0f)
        allyTank.yawDeg = 0f
        allyTank.turretYawDeg = 0f
        allyTank.reloadTimer = 0f
        allyTank.ammo = 6
        sim.enterVehicle(allyBot, allyTank)

        enemyTank.team = 1
        enemyTank.alive = true
        enemyTank.position.set(32f, sim.surfaceHeightAt(32f, 0f), 0f)

        val ammoBefore = allyTank.ammo
        repeat(45) { sim.step(0.04f) }
        assertTrue("Allied tank turret should track enemy tank at 90 deg", allyTank.turretYawDeg in 55f..125f)
        assertTrue("Allied tank gunner should engage enemy tank", allyTank.ammo < ammoBefore)

        // Critical burning vehicle forces bot crew to bail out
        allyTank.onFire = true
        allyTank.hp = allyTank.spec.maxHp * 0.12f
        sim.step(0.04f)
        assertEquals("Bot must bail out of critically burning tank", -1, allyBot.inVehicleId)

        // Assault bot spots enemy tank in front and fires Panzerfaust
        allyBot.alive = true
        allyBot.combatClass = CombatClass.ASSAULT
        allyBot.gadgetCharges = 2
        allyBot.fireCooldownSec = 0f
        allyBot.position.set(14f, sim.surfaceHeightAt(14f, 0f), 0f)
        allyBot.yawDeg = 90f
        allyBot.aiThinkTimer = 0f
        val chargesBefore = allyBot.gadgetCharges
        repeat(15) { sim.step(0.04f) }
        assertTrue("Assault bot must spend AT gadget charge against enemy tank", allyBot.gadgetCharges < chargesBefore)
        assertTrue(sim.projectiles.any { it.weaponId == "panzerfaust" })
        sound.shutdown()
    }

    @Test
    fun `phase4 tactical fortifications, multi-stage vehicle destruction, and HUD telemetry integrate cleanly`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "vardheim", mode = GameMode.CONQUEST, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.MEDIUM)
        )

        // Built MED_STATION heals friendly soldier; AMMO_STATION restores reserve ammo & gadgets
        val medSpot = com.example.game.core.FortificationState(
            id = "test_med", kind = FortificationKind.MED_STATION,
            position = Vec3(sim.player.position.x + 1f, sim.player.position.y, sim.player.position.z),
            rotationDeg = 0f, builtProgress = 1f, hp = 200f, ownerTeam = 0
        )
        val ammoSpot = com.example.game.core.FortificationState(
            id = "test_ammo", kind = FortificationKind.AMMO_STATION,
            position = Vec3(sim.player.position.x + 1.5f, sim.player.position.y, sim.player.position.z),
            rotationDeg = 0f, builtProgress = 1f, hp = 200f, ownerTeam = 0
        )
        sim.fortifications += medSpot
        sim.fortifications += ammoSpot

        sim.player.hp = 45f
        sim.player.reserveAmmo = 10
        sim.player.gadgetCharges = 0
        repeat(35) { sim.step(0.04f) }
        assertTrue("Built MED_STATION must heal nearby ally", sim.player.hp > 60f)
        assertTrue("Built AMMO_STATION must resupply ammo & gadget charges", sim.player.reserveAmmo > 10 && sim.player.gadgetCharges > 0)

        // Vehicle destruction creates multi-stage explosion + bounded crater + player armor hitmarker
        val enemyTank = sim.vehicles.first { it.spec.category.isTank() }
        enemyTank.team = 1
        enemyTank.hp = 10f
        sim.craters.clear()
        sim.damageVehicle(enemyTank, 80f, sim.player.id, "panzerfaust")
        assertFalse("Lethal damage must destroy vehicle", enemyTank.alive)
        assertTrue("Destroying vehicle must create a ground crater", sim.craters.isNotEmpty())
        assertTrue("Destroying vehicle must spawn multi-stage fireball/smoke", sim.particles.any { it.active && it.kind == ParticleKind.FIREBALL })

        // Objective capture & HUD telemetry verification
        val obj = sim.objectives.first { it.activeInSector }
        sim.player.position.copyFrom(obj.position)
        val hud = sim.buildHudSnapshot()
        assertTrue("HUD armor hitmarker flag should reflect vehicle hit", hud.hitmarkerArmor)
        assertEquals(obj.code, hud.activeObjectiveCode)
        assertEquals(sim.player.gadgetCharges, hud.gadgetCharges)
        assertTrue("Destroying enemy tank must increment player vehiclesDestroyed", hud.playerVehiclesDestroyed >= 1)
        sound.shutdown()
    }

    @Test
    fun `phase5 progression catalog, war bonds economy, and repository persistence preserve customizations`() {
        // Rank titles and 7 localized medals exist for ES & EN
        assertEquals("Recluta", ProgressionCatalog.rankTitle(1, AppLanguage.ES))
        assertEquals("Recruit", ProgressionCatalog.rankTitle(1, AppLanguage.EN))
        assertEquals(7, ProgressionCatalog.medals.size)
        for (medal in ProgressionCatalog.medals) {
            assertEquals(medal, ProgressionCatalog.medalById(medal.id))
            assertTrue(medal.title(AppLanguage.ES).isNotBlank())
            assertTrue(medal.desc(AppLanguage.EN).isNotBlank())
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = FrontlineDatabase.getInstance(context)
        val repo = FrontlineRepository(context)
        kotlinx.coroutines.runBlocking {
            repo.ensureInitialized()
            val initProfile = db.dao().getProfile()!!
            assertEquals(1, initProfile.rank)
            assertEquals(4, db.dao().getSoldiers().size)

            // Save custom vehicle paint & exterior kit before match
            repo.saveVehicleCustomization(
                VehicleCustomizationEntity(
                    vehicleId = "sherman_m4",
                    vehicleXp = 100L,
                    paintId = VehiclePaint.WINTER_CAMO.id,
                    wearLevel = 0.72f,
                    exteriorKitIndex = 2
                )
            )

            // Record match victory destroying enemy tank in campaign mission
            repo.recordMatchResult(
                mapId = "meridian",
                modeId = GameMode.CONQUEST.id,
                combatClass = CombatClass.ASSAULT,
                weaponId = "stg_44",
                vehicleId = "sherman_m4",
                victory = true,
                kills = 12,
                deaths = 2,
                assists = 3,
                revives = 4,
                captures = 2,
                vehiclesDestroyed = 2,
                score = 900,
                campaignMissionId = "m_uk_1"
            )

            val afterProfile = db.dao().getProfile()!!
            assertTrue("Rank must increase after 1150 XP earned", afterProfile.rank >= 3)
            assertEquals(2, afterProfile.vehiclesDestroyed)
            assertTrue("m_uk_1" in afterProfile.completedMissions())
            assertTrue("medal_tank_hunter" in afterProfile.earnedMedals())
            assertTrue("medal_campaign_hero" in afterProfile.earnedMedals())
            assertTrue("medal_marksman" in afterProfile.earnedMedals())

            val shermanAfter = db.dao().getVehicleCustomization("sherman_m4")!!
            assertEquals("Existing vehicle paint must not be wiped", VehiclePaint.WINTER_CAMO.id, shermanAfter.paintId)
            assertEquals("Existing vehicle exterior kit must not be wiped", 2, shermanAfter.exteriorKitIndex)
            assertTrue("Vehicle XP must accumulate", shermanAfter.vehicleXp > 100L)

            // War Bonds unlock gating: reject overpriced unlock, allow affordable unlock
            val tooExpensive = repo.unlockWeapon("mg42", 999_999)
            assertFalse("Should reject unlock exceeding War Bonds", tooExpensive)
            val affordable = repo.unlockWeapon("mp40_custom", 200)
            assertTrue("Should unlock affordable weapon", affordable)
            assertTrue("mp40_custom" in db.dao().getProfile()!!.unlockedWeapons())
        }
    }

    @Test
    fun `phase6 combat assists, active smoke concealment, and tactical scoreboard populate cleanly`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "iron_meadow", mode = GameMode.CONQUEST, botCountPerTeam = 3),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()

        // 1. Damage assist: player wounds enemy, ally finishes with headshot -> player gets assist + scoreboard reflects it
        val ally = sim.soldiers.first { !it.isPlayer && it.team == 0 }
        val enemy = sim.soldiers.first { it.team == 1 }
        sim.applyDamage(enemy, 45f, sim.player.id, "StG-44", false)
        assertTrue(enemy.alive)
        sim.applyDamage(enemy, 150f, ally.id, "M1 Garand", true)
        assertFalse(enemy.alive)
        assertEquals("Player must receive assist credit", 1, sim.player.assists)

        val hud = sim.buildHudSnapshot()
        assertEquals(1, hud.playerAssists)
        assertTrue("Scoreboard must include player row with 1 assist", hud.scoreboard.any { it.isPlayer && it.assists == 1 })

        // 2. Smoke cloud blocks line-of-sight between two clear points, then clears after expiration
        val from = Vec3(0f, sim.surfaceHeightAt(0f, 0f) + 1.6f, -10f)
        val to = Vec3(0f, sim.surfaceHeightAt(0f, 0f) + 1.6f, 10f)
        assertTrue("Clear terrain must initially have LOS", sim.hasClearLineOfSight(from, to))

        sim.smokeClouds += com.example.game.core.SmokeCloudState(
            position = Vec3(0f, sim.surfaceHeightAt(0f, 0f), 0f),
            radius = 7.5f,
            lifeSec = 1.0f
        )
        assertFalse("Active smoke cloud must block AI line-of-sight", sim.hasClearLineOfSight(from, to))
        repeat(30) { sim.step(0.04f) }
        assertTrue("Smoke cloud should expire after its duration", sim.smokeClouds.isEmpty())
        assertTrue("LOS must restore after smoke dissipates", sim.hasClearLineOfSight(from, to))
        sound.shutdown()
    }

    @Test
    fun `phase6 frontlines tug of war, final stand elimination, and firing range training behave distinctly`() {
        val sound = SoundEngine()

        // 1. Frontlines starts at midpoint and advances toward enemy base on capture
        val frontSim = GameSimulation(
            MatchConfig(mapId = "vardheim", mode = GameMode.FRONTLINES, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        val activeBefore = frontSim.objectives.count { it.activeInSector }
        assertEquals("Frontlines must activate only 1 contested sector at a time", 1, activeBefore)
        val initialIdx = frontSim.activeFrontlineIdx
        val contested = frontSim.objectives[initialIdx]
        assertEquals(-1, contested.ownerTeam)

        // Move player onto contested objective and clear Axis nearby to force capture advance
        frontSim.soldiers.filter { it.team == 1 }.forEach {
            it.alive = false
            it.respawnTimerSec = 20f
        }
        frontSim.player.position.copyFrom(contested.position)
        repeat(140) { frontSim.step(0.05f) }
        if (initialIdx < frontSim.objectives.lastIndex) {
            assertEquals("Frontlines must advance active sector index", initialIdx + 1, frontSim.activeFrontlineIdx)
            assertEquals(0, frontSim.objectives[initialIdx].ownerTeam)
            assertTrue(frontSim.objectives[frontSim.activeFrontlineIdx].activeInSector)
        }

        // 2. Final Stand eliminates team permanently when all enemies fall
        val finalSim = GameSimulation(
            MatchConfig(mapId = "blackwood", mode = GameMode.FINAL_STAND, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        finalSim.soldiers.filter { it.team == 1 }.forEach {
            it.alive = false
            it.isDowned = false
        }
        finalSim.step(0.04f)
        assertTrue("Final Stand must end when all Axis soldiers are eliminated", finalSim.matchEnded)
        assertEquals(0, finalSim.winnerTeam)

        // 3. Firing Range protects player from lethal damage & restores reserve ammo
        val rangeSim = GameSimulation(
            MatchConfig(mapId = "vardheim", mode = GameMode.CONQUEST, botCountPerTeam = 2, isTrainingRange = true),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        rangeSim.applyDamage(rangeSim.player, 500f, rangeSim.soldiers.first { it.team == 1 }.id, "Kar98k", true)
        assertTrue("Player must stay alive in Firing Range", rangeSim.player.alive)
        assertEquals(100f, rangeSim.player.hp, 0.01f)
        rangeSim.player.reserveAmmo = 0
        rangeSim.step(0.04f)
        assertTrue("Firing Range must keep player reserve ammo replenished", rangeSim.player.reserveAmmo > 0)
        sound.shutdown()
    }

    @Test
    fun `phase7 bipod mounting cuts recoil and corner lean offsets weapon fire`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "vardheim", mode = GameMode.CONQUEST, botCountPerTeam = 1, playerPrimaryId = "mg42"),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()
        val p = sim.player
        p.yawDeg = 0f
        p.pitchDeg = 0f
        p.velocity.set(0f, 0f, 0f)

        // 1. Standing LMG has no bipod and full recoil
        p.stance = com.example.game.core.SoldierStance.STANDING
        sim.step(0.04f)
        assertFalse("Standing LMG should not mount bipod", p.isBipodMounted)
        sim.tryFireWeapon(p)
        val standingRecoil = p.recoilPitch
        p.recoilPitch = 0f
        p.fireCooldownSec = 0f

        // 2. Prone LMG mounts bipod and cuts recoil significantly
        p.stance = com.example.game.core.SoldierStance.PRONE
        sim.step(0.04f)
        assertTrue("Prone LMG must mount bipod", p.isBipodMounted)
        assertTrue("HUD snapshot must report bipod mounted", sim.buildHudSnapshot().isBipodMounted)
        sim.tryFireWeapon(p)
        val proneBipodRecoil = p.recoilPitch
        assertTrue("Bipod + prone recoil ($proneBipodRecoil) must be less than half standing recoil ($standingRecoil)", proneBipodRecoil < standingRecoil * 0.5f)

        // 3. Corner lean shifts bullet spawn laterally and clears on sprint
        p.stance = com.example.game.core.SoldierStance.STANDING
        p.fireCooldownSec = 0f
        p.recoilPitch = 0f
        sim.input.leanDir = 1f
        repeat(15) { sim.step(0.04f) }
        assertTrue("Player leanAmount should converge near +1", p.leanAmount > 0.85f)
        assertTrue(sim.buildHudSnapshot().leanAmount > 0.85f)
        sim.projectiles.forEach { it.active = false }
        sim.tryFireWeapon(p)
        val leanedProj = sim.projectiles.firstOrNull { it.active && it.ownerId == p.id }
        assertNotNull("Fired projectile should exist", leanedProj)
        // At yaw=0, right vector is (-1, 0, 0), so leaning right shifts bullet origin along -X
        assertTrue("Leaning must offset projectile laterally from player center", kotlin.math.abs(leanedProj!!.position.x - p.position.x) > 0.25f)

        sim.input.sprintHeld = true
        sim.input.moveY = 1f
        repeat(15) { sim.step(0.04f) }
        assertTrue("Sprinting must cancel lean", p.leanAmount < 0.15f)
        sound.shutdown()
    }

    @Test
    fun `phase7 plane combat ai engages armor, bails out when burning, and aa tracks overhead`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "iron_meadow", mode = GameMode.CONQUEST, botCountPerTeam = 2),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()
        val ai = com.example.game.core.BotAiController()

        // 1. Allied bot pilot in Ju87/Mosquito attacks enemy tank ahead and fires/bombs
        val pilot = sim.soldiers.first { !it.isPlayer && it.team == 0 }
        val bomber = com.example.game.core.VehicleEntity(
            id = 9001,
            spec = VehicleCatalog.byId("mosquito_fb"),
            team = 0,
            position = Vec3(0f, 38f, -35f),
            yawDeg = 0f
        )
        val enemyTank = com.example.game.core.VehicleEntity(
            id = 9002,
            spec = VehicleCatalog.byId("panzer_iv"),
            team = 1,
            position = Vec3(0f, sim.surfaceHeightAt(0f, 10f), 10f),
            yawDeg = 180f
        )
        sim.vehicles.clear()
        sim.vehicles += bomber
        sim.vehicles += enemyTank
        sim.enterVehicle(pilot, bomber)

        val initialAmmo = bomber.ammo
        repeat(20) {
            ai.updateBot(sim, pilot, 0.05f)
            if (bomber.secondaryCooldown > 0f) bomber.secondaryCooldown -= 0.05f
            if (bomber.reloadTimer > 0f) bomber.reloadTimer -= 0.05f
        }
        val firedOrBombed = sim.projectiles.any { it.active && it.ownerId == pilot.id } || bomber.ammo < initialAmmo
        assertTrue("AI plane pilot must strafe or bomb aligned enemy armor", firedOrBombed)

        // Critically burning plane triggers parachute bailout
        bomber.onFire = true
        bomber.hp = bomber.spec.maxHp * 0.10f
        ai.updateBot(sim, pilot, 0.05f)
        assertEquals("Burning plane pilot must bail out", -1, pilot.inVehicleId)
        assertTrue("Pilot bailing out at altitude must deploy parachute", pilot.isParachuting)

        // 2. AA Flak38 manned by Axis bot elevates above 28 deg to track overhead plane
        val aaGunner = sim.soldiers.first { it.team == 1 }
        val aaGun = com.example.game.core.VehicleEntity(
            id = 9003,
            spec = VehicleCatalog.byId("aa_flak38"),
            team = 1,
            position = Vec3(0f, sim.surfaceHeightAt(0f, 0f), 0f),
            yawDeg = 0f
        )
        bomber.position.set(0f, aaGun.position.y + 52f, 25f)
        bomber.onFire = false
        bomber.hp = bomber.spec.maxHp
        sim.vehicles.clear()
        sim.vehicles += aaGun
        sim.vehicles += bomber
        sim.enterVehicle(aaGunner, aaGun)

        repeat(45) {
            ai.updateBot(sim, aaGunner, 0.05f)
            if (aaGun.secondaryCooldown > 0f) aaGun.secondaryCooldown -= 0.05f
        }
        assertTrue("AA gun must elevate above 30 deg toward overhead plane (was ${aaGun.barrelPitchDeg})", aaGun.barrelPitchDeg > 30f)
        sound.shutdown()
    }

    @Test
    fun `phase8 fuel barrels detonate on impact and chain-react to nearby barrels and enemies`() {
        val sound = SoundEngine()
        val sim = GameSimulation(
            MatchConfig(mapId = "iron_meadow", mode = GameMode.CONQUEST, botCountPerTeam = 2, playerPrimaryId = "stg_44"),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        sim.structures.clear()
        sim.mapProps.clear()
        sim.craters.clear()

        val p = sim.player
        val py = sim.surfaceHeightAt(0f, 0f)
        p.position.set(0f, py, 0f)
        p.yawDeg = 0f
        p.pitchDeg = -4f
        sim.input.adsHeld = true
        p.isAds = true

        val b1Y = sim.surfaceHeightAt(0f, 8f)
        val b2Y = sim.surfaceHeightAt(0f, 11.5f)
        sim.mapProps += com.example.game.core.MapPropInstance(MapPropType.FUEL_BARREL, Vec3(0f, b1Y, 8f), 0f, 1.0f)
        sim.mapProps += com.example.game.core.MapPropInstance(MapPropType.FUEL_BARREL, Vec3(0f, b2Y, 11.5f), 0f, 1.0f)

        val enemy = sim.soldiers.first { it.team == 1 }
        enemy.position.set(0f, sim.surfaceHeightAt(0f, 14f), 14f)
        enemy.hp = 100f
        enemy.alive = true
        enemy.isDowned = false

        sim.input.firing = true
        repeat(6) { sim.step(0.02f) }
        sim.input.firing = false
        repeat(15) { sim.step(0.02f) }

        assertTrue("Both fuel barrels must detonate in chain reaction", sim.mapProps.none { it.type == MapPropType.FUEL_BARREL })
        assertTrue("Fuel barrel blasts must create craters", sim.craters.size >= 2)
        assertTrue("Enemy near second fuel barrel must suffer blast damage (hp=${enemy.hp})", enemy.hp < 100f || !enemy.alive)
        sound.shutdown()
    }

    @Test
    fun `phase8 spot ping marks enemy, killstreaks reward bonus score, and operation day briefing initializes`() {
        val sound = SoundEngine()
        val opSim = GameSimulation(
            MatchConfig(
                mapId = "meridian",
                mode = GameMode.BREAKTHROUGH,
                botCountPerTeam = 3,
                operationTitle = "Fuego en Normandía",
                operationDay = 2,
                operationCarryTickets = 40
            ),
            sound,
            GameSettings(graphicsProfile = GraphicsProfile.LOW)
        )
        assertEquals(280, opSim.alliesTickets)
        assertTrue(opSim.radioAlertEn?.contains("DAY 2") == true)

        opSim.structures.clear()
        val p = opSim.player
        p.position.set(0f, opSim.surfaceHeightAt(0f, 0f), 0f)
        p.yawDeg = 0f
        p.pitchDeg = 0f

        val enemies = opSim.soldiers.filter { it.team == 1 }.take(3)
        enemies[0].position.set(0f, opSim.surfaceHeightAt(0f, 18f), 18f)
        enemies[0].spottedTimer = 0f

        opSim.input.pingPressed = true
        opSim.step(0.04f)
        assertTrue("Spot ping must mark forward enemy", enemies[0].spottedTimer > 5f)
        assertTrue("First spot must award score", p.score >= 25)

        // Trigger 3 consecutive headshot kills within multi-kill window -> streak 3 + multi-kill bonus
        val scoreBeforeKills = p.score
        enemies.forEach { e ->
            e.alive = true
            e.isDowned = false
            e.hp = 10f
            opSim.applyDamage(e, 100f, p.id, "StG-44", true)
        }
        assertEquals(3, opSim.playerKillstreak)
        assertEquals(3, opSim.bestPlayerKillstreak)
        assertEquals(3, opSim.buildHudSnapshot().playerKillstreak)
        assertEquals(3, opSim.buildHudSnapshot().bestKillstreak)
        // 3 headshots (390) + double kill (35) + triple kill (55) = 480 bonus above scoreBeforeKills
        assertTrue("Multi-kill and streak bonuses must stack cleanly", p.score >= scoreBeforeKills + 450)
        sound.shutdown()
    }
}


