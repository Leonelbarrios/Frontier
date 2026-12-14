package com.example.game.render

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.GameSimulation
import com.example.game.core.GraphicsProfile
import com.example.game.core.HudSnapshot
import com.example.game.core.MapPropType
import com.example.game.core.ParticleKind
import com.example.game.core.SoldierEntity
import com.example.game.core.SoldierStance
import com.example.game.core.Vec3
import com.example.game.save.GameSettings
import com.example.game.vehicles.VehicleCatalog
import com.example.game.vehicles.VehiclePaint
import com.example.game.weapons.OpticType
import com.example.game.weapons.WeaponCatalog
import com.example.game.weapons.WeaponFinish
import com.example.game.weapons.WeaponMeshStyle
import com.example.game.world.BuildingArchStyle
import com.example.game.world.FortificationKind
import com.example.game.world.MapDefinition
import com.example.game.world.WeatherType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RenderSceneMode {
    MAIN_MENU_DIORAMA,
    COMPANY_VIEWER,
    ARMORY_VIEWER,
    VEHICLE_VIEWER,
    ACTIVE_MATCH
}

data class ViewerPreviewConfig(
    val faction: Faction = Faction.UK,
    val uniformStyle: Int = 0,
    val helmetStyle: Int = 0,
    val facePaint: Int = 0,
    val backpackStyle: Int = 0,
    val weaponId: String = "stg_44",
    val weaponFinish: WeaponFinish = WeaponFinish.FACTORY_BLUED,
    val weaponOptic: OpticType = OpticType.IRON_SIGHTS,
    val vehicleId: String = "sherman_m4",
    val vehiclePaint: VehiclePaint = VehiclePaint.FACTORY_OLIVE,
    val vehicleWear: Float = 0.30f,
    val vehicleExteriorKit: Int = 0,
    val yawDeg: Float = 32f,
    val pitchDeg: Float = 14f,
    val zoomDist: Float = 3.2f,
    val combatClass: com.example.game.core.CombatClass = com.example.game.core.CombatClass.ASSAULT
)

data class RenderDiagnostics(
    val fps: Int = 30,
    val frameTimeMs: Float = 16.6f,
    val usedRamMb: Long = 128L,
    val activeRenderScale: Float = 1.0f,
    val thermalThrottleRisk: Boolean = false
)

private data class LightingAtmosphere(
    val sunDir: Vec3,
    val sunR: Float, val sunG: Float, val sunB: Float,
    val skyAmbR: Float, val skyAmbG: Float, val skyAmbB: Float,
    val gndAmbR: Float, val gndAmbG: Float, val gndAmbB: Float,
    val zenithR: Float, val zenithG: Float, val zenithB: Float,
    val rimStrength: Float
)

