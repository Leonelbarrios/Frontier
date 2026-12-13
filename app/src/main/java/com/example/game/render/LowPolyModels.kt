package com.example.game.render

import com.example.game.core.Faction
import com.example.game.core.HelmetStyle
import com.example.game.vehicles.VehicleCategory
import com.example.game.vehicles.VehicleSpec
import com.example.game.weapons.OpticType
import com.example.game.weapons.WeaponMeshStyle
import com.example.game.weapons.WeaponSpec
import kotlin.math.cos
import kotlin.math.sin

/**
 * Polyfield-inspired commercial low-poly military 3D models:
 * - Articulated human-proportioned soldiers (LOD0 & LOD1) with sculpted heads, collars, webbing, gloves, boots & faction gear
 * - First-person uniform sleeves & gloved hands
 * - Multi-part weapons (receiver/barrel/stock, animated magazine, reciprocating bolt/slide)
 * - Multi-part articulated vehicles (hull, rotating turret, elevating/recoiling barrel, spinning wheels/propellers)
 */
object LowPolyModels {

    // === 13-PART HIERARCHICAL ARTICULATED SOLDIER SKELETON ===
    data class SoldierModelSet(
        val pelvis: GpuMesh,
        val chest: GpuMesh,
        val head: GpuMesh,
        val helmet: GpuMesh,
        val upperArmLeft: GpuMesh,
        val forearmLeft: GpuMesh,
        val upperArmRight: GpuMesh,
        val forearmRight: GpuMesh,
        val thighLeft: GpuMesh,
        val shinLeft: GpuMesh,
        val thighRight: GpuMesh,
        val shinRight: GpuMesh
    ) {
        val torso: GpuMesh get() = chest
        fun dispose() {
            pelvis.dispose(); chest.dispose(); head.dispose(); helmet.dispose()
            upperArmLeft.dispose(); forearmLeft.dispose()
            upperArmRight.dispose(); forearmRight.dispose()
            thighLeft.dispose(); shinLeft.dispose()
            thighRight.dispose(); shinRight.dispose()
        }
    }

    data class FirstPersonArmSet(
        val leftArm: GpuMesh,
        val rightArm: GpuMesh
    ) {
        fun dispose() {
            leftArm.dispose(); rightArm.dispose()
        }
    }

    fun buildSoldierSet(
        faction: Faction,
        uniformStyle: Int = 0,
        helmetChoice: Int = 0,
        facePaint: Int = 0,
        backpackStyle: Int = 0,
        highDetail: Boolean = true
    ): SoldierModelSet {
        val ur = when (uniformStyle) {
            1 -> (faction.uniformR + 0.14f).coerceAtMost(0.84f)
            2 -> faction.uniformR * 0.84f
            3 -> faction.uniformR * 0.92f
            else -> faction.uniformR
        }
        val ug = when (uniformStyle) {
            1 -> (faction.uniformG + 0.14f).coerceAtMost(0.84f)
            2 -> faction.uniformG * 0.89f
            else -> faction.uniformG
        }
        val ub = when (uniformStyle) {
            1 -> (faction.uniformB + 0.16f).coerceAtMost(0.84f)
            2 -> faction.uniformB * 0.82f
            else -> faction.uniformB
        }
        val strapR = faction.accentR
        val strapG = faction.accentG
        val strapB = faction.accentB
        val segs = if (highDetail) 8 else 6

        // 1. Pelvis / Hip Root (origin = hip center at (0,0,0), extends -0.08..+0.12)
        val pelvisMesh = MeshBuilder(if (highDetail) 1536 else 896).apply {
            setCloth(ao = 0.93f)
            val skirtH = if (uniformStyle == 1) 0.25f else 0.17f
            addChamferedPrism(0f, 0.0f, 0f, 0.36f, 0.23f, 0.32f, 0.20f, skirtH, 0.24f, ur * 0.92f, ug * 0.92f, ub * 0.92f)
            setLeather(ao = 0.88f)
            addChamferedPrism(0f, 0.085f, 0f, 0.34f, 0.215f, 0.34f, 0.215f, 0.052f, 0.22f, 0.17f, 0.12f, 0.09f)
            setSteel()
            addBox(0f, 0.085f, 0.114f, 0.055f, 0.040f, 0.018f, 0.56f, 0.50f, 0.32f)
            setCanvas(ao = 0.90f)
            addBox(-0.105f, 0.088f, 0.120f, 0.085f, 0.092f, 0.048f, strapR, strapG, strapB)
            addBox(0.105f, 0.088f, 0.120f, 0.085f, 0.092f, 0.048f, strapR, strapG, strapB)
            if (highDetail) {
                setPaintedMetal()
                addCylinder(0.185f, 0.06f, -0.02f, 0.042f, 0.036f, 0.11f, 6, 0.26f, 0.28f, 0.22f)
                if (faction == Faction.GERMANY) {
                    addCylinder(-0.08f, 0.04f, -0.165f, 0.050f, 0.050f, 0.21f, 8, 0.24f, 0.27f, 0.25f, axis = 0)
                }
            }
        }.build()

        // 2. Spine / Ribcage Chest (origin = lumbar waist pivot (0,0,0), extends 0..+0.39)
        val chestMesh = MeshBuilder(if (highDetail) 2560 else 1280).apply {
            setCloth(ao = 0.96f)
            addChamferedPrism(0f, 0.16f, 0f, 0.31f, 0.19f, 0.42f, 0.24f, 0.34f, 0.28f, ur, ug, ub)
            addChamferedPrism(0f, 0.32f, 0f, 0.41f, 0.23f, 0.29f, 0.18f, 0.08f, 0.30f, ur * 0.96f, ug * 0.96f, ub * 0.96f)
            addCylinder(0f, 0.37f, 0f, 0.090f, 0.080f, 0.065f, segs, ur * 0.82f, ug * 0.82f, ub * 0.82f)
            if (highDetail) {
                addRotatedBox(-0.04f, 0.27f, 0.115f, 0.05f, 0.14f, 0.02f, rollDeg = -14f, r = ur * 0.88f, g = ug * 0.88f, b = ub * 0.88f)
                addRotatedBox(0.04f, 0.27f, 0.115f, 0.05f, 0.14f, 0.02f, rollDeg = 14f, r = ur * 0.88f, g = ug * 0.88f, b = ub * 0.88f)
            }
            setCanvas(ao = 0.90f)
            addRotatedBox(-0.095f, 0.18f, 0.112f, 0.042f, 0.30f, 0.022f, pitchDeg = -5f, r = strapR, g = strapG, b = strapB)
            addRotatedBox(0.095f, 0.18f, 0.112f, 0.042f, 0.30f, 0.022f, pitchDeg = -5f, r = strapR, g = strapG, b = strapB)
            val packW = if (backpackStyle == 1) 0.30f else 0.25f
            val packH = if (backpackStyle == 1) 0.34f else 0.27f
            addChamferedPrism(0f, 0.17f, -0.165f, packW, 0.12f, packW * 0.88f, 0.10f, packH, 0.25f, strapR * 1.12f, strapG * 1.12f, strapB * 1.12f)
            addCylinder(0f, 0.32f, -0.165f, 0.048f, 0.048f, packW * 0.96f, segs, 0.36f, 0.33f, 0.26f, axis = 0)
            if (highDetail && faction != Faction.GERMANY) {
                setWood()
                addCylinder(0.11f, 0.16f, -0.23f, 0.015f, 0.015f, 0.26f, 6, 0.42f, 0.28f, 0.16f)
            }
        }.build()

        // 3. Neck & Sculpted Low-Poly Head (origin = base of neck at (0,0,0))
        val headMesh = MeshBuilder(1536).apply {
            val skinR = 0.78f; val skinG = 0.61f; val skinB = 0.49f
            setSkin(ao = 0.95f)
            addCylinder(0f, 0.03f, 0f, 0.062f, 0.056f, 0.09f, segs, skinR * 0.88f, skinG * 0.88f, skinB * 0.88f)
            addFacetedSphere(0f, 0.165f, 0f, 0.098f, 0.118f, 0.108f, latSteps = if (highDetail) 4 else 3, lonSteps = segs, r = skinR, g = skinG, b = skinB)
            addChamferedPrism(0f, 0.095f, 0.012f, 0.10f, 0.11f, 0.14f, 0.15f, 0.085f, 0.34f, skinR * 0.94f, skinG * 0.92f, skinB * 0.90f)
            addBox(0f, 0.175f, 0.092f, 0.125f, 0.022f, 0.026f, 0.22f, 0.17f, 0.14f)
            addTaperedBox(0f, 0.135f, 0.102f, 0.028f, 0.032f, 0.018f, 0.020f, 0.048f, skinR * 0.95f, skinG * 0.91f, skinB * 0.88f)
            if (highDetail) {
                addBox(-0.038f, 0.156f, 0.093f, 0.022f, 0.014f, 0.014f, 0.16f, 0.14f, 0.13f)
                addBox(0.038f, 0.156f, 0.093f, 0.022f, 0.014f, 0.014f, 0.16f, 0.14f, 0.13f)
                addBox(-0.098f, 0.145f, 0f, 0.018f, 0.042f, 0.026f, skinR * 0.9f, skinG * 0.86f, skinB * 0.82f)
                addBox(0.098f, 0.145f, 0f, 0.018f, 0.042f, 0.026f, skinR * 0.9f, skinG * 0.86f, skinB * 0.82f)
            }
            if (facePaint > 0) {
                val pr = if (facePaint == 2) 0.14f else 0.20f
                val pg = if (facePaint == 1) 0.30f else 0.16f
                val pb = 0.14f
                addRotatedBox(-0.046f, 0.125f, 0.092f, 0.048f, 0.020f, 0.015f, rollDeg = -18f, r = pr, g = pg, b = pb)
                addRotatedBox(0.046f, 0.125f, 0.092f, 0.048f, 0.020f, 0.015f, rollDeg = 18f, r = pr, g = pg, b = pb)
            }
        }.build()

        // 4. Historical Faction Helmet (same neck origin as head)
        val helmetStyle = if (helmetChoice == 2) HelmetStyle.FIELD_CAP else faction.helmetStyle
        val helmetMesh = MeshBuilder(1024).apply {
            val hr = faction.accentR * 0.96f
            val hg = faction.accentG * 0.96f
            val hb = faction.accentB * 0.96f
            setPaintedMetal(ao = 0.98f)
            when (helmetStyle) {
                HelmetStyle.BRODIE -> {
                    addCylinder(0f, 0.21f, 0f, 0.185f, 0.175f, 0.024f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.215f, 0f, 0.122f, 0.088f, 0.126f, 3, 10, hr * 1.05f, hg * 1.05f, hb * 1.05f)
                }
                HelmetStyle.STAHLHELM -> {
                    addCylinder(0f, 0.195f, -0.015f, 0.148f, 0.128f, 0.075f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.225f, 0f, 0.124f, 0.092f, 0.132f, 3, 10, hr * 1.05f, hg * 1.05f, hb * 1.05f)
                    addRotatedBox(0f, 0.198f, 0.105f, 0.175f, 0.022f, 0.055f, pitchDeg = 12f, r = hr, g = hg, b = hb)
                }
                HelmetStyle.M1_POT -> {
                    addCylinder(0f, 0.21f, 0f, 0.134f, 0.122f, 0.075f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.23f, 0f, 0.122f, 0.085f, 0.130f, 3, 10, hr * 1.04f, hg * 1.04f, hb * 1.04f)
                    addBox(0f, 0.19f, 0.115f, 0.15f, 0.018f, 0.04f, hr * 0.95f, hg * 0.95f, hb * 0.95f)
                }
                HelmetStyle.TYPE90 -> {
                    addCylinder(0f, 0.21f, 0f, 0.132f, 0.120f, 0.075f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.228f, 0f, 0.118f, 0.086f, 0.124f, 3, 10, hr, hg, hb)
                    setSteel()
                    addBox(0f, 0.23f, 0.122f, 0.026f, 0.026f, 0.014f, 0.78f, 0.65f, 0.24f)
                }
                else -> {
                    setCloth()
                    addCylinder(0f, 0.235f, 0f, 0.115f, 0.110f, 0.075f, 8, ur, ug, ub)
                    addRotatedBox(0f, 0.198f, 0.105f, 0.145f, 0.018f, 0.068f, pitchDeg = 10f, r = ur * 0.85f, g = ug * 0.85f, b = ub * 0.85f)
                }
            }
            if (helmetChoice == 1) {
                setCloth(ao = 0.85f)
                addCylinder(0f, 0.22f, 0f, 0.138f, 0.134f, 0.028f, 10, 0.25f, 0.29f, 0.21f)
            } else if (helmetChoice == 3) {
                setGlass()
                addBox(-0.042f, 0.225f, 0.126f, 0.062f, 0.036f, 0.028f, 0.16f, 0.22f, 0.26f)
                addBox(0.042f, 0.225f, 0.126f, 0.062f, 0.036f, 0.028f, 0.16f, 0.22f, 0.26f)
                setLeather()
                addCylinder(0f, 0.225f, 0f, 0.132f, 0.132f, 0.022f, 10, 0.15f, 0.14f, 0.13f)
            }
        }.build()

        // 5-6. Upper Arms (origin = shoulder joint (0,0,0), extends -0.24 down to elbow)
        fun buildUpperArm(): GpuMesh = MeshBuilder(512).apply {
            setCloth(ao = 0.94f)
            addFacetedSphere(0f, 0f, 0f, 0.066f, 0.060f, 0.066f, 3, segs, ur * 0.96f, ug * 0.96f, ub * 0.96f)
            addCylinder(0f, -0.12f, 0f, 0.050f, 0.060f, 0.24f, segs, ur, ug, ub)
        }.build()

        // 7-8. Forearms + Elbow Joint + Wrist Cuff + Gloved Hand + Fingers (origin = elbow joint (0,0,0), extends -0.26 down to palm)
        fun buildForearm(isLeft: Boolean): GpuMesh = MeshBuilder(640).apply {
            val thumbSign = if (isLeft) 1f else -1f
            setCloth(ao = 0.92f)
            addFacetedSphere(0f, 0f, 0f, 0.048f, 0.046f, 0.048f, 2, segs, ur * 0.92f, ug * 0.92f, ub * 0.92f)
            addCylinder(0f, -0.105f, 0f, 0.040f, 0.050f, 0.21f, segs, ur * 0.93f, ug * 0.93f, ub * 0.93f)
            // Rolled cuff + wrist
            addCylinder(0f, -0.20f, 0f, 0.044f, 0.044f, 0.032f, segs, ur * 0.85f, ug * 0.85f, ub * 0.85f)
            // Combat glove + sculpted thumb & finger cluster
            setLeather(ao = 0.88f)
            addChamferedPrism(0f, -0.245f, 0.008f, 0.056f, 0.066f, 0.062f, 0.072f, 0.068f, 0.28f, 0.20f, 0.16f, 0.13f)
            if (highDetail) {
                addRotatedBox(thumbSign * 0.034f, -0.248f, 0.034f, 0.022f, 0.042f, 0.024f, pitchDeg = -25f, r = 0.22f, g = 0.17f, b = 0.14f)
                addBox(0f, -0.285f, 0.018f, 0.052f, 0.032f, 0.044f, 0.18f, 0.14f, 0.12f)
            }
        }.build()

        // 9-10. Thighs (origin = hip joint (0,0,0), extends -0.36 down to knee)
        fun buildThigh(): GpuMesh = MeshBuilder(512).apply {
            setCloth(ao = 0.92f)
            addFacetedSphere(0f, 0f, 0f, 0.078f, 0.074f, 0.078f, 2, segs, ur * 0.90f, ug * 0.90f, ub * 0.90f)
            addCylinder(0f, -0.18f, 0f, 0.066f, 0.082f, 0.36f, segs, ur * 0.92f, ug * 0.92f, ub * 0.92f)
        }.build()

        // 11-12. Shins + Knee Joint + Puttee Gaiter + Ankle + Combat Boot (origin = knee joint (0,0,0), extends -0.37 down to sole)
        fun buildShin(): GpuMesh = MeshBuilder(640).apply {
            setCloth(ao = 0.90f)
            addFacetedSphere(0f, 0f, 0f, 0.064f, 0.062f, 0.068f, 2, segs, ur * 0.88f, ug * 0.88f, ub * 0.88f)
            addCylinder(0f, -0.145f, 0f, 0.052f, 0.065f, 0.28f, segs, strapR * 0.96f, strapG * 0.96f, strapB * 0.96f)
            setLeather(ao = 0.82f)
            addChamferedPrism(0f, -0.315f, 0.032f, 0.110f, 0.21f, 0.100f, 0.155f, 0.092f, 0.26f, 0.15f, 0.115f, 0.095f)
            addBox(0f, -0.364f, 0.032f, 0.114f, 0.022f, 0.22f, 0.09f, 0.07f, 0.06f)
        }.build()

        return SoldierModelSet(
            pelvis = pelvisMesh,
            chest = chestMesh,
            head = headMesh,
            helmet = helmetMesh,
            upperArmLeft = buildUpperArm(),
            forearmLeft = buildForearm(isLeft = true),
            upperArmRight = buildUpperArm(),
            forearmRight = buildForearm(isLeft = false),
            thighLeft = buildThigh(),
            shinLeft = buildShin(),
            thighRight = buildThigh(),
            shinRight = buildShin()
        )
    }