class FrontlineGLRenderer(
    private val onHudSnapshot: (HudSnapshot) -> Unit,
    private val onDiagnostics: (RenderDiagnostics) -> Unit,
    private val onResolutionScaleAdjust: (Float) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var sceneMode: RenderSceneMode = RenderSceneMode.MAIN_MENU_DIORAMA
    @Volatile var viewerConfig: ViewerPreviewConfig = ViewerPreviewConfig()
    @Volatile var settings: GameSettings = GameSettings()
    @Volatile var thirdPersonMode: Boolean = false
    @Volatile var simulation: GameSimulation? = null
    @Volatile var eglRequestedEs3: Boolean = false
    @Volatile var glErrorCount: Int = 0
        private set
    @Volatile var lastGlErrorCode: Int = GLES20.GL_NO_ERROR
        private set

    private val shader = ShaderProgram()
    private val textureAtlas = TextureAtlas()
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val partMatrix = FloatArray(16)
    private val localMatrix = FloatArray(16)
    private val hullMatrix = FloatArray(16)
    private val turretMatrix = FloatArray(16)
    private val boneMatrices = SoldierBoneMatrices()
    private val soldierPose = MutableSoldierPose()
    private val camPosScratch = Vec3()
    private val lookAtScratch = Vec3()
    private val fwdScratch = Vec3()

    private var surfaceWidth = 1280
    private var surfaceHeight = 720
    private var aspect = 16f / 9f

    // Cached GPU meshes
    private var lastLoadedMapId: String? = null
    private var terrainMesh: GpuMesh? = null
    private var mapSkyDomeMesh: GpuMesh? = null
    private var menuSkyDomeMesh: GpuMesh? = null
    private val structureMeshesIntact = mutableMapOf<String, GpuMesh>()
    private val structureMeshesDamaged = mutableMapOf<String, GpuMesh>()
    private val fortMeshes = mutableMapOf<FortificationKind, GpuMesh>()
    private val propMeshes = mutableMapOf<MapPropType, GpuMesh>()
    private val treeMeshesHigh = mutableMapOf<TreeStyle, GpuMesh>()
    private val treeMeshesLow = mutableMapOf<TreeStyle, GpuMesh>()

    private var flagAlliesMesh: GpuMesh? = null
    private var flagAxisMesh: GpuMesh? = null
    private var flagNeutralMesh: GpuMesh? = null
    private var crateAmmoMesh: GpuMesh? = null
    private var crateMedMesh: GpuMesh? = null
    private var craterMesh: GpuMesh? = null
    private var shadowBlobMesh: GpuMesh? = null
    private var parachuteMesh: GpuMesh? = null
    private var weatherDropMesh: GpuMesh? = null
    private var dioramaGroundMesh: GpuMesh? = null
    private var dioramaWallMesh: GpuMesh? = null
    private var fxBank: LowPolyWorldModels.FxMeshBank? = null

    private val soldierMeshCache = java.util.LinkedHashMap<String, LowPolyModels.SoldierModelSet>(32, 0.75f, true)
    private val fpArmCache = java.util.LinkedHashMap<String, LowPolyModels.FirstPersonArmSet>(16, 0.75f, true)
    private val weaponMeshCache = java.util.LinkedHashMap<String, LowPolyModels.WeaponModelSet>(20, 0.75f, true)
    private val vehicleMeshCache = java.util.LinkedHashMap<String, LowPolyModels.VehicleModelSet>(16, 0.75f, true)

    private var lastFrameNs = System.nanoTime()
    private var fpsAccumFrames = 0
    private var fpsAccumTime = 0f
    private var currentFps = 30
    private var hudEmitAccum = 0f
    private var simStepAccum = 0f
    private var animClock = 0f
    private var activeResScale = 1.0f

    // First-person viewmodel look-sway inertia & breathing state (zero-alloc)
    private var lastVmYawDeg = 0f
    private var lastVmPitchDeg = 0f
    private var vmSwayX = 0f
    private var vmSwayY = 0f
    private var vmHasPrevLook = false
    private var vmLastClock = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val glVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: ""
        GpuMesh.useVaoIfSupported = eglRequestedEs3 && glVersion.contains("OpenGL ES 3.")
        clearCaches()
        shader.compile()
        textureAtlas.uploadIfNeeded()
        buildSharedMeshes()
        drainGlErrors("onSurfaceCreated")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    fun releaseMatchResources() {
        lastLoadedMapId = null
        simStepAccum = 0f
        vmHasPrevLook = false
        vmSwayX = 0f
        vmSwayY = 0f
        terrainMesh?.dispose(); terrainMesh = null
        mapSkyDomeMesh?.dispose(); mapSkyDomeMesh = null
        structureMeshesIntact.values.forEach { it.dispose() }; structureMeshesIntact.clear()
        structureMeshesDamaged.values.forEach { it.dispose() }; structureMeshesDamaged.clear()
        propMeshes.values.forEach { it.dispose() }; propMeshes.clear()
    }

    private fun drainGlErrors(stage: String) {
        var err = GLES20.glGetError()
        while (err != GLES20.GL_NO_ERROR) {
            glErrorCount++
            lastGlErrorCode = err
            android.util.Log.e("FrontlineGL", "OpenGL error at $stage: 0x${err.toString(16)}")
            err = GLES20.glGetError()
        }
    }

    internal fun clearCaches() {
        releaseMatchResources()
        shader.dispose()
        textureAtlas.dispose()
        menuSkyDomeMesh?.dispose(); menuSkyDomeMesh = null
        flagAlliesMesh?.dispose(); flagAlliesMesh = null
        flagAxisMesh?.dispose(); flagAxisMesh = null
        flagNeutralMesh?.dispose(); flagNeutralMesh = null
        crateAmmoMesh?.dispose(); crateAmmoMesh = null
        crateMedMesh?.dispose(); crateMedMesh = null
        craterMesh?.dispose(); craterMesh = null
        shadowBlobMesh?.dispose(); shadowBlobMesh = null
        parachuteMesh?.dispose(); parachuteMesh = null
        weatherDropMesh?.dispose(); weatherDropMesh = null
        dioramaGroundMesh?.dispose(); dioramaGroundMesh = null
        dioramaWallMesh?.dispose(); dioramaWallMesh = null
        fxBank?.let {
            it.fireball.dispose(); it.smokePuff.dispose(); it.sparkStreak.dispose()
            it.debrisShard.dispose(); it.brassCasing.dispose(); it.muzzleFlash.dispose()
            it.shockwaveRing.dispose(); it.tracer.dispose()
        }
        fxBank = null
        fortMeshes.values.forEach { it.dispose() }; fortMeshes.clear()
        treeMeshesHigh.values.forEach { it.dispose() }; treeMeshesHigh.clear()
        treeMeshesLow.values.forEach { it.dispose() }; treeMeshesLow.clear()
        soldierMeshCache.values.forEach { it.dispose() }; soldierMeshCache.clear()
        fpArmCache.values.forEach { it.dispose() }; fpArmCache.clear()
        weaponMeshCache.values.forEach { it.dispose() }; weaponMeshCache.clear()
        vehicleMeshCache.values.forEach { it.dispose() }; vehicleMeshCache.clear()
    }

    private fun buildSharedMeshes() {
        for (style in TreeStyle.entries) {
            treeMeshesHigh[style] = LowPolyWorldModels.buildTreeMesh(style, highDetail = true)
            treeMeshesLow[style] = LowPolyWorldModels.buildTreeMesh(style, highDetail = false)
        }
        flagAlliesMesh = LowPolyWorldModels.buildFlagPole(0.28f, 0.65f, 0.92f)
        flagAxisMesh = LowPolyWorldModels.buildFlagPole(0.88f, 0.28f, 0.24f)
        flagNeutralMesh = LowPolyWorldModels.buildFlagPole(0.85f, 0.85f, 0.85f)
        crateAmmoMesh = LowPolyWorldModels.buildFortificationMesh(FortificationKind.AMMO_STATION)
        crateMedMesh = LowPolyWorldModels.buildFortificationMesh(FortificationKind.MED_STATION)
        craterMesh = MeshBuilder(256).apply {
            setStone(ao = 0.72f)
            addCylinder(0f, 0.04f, 0f, 1.0f, 0.72f, 0.14f, 10, 0.18f, 0.16f, 0.14f)
            addRing(0f, 0.08f, 0f, 0.68f, 1.05f, 0.10f, 10, 0.25f, 0.22f, 0.19f)
        }.build()
        shadowBlobMesh = LowPolyWorldModels.buildShadowBlobMesh()
        parachuteMesh = LowPolyWorldModels.buildParachuteMesh()
        weatherDropMesh = MeshBuilder(96).apply {
            setEmissive(1.25f)
            addBox(0f, 0f, 0f, 1f, 1f, 1f, 0.86f, 0.90f, 0.94f)
        }.build()
        fxBank = LowPolyWorldModels.buildFxMeshBank()
        for (kind in FortificationKind.entries) {
            fortMeshes[kind] = LowPolyWorldModels.buildFortificationMesh(kind)
        }
        dioramaGroundMesh = MeshBuilder(512).apply {
            setStone(ao = 0.92f)
            addBox(0f, -0.25f, 0f, 38f, 0.5f, 38f, 0.24f, 0.25f, 0.22f)
            addCylinder(0f, 0.01f, 0f, 2.2f, 2.0f, 0.05f, 12, 0.28f, 0.29f, 0.26f)
        }.build()
        dioramaWallMesh = LowPolyWorldModels.buildStructureMesh(BuildingArchStyle.EUROPEAN_TOWNHOUSE, 7f, 6f, 4f, damaged = true)
        menuSkyDomeMesh = LowPolyWorldModels.buildSkyDomeMesh(0.06f, 0.09f, 0.12f, 0.18f, 0.20f, 0.22f, Vec3(0.65f, 0.55f, 0.48f), 1.05f, 0.84f, 0.62f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs
        animClock += dt

        // FPS & Dynamic Resolution Telemetry
        fpsAccumFrames++
        fpsAccumTime += dt
        if (fpsAccumTime >= 0.75f) {
            currentFps = (fpsAccumFrames / fpsAccumTime).toInt().coerceAtLeast(1)
            val runtime = Runtime.getRuntime()
            val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
            val targetFps = settings.targetFps
            if (settings.dynamicResolution && sceneMode == RenderSceneMode.ACTIVE_MATCH) {
                if (currentFps < targetFps - 5 && activeResScale > 0.50f) {
                    activeResScale = (activeResScale - 0.06f).coerceAtLeast(0.50f)
                    onResolutionScaleAdjust(activeResScale)
                } else if (currentFps >= targetFps && activeResScale < settings.resolutionScale) {
                    activeResScale = (activeResScale + 0.04f).coerceAtMost(settings.resolutionScale)
                    onResolutionScaleAdjust(activeResScale)
                }
            } else {
                activeResScale = settings.resolutionScale
            }
            onDiagnostics(
                RenderDiagnostics(
                    fps = currentFps,
                    frameTimeMs = (fpsAccumTime * 1000f) / fpsAccumFrames,
                    usedRamMb = usedMb,
                    activeRenderScale = activeResScale,
                    thermalThrottleRisk = currentFps < 18 && usedMb > 380
                )
            )
            drainGlErrors("onDrawFrame")
            fpsAccumFrames = 0
            fpsAccumTime = 0f
        }

        if (shader.programId == 0) return
        GLES20.glUseProgram(shader.programId)
        textureAtlas.bind(0)
        GLES20.glUniform1i(shader.uAtlasTex, 0)
        GLES20.glUniform1f(shader.uUseTexAtlas, if (textureAtlas.textureId != 0) 1f else 0f)

        if (sceneMode != RenderSceneMode.ACTIVE_MATCH) {
            simStepAccum = 0f
        }
        when (sceneMode) {
            RenderSceneMode.MAIN_MENU_DIORAMA -> renderMainMenuDiorama()
            RenderSceneMode.COMPANY_VIEWER -> renderCompanyViewer()
            RenderSceneMode.ARMORY_VIEWER -> renderArmoryViewer()
            RenderSceneMode.VEHICLE_VIEWER -> renderVehicleViewer()
            RenderSceneMode.ACTIVE_MATCH -> renderActiveMatch(dt)
        }
    }

    private fun setupProjection(fovDeg: Float, near: Float, far: Float) {
        val adjustedFov = if (aspect < 1f) (fovDeg * 1.18f).coerceAtMost(92f) else fovDeg
        Matrix.perspectiveM(projMatrix, 0, adjustedFov, aspect, near, far)
    }

    private fun setSceneUniforms(
        camPos: Vec3,
        atmo: LightingAtmosphere,
        fogR: Float, fogG: Float, fogB: Float,
        fogStart: Float, fogEnd: Float,
        waterLevel: Float = -10f
    ) {
        GLES20.glClearColor(fogR, fogG, fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUniform3f(shader.uSunDir, atmo.sunDir.x, atmo.sunDir.y, atmo.sunDir.z)
        GLES20.glUniform3f(shader.uSunColor, atmo.sunR, atmo.sunG, atmo.sunB)
        GLES20.glUniform3f(shader.uSkyAmbient, atmo.skyAmbR, atmo.skyAmbG, atmo.skyAmbB)
        GLES20.glUniform3f(shader.uGroundAmbient, atmo.gndAmbR, atmo.gndAmbG, atmo.gndAmbB)
        GLES20.glUniform3f(shader.uFogColor, fogR, fogG, fogB)
        GLES20.glUniform2f(shader.uFogRange, fogStart, fogEnd)
        GLES20.glUniform3f(shader.uCameraPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform1f(shader.uWeatherFactor, 1.0f)
        GLES20.glUniform1f(shader.uRimStrength, atmo.rimStrength)
        GLES20.glUniform1f(shader.uUnlitMode, 0f)
        if (shader.uWaterLevel >= 0) GLES20.glUniform1f(shader.uWaterLevel, waterLevel)
        if (shader.uAnimTime >= 0) GLES20.glUniform1f(shader.uAnimTime, animClock)
    }

    private fun drawSkyDome(mesh: GpuMesh?, camPos: Vec3, scale: Float) {
        if (mesh == null) return
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uUnlitMode, 1f)
        drawMesh(mesh, camPos.x, camPos.y - scale * 0.12f, camPos.z, sx = scale, sy = scale, sz = scale)
        GLES20.glUniform1f(shader.uUnlitMode, 0f)
        GLES20.glDepthMask(true)
    }

    private fun drawContactShadow(x: Float, y: Float, z: Float, yawDeg: Float = 0f, sx: Float = 1f, sz: Float = 1f) {
        val sb = shadowBlobMesh ?: return
        GLES20.glDepthMask(false)
        drawMesh(sb, x, y, z, yawDeg = yawDeg, sx = sx, sy = 1f, sz = sz, tintR = 1f, tintG = 1f, tintB = 1f, tintA = 0.42f)
        GLES20.glDepthMask(true)
    }

    private fun drawMesh(
        mesh: GpuMesh,
        x: Float, y: Float, z: Float,
        yawDeg: Float = 0f, pitchDeg: Float = 0f, rollDeg: Float = 0f,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
        tintR: Float = 1f, tintG: Float = 1f, tintB: Float = 1f, tintA: Float = 1f
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(modelMatrix, 0, rollDeg, 0f, 0f, 1f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uTintColor, tintR, tintG, tintB, tintA)
        mesh.draw(shader)
    }

    private fun drawMeshMatrix(
        mesh: GpuMesh,
        worldMat: FloatArray,
        tintR: Float = 1f, tintG: Float = 1f, tintB: Float = 1f, tintA: Float = 1f
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, worldMat, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, worldMat, 0)
        GLES20.glUniform4f(shader.uTintColor, tintR, tintG, tintB, tintA)
        mesh.draw(shader)
    }

    private fun renderMainMenuDiorama() {
        val camPos = Vec3(sin(animClock * 0.22f) * 0.45f + 1.65f, 1.48f, 3.85f)
        setupProjection(52f, 0.1f, 130f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, -0.35f, 1.05f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val menuAtmo = LightingAtmosphere(
            sunDir = Vec3(0.65f, 0.55f, 0.48f),
            sunR = 1.05f, sunG = 0.84f, sunB = 0.62f,
            skyAmbR = 0.36f, skyAmbG = 0.44f, skyAmbB = 0.54f,
            gndAmbR = 0.22f, gndAmbG = 0.19f, gndAmbB = 0.16f,
            zenithR = 0.06f, zenithG = 0.09f, zenithB = 0.12f,
            rimStrength = 0.48f
        )
        setSceneUniforms(camPos, menuAtmo, 0.16f, 0.18f, 0.20f, 10f, 48f)
        drawSkyDome(menuSkyDomeMesh, camPos, 85f)

        dioramaGroundMesh?.let { drawMesh(it, 0f, 0f, 0f) }
        dioramaWallMesh?.let { drawMesh(it, -4.5f, 0f, -6.5f, yawDeg = 22f) }
        fortMeshes[FortificationKind.SANDBAGS]?.let { drawMesh(it, 0.4f, 0f, -1.6f, yawDeg = -18f) }
        fortMeshes[FortificationKind.AMMO_STATION]?.let { drawMesh(it, 1.9f, 0f, -0.8f, yawDeg = 12f) }

        // Distant tank silhouette with barrel & tracks
        val tankSet = getOrBuildVehicle(VehicleCatalog.byId("panzer_iv"), VehiclePaint.FELDGRAU)
        drawVehicleSet(tankSet, -6.5f, 0f, -13.5f, yawDeg = 42f, pitchDeg = 0f, rollDeg = 0f, turretYawDeg = 60f, barrelPitchDeg = 4f, barrelRecoil = 0f, wheelSpinDeg = 0f, propSpinDeg = 0f, isPlane = false, tint = 1f)

        // Hero Soldier standing alert with gentle breathing & contact shadow
        val vc = viewerConfig
        drawContactShadow(-0.4f, 0.03f, 0f, sx = 1.1f, sz = 1.1f)
        val set = getOrBuildSoldier(vc.faction, vc.uniformStyle, vc.helmetStyle, vc.facePaint, vc.backpackStyle, highDetail = true, combatClass = vc.combatClass)
        drawArticulatedSoldier(
            set = set,
            x = -0.4f, y = 0f, z = 0f,
            yawDeg = 16f, pitchDeg = 0f,
            walkPhase = 0f,
            breathOffset = sin(animClock * 1.8f) * 0.015f,
            crouchBlend = 0f, isDowned = false,
            fireAnim = 0f, meleeAnim = 0f, reloadProgress = 0f,
            weaponId = vc.weaponId, finish = vc.weaponFinish, optic = vc.weaponOptic
        )

        // Drifting embers & smoke wisps
        val embers = fxBank?.sparkStreak ?: return
        val smoke = fxBank?.smokePuff ?: return
        for (i in 0..14) {
            val t = (animClock * 0.65f + i * 0.7f) % 5f
            val px = -2.5f + (i % 5) * 1.3f + sin(animClock + i) * 0.45f
            val py = t * 0.75f + 0.2f
            val pz = -2f - (i / 5) * 2.2f
            if (i % 3 == 0) {
                drawMesh(smoke, px, py + 0.5f, pz, sx = 0.55f, sy = 0.45f, sz = 0.55f, tintR = 0.35f, tintG = 0.36f, tintB = 0.38f)
            } else {
                drawMesh(embers, px, py, pz, pitchDeg = 45f, yawDeg = animClock * 120f, sx = 0.25f, sy = 0.25f, sz = 0.25f, tintR = 1.0f, tintG = 0.58f, tintB = 0.18f)
            }
        }
    }

    private fun renderCompanyViewer() {
        val vc = viewerConfig
        val dist = vc.zoomDist.coerceIn(1.8f, 5.5f)
        val yr = Math.toRadians(vc.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(vc.pitchDeg.toDouble()).toFloat()
        val camPos = Vec3(sin(yr) * cos(pr) * dist, 1.05f + sin(pr) * dist * 0.5f, cos(yr) * cos(pr) * dist)
        val shift = if (aspect > 1.2f) 0.55f else 0f
        val rx = cos(yr) * shift
        val rz = -sin(yr) * shift

        setupProjection(46f, 0.1f, 60f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x + rx, camPos.y, camPos.z + rz, rx, 0.95f, rz, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        val studioAtmo = LightingAtmosphere(
            sunDir = Vec3(0.6f, 0.75f, 0.5f),
            sunR = 1.04f, sunG = 0.98f, sunB = 0.88f,
            skyAmbR = 0.44f, skyAmbG = 0.50f, skyAmbB = 0.58f,
            gndAmbR = 0.24f, gndAmbG = 0.22f, gndAmbB = 0.19f,
            zenithR = 0.08f, zenithG = 0.10f, zenithB = 0.11f,
            rimStrength = 0.55f
        )
        setSceneUniforms(camPos, studioAtmo, 0.10f, 0.12f, 0.12f, 8f, 30f)

        craterMesh?.let { drawMesh(it, 0f, -0.05f, 0f, sx = 1.6f, sy = 1f, sz = 1.6f, tintR = 0.35f, tintG = 0.38f, tintB = 0.34f) }
        drawContactShadow(0f, 0.04f, 0f, sx = 1.0f, sz = 1.0f)
        val set = getOrBuildSoldier(vc.faction, vc.uniformStyle, vc.helmetStyle, vc.facePaint, vc.backpackStyle, highDetail = true, combatClass = vc.combatClass)
        drawArticulatedSoldier(
            set = set,
            x = 0f, y = 0f, z = 0f,
            yawDeg = 0f, pitchDeg = 0f,
            walkPhase = 0f, breathOffset = sin(animClock * 2f) * 0.012f,
            crouchBlend = 0f, isDowned = false,
            fireAnim = 0f, meleeAnim = 0f, reloadProgress = 0f,
            weaponId = vc.weaponId, finish = vc.weaponFinish, optic = vc.weaponOptic
        )
    }

    private fun renderArmoryViewer() {
        val vc = viewerConfig
        val dist = vc.zoomDist.coerceIn(0.65f, 2.4f)
        val yr = Math.toRadians(vc.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(vc.pitchDeg.toDouble()).toFloat()
        val camPos = Vec3(sin(yr) * cos(pr) * dist, sin(pr) * dist, cos(yr) * cos(pr) * dist)
        val shift = if (aspect > 1.2f) 0.24f else 0f
        val rx = cos(yr) * shift
        val rz = -sin(yr) * shift

        setupProjection(42f, 0.05f, 30f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x + rx, camPos.y, camPos.z + rz, rx, 0.02f, 0.06f + rz, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        val armoryAtmo = LightingAtmosphere(
            sunDir = Vec3(0.55f, 0.80f, 0.55f),
            sunR = 1.08f, sunG = 1.02f, sunB = 0.94f,
            skyAmbR = 0.48f, skyAmbG = 0.54f, skyAmbB = 0.62f,
            gndAmbR = 0.22f, gndAmbG = 0.22f, gndAmbB = 0.24f,
            zenithR = 0.07f, zenithG = 0.08f, zenithB = 0.09f,
            rimStrength = 0.62f
        )
        setSceneUniforms(camPos, armoryAtmo, 0.09f, 0.10f, 0.11f, 4f, 18f)

        val wSet = getOrBuildWeapon(vc.weaponId, vc.weaponFinish, vc.weaponOptic)
        val hoverY = sin(animClock * 1.4f) * 0.012f
        drawWeaponSetWorld(wSet, 0f, hoverY, 0f, yawDeg = 90f, pitchDeg = 0f, rollDeg = 0f, boltKick = 0f, boltCycleProgress = 0f, reloadProgress = 0f, isTacticalReload = false)
    }

    private fun renderVehicleViewer() {
        val vc = viewerConfig
        val spec = VehicleCatalog.byId(vc.vehicleId)
        val dist = (vc.zoomDist * 2.3f).coerceIn(4.5f, 14f)
        val yr = Math.toRadians(vc.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(vc.pitchDeg.toDouble()).toFloat()
        val camPos = Vec3(sin(yr) * cos(pr) * dist, 1.2f + sin(pr) * dist * 0.6f, cos(yr) * cos(pr) * dist)
        val shift = if (aspect > 1.2f) 1.55f else 0f
        val rx = cos(yr) * shift
        val rz = -sin(yr) * shift

        setupProjection(48f, 0.1f, 80f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x + rx, camPos.y, camPos.z + rz, rx, spec.height * 0.45f, rz, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        val hangarAtmo = LightingAtmosphere(
            sunDir = Vec3(0.62f, 0.78f, 0.42f),
            sunR = 1.06f, sunG = 0.98f, sunB = 0.86f,
            skyAmbR = 0.42f, skyAmbG = 0.48f, skyAmbB = 0.56f,
            gndAmbR = 0.24f, gndAmbG = 0.22f, gndAmbB = 0.20f,
            zenithR = 0.09f, zenithG = 0.11f, zenithB = 0.12f,
            rimStrength = 0.52f
        )
        setSceneUniforms(camPos, hangarAtmo, 0.11f, 0.13f, 0.14f, 14f, 48f)

        craterMesh?.let { drawMesh(it, 0f, -0.05f, 0f, sx = 4.6f, sy = 1f, sz = 4.6f, tintR = 0.34f, tintG = 0.36f, tintB = 0.34f) }
        drawContactShadow(0f, 0.04f, 0f, sx = spec.width * 1.1f, sz = spec.length * 1.05f)
        val vSet = getOrBuildVehicle(spec, vc.vehiclePaint, vc.vehicleWear, vc.vehicleExteriorKit)
        val yLift = if (spec.category.isPlane()) 1.8f else 0f
        drawVehicleSet(
            set = vSet,
            x = 0f, y = yLift, z = 0f,
            yawDeg = 0f, pitchDeg = 0f, rollDeg = 0f,
            turretYawDeg = sin(animClock * 0.7f) * 18f,
            barrelPitchDeg = 4f + sin(animClock * 1.1f) * 4f,
            barrelRecoil = 0f,
            wheelSpinDeg = animClock * 42f,
            propSpinDeg = animClock * 480f,
            steerAngleDeg = sin(animClock * 0.8f) * 18f,
            suspensionBounce = 0f,
            gearDeployBlend = 1f,
            isPlane = spec.category.isPlane(),
            tint = 1f
        )
    }

    private fun renderActiveMatch(dt: Float) {
        val sim = simulation ?: return
        sim.settings = settings
        if (!sim.isPaused) {
            simStepAccum = (simStepAccum + dt).coerceAtMost(FIXED_SIM_DT * 3f)
            var substeps = 0
            while (simStepAccum >= FIXED_SIM_DT && substeps < 3) {
                sim.step(FIXED_SIM_DT)
                simStepAccum -= FIXED_SIM_DT
                substeps++
            }
            if (substeps == 0 && simStepAccum > 0.002f) {
                sim.step(simStepAccum)
                simStepAccum = 0f
            }
        } else {
            simStepAccum = 0f
        }

        val map = sim.map
        val atmo = atmosphereFor(map)
        if (lastLoadedMapId != map.id) {
            releaseMatchResources()
            terrainMesh = LowPolyWorldModels.buildTerrainMesh(map, gridStep = if (settings.graphicsProfile.renderScale < 0.65f) 42 else 56)
            mapSkyDomeMesh = LowPolyWorldModels.buildSkyDomeMesh(
                atmo.zenithR, atmo.zenithG, atmo.zenithB,
                map.fogR, map.fogG, map.fogB,
                atmo.sunDir, atmo.sunR, atmo.sunG, atmo.sunB
            )
            for (pt in MapPropType.entries) {
                propMeshes[pt] = LowPolyWorldModels.buildPropMesh(pt, map)
            }
            lastLoadedMapId = map.id
        }

        val p = sim.player
        val drawDist = settings.drawDistance
        val camPos = camPosScratch
        val lookAt = lookAtScratch
        val fwd = fwdScratch
        val activeVehicle = if (p.inVehicleId > 0) sim.vehicles.firstOrNull { it.id == p.inVehicleId && it.alive } else null

        if (activeVehicle != null) {
            val yr = Math.toRadians(p.yawDeg.toDouble()).toFloat()
            val pr = Math.toRadians(p.pitchDeg.toDouble()).toFloat()
            fwd.set(sin(yr) * cos(pr), sin(pr), cos(yr) * cos(pr))
            if (activeVehicle.spec.category.isPlane()) {
                camPos.set(
                    activeVehicle.position.x - fwd.x * 9.5f,
                    activeVehicle.position.y - fwd.y * 9.5f + 2.8f,
                    activeVehicle.position.z - fwd.z * 9.5f
                )
                lookAt.set(
                    activeVehicle.position.x + fwd.x * 14f,
                    activeVehicle.position.y + fwd.y * 14f,
                    activeVehicle.position.z + fwd.z * 14f
                )
            } else {
                camPos.set(
                    activeVehicle.position.x - fwd.x * 7.2f,
                    activeVehicle.position.y - fwd.y * 7.2f + activeVehicle.spec.height + 1.8f,
                    activeVehicle.position.z - fwd.z * 7.2f
                )
                lookAt.set(
                    activeVehicle.position.x + fwd.x * 14f,
                    activeVehicle.position.y + fwd.y * 14f + 1.2f,
                    activeVehicle.position.z + fwd.z * 14f
                )
            }
        } else if (!p.alive) {
            val yr = Math.toRadians((animClock * 22f).toDouble()).toFloat()
            camPos.set(p.position.x + sin(yr) * 6f, p.position.y + 4.5f, p.position.z + cos(yr) * 6f)
            lookAt.set(p.position.x, p.position.y + 0.8f, p.position.z)
        } else {
            val bobY = if (p.velocity.length() > 0.6f) sin(p.walkPhase * 2f) * 0.042f * (1f - p.adsBlend * 0.72f) else 0f
            val eyeH = when {
                p.stance == SoldierStance.SWIMMING -> SoldierStance.SWIMMING.eyeHeight
                else -> 1.65f - p.crouchBlend * 1.23f // Smooth interpolation between standing (1.65), crouch (1.03), prone (0.42)
            }
            val leanX = p.leanAmount * 0.42f
            val yr = Math.toRadians(p.yawDeg.toDouble()).toFloat()
            val pr = Math.toRadians((p.pitchDeg + p.recoilPitch * 0.25f).toDouble()).toFloat()
            fwd.set(sin(yr) * cos(pr), sin(pr), cos(yr) * cos(pr))
            val rightX = -cos(yr); val rightZ = sin(yr)

            if (thirdPersonMode) {
                camPos.set(p.position.x - fwd.x * 3.2f + rightX * 0.6f, p.position.y + eyeH + 0.55f, p.position.z - fwd.z * 3.2f + rightZ * 0.6f)
                lookAt.set(p.position.x + fwd.x * 12f, p.position.y + eyeH + fwd.y * 12f, p.position.z + fwd.z * 12f)
            } else {
                camPos.set(p.position.x + rightX * leanX, p.position.y + eyeH + bobY, p.position.z + rightZ * leanX)
                lookAt.set(camPos.x + fwd.x * 20f, camPos.y + fwd.y * 20f, camPos.z + fwd.z * 20f)
            }
        }

        // Smooth FOV zoom transition when ADS
        val baseFov = settings.fovDegrees
        val adsFov = sim.config.playerOptic.zoomFov
        val targetFov = if (activeVehicle == null) baseFov + (adsFov - baseFov) * p.adsBlend else baseFov
        setupProjection(targetFov, 0.1f, drawDist + 65f)
        val yrCam = Math.toRadians(p.yawDeg.toDouble()).toFloat()
        val leanTilt = if (activeVehicle == null && !thirdPersonMode && p.alive) p.leanAmount * 0.12f else 0f
        val upX = -cos(yrCam) * leanTilt
        val upZ = sin(yrCam) * leanTilt
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, lookAt.x, lookAt.y, lookAt.z, upX, 1f, upZ)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        setSceneUniforms(camPos, atmo, map.fogR, map.fogG, map.fogB, drawDist * 0.30f, drawDist, waterLevel = map.waterLevel)

        val camFwdX = (lookAt.x - camPos.x)
        val camFwdZ = (lookAt.z - camPos.z)
        val camFwdLen = kotlin.math.sqrt(camFwdX * camFwdX + camFwdZ * camFwdZ).coerceAtLeast(0.01f)
        val fdx = camFwdX / camFwdLen
        val fdz = camFwdZ / camFwdLen

        fun inFrustum(wx: Float, wz: Float, pad: Float = 10f): Boolean {
            val dx = wx - camPos.x
            val dz = wz - camPos.z
            val dSq = dx * dx + dz * dz
            if (dSq > (drawDist + pad) * (drawDist + pad)) return false
            if (dSq < (pad + 8f) * (pad + 8f)) return true
            val dot = dx * fdx + dz * fdz
            return dot > -pad
        }

        // 0. Atmospheric Sky Dome
        drawSkyDome(mapSkyDomeMesh, camPos, drawDist + 45f)

        // 1. Terrain & Water
        terrainMesh?.let { drawMesh(it, 0f, 0f, 0f) }

        val drawSoftShadows = settings.shadowsEnabled || settings.graphicsProfile != GraphicsProfile.ULTRA_LOW
        val isHighProfile = settings.graphicsProfile == GraphicsProfile.HIGH || settings.graphicsProfile == GraphicsProfile.MEDIUM

        // 2. Structures (with frustum culling & intact/ruined variants without per-frame key allocations)
        for (st in sim.structures) {
            if (!inFrustum(st.position.x, st.position.z, maxOf(st.size.x, st.size.z))) continue
            val mapStore = if (st.damaged) structureMeshesDamaged else structureMeshesIntact
            val mesh = mapStore.getOrPut(st.id) {
                LowPolyWorldModels.buildStructureMesh(st.style, st.size.x, st.size.y, st.size.z, st.damaged)
            }
            drawMesh(mesh, st.position.x, st.position.y, st.position.z, yawDeg = st.rotationDeg)
        }

        // 3. Fortifications
        for (fort in sim.fortifications) {
            if (!inFrustum(fort.position.x, fort.position.z, 6f)) continue
            val mesh = fortMeshes[fort.kind] ?: continue
            if (fort.isBuilt) {
                drawMesh(mesh, fort.position.x, fort.position.y, fort.position.z, yawDeg = fort.rotationDeg)
            } else {
                drawMesh(mesh, fort.position.x, fort.position.y, fort.position.z, yawDeg = fort.rotationDeg, sy = 0.25f, tintR = 0.4f, tintG = 0.85f, tintB = 1.0f)
            }
        }

        // 4. Trees (LOD0 near, LOD1 far), Battlefield Props, Craters & Supply Drops
        val treeStyle = when (map.id) {
            "vardheim" -> TreeStyle.NORDIC_SNOW_PINE
            "coral_spear", "drowned_causeway" -> TreeStyle.TROPICAL_PALM
            "red_monastery" -> TreeStyle.MEDITERRANEAN_CYPRESS
            else -> TreeStyle.FOREST_PINE
        }
        val treeHi = treeMeshesHigh[treeStyle]
        val treeLo = treeMeshesLow[treeStyle]
        for (tp in sim.treePositions) {
            if (!inFrustum(tp.x, tp.z, 8f)) continue
            val dist = tp.distTo(camPos)
            if (dist > drawDist * 0.88f) continue
            val mesh = if (isHighProfile && dist < 44f) treeHi else treeLo
            mesh?.let { drawMesh(it, tp.x, tp.y, tp.z) }
            if (drawSoftShadows && dist < 48f) {
                drawContactShadow(tp.x - atmo.sunDir.x * 0.9f, tp.y + 0.08f, tp.z - atmo.sunDir.z * 0.9f, sx = 2.6f, sz = 2.6f)
            }
        }

        for (prop in sim.mapProps) {
            if (!inFrustum(prop.position.x, prop.position.z, 5f)) continue
            if (prop.position.distTo(camPos) > drawDist * 0.72f) continue
            propMeshes[prop.type]?.let { pm ->
                drawMesh(pm, prop.position.x, prop.position.y, prop.position.z, yawDeg = prop.yawDeg, sx = prop.scale, sy = prop.scale, sz = prop.scale)
            }
        }

        craterMesh?.let { cm ->
            for (c in sim.craters) {
                if (inFrustum(c.position.x, c.position.z, c.radius)) {
                    drawMesh(cm, c.position.x, c.position.y + 0.05f, c.position.z, sx = c.radius, sy = 1f, sz = c.radius)
                }
            }
        }
        for (drop in sim.supplyDrops) {
            if (!inFrustum(drop.position.x, drop.position.z, 4f)) continue
            val dm = if (drop.isMed) crateMedMesh else crateAmmoMesh
            dm?.let { drawMesh(it, drop.position.x, drop.position.y, drop.position.z) }
        }

        // 5. Objective Flags
        for (obj in sim.objectives) {
            if (!obj.activeInSector || !inFrustum(obj.position.x, obj.position.z, 6f)) continue
            val fm = when (obj.ownerTeam) {
                0 -> flagAlliesMesh
                1 -> flagAxisMesh
                else -> flagNeutralMesh
            }
            fm?.let { drawMesh(it, obj.position.x, obj.position.y, obj.position.z) }
        }

        // 6. Multi-part Articulated Vehicles
        for (v in sim.vehicles) {
            if (!v.alive || !inFrustum(v.position.x, v.position.z, 10f)) continue
            val defaultPaint = if (v.team == 1 && v.spec.faction == Faction.GERMANY) VehiclePaint.FELDGRAU
            else if (map.id == "sahara") VehiclePaint.AFRIKA_TAN
            else if (map.id == "vardheim") VehiclePaint.WINTER_CAMO
            else VehiclePaint.FACTORY_OLIVE
            val custom = if (v.team != 1 || sim.player.inVehicleId == v.id) sim.config.vehicleCustomizations[v.spec.id] else null
            val paint = if (custom != null) VehiclePaint.entries.firstOrNull { it.id == custom.paintId } ?: defaultPaint else defaultPaint
            val wear = custom?.wearLevel ?: 0.30f
            val kit = custom?.exteriorKitIndex ?: 0

            val vSet = getOrBuildVehicle(v.spec, paint, wear, kit)
            val tint = if (v.onFire) 0.58f else 1f

            if (drawSoftShadows && !v.spec.category.isPlane()) {
                drawContactShadow(v.position.x, v.position.y + 0.08f, v.position.z, yawDeg = v.yawDeg, sx = v.spec.width * 1.15f, sz = v.spec.length * 1.05f)
            }

            drawVehicleSet(
                set = vSet,
                x = v.position.x, y = v.position.y, z = v.position.z,
                yawDeg = v.yawDeg, pitchDeg = v.pitchDeg, rollDeg = v.rollDeg,
                turretYawDeg = v.turretYawDeg,
                barrelPitchDeg = v.barrelPitchDeg,
                barrelRecoil = v.cannonRecoil,
                wheelSpinDeg = v.wheelSpinDeg,
                propSpinDeg = v.propellerSpin,
                steerAngleDeg = v.steerAngleDeg,
                suspensionBounce = v.suspensionBounce,
                gearDeployBlend = v.gearDeployBlend,
                isPlane = v.spec.category.isPlane(),
                tint = tint
            )
        }

        // 7. Articulated 13-Part Soldiers (with LOD0/LOD1, contact shadows, parachutes, 15 blended animations & death fall)
        val keepDeadPermanent = sim.config.mode == GameMode.FINAL_STAND || sim.config.mode == GameMode.SURVIVAL
        for (s in sim.soldiers) {
            if (s.inVehicleId > 0) continue
            if (!s.alive && !keepDeadPermanent && s.deathAnimTimer > 5.4f) continue
            if (s.isPlayer && !thirdPersonMode) continue
            if (!inFrustum(s.position.x, s.position.z, 4f)) continue
            val dist = s.position.distTo(camPos)
            if (dist > drawDist) continue

            val useHighDetail = isHighProfile && dist < 34f
            val set = getOrBuildSoldier(s.faction, s.uniformStyle, s.helmetStyle, s.facePaint, s.backpackStyle, highDetail = useHighDetail, combatClass = s.combatClass)
            val hitTint = if (s.hitFlashTimer > 0f && s.alive) 1.38f else 1.0f

            if (drawSoftShadows && dist < 45f && !s.isParachuting) {
                val shScale = if (s.alive) 0.92f else 1.25f
                drawContactShadow(s.position.x, s.position.y + 0.06f, s.position.z, sx = shScale, sz = shScale)
            }
            if (s.alive && s.isParachuting) {
                parachuteMesh?.let { pm -> drawMesh(pm, s.position.x, s.position.y, s.position.z, yawDeg = s.yawDeg) }
            }

            val reloadProg = if (s.isReloading && s.reloadTotalSec > 0.01f) {
                (1f - s.reloadTimerSec / s.reloadTotalSec).coerceIn(0f, 1f)
            } else 0f
            val hSpeed = kotlin.math.sqrt(s.velocity.x * s.velocity.x + s.velocity.z * s.velocity.z)
            val speedRatio = (hSpeed / 5.4f).coerceIn(0f, 1.35f)
            val boltCycleProg = if (s.boltCycleTimer > 0f) (1f - s.boltCycleTimer / 0.55f).coerceIn(0f, 1f) else 0f
            val curWeaponId = s.currentWeaponId()
            val thirdPersonFinish = if (s.isPlayer) sim.config.playerWeaponFinish else WeaponFinish.FACTORY_BLUED
            val thirdPersonOptic = when {
                s.isPlayer -> sim.config.playerOptic
                s.activeSlot == 0 && s.combatClass == com.example.game.core.CombatClass.RECON -> OpticType.ZF4_3X
                else -> OpticType.IRON_SIGHTS
            }

            drawArticulatedSoldier(
                set = set,
                x = s.position.x, y = s.position.y, z = s.position.z,
                yawDeg = s.yawDeg,
                pitchDeg = s.pitchDeg,
                walkPhase = s.walkPhase,
                speedRatio = speedRatio,
                breathOffset = sin(animClock * 1.9f + s.id) * 0.012f,
                crouchBlend = s.crouchBlend,
                sprintBlend = s.sprintBlend,
                adsBlend = s.adsBlend,
                jumpAirBlend = s.jumpAirBlend,
                landAnim = s.landAnimTimer,
                isDowned = s.isDowned,
                alive = s.alive,
                deathAnimTimer = s.deathAnimTimer,
                deathRollDir = s.deathRollDir,
                fireAnim = s.fireAnimTimer,
                meleeAnim = s.meleeAnimTimer,
                throwAnim = s.throwAnimTimer,
                switchAnim = s.switchAnimTimer,
                boltCycleProgress = boltCycleProg,
                hitFlashTimer = s.hitFlashTimer,
                reloadProgress = reloadProg,
                isTacticalReload = s.isTacticalReload,
                weaponId = curWeaponId,
                finish = thirdPersonFinish,
                optic = thirdPersonOptic,
                tintBoost = hitTint
            )
        }

        // 8. Projectiles / Tracers & Multi-Stage Low-Poly Particles
        val bank = fxBank
        if (bank != null) {
            for (proj in sim.projectiles) {
                if (!proj.active || !inFrustum(proj.position.x, proj.position.z, 4f)) continue
                val scale = if (proj.isExplosive) 0.35f else 0.14f
                val yawP = Math.toDegrees(kotlin.math.atan2(proj.velocity.x.toDouble(), proj.velocity.z.toDouble())).toFloat()
                GLES20.glUniform1f(shader.uUnlitMode, 1f)
                drawMesh(bank.tracer, proj.position.x, proj.position.y, proj.position.z, yawDeg = yawP, sx = scale, sy = scale, sz = scale * 2.2f)
                GLES20.glUniform1f(shader.uUnlitMode, 0f)
            }

            for (pt in sim.particles) {
                if (!pt.active || !inFrustum(pt.position.x, pt.position.z, 4f)) continue
                val lifeRatio = (pt.lifeSec / pt.maxLifeSec).coerceIn(0f, 1f)
                val ageRatio = 1f - lifeRatio
                val curScale = pt.scale + (pt.endScale - pt.scale) * ageRatio
                val (mesh, unlit) = when (pt.kind) {
                    ParticleKind.FIREBALL -> bank.fireball to true
                    ParticleKind.SMOKE_PLUME -> bank.smokePuff to false
                    ParticleKind.SPARK -> bank.sparkStreak to true
                    ParticleKind.DEBRIS_CHUNK -> bank.debrisShard to false
                    ParticleKind.SHELL_CASING -> bank.brassCasing to false
                    ParticleKind.MUZZLE_FLASH -> bank.muzzleFlash to true
                    ParticleKind.SHOCKWAVE_RING -> bank.shockwaveRing to true
                    ParticleKind.WATER_SPLASH -> bank.smokePuff to false
                    ParticleKind.DUST_PUFF -> bank.smokePuff to false
                }
                if (unlit) GLES20.glUniform1f(shader.uUnlitMode, 1f)
                drawMesh(
                    mesh = mesh,
                    x = pt.position.x, y = pt.position.y, z = pt.position.z,
                    yawDeg = pt.spinDeg, pitchDeg = pt.spinDeg * 0.6f,
                    sx = curScale, sy = if (pt.kind == ParticleKind.SHOCKWAVE_RING) 0.25f else curScale, sz = curScale,
                    tintR = pt.r * (0.4f + 0.6f * lifeRatio),
                    tintG = pt.g * (0.3f + 0.7f * lifeRatio),
                    tintB = pt.b * (0.3f + 0.7f * lifeRatio)
                )
                if (unlit) GLES20.glUniform1f(shader.uUnlitMode, 0f)
            }

            // Volumetric low-poly concealment domes for active smoke screens
            for (sc in sim.smokeClouds) {
                if (!inFrustum(sc.position.x, sc.position.z, sc.radius + 4f)) continue
                val fade = (sc.lifeSec / 2.2f).coerceIn(0.25f, 1f)
                val baseR = sc.radius * 0.52f * fade
                for (k in 0 until 5) {
                    val ang = animClock * 0.35f + k * 1.2566f
                    val ox = if (k == 0) 0f else cos(ang) * sc.radius * 0.40f
                    val oz = if (k == 0) 0f else sin(ang) * sc.radius * 0.40f
                    val oy = if (k == 0) 2.2f else 1.25f + (k % 2) * 0.8f
                    val sScale = baseR * (if (k == 0) 1.25f else 0.88f)
                    drawMesh(
                        mesh = bank.smokePuff,
                        x = sc.position.x + ox,
                        y = sc.position.y + oy,
                        z = sc.position.z + oz,
                        yawDeg = (animClock * 18f + k * 72f) % 360f,
                        sx = sScale, sy = sScale * 0.78f, sz = sScale,
                        tintR = 0.82f, tintG = 0.84f, tintB = 0.86f
                    )
                }
            }

            // Firestorm / Survival shrinking safe-zone ember perimeter in 3D
            if (sim.config.mode == GameMode.FINAL_STAND || sim.config.mode == GameMode.SURVIVAL) {
                val ringR = sim.fireRingRadius
                val markerCount = 16
                GLES20.glUniform1f(shader.uUnlitMode, 1f)
                for (i in 0 until markerCount) {
                    val ang = i * (6.28318f / markerCount) + animClock * 0.04f
                    val fx = cos(ang) * ringR
                    val fz = sin(ang) * ringR
                    if (!inFrustum(fx, fz, 12f)) continue
                    val fy = sim.surfaceHeightAt(fx, fz)
                    val pulse = 1.6f + sin(animClock * 4f + i) * 0.4f
                    drawMesh(
                        mesh = bank.fireball,
                        x = fx, y = fy + pulse * 0.8f, z = fz,
                        yawDeg = (animClock * 45f + i * 25f) % 360f,
                        sx = 1.4f, sy = pulse * 2.2f, sz = 1.4f,
                        tintR = 1.0f, tintG = 0.36f, tintB = 0.08f
                    )
                }
                GLES20.glUniform1f(shader.uUnlitMode, 0f)
            }
        }

        // 9. Atmospheric Weather Effects (Snow, Rain, Sandstorm, Industrial Embers)
        if (settings.graphicsProfile.maxParticles > 36) {
            weatherDropMesh?.let { wm ->
                val count = if (settings.graphicsProfile.maxParticles > 100) 28 else 12
                val isRain = map.weather == WeatherType.OVERCAST_RAIN || map.weather == WeatherType.TROPICAL_SQUALL
                val isSand = map.weather == WeatherType.SAND_STORM || map.weather == WeatherType.CANYON_DUST
                val isEmber = map.weather == WeatherType.INDUSTRIAL_SMOKE
                GLES20.glUniform1f(shader.uUnlitMode, 1f)
                for (i in 0 until count) {
                    val driftX = if (isSand) (animClock * 10f + i * 2.1f) % 18f - 9f else sin(animClock + i) * 0.8f
                    val wx = camPos.x + ((i * 37 % 19) - 9.5f) * 1.6f + driftX
                    val wz = camPos.z + ((i * 53 % 19) - 9.5f) * 1.6f
                    val speedY = when {
                        isRain -> 13f
                        isSand -> 2.4f
                        isEmber -> -1.8f
                        else -> 3.4f
                    }
                    val wy = camPos.y + (if (isEmber) -1f else 4.2f) - ((animClock * speedY + i * 1.7f) % 8f)
                    val sx = if (isSand) 0.26f else 0.03f
                    val sy = if (isRain) 0.38f else if (isSand) 0.03f else 0.06f
                    val cr = if (isEmber) 1.0f else map.fogR
                    val cg = if (isEmber) 0.45f else map.fogG
                    val cb = if (isEmber) 0.14f else map.fogB
                    drawMesh(wm, wx, wy, wz, rollDeg = if (isRain) 10f else 0f, sx = sx, sy = sy, sz = 0.03f, tintR = cr, tintG = cg, tintB = cb)
                }
                GLES20.glUniform1f(shader.uUnlitMode, 0f)
            }
        }

        // 10. First-Person Viewmodel (Sleeved Arms + Gloved Hands + Animated Weapon + Muzzle Flash)
        if (p.alive && !p.isDowned && activeVehicle == null && !thirdPersonMode) {
            renderFirstPersonViewmodel(sim, p)
        } else {
            vmHasPrevLook = false
            vmSwayX = 0f
            vmSwayY = 0f
        }

        // Emit HUD snapshot ~18 Hz
        hudEmitAccum += dt
        if (hudEmitAccum >= 0.055f) {
            hudEmitAccum = 0f
            onHudSnapshot(sim.buildHudSnapshot())
        }
    }

    private fun renderFirstPersonViewmodel(sim: GameSimulation, p: SoldierEntity) {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val wSet = getOrBuildWeapon(p.currentWeaponId(), sim.config.playerWeaponFinish, sim.config.playerOptic)
        val armSet = getOrBuildFirstPersonArms(p.faction, p.uniformStyle)

        val ads = p.adsBlend
        val sprint = p.sprintBlend
        val meleeSwing = if (p.meleeAnimTimer > 0f) sin((p.meleeAnimTimer / 0.30f) * Math.PI.toFloat()) else 0f
        val throwDip = if (p.throwAnimTimer > 0f) sin((p.throwAnimTimer / 0.28f) * Math.PI.toFloat()) else 0f
        val switchDip = if (p.switchAnimTimer > 0f) sin((p.switchAnimTimer / 0.34f) * Math.PI.toFloat()) else 0f
        val landDip = if (p.landAnimTimer > 0f) sin((p.landAnimTimer / 0.28f) * Math.PI.toFloat()) * 0.045f else 0f
        val reloadProgress = if (p.isReloading && p.reloadTotalSec > 0.01f) {
            (1f - p.reloadTimerSec / p.reloadTotalSec).coerceIn(0f, 1f)
        } else 0f
        val reloadWave = if (reloadProgress > 0f) sin(reloadProgress * Math.PI.toFloat()) else 0f
        val boltCycleProg = if (p.boltCycleTimer > 0f) (1f - p.boltCycleTimer / 0.55f).coerceIn(0f, 1f) else 0f

        // Smooth camera-look sway inertia + subtle figure-8 breathing
        val vmDt = if (vmHasPrevLook) (animClock - vmLastClock).coerceIn(0.001f, 0.05f) else 0.016f
        vmLastClock = animClock
        if (!vmHasPrevLook) {
            lastVmYawDeg = p.yawDeg
            lastVmPitchDeg = p.pitchDeg
            vmHasPrevLook = true
        } else {
            val rawYawDelta = ((p.yawDeg - lastVmYawDeg + 540f) % 360f) - 180f
            val pitchDelta = p.pitchDeg - lastVmPitchDeg
            lastVmYawDeg = p.yawDeg
            lastVmPitchDeg = p.pitchDeg
            val swayScale = 1f - ads * 0.72f
            vmSwayX = (vmSwayX - rawYawDelta * 0.0018f * swayScale).coerceIn(-0.045f, 0.045f)
            vmSwayY = (vmSwayY - pitchDelta * 0.0015f * swayScale).coerceIn(-0.038f, 0.038f)
        }
        val swayDecay = (1f - vmDt * 9.5f).coerceIn(0f, 1f)
        vmSwayX *= swayDecay
        vmSwayY *= swayDecay

        val breathScale = 1f - ads * 0.78f
        val breathX = sin(animClock * 1.6f) * 0.0045f * breathScale
        val breathY = sin(animClock * 3.2f) * 0.0032f * breathScale

        val isKnife = wSet.meshStyle == WeaponMeshStyle.KNIFE
        val xOff = (if (isKnife) 0.24f else 0.21f) * (1f - ads) - meleeSwing * 0.26f - sprint * 0.08f
        val yOff = -0.22f * (1f - ads * 0.45f) - reloadWave * 0.09f - throwDip * 0.14f - switchDip * 0.22f - landDip
        val zOff = -0.44f + ads * 0.08f + p.recoilPitch * 0.012f - meleeSwing * 0.22f
        val bobX = sin(p.walkPhase) * 0.015f * (1f - ads * 0.72f)
        val bobY = abs(cos(p.walkPhase)) * 0.014f * (1f - ads * 0.72f)
        val sprintRoll = sprint * -28f + (if (wSet.meshStyle == WeaponMeshStyle.REVOLVER && reloadProgress > 0f) reloadWave * 28f else 0f)
        val swayRoll = sprintRoll + vmSwayX * 165f
        val reloadPitch = (if (p.isReloading) -22f * reloadWave else p.recoilPitch * 2.2f) + meleeSwing * 46f + switchDip * 28f
        val yaw = 180f + sprint * 28f + meleeSwing * 38f

        val wx = xOff + bobX + vmSwayX + breathX
        val wy = yOff - bobY + vmSwayY + breathY
        val wz = zOff
        val boltKick = (p.fireAnimTimer / 0.14f).coerceIn(0f, 1f) * 0.055f

        drawWeaponSetWorld(
            set = wSet,
            x = wx, y = wy, z = wz,
            yawDeg = yaw, pitchDeg = -reloadPitch, rollDeg = swayRoll,
            boltKick = boltKick,
            boltCycleProgress = boltCycleProg,
            reloadProgress = reloadProgress,
            isTacticalReload = p.isTacticalReload
        )

        // First-Person Uniform Sleeves & Gloved Hands anchored to weapon grip & forend/magwell
        val leftMagReachX = when (wSet.meshStyle) {
            WeaponMeshStyle.STEN, WeaponMeshStyle.MG42_BELT -> -0.09f * reloadWave
            else -> 0f
        }
        val leftMagReachY = when (wSet.meshStyle) {
            WeaponMeshStyle.BREN_TOP_MAG -> 0.10f * reloadWave
            else -> -0.09f * reloadWave
        }
        val pumpFollowZ = if (wSet.isPumpSlide) sin(boltCycleProg * Math.PI.toFloat()) * 0.08f else 0f
        drawMesh(armSet.rightArm, wx + 0.04f, wy - 0.07f, wz + 0.11f, yawDeg = yaw - 172f, pitchDeg = reloadPitch * 0.6f, rollDeg = swayRoll * 0.4f)
        drawMesh(armSet.leftArm, wx - 0.11f * (1f - ads * 0.5f) + leftMagReachX, wy - 0.06f + leftMagReachY, wz - 0.10f + pumpFollowZ, yawDeg = yaw - 188f, pitchDeg = reloadPitch * 0.4f, rollDeg = swayRoll * 0.25f)

        // First-person Muzzle Flash starburst on shot
        if (p.fireAnimTimer > 0.08f) {
            fxBank?.muzzleFlash?.let { mf ->
                GLES20.glUniform1f(shader.uUnlitMode, 1f)
                drawMesh(mf, wx, wy + wSet.muzzleY, wz - wSet.muzzleZ * 0.72f, yawDeg = yaw, rollDeg = animClock * 720f, sx = 0.52f, sy = 0.52f, sz = 0.65f)
                GLES20.glUniform1f(shader.uUnlitMode, 0f)
            }
        }
    }

    private fun drawWeaponSetWorld(
        set: LowPolyModels.WeaponModelSet,
        x: Float, y: Float, z: Float,
        yawDeg: Float, pitchDeg: Float, rollDeg: Float,
        boltKick: Float,
        boltCycleProgress: Float,
        reloadProgress: Float,
        isTacticalReload: Boolean
    ) {
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, x, y, z)
        if (yawDeg != 0f) Matrix.rotateM(partMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (pitchDeg != 0f) Matrix.rotateM(partMatrix, 0, pitchDeg, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(partMatrix, 0, rollDeg, 0f, 0f, 1f)
        drawWeaponSetMatrix(set, partMatrix, boltKick, boltCycleProgress, reloadProgress, isTacticalReload)
    }

    private fun drawWeaponSetMatrix(
        set: LowPolyModels.WeaponModelSet,
        rootMat: FloatArray,
        boltKick: Float,
        boltCycleProgress: Float,
        reloadProgress: Float,
        isTacticalReload: Boolean
    ) {
        drawMeshMatrix(set.body, rootMat)

        val reloadWave = if (reloadProgress > 0f) sin(reloadProgress * Math.PI.toFloat()) else 0f
        val magMove = reloadWave * (if (isTacticalReload) 0.11f else 0.14f)

        set.magazine?.let { mag ->
            Matrix.setIdentityM(localMatrix, 0)
            when (set.meshStyle) {
                WeaponMeshStyle.STEN -> {
                    // Horizontal side magazine slides outward along -X
                    Matrix.translateM(localMatrix, 0, -magMove * 1.1f, 0f, 0f)
                }
                WeaponMeshStyle.BREN_TOP_MAG -> {
                    // Top-mounted curved magazine pulls straight UP + tilts
                    Matrix.translateM(localMatrix, 0, 0f, magMove * 1.15f, -magMove * 0.25f)
                    if (reloadWave > 0.01f) Matrix.rotateM(localMatrix, 0, -reloadWave * 18f, 1f, 0f, 0f)
                }
                WeaponMeshStyle.MG42_BELT -> {
                    // Belt drum swings down and tilts outward
                    Matrix.translateM(localMatrix, 0, -magMove * 0.4f, -magMove * 0.9f, 0f)
                    if (reloadWave > 0.01f) Matrix.rotateM(localMatrix, 0, reloadWave * 30f, 0f, 0f, 1f)
                }
                WeaponMeshStyle.GARAND -> {
                    // En-bloc clip pops upward into top receiver during reload
                    Matrix.translateM(localMatrix, 0, 0f, magMove * 0.85f, 0f)
                }
                WeaponMeshStyle.REVOLVER -> {
                    // Swing-out cylinder tilts left (-X)
                    Matrix.translateM(localMatrix, 0, -magMove * 0.35f, -magMove * 0.1f, 0f)
                    if (reloadWave > 0.01f) Matrix.rotateM(localMatrix, 0, reloadWave * 38f, 0f, 0f, 1f)
                }
                WeaponMeshStyle.SHOTGUN_PUMP -> {
                    val pumpSlide = (boltKick * 1.3f + sin(boltCycleProgress * Math.PI.toFloat()) * 0.11f + magMove * 0.4f).coerceAtMost(0.12f)
                    Matrix.translateM(localMatrix, 0, 0f, 0f, -pumpSlide)
                }
                else -> {
                    Matrix.translateM(localMatrix, 0, 0f, -magMove, 0f)
                }
            }
            Matrix.multiplyMM(partMatrix, 0, rootMat, 0, localMatrix, 0)
            drawMeshMatrix(mag, partMatrix)
        }

        set.boltOrSlide?.let { bolt ->
            Matrix.setIdentityM(localMatrix, 0)
            if (set.meshStyle == WeaponMeshStyle.BOLT_SNIPER) {
                // 4-step bolt action cycle: unlock (+58 deg), pull back (-0.085), push forward, lock down
                val cycle = boltCycleProgress.coerceIn(0f, 1f)
                val emptyRack = if (!isTacticalReload && reloadProgress > 0.68f) sin(((reloadProgress - 0.68f) / 0.32f) * Math.PI.toFloat()) else 0f
                val activeCycle = maxOf(cycle, emptyRack)
                val unlockDeg = when {
                    activeCycle <= 0f -> 0f
                    activeCycle < 0.25f -> (activeCycle / 0.25f) * 58f
                    activeCycle < 0.75f -> 58f
                    else -> ((1f - activeCycle) / 0.25f) * 58f
                }
                val pullBack = when {
                    activeCycle < 0.25f -> 0f
                    activeCycle < 0.50f -> ((activeCycle - 0.25f) / 0.25f) * 0.085f
                    activeCycle < 0.75f -> ((0.75f - activeCycle) / 0.25f) * 0.085f
                    else -> 0f
                }
                Matrix.translateM(localMatrix, 0, 0f, 0.046f, 0.01f - pullBack)
                if (unlockDeg != 0f) Matrix.rotateM(localMatrix, 0, unlockDeg, 0f, 0f, 1f)
            } else {
                val rackBack = if (!isTacticalReload && reloadProgress > 0.68f) {
                    sin(((reloadProgress - 0.68f) / 0.32f) * Math.PI.toFloat()) * 0.055f
                } else 0f
                Matrix.translateM(localMatrix, 0, 0f, 0f, -(boltKick + rackBack))
            }
            Matrix.multiplyMM(partMatrix, 0, rootMat, 0, localMatrix, 0)
            drawMeshMatrix(bolt, partMatrix)
        }
    }

    private fun drawVehicleSet(
        set: LowPolyModels.VehicleModelSet,
        x: Float, y: Float, z: Float,
        yawDeg: Float, pitchDeg: Float, rollDeg: Float,
        turretYawDeg: Float, barrelPitchDeg: Float, barrelRecoil: Float,
        wheelSpinDeg: Float, propSpinDeg: Float,
        steerAngleDeg: Float = 0f,
        suspensionBounce: Float = 0f,
        gearDeployBlend: Float = 1f,
        isPlane: Boolean,
        tint: Float
    ) {
        // Note: OpenGL rotateM(+pitch, 1,0,0) tilts +Z nose downward; simulation positive pitch = nose-up.
        val renderPitch = -pitchDeg
        val suspOffset = if (isPlane) 0f else suspensionBounce * 0.055f

        Matrix.setIdentityM(hullMatrix, 0)
        Matrix.translateM(hullMatrix, 0, x, y + suspOffset, z)
        if (yawDeg != 0f) Matrix.rotateM(hullMatrix, 0, yawDeg, 0f, 1f, 0f)
        if (renderPitch != 0f) Matrix.rotateM(hullMatrix, 0, renderPitch, 1f, 0f, 0f)
        if (rollDeg != 0f) Matrix.rotateM(hullMatrix, 0, rollDeg, 0f, 0f, 1f)

        drawMeshMatrix(set.hull, hullMatrix, tint, tint, tint)

        // Tank repeating track cleats sliding linearly along hull track loop
        set.trackTreads?.let { treads ->
            val sp = set.trackCleatSpacing.coerceAtLeast(0.15f)
            val rawShift = ((wheelSpinDeg / 360f) * 2.15f) % sp
            val wrappedShift = (if (rawShift < 0f) rawShift + sp else rawShift) - sp * 0.5f
            Matrix.setIdentityM(localMatrix, 0)
            Matrix.translateM(localMatrix, 0, 0f, 0f, wrappedShift)
            Matrix.multiplyMM(partMatrix, 0, hullMatrix, 0, localMatrix, 0)
            drawMeshMatrix(treads, partMatrix, tint, tint, tint)
        }

        // Individual spinning road wheels (tanks) or steerable + spinning tires (transports)
        set.wheelsOrTracks?.let { singleWheel ->
            if (set.wheelOffsetsZ.isNotEmpty()) {
                val hasTwoSides = set.wheelOffsetX > 0.05f
                val sideCount = if (hasTwoSides) 2 else 1
                for (wz in set.wheelOffsetsZ) {
                    val isFrontSteer = wz >= set.frontWheelZ && steerAngleDeg != 0f
                    for (sideIdx in 0 until sideCount) {
                        val wx = if (!hasTwoSides) 0f else if (sideIdx == 0) -set.wheelOffsetX else set.wheelOffsetX
                        Matrix.setIdentityM(localMatrix, 0)
                        Matrix.translateM(localMatrix, 0, wx, set.wheelCenterY, wz)
                        if (isFrontSteer) Matrix.rotateM(localMatrix, 0, steerAngleDeg, 0f, 1f, 0f)
                        if (wheelSpinDeg != 0f) Matrix.rotateM(localMatrix, 0, wheelSpinDeg, 1f, 0f, 0f)
                        Matrix.multiplyMM(partMatrix, 0, hullMatrix, 0, localMatrix, 0)
                        drawMeshMatrix(singleWheel, partMatrix, tint, tint, tint)
                    }
                }
            } else {
                drawMeshMatrix(singleWheel, hullMatrix, tint, tint, tint)
            }
        }

        if (isPlane) {
            // Spinning propeller(s) anchored at nose / twin engine nacelles inside airframe space
            set.turretOrProp?.let { prop ->
                val isTwin = set.propOffsetX > 0.01f
                val propCount = if (isTwin) 2 else 1
                for (pIdx in 0 until propCount) {
                    val ox = if (!isTwin) 0f else if (pIdx == 0) -set.propOffsetX else set.propOffsetX
                    Matrix.setIdentityM(localMatrix, 0)
                    Matrix.translateM(localMatrix, 0, ox, set.propOffsetY, set.propOffsetZ)
                    Matrix.rotateM(localMatrix, 0, propSpinDeg, 0f, 0f, 1f)
                    Matrix.multiplyMM(partMatrix, 0, hullMatrix, 0, localMatrix, 0)
                    drawMeshMatrix(prop, partMatrix, tint, tint, tint)
                }
            }
            // Retractable landing gear struts folding smoothly into wing roots at cruise altitude
            set.landingGear?.let { gear ->
                if (gearDeployBlend > 0.04f) {
                    val retractPitch = (1f - gearDeployBlend) * -86f
                    Matrix.setIdentityM(localMatrix, 0)
                    Matrix.translateM(localMatrix, 0, 0f, set.gearMountY, set.gearMountZ)
                    if (retractPitch != 0f) Matrix.rotateM(localMatrix, 0, retractPitch, 1f, 0f, 0f)
                    Matrix.multiplyMM(partMatrix, 0, hullMatrix, 0, localMatrix, 0)
                    drawMeshMatrix(gear, partMatrix, tint, tint, tint)
                }
            }
            // Deflecting aileron/elevator control surfaces
            set.controlSurface?.let { ctrl ->
                val elevDeflect = (pitchDeg * 0.45f).coerceIn(-18f, 18f)
                val ailDeflect = (rollDeg * 0.25f).coerceIn(-14f, 14f)
                Matrix.setIdentityM(localMatrix, 0)
                if (elevDeflect != 0f) Matrix.rotateM(localMatrix, 0, elevDeflect, 1f, 0f, 0f)
                if (ailDeflect != 0f) Matrix.rotateM(localMatrix, 0, ailDeflect, 0f, 0f, 1f)
                Matrix.multiplyMM(partMatrix, 0, hullMatrix, 0, localMatrix, 0)
                drawMeshMatrix(ctrl, partMatrix, tint, tint, tint)
            }
        } else {
            // Tank turret / AA shield hierarchically parented on hull so it stays flush on slopes
            set.turretOrProp?.let { turret ->
                val relTurretYaw = turretYawDeg - yawDeg
                Matrix.setIdentityM(localMatrix, 0)
                Matrix.rotateM(localMatrix, 0, relTurretYaw, 0f, 1f, 0f)
                Matrix.multiplyMM(turretMatrix, 0, hullMatrix, 0, localMatrix, 0)
                drawMeshMatrix(turret, turretMatrix, tint, tint, tint)

                set.barrel?.let { barrel ->
                    Matrix.setIdentityM(localMatrix, 0)
                    Matrix.translateM(localMatrix, 0, 0f, set.barrelPivotY, set.barrelPivotZ)
                    Matrix.rotateM(localMatrix, 0, -barrelPitchDeg, 1f, 0f, 0f)
                    val recOff = barrelRecoil * 0.42f
                    if (recOff != 0f) Matrix.translateM(localMatrix, 0, 0f, 0f, -recOff)
                    Matrix.multiplyMM(partMatrix, 0, turretMatrix, 0, localMatrix, 0)
                    drawMeshMatrix(barrel, partMatrix, tint, tint, tint)
                }
            }
        }
    }

    private fun drawArticulatedSoldier(
        set: LowPolyModels.SoldierModelSet,
        x: Float, y: Float, z: Float,
        yawDeg: Float, pitchDeg: Float,
        walkPhase: Float,
        speedRatio: Float = 0f,
        breathOffset: Float = 0f,
        crouchBlend: Float = 0f,
        sprintBlend: Float = 0f,
        adsBlend: Float = 0f,
        jumpAirBlend: Float = 0f,
        landAnim: Float = 0f,
        isDowned: Boolean = false,
        alive: Boolean = true,
        deathAnimTimer: Float = 0f,
        deathRollDir: Float = 1f,
        fireAnim: Float = 0f,
        meleeAnim: Float = 0f,
        throwAnim: Float = 0f,
        switchAnim: Float = 0f,
        boltCycleProgress: Float = 0f,
        hitFlashTimer: Float = 0f,
        reloadProgress: Float = 0f,
        isTacticalReload: Boolean = false,
        weaponId: String,
        finish: WeaponFinish,
        optic: OpticType,
        tintBoost: Float = 1.0f
    ) {
        val wSet = getOrBuildWeapon(weaponId, finish, optic)
        SoldierAnimator.computePoseInto(
            pitchDeg = pitchDeg,
            walkPhase = walkPhase,
            speedRatio = speedRatio,
            breathOffset = breathOffset,
            crouchBlend = crouchBlend,
            sprintBlend = sprintBlend,
            adsBlend = adsBlend,
            jumpAirBlend = jumpAirBlend,
            landAnimTimer = landAnim,
            fireAnimTimer = fireAnim,
            meleeAnimTimer = meleeAnim,
            throwAnimTimer = throwAnim,
            switchAnimTimer = switchAnim,
            boltCycleTimer = if (boltCycleProgress > 0f) (1f - boltCycleProgress) * 0.55f else 0f,
            hitFlashTimer = hitFlashTimer,
            reloadProgress = reloadProgress,
            isTacticalReload = isTacticalReload,
            isDowned = isDowned,
            alive = alive,
            deathAnimTimer = deathAnimTimer,
            deathRollDir = deathRollDir,
            weaponStyle = wSet.meshStyle,
            out = soldierPose
        )
        SoldierAnimator.buildSkeletonMatrices(x, y, z, yawDeg, soldierPose, boneMatrices)

        drawMeshMatrix(set.pelvis, boneMatrices.pelvis, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.chest, boneMatrices.chest, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.head, boneMatrices.head, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.helmet, boneMatrices.head, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.upperArmLeft, boneMatrices.upperArmLeft, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.forearmLeft, boneMatrices.forearmLeft, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.upperArmRight, boneMatrices.upperArmRight, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.forearmRight, boneMatrices.forearmRight, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.thighLeft, boneMatrices.thighLeft, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.shinLeft, boneMatrices.shinLeft, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.thighRight, boneMatrices.thighRight, tintBoost, tintBoost, tintBoost)
        drawMeshMatrix(set.shinRight, boneMatrices.shinRight, tintBoost, tintBoost, tintBoost)

        drawWeaponSetMatrix(
            set = wSet,
            rootMat = boneMatrices.weapon,
            boltKick = (fireAnim / 0.14f).coerceIn(0f, 1f) * 0.04f,
            boltCycleProgress = boltCycleProgress,
            reloadProgress = reloadProgress,
            isTacticalReload = isTacticalReload
        )
    }

    private fun atmosphereFor(map: MapDefinition): LightingAtmosphere = when (map.weather) {
        WeatherType.SNOW_STORM -> LightingAtmosphere(
            sunDir = Vec3(0.45f, 0.52f, 0.62f),
            sunR = 0.88f, sunG = 0.93f, sunB = 1.02f,
            skyAmbR = 0.48f, skyAmbG = 0.56f, skyAmbB = 0.66f,
            gndAmbR = 0.30f, gndAmbG = 0.32f, gndAmbB = 0.36f,
            zenithR = 0.36f, zenithG = 0.44f, zenithB = 0.56f,
            rimStrength = 0.42f
        )
        WeatherType.SAND_STORM, WeatherType.CANYON_DUST -> LightingAtmosphere(
            sunDir = Vec3(0.65f, 0.72f, 0.32f),
            sunR = 1.10f, sunG = 0.92f, sunB = 0.68f,
            skyAmbR = 0.62f, skyAmbG = 0.52f, skyAmbB = 0.38f,
            gndAmbR = 0.38f, gndAmbG = 0.30f, gndAmbB = 0.20f,
            zenithR = 0.62f, zenithG = 0.50f, zenithB = 0.35f,
            rimStrength = 0.36f
        )
        WeatherType.CLEAR_DAWN -> LightingAtmosphere(
            sunDir = Vec3(0.82f, 0.34f, 0.45f),
            sunR = 1.12f, sunG = 0.84f, sunB = 0.58f,
            skyAmbR = 0.46f, skyAmbG = 0.48f, skyAmbB = 0.58f,
            gndAmbR = 0.26f, gndAmbG = 0.24f, gndAmbB = 0.20f,
            zenithR = 0.32f, zenithG = 0.40f, zenithB = 0.58f,
            rimStrength = 0.48f
        )
        WeatherType.INDUSTRIAL_SMOKE -> LightingAtmosphere(
            sunDir = Vec3(0.45f, 0.65f, 0.40f),
            sunR = 0.96f, sunG = 0.74f, sunB = 0.54f,
            skyAmbR = 0.28f, skyAmbG = 0.30f, skyAmbB = 0.35f,
            gndAmbR = 0.20f, gndAmbG = 0.16f, gndAmbB = 0.14f,
            zenithR = 0.14f, zenithG = 0.15f, zenithB = 0.19f,
            rimStrength = 0.50f
        )
        WeatherType.OVERCAST_RAIN, WeatherType.FOGGY_FOREST, WeatherType.SWAMP_MIST -> LightingAtmosphere(
            sunDir = Vec3(0.40f, 0.82f, 0.38f),
            sunR = 0.86f, sunG = 0.90f, sunB = 0.94f,
            skyAmbR = 0.40f, skyAmbG = 0.45f, skyAmbB = 0.48f,
            gndAmbR = 0.22f, gndAmbG = 0.23f, gndAmbB = 0.20f,
            zenithR = 0.26f, zenithG = 0.32f, zenithB = 0.36f,
            rimStrength = 0.38f
        )
        else -> LightingAtmosphere(
            sunDir = Vec3(0.55f, 0.85f, 0.35f),
            sunR = 1.04f, sunG = 0.98f, sunB = 0.86f,
            skyAmbR = 0.44f, skyAmbG = 0.54f, skyAmbB = 0.66f,
            gndAmbR = 0.26f, gndAmbG = 0.24f, gndAmbB = 0.19f,
            zenithR = 0.22f, zenithG = 0.44f, zenithB = 0.72f,
            rimStrength = 0.40f
        )
    }

    private fun getOrBuildSoldier(
        faction: Faction,
        uniformStyle: Int,
        helmetStyle: Int,
        facePaint: Int,
        backpackStyle: Int,
        highDetail: Boolean,
        combatClass: com.example.game.core.CombatClass = com.example.game.core.CombatClass.ASSAULT
    ): LowPolyModels.SoldierModelSet {
        val lodTag = if (highDetail) "hi" else "lo"
        val key = "${faction.id}_${combatClass.id}_${uniformStyle}_${helmetStyle}_${facePaint}_${backpackStyle}_$lodTag"
        soldierMeshCache[key]?.let { return it }
        if (soldierMeshCache.size >= 24) {
            val oldest = soldierMeshCache.keys.first()
            soldierMeshCache.remove(oldest)?.dispose()
        }
        return LowPolyModels.buildSoldierSet(faction, uniformStyle, helmetStyle, facePaint, backpackStyle, highDetail, combatClass)
            .also { soldierMeshCache[key] = it }
    }

    private fun getOrBuildFirstPersonArms(faction: Faction, uniformStyle: Int): LowPolyModels.FirstPersonArmSet {
        val key = "${faction.id}_$uniformStyle"
        fpArmCache[key]?.let { return it }
        if (fpArmCache.size >= 12) {
            val oldest = fpArmCache.keys.first()
            fpArmCache.remove(oldest)?.dispose()
        }
        return LowPolyModels.buildFirstPersonArms(faction, uniformStyle)
            .also { fpArmCache[key] = it }
    }

    private fun getOrBuildWeapon(weaponId: String, finish: WeaponFinish, optic: OpticType): LowPolyModels.WeaponModelSet {
        val key = "${weaponId}_${finish.id}_${optic.id}"
        weaponMeshCache[key]?.let { return it }
        if (weaponMeshCache.size >= 14) {
            val oldest = weaponMeshCache.keys.first()
            weaponMeshCache.remove(oldest)?.dispose()
        }
        return LowPolyModels.buildWeaponSet(WeaponCatalog.byId(weaponId), finish.r, finish.g, finish.b, optic)
            .also { weaponMeshCache[key] = it }
    }

    private fun getOrBuildVehicle(
        spec: com.example.game.vehicles.VehicleSpec,
        paint: VehiclePaint,
        wearLevel: Float = 0.30f,
        exteriorKitIndex: Int = 0
    ): LowPolyModels.VehicleModelSet {
        val wearBucket = (wearLevel.coerceIn(0f, 1f) * 4f).roundToInt()
        val kit = exteriorKitIndex.coerceIn(0, 2)
        val key = vehicleCacheKey(spec.id, paint.id, wearLevel, exteriorKitIndex)
        vehicleMeshCache[key]?.let { return it }
        if (vehicleMeshCache.size >= 10) {
            val oldest = vehicleMeshCache.keys.first()
            vehicleMeshCache.remove(oldest)?.dispose()
        }
        return LowPolyModels.buildVehicleSet(spec, paint.r, paint.g, paint.b, wearBucket / 4f, kit)
            .also { vehicleMeshCache[key] = it }
    }

    companion object {
        private const val FIXED_SIM_DT = 1f / 60f

        internal fun vehicleCacheKey(
            specId: String,
            paintId: String,
            wearLevel: Float,
            exteriorKitIndex: Int
        ): String {
            val wearBucket = (wearLevel.coerceIn(0f, 1f) * 4f).roundToInt()
            val kit = exteriorKitIndex.coerceIn(0, 2)
            return "${specId}_${paintId}_w${wearBucket}_k${kit}"
        }
    }
}