    fun buildFirstPersonArms(faction: Faction, uniformStyle: Int = 0): FirstPersonArmSet {
        val ur = if (uniformStyle == 1) (faction.uniformR + 0.14f).coerceAtMost(0.84f) else faction.uniformR
        val ug = if (uniformStyle == 1) (faction.uniformG + 0.14f).coerceAtMost(0.84f) else faction.uniformG
        val ub = if (uniformStyle == 1) (faction.uniformB + 0.16f).coerceAtMost(0.84f) else faction.uniformB

        fun buildSleeveArm(isLeft: Boolean): GpuMesh = MeshBuilder(640).apply {
            val sx = if (isLeft) -1f else 1f
            setCloth(ao = 0.94f)
            addRotatedBox(sx * 0.08f, -0.09f, 0.16f, 0.082f, 0.082f, 0.34f, pitchDeg = 18f, yawDeg = sx * -22f, r = ur, g = ug, b = ub)
            addRotatedBox(sx * 0.02f, -0.04f, 0.02f, 0.086f, 0.086f, 0.05f, pitchDeg = 18f, yawDeg = sx * -22f, r = ur * 0.85f, g = ug * 0.85f, b = ub * 0.85f)
            setLeather(ao = 0.90f)
            addChamferedPrism(0f, -0.02f, -0.03f, 0.070f, 0.085f, 0.064f, 0.075f, 0.068f, 0.26f, 0.22f, 0.17f, 0.13f)
        }.build()

        return FirstPersonArmSet(
            leftArm = buildSleeveArm(isLeft = true),
            rightArm = buildSleeveArm(isLeft = false)
        )
    }

    // === MULTI-PART DIFFERENTIATED 3D WEAPON MODELS ===
    data class WeaponModelSet(
        val body: GpuMesh,
        val magazine: GpuMesh?,
        val boltOrSlide: GpuMesh?,
        val muzzleZ: Float,
        val muzzleY: Float,
        val meshStyle: WeaponMeshStyle,
        val isPumpSlide: Boolean = false
    ) {
        fun dispose() {
            body.dispose()
            magazine?.dispose()
            boltOrSlide?.dispose()
        }
    }

    fun buildWeaponSet(
        spec: WeaponSpec,
        metalR: Float = 0.24f,
        metalG: Float = 0.26f,
        metalB: Float = 0.28f,
        optic: OpticType = OpticType.IRON_SIGHTS
    ): WeaponModelSet {
        val wr = spec.woodColorR; val wg = spec.woodColorG; val wb = spec.woodColorB
        var muzzleZ = 0.56f
        var muzzleY = 0.035f

        val bodyMesh = MeshBuilder(2048).apply {
            when (spec.meshStyle) {
                WeaponMeshStyle.STG_STYLE -> {
                    setWood()
                    addRotatedBox(0f, -0.025f, -0.24f, 0.042f, 0.105f, 0.27f, pitchDeg = -5f, r = wr, g = wg, b = wb)
                    setSteel()
                    addBox(0f, -0.025f, -0.375f, 0.044f, 0.11f, 0.015f, 0.16f, 0.17f, 0.18f) // buttplate
                    addChamferedPrism(0f, 0.02f, 0.07f, 0.054f, 0.35f, 0.050f, 0.35f, 0.082f, 0.22f, metalR, metalG, metalB)
                    // Trigger guard + trigger
                    addBox(0f, -0.038f, 0.01f, 0.014f, 0.028f, 0.055f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                    setLeather()
                    addRotatedBox(0f, -0.078f, -0.04f, 0.034f, 0.105f, 0.046f, pitchDeg = -18f, r = 0.22f, g = 0.16f, b = 0.12f) // grip
                    setSteel()
                    addBox(0f, 0.022f, 0.31f, 0.044f, 0.055f, 0.18f, metalR * 0.92f, metalG * 0.92f, metalB * 0.92f) // handguard
                    addCylinder(0f, 0.035f, 0.43f, 0.014f, 0.013f, 0.38f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.058f, 0.35f, 0.011f, 0.011f, 0.24f, 6, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f, axis = 2)
                    addBox(0f, 0.078f, 0.52f, 0.014f, 0.034f, 0.02f, metalR, metalG, metalB) // hooded front sight
                    addBox(0f, 0.074f, 0.02f, 0.024f, 0.022f, 0.03f, metalR, metalG, metalB) // rear sight
                    muzzleZ = 0.62f; muzzleY = 0.035f
                }
                WeaponMeshStyle.GARAND, WeaponMeshStyle.M1_CARBINE -> {
                    setWood()
                    addRotatedBox(0f, -0.028f, -0.22f, 0.044f, 0.098f, 0.31f, pitchDeg = -6f, r = wr, g = wg, b = wb)
                    addChamferedPrism(0f, 0.010f, 0.16f, 0.052f, 0.48f, 0.046f, 0.46f, 0.064f, 0.25f, wr * 1.04f, wg * 1.04f, wb * 1.04f)
                    setSteel()
                    addBox(0f, 0.044f, 0.08f, 0.048f, 0.048f, 0.24f, metalR, metalG, metalB)
                    addBox(0f, -0.028f, -0.02f, 0.014f, 0.026f, 0.05f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f)
                    addCylinder(0f, 0.035f, 0.49f, 0.014f, 0.012f, 0.32f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.012f, 0.43f, 0.010f, 0.010f, 0.16f, 6, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f, axis = 2)
                    addBox(0f, 0.066f, 0.59f, 0.012f, 0.026f, 0.018f, metalR, metalG, metalB)
                    muzzleZ = 0.65f; muzzleY = 0.035f
                }
                WeaponMeshStyle.MP40, WeaponMeshStyle.STEN -> {
                    setSteel()
                    addCylinder(0f, 0.022f, 0.06f, 0.028f, 0.028f, 0.38f, 8, metalR, metalG, metalB, axis = 2) // tubular receiver
                    addRotatedBox(0f, -0.072f, -0.05f, 0.034f, 0.105f, 0.044f, pitchDeg = -14f, r = 0.16f, g = 0.16f, b = 0.17f)
                    addBox(0f, -0.028f, 0.01f, 0.014f, 0.024f, 0.05f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                    if (spec.meshStyle == WeaponMeshStyle.MP40) {
                        addBox(0f, -0.028f, -0.20f, 0.014f, 0.016f, 0.24f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f) // folding stock bars
                        addBox(0f, -0.035f, 0.13f, 0.042f, 0.045f, 0.065f, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f) // magwell
                    } else {
                        // Sten wire loop stock
                        addBox(0f, -0.01f, -0.22f, 0.020f, 0.09f, 0.22f, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f)
                    }
                    addCylinder(0f, 0.025f, 0.35f, 0.015f, 0.014f, 0.28f, 8, metalR, metalG, metalB, axis = 2)
                    addBox(0f, 0.056f, 0.44f, 0.012f, 0.025f, 0.016f, metalR, metalG, metalB)
                    muzzleZ = 0.49f; muzzleY = 0.025f
                }
                WeaponMeshStyle.THOMPSON, WeaponMeshStyle.TYPE100 -> {
                    setWood()
                    addRotatedBox(0f, -0.032f, -0.22f, 0.042f, 0.095f, 0.28f, pitchDeg = -7f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.078f, -0.03f, 0.034f, 0.105f, 0.044f, pitchDeg = -14f, r = wr, g = wg, b = wb)
                    addBox(0f, -0.032f, 0.24f, 0.042f, 0.052f, 0.16f, wr, wg, wb)
                    setSteel()
                    addChamferedPrism(0f, 0.02f, 0.06f, 0.054f, 0.32f, 0.050f, 0.32f, 0.072f, 0.2f, metalR, metalG, metalB)
                    addCylinder(0f, 0.03f, 0.36f, 0.016f, 0.015f, 0.28f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.03f, 0.48f, 0.020f, 0.019f, 0.05f, 8, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f, axis = 2) // Cutts compensator
                    muzzleZ = 0.51f; muzzleY = 0.03f
                }
                WeaponMeshStyle.BREN_TOP_MAG, WeaponMeshStyle.MG42_BELT, WeaponMeshStyle.BAR_BOX -> {
                    setWood()
                    addRotatedBox(0f, -0.032f, -0.26f, 0.048f, 0.115f, 0.30f, pitchDeg = -4f, r = wr, g = wg, b = wb)
                    setSteel()
                    addChamferedPrism(0f, 0.02f, 0.08f, 0.070f, 0.44f, 0.064f, 0.44f, 0.088f, 0.22f, metalR, metalG, metalB)
                    addCylinder(0f, 0.03f, 0.49f, 0.022f, 0.017f, 0.46f, 8, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f, axis = 2)
                    // Carry handle & folded bipod
                    addBox(0f, 0.09f, 0.26f, 0.016f, 0.045f, 0.09f, 0.18f, 0.16f, 0.14f)
                    addCylinder(-0.042f, -0.02f, 0.44f, 0.009f, 0.009f, 0.28f, 6, 0.15f, 0.15f, 0.16f, axis = 2)
                    addCylinder(0.042f, -0.02f, 0.44f, 0.009f, 0.009f, 0.28f, 6, 0.15f, 0.15f, 0.16f, axis = 2)
                    muzzleZ = 0.72f; muzzleY = 0.03f
                }
                WeaponMeshStyle.SHOTGUN_PUMP -> {
                    setWood()
                    addRotatedBox(0f, -0.032f, -0.22f, 0.044f, 0.105f, 0.30f, pitchDeg = -7f, r = wr, g = wg, b = wb)
                    setSteel()
                    addChamferedPrism(0f, 0.02f, 0.04f, 0.054f, 0.24f, 0.050f, 0.24f, 0.074f, 0.22f, metalR, metalG, metalB)
                    addCylinder(0f, 0.042f, 0.38f, 0.017f, 0.016f, 0.48f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.008f, 0.34f, 0.014f, 0.014f, 0.40f, 8, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f, axis = 2)
                    muzzleZ = 0.62f; muzzleY = 0.042f
                }
                WeaponMeshStyle.BOLT_SNIPER -> {
                    setWood()
                    addRotatedBox(0f, -0.025f, -0.24f, 0.042f, 0.098f, 0.34f, pitchDeg = -6f, r = wr, g = wg, b = wb)
                    addChamferedPrism(0f, 0.014f, 0.18f, 0.046f, 0.54f, 0.040f, 0.52f, 0.058f, 0.25f, wr, wg, wb)
                    setSteel()
                    addBox(0f, 0.042f, 0.04f, 0.042f, 0.044f, 0.22f, metalR, metalG, metalB)
                    addCylinder(0f, 0.04f, 0.57f, 0.013f, 0.011f, 0.40f, 8, metalR, metalG, metalB, axis = 2)
                    addBox(0f, 0.065f, 0.72f, 0.010f, 0.025f, 0.015f, metalR, metalG, metalB)
                    muzzleZ = 0.77f; muzzleY = 0.04f
                }
                WeaponMeshStyle.PISTOL_AUTO, WeaponMeshStyle.REVOLVER -> {
                    setWood()
                    addRotatedBox(0f, -0.055f, -0.02f, 0.032f, 0.11f, 0.048f, pitchDeg = -16f, r = wr, g = wg, b = wb)
                    setSteel()
                    addBox(0f, 0.005f, 0.05f, 0.030f, 0.024f, 0.17f, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f) // frame
                    addBox(0f, -0.024f, 0.025f, 0.012f, 0.022f, 0.042f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f) // trigger guard
                    addCylinder(0f, 0.025f, 0.17f, 0.012f, 0.011f, 0.13f, 8, metalR, metalG, metalB, axis = 2)
                    muzzleZ = 0.24f; muzzleY = 0.025f
                }
                WeaponMeshStyle.KNIFE -> {
                    setLeather()
                    addCylinder(0f, 0f, 0f, 0.018f, 0.017f, 0.12f, 8, wr, wg, wb, axis = 2)
                    setSteel()
                    addBox(0f, 0f, 0.065f, 0.054f, 0.016f, 0.012f, 0.54f, 0.46f, 0.28f) // brass crossguard
                    addTaperedBox(0f, 0f, 0.18f, 0.008f, 0.22f, 0.003f, 0.22f, 0.032f, 0.78f, 0.80f, 0.84f)
                    muzzleZ = 0.30f; muzzleY = 0f
                }
                WeaponMeshStyle.LAUNCHER_AT -> {
                    setPaintedMetal()
                    addCylinder(0f, 0.03f, 0.08f, 0.046f, 0.046f, 0.86f, 10, 0.34f, 0.38f, 0.26f, axis = 2)
                    addBox(0f, 0.08f, 0.14f, 0.016f, 0.045f, 0.02f, 0.18f, 0.18f, 0.19f) // flip sight
                    addCylinder(0f, 0.03f, 0.58f, 0.046f, 0.095f, 0.18f, 10, 0.25f, 0.29f, 0.20f, axis = 2)
                    muzzleZ = 0.67f; muzzleY = 0.03f
                }
            }

            // Optic attachment on top rail
            if (spec.meshStyle != WeaponMeshStyle.KNIFE && spec.meshStyle != WeaponMeshStyle.LAUNCHER_AT) {
                setSteel()
                when (optic) {
                    OpticType.LATTEY_1_5X, OpticType.NYDAR_REFLEX -> {
                        addBox(0f, 0.072f, 0.04f, 0.022f, 0.020f, 0.05f, 0.15f, 0.16f, 0.18f)
                        addCylinder(0f, 0.092f, 0.04f, 0.018f, 0.018f, 0.09f, 8, 0.14f, 0.15f, 0.17f, axis = 2)
                        setGlass()
                        addCylinder(0f, 0.092f, 0.085f, 0.014f, 0.014f, 0.008f, 8, 0.38f, 0.66f, 0.78f, axis = 2)
                    }
                    OpticType.ZF4_3X, OpticType.LONG_6X -> {
                        val len = if (optic == OpticType.LONG_6X) 0.26f else 0.18f
                        addBox(0f, 0.074f, 0.01f, 0.024f, 0.024f, 0.022f, 0.15f, 0.16f, 0.18f)
                        addBox(0f, 0.074f, 0.08f, 0.024f, 0.024f, 0.022f, 0.15f, 0.16f, 0.18f)
                        addCylinder(0f, 0.096f, 0.045f, 0.020f, 0.025f, len, 8, 0.13f, 0.14f, 0.16f, axis = 2)
                        setGlass()
                        addCylinder(0f, 0.096f, 0.045f - len * 0.5f, 0.017f, 0.017f, 0.008f, 8, 0.32f, 0.54f, 0.68f, axis = 2)
                    }
                    OpticType.IRON_SIGHTS -> Unit
                }
            }
        }.build()

        // Independent Magazine / Pump Forend Mesh (animates down/forward during reload or pump!)
        val magMesh: GpuMesh? = when (spec.meshStyle) {
            WeaponMeshStyle.STG_STYLE -> MeshBuilder(256).apply {
                setSteel()
                addRotatedBox(0f, -0.11f, 0.115f, 0.032f, 0.165f, 0.056f, pitchDeg = 14f, r = metalR * 0.85f, g = metalG * 0.85f, b = metalB * 0.85f)
            }.build()
            WeaponMeshStyle.M1_CARBINE -> MeshBuilder(192).apply {
                setSteel()
                addBox(0f, -0.075f, 0.12f, 0.028f, 0.13f, 0.048f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
            }.build()
            WeaponMeshStyle.MP40 -> MeshBuilder(192).apply {
                setSteel()
                addBox(0f, -0.125f, 0.135f, 0.030f, 0.185f, 0.044f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
            }.build()
            WeaponMeshStyle.STEN -> MeshBuilder(192).apply {
                setSteel()
                addBox(-0.12f, 0.022f, 0.14f, 0.18f, 0.036f, 0.044f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
            }.build()
            WeaponMeshStyle.THOMPSON, WeaponMeshStyle.TYPE100 -> MeshBuilder(192).apply {
                setSteel()
                addBox(0f, -0.11f, 0.12f, 0.032f, 0.165f, 0.046f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
            }.build()
            WeaponMeshStyle.BREN_TOP_MAG -> MeshBuilder(192).apply {
                setSteel()
                addRotatedBox(0f, 0.145f, 0.12f, 0.034f, 0.175f, 0.056f, pitchDeg = 10f, r = metalR * 0.82f, g = metalG * 0.82f, b = metalB * 0.82f)
            }.build()
            WeaponMeshStyle.MG42_BELT -> MeshBuilder(256).apply {
                setPaintedMetal()
                addCylinder(-0.072f, -0.01f, 0.12f, 0.062f, 0.062f, 0.095f, 8, 0.34f, 0.38f, 0.25f, axis = 0)
            }.build()
            WeaponMeshStyle.BAR_BOX -> MeshBuilder(192).apply {
                setSteel()
                addBox(0f, -0.088f, 0.12f, 0.034f, 0.135f, 0.056f, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f)
            }.build()
            WeaponMeshStyle.GARAND -> MeshBuilder(192).apply {
                setSteel()
                addBox(0f, 0.045f, 0.08f, 0.024f, 0.045f, 0.052f, 0.36f, 0.34f, 0.24f)
            }.build()
            WeaponMeshStyle.REVOLVER -> MeshBuilder(192).apply {
                setSteel()
                addCylinder(0f, 0.022f, 0.05f, 0.026f, 0.026f, 0.065f, 8, metalR * 0.92f, metalG * 0.92f, metalB * 0.92f, axis = 2)
            }.build()
            WeaponMeshStyle.SHOTGUN_PUMP -> MeshBuilder(192).apply {
                setWood()
                addBox(0f, 0.005f, 0.28f, 0.048f, 0.045f, 0.16f, wr, wg, wb)
            }.build()
            else -> null
        }

        // Independent Bolt / Reciprocating Slide Mesh (animates backward on fire & rotates on bolt-action!)
        val boltMesh: GpuMesh? = when (spec.meshStyle) {
            WeaponMeshStyle.KNIFE, WeaponMeshStyle.LAUNCHER_AT, WeaponMeshStyle.REVOLVER -> null
            WeaponMeshStyle.PISTOL_AUTO -> MeshBuilder(192).apply {
                setSteel()
                addBox(0f, 0.028f, 0.05f, 0.034f, 0.028f, 0.18f, metalR * 1.08f, metalG * 1.08f, metalB * 1.08f)
            }.build()
            WeaponMeshStyle.BOLT_SNIPER -> MeshBuilder(192).apply {
                setSteel()
                addCylinder(0f, 0f, 0f, 0.012f, 0.012f, 0.09f, 6, metalR * 1.2f, metalG * 1.2f, metalB * 1.2f, axis = 2)
                addBox(0.038f, 0f, 0f, 0.056f, 0.015f, 0.015f, metalR * 1.25f, metalG * 1.25f, metalB * 1.25f)
                addFacetedSphere(0.068f, 0f, 0f, 0.014f, 0.014f, 0.014f, 2, 6, metalR * 1.3f, metalG * 1.3f, metalB * 1.3f)
            }.build()
            else -> MeshBuilder(192).apply {
                setSteel()
                addBox(0.036f, 0.036f, 0.06f, 0.028f, 0.018f, 0.022f, metalR * 1.2f, metalG * 1.2f, metalB * 1.2f)
            }.build()
        }

        return WeaponModelSet(
            body = bodyMesh,
            magazine = magMesh,
            boltOrSlide = boltMesh,
            muzzleZ = muzzleZ,
            muzzleY = muzzleY,
            meshStyle = spec.meshStyle,
            isPumpSlide = spec.meshStyle == WeaponMeshStyle.SHOTGUN_PUMP
        )
    }

    // === MULTI-PART ARTICULATED VEHICLES ===
    data class VehicleModelSet(
        val hull: GpuMesh,
        val turretOrProp: GpuMesh?,
        val barrel: GpuMesh?,
        val wheelsOrTracks: GpuMesh?,
        val trackTreads: GpuMesh? = null,
        val landingGear: GpuMesh? = null,
        val controlSurface: GpuMesh? = null,
        val barrelPivotY: Float = 0f,
        val barrelPivotZ: Float = 0f,
        val turretYawInHull: Boolean = false,
        val propOffsetX: Float = 0f,
        val propOffsetY: Float = 0f,
        val propOffsetZ: Float = 0f,
        val wheelOffsetX: Float = 0f,
        val wheelCenterY: Float = 0f,
        val wheelOffsetsZ: FloatArray = floatArrayOf(),
        val frontWheelZ: Float = 999f,
        val gearMountY: Float = -0.22f,
        val gearMountZ: Float = 0.58f,
        val trackCleatSpacing: Float = 0.36f
    ) {
        fun dispose() {
            hull.dispose()
            turretOrProp?.dispose()
            barrel?.dispose()
            wheelsOrTracks?.dispose()
            trackTreads?.dispose()
            landingGear?.dispose()
            controlSurface?.dispose()
        }
    }

    fun buildVehicleSet(spec: VehicleSpec, paintR: Float, paintG: Float, paintB: Float): VehicleModelSet {
        return when {
            spec.category.isTank() -> {
                val w = spec.width; val l = spec.length; val h = spec.height * 0.5f
                val hull = MeshBuilder(2400).apply {
                    setPaintedMetal(ao = 0.94f)
                    // Sloped front glacis & armored hull
                    addChamferedPrism(0f, h * 0.65f, 0f, w * 0.74f, l * 0.96f, w * 0.66f, l * 0.82f, h * 0.85f, 0.14f, paintR, paintG, paintB)
                    // Engine deck louver grille + exhaust mufflers
                    setSteel(ao = 0.82f)
                    addBox(0f, h * 1.09f, -l * 0.28f, w * 0.44f, 0.06f, l * 0.24f, 0.16f, 0.16f, 0.17f)
                    addCylinder(-w * 0.24f, h * 0.72f, -l * 0.49f, 0.09f, 0.09f, 0.55f, 8, 0.22f, 0.18f, 0.16f)
                    addCylinder(w * 0.24f, h * 0.72f, -l * 0.49f, 0.09f, 0.09f, 0.55f, 8, 0.22f, 0.18f, 0.16f)
                    // Armored Track Pods, Drive Sprockets & Mudguards
                    addBox(-w * 0.39f, h * 0.48f, 0f, w * 0.20f, h * 0.56f, l * 0.94f, 0.15f, 0.14f, 0.13f)
                    addBox(w * 0.39f, h * 0.48f, 0f, w * 0.20f, h * 0.56f, l * 0.94f, 0.15f, 0.14f, 0.13f)
                    setPaintedMetal()
                    addBox(-w * 0.39f, h * 0.84f, 0f, w * 0.26f, 0.09f, l * 1.02f, paintR * 0.9f, paintG * 0.9f, paintB * 0.9f)
                    addBox(w * 0.39f, h * 0.84f, 0f, w * 0.26f, 0.09f, l * 1.02f, paintR * 0.9f, paintG * 0.9f, paintB * 0.9f)
                    // Headlight & tow shackles
                    setEmissive(1.6f)
                    addCylinder(-w * 0.26f, h * 0.88f, l * 0.44f, 0.08f, 0.07f, 0.10f, 6, 0.95f, 0.90f, 0.72f, axis = 2)
                }.build()

                // Single centered road wheel with hubcap & rim detail — instanced per axle & spun around X
                val wheelR = (h * 0.28f).coerceIn(0.26f, 0.38f)
                val singleRoadWheel = MeshBuilder(384).apply {
                    setSteel(ao = 0.88f)
                    addCylinder(0f, 0f, 0f, wheelR, wheelR, 0.16f, 10, 0.20f, 0.19f, 0.18f, axis = 0)
                    setPaintedMetal(ao = 0.95f)
                    addCylinder(0f, 0f, 0f, wheelR * 0.72f, wheelR * 0.72f, 0.19f, 8, paintR * 0.86f, paintG * 0.86f, paintB * 0.86f, axis = 0)
                    setSteel(ao = 0.76f)
                    addBox(0f, 0f, 0f, 0.21f, wheelR * 1.32f, 0.055f, 0.14f, 0.14f, 0.15f)
                    addBox(0f, 0f, 0f, 0.21f, 0.055f, wheelR * 1.32f, 0.14f, 0.14f, 0.15f)
                }.build()

                // Repeating tank track cleats (top + bottom runs) shifted linearly along Z by wheel rotation
                val cleatSpacing = (l * 0.14f).coerceIn(0.30f, 0.46f)
                val trackTreads = MeshBuilder(768).apply {
                    setSteel(ao = 0.78f)
                    val topY = h * 0.78f
                    val botY = 0.04f
                    var zPos = -l * 0.44f
                    while (zPos <= l * 0.44f) {
                        addBox(-w * 0.44f, topY, zPos, w * 0.21f, 0.055f, 0.10f, 0.16f, 0.15f, 0.14f)
                        addBox(w * 0.44f, topY, zPos, w * 0.21f, 0.055f, 0.10f, 0.16f, 0.15f, 0.14f)
                        addBox(-w * 0.44f, botY, zPos, w * 0.21f, 0.055f, 0.10f, 0.14f, 0.13f, 0.12f)
                        addBox(w * 0.44f, botY, zPos, w * 0.21f, 0.055f, 0.10f, 0.14f, 0.13f, 0.12f)
                        zPos += cleatSpacing
                    }
                }.build()

                val tw = w * 0.56f; val tl = l * 0.46f; val th = spec.height * 0.42f
                val turretY = spec.height * 0.65f
                val turret = MeshBuilder(1024).apply {
                    setPaintedMetal(ao = 0.96f)
                    addChamferedPrism(0f, turretY, 0f, tw, tl, tw * 0.82f, tl * 0.80f, th, 0.24f, paintR * 1.05f, paintG * 1.05f, paintB * 1.05f)
                    // Commander Cupola + Stowage Bin + Gun Mantlet
                    addCylinder(-tw * 0.2f, turretY + th * 0.58f, -tl * 0.14f, 0.28f, 0.26f, 0.22f, 8, paintR * 0.95f, paintG * 0.95f, paintB * 0.95f)
                    addBox(0f, turretY + 0.04f, -tl * 0.56f, tw * 0.62f, th * 0.55f, 0.36f, paintR * 0.88f, paintG * 0.88f, paintB * 0.88f)
                    addBox(0f, turretY + 0.02f, tl * 0.46f, tw * 0.44f, th * 0.48f, 0.44f, paintR * 0.84f, paintG * 0.84f, paintB * 0.84f)
                }.build()

                val barrelY = turretY + 0.02f
                val barrelZ = tl * 0.46f
                val barrel = MeshBuilder(512).apply {
                    setSteel(ao = 0.94f)
                    val bLen = l * 0.72f
                    addCylinder(0f, 0f, bLen * 0.5f, 0.105f, 0.086f, bLen, 10, 0.20f, 0.21f, 0.22f, axis = 2)
                    // Muzzle brake
                    addBox(0f, 0f, bLen + 0.08f, 0.24f, 0.20f, 0.22f, 0.17f, 0.18f, 0.19f)
                }.build()

                VehicleModelSet(
                    hull = hull,
                    turretOrProp = turret,
                    barrel = barrel,
                    wheelsOrTracks = singleRoadWheel,
                    trackTreads = trackTreads,
                    barrelPivotY = barrelY,
                    barrelPivotZ = barrelZ,
                    turretYawInHull = true,
                    wheelOffsetX = w * 0.46f,
                    wheelCenterY = wheelR,
                    wheelOffsetsZ = floatArrayOf(-l * 0.36f, -l * 0.18f, 0f, l * 0.18f, l * 0.36f),
                    trackCleatSpacing = cleatSpacing
                )
            }

            spec.category.isPlane() -> {
                val l = spec.length; val span = spec.width
                val isTwinEngine = spec.id == "mosquito_fb" || spec.id == "ju88_bomber" || spec.id == "blenheim_mk1"
                val isGullWing = spec.id == "f4u_corsair" || spec.id == "ju87_stuka"
                val isAllies = spec.faction == Faction.UK || spec.faction == Faction.USA

                val airframe = MeshBuilder(2560).apply {
                    setPaintedMetal(ao = 0.96f)
                    // Tapered fuselage + nose cowling + spinner cone
                    addCylinder(0f, 0f, 0f, 0.52f, 0.24f, l * 0.86f, 10, paintR, paintG, paintB, axis = 2)
                    addCylinder(0f, 0f, l * 0.43f, 0.42f, 0.48f, l * 0.16f, 10, paintR * 0.82f, paintG * 0.82f, paintB * 0.82f, axis = 2)
                    // Faction nose stripe (yellow/gold Axis, invasion white/red Allies)
                    val nr = if (isAllies) 0.82f else 0.86f
                    val ng = if (isAllies) 0.26f else 0.70f
                    val nb = if (isAllies) 0.22f else 0.20f
                    addCylinder(0f, 0f, l * 0.51f, 0.34f, 0.06f, 0.35f, 10, nr, ng, nb, axis = 2)

                    // Glass Canopy greenhouse
                    setGlass(ao = 1.0f)
                    addChamferedPrism(0f, 0.46f, 0.15f, 0.48f, 1.55f, 0.30f, 1.0f, 0.38f, 0.28f, 0.52f, 0.70f, 0.82f)

                    // Main Wings (gull-wing bend for Corsair/Stuka, straight tapered otherwise)
                    setPaintedMetal()
                    if (isGullWing) {
                        addRotatedBox(-span * 0.15f, -0.14f, 0.25f, span * 0.30f, 0.14f, 1.40f, rollDeg = 12f, r = paintR * 1.03f, g = paintG * 1.03f, b = paintB * 1.03f)
                        addRotatedBox(span * 0.15f, -0.14f, 0.25f, span * 0.30f, 0.14f, 1.40f, rollDeg = -12f, r = paintR * 1.03f, g = paintG * 1.03f, b = paintB * 1.03f)
                        addRotatedBox(-span * 0.38f, -0.02f, 0.25f, span * 0.28f, 0.12f, 1.05f, rollDeg = -6f, r = paintR, g = paintG, b = paintB)
                        addRotatedBox(span * 0.38f, -0.02f, 0.25f, span * 0.28f, 0.12f, 1.05f, rollDeg = 6f, r = paintR, g = paintG, b = paintB)
                    } else {
                        addTaperedBox(0f, -0.05f, 0.28f, span, 1.45f, span * 0.90f, 1.12f, 0.14f, paintR * 1.04f, paintG * 1.04f, paintB * 1.04f)
                    }

                    // Wing insignia roundels / crosses
                    addBox(-span * 0.34f, 0.04f, 0.28f, 0.75f, 0.03f, 0.75f, nr, ng, nb)
                    addBox(span * 0.34f, 0.04f, 0.28f, 0.75f, 0.03f, 0.75f, nr, ng, nb)

                    if (isTwinEngine) {
                        addCylinder(-span * 0.22f, -0.04f, 0.65f, 0.30f, 0.26f, 1.8f, 8, paintR * 0.85f, paintG * 0.85f, paintB * 0.85f, axis = 2)
                        addCylinder(span * 0.22f, -0.04f, 0.65f, 0.30f, 0.26f, 1.8f, 8, paintR * 0.85f, paintG * 0.85f, paintB * 0.85f, axis = 2)
                    }

                    // Tailplane & Rudder
                    addTaperedBox(0f, 0.08f, -l * 0.40f, span * 0.36f, 0.75f, span * 0.32f, 0.6f, 0.10f, paintR, paintG, paintB)
                    addTaperedBox(0f, 0.55f, -l * 0.40f, 0.12f, 0.85f, 0.08f, 0.55f, 0.95f, paintR * 0.95f, paintG * 0.95f, paintB * 0.95f)
                }.build()

                // Retractable landing gear struts & rubber tires centered around wing mount (0, 0, 0)
                val landingGear = MeshBuilder(384).apply {
                    setSteel(ao = 0.90f)
                    addCylinder(-0.85f, -0.34f, 0f, 0.055f, 0.042f, 0.68f, 6, 0.22f, 0.22f, 0.24f)
                    addCylinder(0.85f, -0.34f, 0f, 0.055f, 0.042f, 0.68f, 6, 0.22f, 0.22f, 0.24f)
                    setLeather(ao = 0.84f)
                    addCylinder(-0.85f, -0.68f, 0f, 0.24f, 0.24f, 0.14f, 8, 0.12f, 0.12f, 0.13f, axis = 0)
                    addCylinder(0.85f, -0.68f, 0f, 0.24f, 0.24f, 0.14f, 8, 0.12f, 0.12f, 0.13f, axis = 0)
                }.build()

                // Hinged tail elevators + wing trailing ailerons (deflect with pitch/roll)
                val controlSurface = MeshBuilder(384).apply {
                    setPaintedMetal(ao = 0.92f)
                    addBox(0f, 0.08f, -l * 0.46f, span * 0.32f, 0.07f, 0.26f, paintR * 0.86f, paintG * 0.86f, paintB * 0.86f)
                    addBox(-span * 0.36f, -0.04f, -0.45f, span * 0.20f, 0.07f, 0.24f, paintR * 0.90f, paintG * 0.90f, paintB * 0.90f)
                    addBox(span * 0.36f, -0.04f, -0.45f, span * 0.20f, 0.07f, 0.24f, paintR * 0.90f, paintG * 0.90f, paintB * 0.90f)
                }.build()

                // Centered propeller blades around local (0,0,0) so rotation stays on each engine spinner axis
                val propSize = if (isTwinEngine) 1.7f else 2.1f
                val bladeThick = if (isTwinEngine) 0.13f else 0.15f
                val prop = MeshBuilder(256).apply {
                    setSteel()
                    addBox(0f, 0f, 0f, propSize, bladeThick, 0.07f, 0.18f, 0.18f, 0.19f)
                    addBox(0f, 0f, 0f, bladeThick, propSize, 0.07f, 0.18f, 0.18f, 0.19f)
                }.build()

                VehicleModelSet(
                    hull = airframe,
                    turretOrProp = prop,
                    barrel = null,
                    wheelsOrTracks = null,
                    landingGear = landingGear,
                    controlSurface = controlSurface,
                    propOffsetX = if (isTwinEngine) span * 0.22f else 0f,
                    propOffsetY = if (isTwinEngine) -0.04f else 0f,
                    propOffsetZ = if (isTwinEngine) 1.56f else l * 0.54f,
                    gearMountY = -0.18f,
                    gearMountZ = 0.60f
                )
            }

            spec.category == VehicleCategory.AMPHIBIOUS_BOAT -> {
                val w = spec.width; val l = spec.length
                val boat = MeshBuilder(1024).apply {
                    setPaintedMetal()
                    addTaperedBox(0f, 0.55f, 0f, w * 0.76f, l * 0.88f, w, l, 0.95f, paintR, paintG, paintB)
                    // Raised gunwales & interior benches
                    addBox(-w * 0.44f, 1.15f, 0f, 0.18f, 0.45f, l * 0.86f, paintR * 0.92f, paintG * 0.92f, paintB * 0.92f)
                    addBox(w * 0.44f, 1.15f, 0f, 0.18f, 0.45f, l * 0.86f, paintR * 0.92f, paintG * 0.92f, paintB * 0.92f)
                    setWood()
                    addBox(0f, 0.68f, 0f, w * 0.72f, 0.12f, l * 0.70f, 0.42f, 0.28f, 0.16f)
                    setSteel()
                    addBox(0f, 0.85f, l * 0.47f, w * 0.84f, 1.05f, 0.16f, 0.26f, 0.27f, 0.28f) // Bow ramp
                    addBox(0f, 1.15f, -l * 0.36f, w * 0.65f, 0.75f, 1.1f, paintR * 0.88f, paintG * 0.88f, paintB * 0.88f)
                }.build()
                VehicleModelSet(boat, null, null, null)
            }

            spec.category == VehicleCategory.STATIONARY -> {
                val base = MeshBuilder(512).apply {
                    setSteel()
                    addCylinder(0f, 0.35f, 0f, 0.65f, 0.25f, 0.7f, 8, 0.24f, 0.25f, 0.26f)
                    // Outrigger legs
                    addRotatedBox(-0.6f, 0.12f, -0.5f, 0.18f, 0.12f, 1.2f, yawDeg = 35f, r = 0.22f, g = 0.23f, b = 0.24f)
                    addRotatedBox(0.6f, 0.12f, -0.5f, 0.18f, 0.12f, 1.2f, yawDeg = -35f, r = 0.22f, g = 0.23f, b = 0.24f)
                }.build()
                val gun = MeshBuilder(512).apply {
                    setPaintedMetal()
                    addRotatedBox(0f, 0.85f, 0.2f, 0.90f, 0.62f, 0.08f, pitchDeg = -14f, r = paintR, g = paintG, b = paintB)
                    setSteel()
                    addCylinder(0f, 0.95f, 0.65f, 0.065f, 0.052f, 1.6f, 8, 0.18f, 0.19f, 0.20f, axis = 2)
                }.build()
                VehicleModelSet(base, gun, null, null)
            }

            else -> {
                // Jeep / Halftrack / Motorcycle
                val w = spec.width; val l = spec.length; val h = spec.height
                val transport = MeshBuilder(1280).apply {
                    setPaintedMetal(ao = 0.94f)
                    addChamferedPrism(0f, h * 0.45f, 0f, w * 0.86f, l * 0.92f, w * 0.82f, l * 0.88f, h * 0.42f, 0.15f, paintR, paintG, paintB)
                    addChamferedPrism(0f, h * 0.72f, l * 0.24f, w * 0.78f, l * 0.35f, w * 0.70f, l * 0.32f, h * 0.30f, 0.15f, paintR * 1.05f, paintG * 1.05f, paintB * 1.05f)
                    // Windshield + canvas/roll bar
                    setGlass()
                    addRotatedBox(0f, h * 0.92f, l * 0.06f, w * 0.74f, h * 0.32f, 0.06f, pitchDeg = -12f, r = 0.45f, g = 0.58f, b = 0.66f)
                    setCloth()
                    addBox(0f, h * 0.62f, -l * 0.45f, 0.55f, 0.55f, 0.18f, 0.16f, 0.16f, 0.17f) // spare tire on back
                    setEmissive(1.5f)
                    addCylinder(-w * 0.30f, h * 0.58f, l * 0.45f, 0.09f, 0.08f, 0.08f, 6, 0.96f, 0.90f, 0.70f, axis = 2)
                    addCylinder(w * 0.30f, h * 0.58f, l * 0.45f, 0.09f, 0.08f, 0.08f, 6, 0.96f, 0.90f, 0.70f, axis = 2)
                }.build()

                // Single centered tire + painted hub rim + cross spokes (instanced at all 4 wheels; front pair steers + all spin)
                val singleTire = MeshBuilder(384).apply {
                    setLeather(ao = 0.82f)
                    addCylinder(0f, 0f, 0f, 0.38f, 0.38f, 0.20f, 10, 0.12f, 0.12f, 0.13f, axis = 0)
                    setPaintedMetal(ao = 0.95f)
                    addCylinder(0f, 0f, 0f, 0.22f, 0.22f, 0.23f, 8, paintR * 0.92f, paintG * 0.92f, paintB * 0.92f, axis = 0)
                    setSteel(ao = 0.80f)
                    addBox(0f, 0f, 0f, 0.25f, 0.38f, 0.05f, 0.18f, 0.18f, 0.19f)
                    addBox(0f, 0f, 0f, 0.25f, 0.05f, 0.38f, 0.18f, 0.18f, 0.19f)
                }.build()

                VehicleModelSet(
                    hull = transport,
                    turretOrProp = null,
                    barrel = null,
                    wheelsOrTracks = singleTire,
                    wheelOffsetX = w * 0.46f,
                    wheelCenterY = 0.38f,
                    wheelOffsetsZ = floatArrayOf(-l * 0.34f, l * 0.32f),
                    frontWheelZ = l * 0.28f
                )
            }
        }
    }
}
