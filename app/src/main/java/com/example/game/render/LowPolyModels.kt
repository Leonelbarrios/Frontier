package com.example.game.render

import com.example.game.core.CombatClass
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
 * - Articulated human-proportioned soldiers (LOD0 & LOD1) with sculpted faces, collars, webbing, class gear, gloves & boots
 * - First-person uniform sleeves, wrist details, and articulated gloved hands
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
        highDetail: Boolean = true,
        combatClass: CombatClass = CombatClass.ASSAULT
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
        val pelvisMesh = MeshBuilder(if (highDetail) 1920 else 960).apply {
            setCloth(ao = 0.93f)
            val skirtH = if (uniformStyle == 1) 0.25f else 0.17f
            addChamferedPrism(0f, 0.0f, 0f, 0.36f, 0.23f, 0.32f, 0.20f, skirtH, 0.25f, ur * 0.92f, ug * 0.92f, ub * 0.92f)
            setLeather(ao = 0.88f)
            addChamferedPrism(0f, 0.085f, 0f, 0.345f, 0.22f, 0.345f, 0.22f, 0.054f, 0.24f, 0.17f, 0.12f, 0.09f)
            setSteel()
            addChamferedPrism(0f, 0.085f, 0.114f, 0.056f, 0.022f, 0.052f, 0.020f, 0.042f, 0.18f, 0.58f, 0.52f, 0.32f)
            setCanvas(ao = 0.90f)
            // Twin magazine pouches with chamfered flaps
            addChamferedPrism(-0.105f, 0.088f, 0.122f, 0.086f, 0.048f, 0.080f, 0.044f, 0.092f, 0.20f, strapR, strapG, strapB)
            addChamferedPrism(0.105f, 0.088f, 0.122f, 0.086f, 0.048f, 0.080f, 0.044f, 0.092f, 0.20f, strapR, strapG, strapB)
            if (highDetail) {
                // Canteen & bayonet scabbard on left/right hips
                setPaintedMetal(ao = 0.88f)
                addCylinder(0.188f, 0.055f, -0.02f, 0.044f, 0.036f, 0.115f, 6, 0.26f, 0.28f, 0.22f)
                setSteel(ao = 0.82f)
                addRotatedBox(-0.182f, -0.01f, -0.04f, 0.022f, 0.22f, 0.034f, pitchDeg = 16f, r = 0.16f, g = 0.17f, b = 0.18f)
                if (faction == Faction.GERMANY) {
                    // Gas mask canister & Stielhandgranate stick grenade on belt
                    addCylinder(-0.08f, 0.04f, -0.168f, 0.050f, 0.050f, 0.21f, 8, 0.24f, 0.27f, 0.25f, axis = 0)
                    setWood()
                    addRotatedBox(0.055f, 0.05f, 0.122f, 0.020f, 0.14f, 0.020f, rollDeg = -18f, r = 0.44f, g = 0.28f, b = 0.16f)
                    setPaintedMetal()
                    addCylinder(0.032f, 0.125f, 0.124f, 0.028f, 0.026f, 0.068f, 6, 0.22f, 0.24f, 0.21f)
                } else {
                    // Allied/Japanese cartridge belt extra cells
                    addChamferedPrism(-0.165f, 0.085f, 0.06f, 0.048f, 0.064f, 0.044f, 0.060f, 0.082f, 0.18f, strapR * 0.94f, strapG * 0.94f, strapB * 0.94f)
                }
            }
        }.build()

        // 2. Spine / Ribcage Chest (origin = lumbar waist pivot (0,0,0), extends 0..+0.39)
        val chestMesh = MeshBuilder(if (highDetail) 3072 else 1400).apply {
            setCloth(ao = 0.96f)
            addChamferedPrism(0f, 0.16f, 0f, 0.31f, 0.19f, 0.43f, 0.245f, 0.34f, 0.28f, ur, ug, ub)
            addChamferedPrism(0f, 0.32f, 0f, 0.42f, 0.235f, 0.29f, 0.185f, 0.085f, 0.30f, ur * 0.96f, ug * 0.96f, ub * 0.96f)
            addCylinder(0f, 0.372f, 0f, 0.092f, 0.080f, 0.068f, segs, ur * 0.82f, ug * 0.82f, ub * 0.82f)
            if (highDetail) {
                // Tunic lapel + shoulder epaulettes + chest pocket flaps
                addRotatedBox(-0.042f, 0.27f, 0.116f, 0.052f, 0.14f, 0.022f, rollDeg = -14f, r = ur * 0.88f, g = ug * 0.88f, b = ub * 0.88f)
                addRotatedBox(0.042f, 0.27f, 0.116f, 0.052f, 0.14f, 0.022f, rollDeg = 14f, r = ur * 0.88f, g = ug * 0.88f, b = ub * 0.88f)
                addRotatedBox(-0.145f, 0.345f, 0f, 0.105f, 0.020f, 0.054f, rollDeg = -10f, r = strapR * 0.95f, g = strapG * 0.95f, b = strapB * 0.95f)
                addRotatedBox(0.145f, 0.345f, 0f, 0.105f, 0.020f, 0.054f, rollDeg = 10f, r = strapR * 0.95f, g = strapG * 0.95f, b = strapB * 0.95f)
                addChamferedPrism(-0.095f, 0.22f, 0.114f, 0.085f, 0.024f, 0.085f, 0.024f, 0.095f, 0.18f, ur * 0.93f, ug * 0.93f, ub * 0.93f)
                addChamferedPrism(0.095f, 0.22f, 0.114f, 0.085f, 0.024f, 0.085f, 0.024f, 0.095f, 0.18f, ur * 0.93f, ug * 0.93f, ub * 0.93f)
            }
            // Webbing harness (Y-straps vs H-harness)
            setCanvas(ao = 0.90f)
            addRotatedBox(-0.095f, 0.18f, 0.116f, 0.042f, 0.30f, 0.022f, pitchDeg = -5f, r = strapR, g = strapG, b = strapB)
            addRotatedBox(0.095f, 0.18f, 0.116f, 0.042f, 0.30f, 0.022f, pitchDeg = -5f, r = strapR, g = strapG, b = strapB)
            val packW = if (backpackStyle == 1 || combatClass == CombatClass.SUPPORT) 0.31f else 0.25f
            val packH = if (backpackStyle == 1 || combatClass == CombatClass.SUPPORT) 0.34f else 0.27f
            addChamferedPrism(0f, 0.17f, -0.168f, packW, 0.125f, packW * 0.88f, 0.105f, packH, 0.26f, strapR * 1.12f, strapG * 1.12f, strapB * 1.12f)
            addCylinder(0f, 0.32f, -0.168f, 0.048f, 0.048f, packW * 0.96f, segs, 0.36f, 0.33f, 0.26f, axis = 0)
            // Class-distinct tactical chest/pack equipment
            when (combatClass) {
                CombatClass.MEDIC -> {
                    setCloth(ao = 0.96f)
                    addBox(-0.005f, 0.17f, -0.236f, 0.11f, 0.11f, 0.02f, 0.88f, 0.88f, 0.88f)
                    addBox(-0.005f, 0.17f, -0.244f, 0.07f, 0.022f, 0.015f, 0.78f, 0.16f, 0.16f)
                    addBox(-0.005f, 0.17f, -0.244f, 0.022f, 0.07f, 0.015f, 0.78f, 0.16f, 0.16f)
                }
                CombatClass.SUPPORT -> {
                    setSteel(ao = 0.90f)
                    addRotatedBox(0f, 0.21f, 0.122f, 0.34f, 0.055f, 0.028f, rollDeg = 32f, r = 0.76f, g = 0.62f, b = 0.26f)
                }
                CombatClass.RECON -> {
                    setFoliage(ao = 0.88f)
                    addChamferedPrism(0f, 0.34f, -0.09f, 0.32f, 0.14f, 0.22f, 0.11f, 0.09f, 0.25f, 0.26f, 0.32f, 0.21f)
                }
                CombatClass.ASSAULT -> {
                    setPaintedMetal(ao = 0.88f)
                    addFacetedSphere(-0.09f, 0.25f, 0.126f, 0.028f, 0.034f, 0.028f, 2, 6, 0.25f, 0.30f, 0.20f)
                }
            }
            if (highDetail && faction != Faction.GERMANY) {
                setWood()
                addCylinder(0.11f, 0.16f, -0.235f, 0.015f, 0.015f, 0.26f, 6, 0.42f, 0.28f, 0.16f)
            }
        }.build()

        // 3. Neck & Sculpted Low-Poly Head (origin = base of neck at (0,0,0))
        val headMesh = MeshBuilder(1920).apply {
            val skinR = 0.78f; val skinG = 0.61f; val skinB = 0.49f
            setSkin(ao = 0.95f)
            // Neck & trapezius taper
            addCylinder(0f, 0.032f, 0f, 0.064f, 0.056f, 0.092f, segs, skinR * 0.88f, skinG * 0.88f, skinB * 0.88f)
            // Cranium + sculpted cheekbones + strong tapered jaw/chin
            addFacetedSphere(0f, 0.170f, -0.004f, 0.096f, 0.116f, 0.108f, latSteps = if (highDetail) 4 else 3, lonSteps = segs, r = skinR, g = skinG, b = skinB)
            addChamferedPrism(0f, 0.105f, 0.014f, 0.092f, 0.104f, 0.138f, 0.146f, 0.088f, 0.36f, skinR * 0.94f, skinG * 0.91f, skinB * 0.88f)
            // Sculpted brow ridges (angled pair) + nose bridge
            addRotatedBox(-0.034f, 0.182f, 0.092f, 0.054f, 0.018f, 0.024f, rollDeg = 6f, r = 0.23f, g = 0.17f, b = 0.14f)
            addRotatedBox(0.034f, 0.182f, 0.092f, 0.054f, 0.018f, 0.024f, rollDeg = -6f, r = 0.23f, g = 0.17f, b = 0.14f)
            addTaperedBox(0f, 0.140f, 0.103f, 0.026f, 0.030f, 0.016f, 0.018f, 0.050f, skinR * 0.96f, skinG * 0.90f, skinB * 0.86f)
            if (highDetail) {
                // Inset eyes + subtle iris & chinstrap
                addFacetedSphere(-0.036f, 0.160f, 0.092f, 0.013f, 0.009f, 0.010f, 2, 5, 0.88f, 0.86f, 0.84f)
                addFacetedSphere(0.036f, 0.160f, 0.092f, 0.013f, 0.009f, 0.010f, 2, 5, 0.88f, 0.86f, 0.84f)
                addFacetedSphere(-0.036f, 0.160f, 0.098f, 0.006f, 0.006f, 0.005f, 2, 4, 0.18f, 0.22f, 0.26f)
                addFacetedSphere(0.036f, 0.160f, 0.098f, 0.006f, 0.006f, 0.005f, 2, 4, 0.18f, 0.22f, 0.26f)
                addChamferedPrism(-0.096f, 0.148f, -0.004f, 0.018f, 0.026f, 0.014f, 0.020f, 0.044f, 0.25f, skinR * 0.9f, skinG * 0.85f, skinB * 0.81f)
                addChamferedPrism(0.096f, 0.148f, -0.004f, 0.018f, 0.026f, 0.014f, 0.020f, 0.044f, 0.25f, skinR * 0.9f, skinG * 0.85f, skinB * 0.81f)
                // Helmet chinstrap under chin
                setLeather(ao = 0.84f)
                addChamferedPrism(0f, 0.068f, 0.038f, 0.092f, 0.072f, 0.128f, 0.088f, 0.016f, 0.30f, 0.18f, 0.13f, 0.10f)
                setSkin(ao = 0.95f)
            }
            if (facePaint > 0) {
                val pr = if (facePaint == 2) 0.14f else 0.20f
                val pg = if (facePaint == 1) 0.30f else 0.16f
                val pb = 0.14f
                addRotatedBox(-0.046f, 0.128f, 0.094f, 0.048f, 0.020f, 0.015f, rollDeg = -18f, r = pr, g = pg, b = pb)
                addRotatedBox(0.046f, 0.128f, 0.094f, 0.048f, 0.020f, 0.015f, rollDeg = 18f, r = pr, g = pg, b = pb)
            }
        }.build()

        // 4. Historical Faction Helmet (same neck origin as head)
        val helmetStyle = if (helmetChoice == 2) HelmetStyle.FIELD_CAP else faction.helmetStyle
        val helmetMesh = MeshBuilder(1280).apply {
            val hr = faction.accentR * 0.96f
            val hg = faction.accentG * 0.96f
            val hb = faction.accentB * 0.96f
            setPaintedMetal(ao = 0.98f)
            when (helmetStyle) {
                HelmetStyle.BRODIE -> {
                    addCylinder(0f, 0.21f, 0f, 0.188f, 0.176f, 0.024f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.216f, 0f, 0.124f, 0.088f, 0.128f, 3, 10, hr * 1.05f, hg * 1.05f, hb * 1.05f)
                }
                HelmetStyle.STAHLHELM -> {
                    addCylinder(0f, 0.194f, -0.016f, 0.150f, 0.128f, 0.078f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.225f, 0f, 0.124f, 0.092f, 0.132f, 3, 10, hr * 1.05f, hg * 1.05f, hb * 1.05f)
                    addRotatedBox(0f, 0.198f, 0.106f, 0.175f, 0.022f, 0.056f, pitchDeg = 12f, r = hr, g = hg, b = hb)
                }
                HelmetStyle.M1_POT -> {
                    addCylinder(0f, 0.21f, 0f, 0.136f, 0.122f, 0.076f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.23f, 0f, 0.122f, 0.085f, 0.130f, 3, 10, hr * 1.04f, hg * 1.04f, hb * 1.04f)
                    addChamferedPrism(0f, 0.192f, 0.114f, 0.152f, 0.042f, 0.144f, 0.038f, 0.020f, 0.25f, hr * 0.95f, hg * 0.95f, hb * 0.95f)
                }
                HelmetStyle.TYPE90 -> {
                    addCylinder(0f, 0.21f, 0f, 0.134f, 0.120f, 0.075f, 10, hr, hg, hb)
                    addFacetedSphere(0f, 0.228f, 0f, 0.118f, 0.086f, 0.124f, 3, 10, hr, hg, hb)
                    setSteel()
                    addBox(0f, 0.23f, 0.122f, 0.026f, 0.026f, 0.014f, 0.78f, 0.65f, 0.24f)
                    if (highDetail) {
                        setCloth(ao = 0.90f)
                        addRotatedBox(-0.11f, 0.12f, -0.05f, 0.022f, 0.14f, 0.11f, rollDeg = -8f, r = ur * 0.92f, g = ug * 0.92f, b = ub * 0.92f)
                        addRotatedBox(0.11f, 0.12f, -0.05f, 0.022f, 0.14f, 0.11f, rollDeg = 8f, r = ur * 0.92f, g = ug * 0.92f, b = ub * 0.92f)
                    }
                }
                else -> {
                    setCloth()
                    addCylinder(0f, 0.235f, 0f, 0.115f, 0.110f, 0.075f, 8, ur, ug, ub)
                    addRotatedBox(0f, 0.198f, 0.105f, 0.145f, 0.018f, 0.068f, pitchDeg = 10f, r = ur * 0.85f, g = ug * 0.85f, b = ub * 0.85f)
                }
            }
            if (combatClass == CombatClass.MEDIC) {
                setCloth(ao = 0.98f)
                addCylinder(0f, 0.292f, 0f, 0.048f, 0.048f, 0.016f, 8, 0.88f, 0.88f, 0.88f)
                addBox(0f, 0.302f, 0f, 0.055f, 0.012f, 0.018f, 0.82f, 0.16f, 0.16f)
                addBox(0f, 0.302f, 0f, 0.018f, 0.012f, 0.055f, 0.82f, 0.16f, 0.16f)
            }
            if (helmetChoice == 1) {
                setCloth(ao = 0.85f)
                addCylinder(0f, 0.22f, 0f, 0.138f, 0.134f, 0.028f, 10, 0.25f, 0.29f, 0.21f)
            } else if (helmetChoice == 3) {
                setGlass()
                addChamferedPrism(-0.042f, 0.225f, 0.126f, 0.062f, 0.028f, 0.058f, 0.026f, 0.036f, 0.25f, 0.16f, 0.24f, 0.28f)
                addChamferedPrism(0.042f, 0.225f, 0.126f, 0.062f, 0.028f, 0.058f, 0.026f, 0.036f, 0.25f, 0.16f, 0.24f, 0.28f)
                setLeather()
                addCylinder(0f, 0.225f, 0f, 0.132f, 0.132f, 0.022f, 10, 0.15f, 0.14f, 0.13f)
            }
        }.build()

        // 5-6. Upper Arms (origin = shoulder joint (0,0,0), extends -0.24 down to elbow)
        fun buildUpperArm(isLeft: Boolean): GpuMesh = MeshBuilder(512).apply {
            setCloth(ao = 0.94f)
            addFacetedSphere(0f, 0f, 0f, 0.068f, 0.062f, 0.068f, 3, segs, ur * 0.96f, ug * 0.96f, ub * 0.96f)
            addCylinder(0f, -0.12f, 0f, 0.050f, 0.062f, 0.24f, segs, ur, ug, ub)
            if (highDetail && isLeft && combatClass == CombatClass.MEDIC) {
                addCylinder(0f, -0.11f, 0f, 0.058f, 0.060f, 0.052f, segs, 0.88f, 0.88f, 0.88f)
            }
        }.build()

        // 7-8. Forearms + Elbow Joint + Wrist Cuff + Gloved Hand + Fingers (origin = elbow joint (0,0,0), extends -0.26 down to palm)
        fun buildForearm(isLeft: Boolean): GpuMesh = MeshBuilder(640).apply {
            val thumbSign = if (isLeft) 1f else -1f
            setCloth(ao = 0.92f)
            addFacetedSphere(0f, 0f, 0f, 0.048f, 0.046f, 0.048f, 2, segs, ur * 0.92f, ug * 0.92f, ub * 0.92f)
            addCylinder(0f, -0.105f, 0f, 0.040f, 0.050f, 0.21f, segs, ur * 0.93f, ug * 0.93f, ub * 0.93f)
            // Rolled cuff + wrist
            addCylinder(0f, -0.20f, 0f, 0.045f, 0.045f, 0.032f, segs, ur * 0.85f, ug * 0.85f, ub * 0.85f)
            // Combat glove + sculpted thumb & finger cluster
            setLeather(ao = 0.88f)
            addChamferedPrism(0f, -0.245f, 0.008f, 0.056f, 0.066f, 0.062f, 0.072f, 0.068f, 0.28f, 0.20f, 0.16f, 0.13f)
            if (highDetail) {
                addRotatedBox(thumbSign * 0.034f, -0.248f, 0.034f, 0.022f, 0.042f, 0.024f, pitchDeg = -25f, r = 0.22f, g = 0.17f, b = 0.14f)
                addChamferedPrism(0f, -0.285f, 0.018f, 0.052f, 0.044f, 0.054f, 0.046f, 0.034f, 0.24f, 0.18f, 0.14f, 0.12f)
            }
        }.build()

        // 9-10. Thighs (origin = hip joint (0,0,0), extends -0.36 down to knee)
        fun buildThigh(): GpuMesh = MeshBuilder(512).apply {
            setCloth(ao = 0.92f)
            addFacetedSphere(0f, 0f, 0f, 0.078f, 0.074f, 0.078f, 2, segs, ur * 0.90f, ug * 0.90f, ub * 0.90f)
            addCylinder(0f, -0.18f, 0f, 0.066f, 0.082f, 0.36f, segs, ur * 0.92f, ug * 0.92f, ub * 0.92f)
        }.build()

        // 11-12. Shins + Knee Joint + Puttee Gaiter / Jackboot + Ankle + Combat Boot (origin = knee joint (0,0,0), extends -0.37 down to sole)
        fun buildShin(): GpuMesh = MeshBuilder(680).apply {
            setCloth(ao = 0.90f)
            addFacetedSphere(0f, 0f, 0f, 0.064f, 0.062f, 0.068f, 2, segs, ur * 0.88f, ug * 0.88f, ub * 0.88f)
            if (faction == Faction.GERMANY) {
                addCylinder(0f, -0.075f, 0f, 0.058f, 0.065f, 0.15f, segs, ur * 0.88f, ug * 0.88f, ub * 0.88f)
                setLeather(ao = 0.84f)
                addCylinder(0f, -0.22f, 0f, 0.054f, 0.060f, 0.16f, segs, 0.14f, 0.12f, 0.10f)
            } else {
                addCylinder(0f, -0.145f, 0f, 0.052f, 0.065f, 0.28f, segs, strapR * 0.96f, strapG * 0.96f, strapB * 0.96f)
                setLeather(ao = 0.82f)
            }
            addChamferedPrism(0f, -0.315f, 0.032f, 0.110f, 0.21f, 0.100f, 0.155f, 0.092f, 0.26f, 0.15f, 0.115f, 0.095f)
            addChamferedPrism(0f, -0.364f, 0.032f, 0.114f, 0.22f, 0.112f, 0.215f, 0.022f, 0.20f, 0.09f, 0.07f, 0.06f)
        }.build()

        return SoldierModelSet(
            pelvis = pelvisMesh,
            chest = chestMesh,
            head = headMesh,
            helmet = helmetMesh,
            upperArmLeft = buildUpperArm(isLeft = true),
            forearmLeft = buildForearm(isLeft = true),
            upperArmRight = buildUpperArm(isLeft = false),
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

        fun buildSleeveArm(isLeft: Boolean): GpuMesh = MeshBuilder(1152).apply {
            val sx = if (isLeft) -1f else 1f
            // Sculpted tapered wool forearm sleeve
            setCloth(ao = 0.94f)
            addRotatedBox(sx * 0.08f, -0.09f, 0.16f, 0.084f, 0.080f, 0.34f, pitchDeg = 18f, yawDeg = sx * -22f, r = ur, g = ug, b = ub)
            // Rolled tunic wrist cuff + brass cuff button
            addRotatedBox(sx * 0.02f, -0.04f, 0.02f, 0.088f, 0.084f, 0.052f, pitchDeg = 18f, yawDeg = sx * -22f, r = ur * 0.84f, g = ug * 0.84f, b = ub * 0.84f)
            if (isLeft) {
                // Field wristwatch on left wrist
                setLeather(ao = 0.85f)
                addBox(sx * 0.015f, -0.030f, 0.012f, 0.042f, 0.022f, 0.030f, 0.16f, 0.12f, 0.10f)
                setSteel()
                addCylinder(sx * 0.015f, -0.016f, 0.012f, 0.015f, 0.015f, 0.008f, 8, 0.72f, 0.74f, 0.76f)
            }
            // Stitched leather glove palm, articulated thumb, and curled grip fingers
            setLeather(ao = 0.90f)
            addChamferedPrism(0f, -0.02f, -0.032f, 0.068f, 0.084f, 0.062f, 0.074f, 0.066f, 0.28f, 0.22f, 0.17f, 0.13f)
            // Thumb wrapping inward
            addRotatedBox(-sx * 0.032f, 0.014f, -0.048f, 0.022f, 0.024f, 0.048f, pitchDeg = 18f, yawDeg = sx * 24f, r = 0.24f, g = 0.18f, b = 0.14f)
            // Curled fingers (index, middle, ring/pinky)
            for (fi in 0..2) {
                val fz = -0.056f - fi * 0.015f
                addRotatedBox(sx * 0.022f, -0.016f + fi * 0.002f, fz, 0.044f, 0.020f, 0.018f, pitchDeg = -32f, rollDeg = sx * 18f, r = 0.19f, g = 0.15f, b = 0.12f)
            }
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

        val bodyMesh = MeshBuilder(2800).apply {
            when (spec.meshStyle) {
                WeaponMeshStyle.STG_STYLE -> {
                    setWood()
                    addRotatedBox(0f, -0.025f, -0.24f, 0.042f, 0.105f, 0.27f, pitchDeg = -5f, r = wr, g = wg, b = wb)
                    addBox(0f, -0.008f, -0.14f, 0.036f, 0.056f, 0.09f, wr * 0.94f, wg * 0.94f, wb * 0.94f) // wrist neck
                    setSteel()
                    addBox(0f, -0.025f, -0.375f, 0.044f, 0.112f, 0.016f, 0.16f, 0.17f, 0.18f) // buttplate
                    addBox(-0.022f, -0.055f, -0.30f, 0.010f, 0.022f, 0.024f, 0.18f, 0.19f, 0.20f) // sling loop
                    addChamferedPrism(0f, 0.02f, 0.07f, 0.054f, 0.35f, 0.050f, 0.35f, 0.082f, 0.22f, metalR, metalG, metalB)
                    // Receiver dust cover ribs & ejection port
                    addBox(0f, 0.064f, 0.04f, 0.042f, 0.010f, 0.24f, metalR * 1.06f, metalG * 1.06f, metalB * 1.06f)
                    addBox(0.028f, 0.035f, 0.06f, 0.006f, 0.022f, 0.075f, metalR * 0.55f, metalG * 0.55f, metalB * 0.55f)
                    // Trigger guard + trigger
                    addBox(0f, -0.038f, 0.01f, 0.014f, 0.028f, 0.055f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                    addRotatedBox(0f, -0.032f, 0.01f, 0.008f, 0.018f, 0.008f, pitchDeg = 18f, r = metalR * 1.1f, g = metalG * 1.1f, b = metalB * 1.1f)
                    setLeather()
                    addRotatedBox(0f, -0.078f, -0.04f, 0.034f, 0.105f, 0.046f, pitchDeg = -18f, r = 0.22f, g = 0.16f, b = 0.12f) // Bakelite grip
                    setSteel()
                    addBox(0f, 0.022f, 0.31f, 0.044f, 0.055f, 0.19f, metalR * 0.92f, metalG * 0.92f, metalB * 0.92f) // stamped handguard
                    for (vz in listOf(0.24f, 0.29f, 0.34f, 0.39f)) {
                        addBox(0f, 0.026f, vz, 0.048f, 0.014f, 0.018f, metalR * 0.65f, metalG * 0.65f, metalB * 0.65f) // cooling slots
                    }
                    addCylinder(0f, 0.035f, 0.43f, 0.014f, 0.013f, 0.38f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.058f, 0.35f, 0.011f, 0.011f, 0.24f, 6, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f, axis = 2)
                    addBox(0f, 0.046f, 0.46f, 0.026f, 0.038f, 0.032f, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f) // gas block
                    addBox(0f, 0.078f, 0.52f, 0.014f, 0.034f, 0.02f, metalR, metalG, metalB) // hooded front sight
                    addBox(0f, 0.074f, 0.02f, 0.024f, 0.022f, 0.03f, metalR, metalG, metalB) // rear sight leaf
                    muzzleZ = 0.62f; muzzleY = 0.035f
                }
                WeaponMeshStyle.GARAND, WeaponMeshStyle.M1_CARBINE -> {
                    setWood()
                    addRotatedBox(0f, -0.028f, -0.22f, 0.044f, 0.098f, 0.31f, pitchDeg = -6f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.052f, -0.05f, 0.038f, 0.068f, 0.08f, pitchDeg = -22f, r = wr * 0.96f, g = wg * 0.96f, b = wb * 0.96f) // grip wrist
                    addChamferedPrism(0f, 0.010f, 0.16f, 0.052f, 0.48f, 0.046f, 0.46f, 0.064f, 0.25f, wr * 1.04f, wg * 1.04f, wb * 1.04f)
                    addBox(0f, 0.042f, 0.28f, 0.042f, 0.024f, 0.24f, wr * 0.95f, wg * 0.95f, wb * 0.95f) // upper handguard
                    setSteel()
                    addBox(0f, -0.028f, -0.37f, 0.045f, 0.10f, 0.014f, 0.18f, 0.19f, 0.20f) // steel buttplate
                    addBox(0f, 0.044f, 0.08f, 0.048f, 0.048f, 0.24f, metalR, metalG, metalB)
                    // Barrel bands & sling swivels
                    addBox(0f, 0.016f, 0.22f, 0.056f, 0.068f, 0.022f, metalR * 0.86f, metalG * 0.86f, metalB * 0.86f)
                    addBox(0f, 0.018f, 0.39f, 0.052f, 0.064f, 0.022f, metalR * 0.86f, metalG * 0.86f, metalB * 0.86f)
                    addBox(0f, -0.028f, -0.02f, 0.014f, 0.026f, 0.05f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f)
                    addCylinder(0f, 0.035f, 0.49f, 0.014f, 0.012f, 0.32f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.012f, 0.43f, 0.010f, 0.010f, 0.18f, 6, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f, axis = 2) // gas cylinder / rod
                    addBox(0f, 0.012f, 0.56f, 0.016f, 0.026f, 0.024f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f) // bayonet lug
                    addBox(0f, 0.066f, 0.59f, 0.014f, 0.026f, 0.018f, metalR, metalG, metalB) // front sight + ears
                    addBox(0f, 0.072f, -0.02f, 0.026f, 0.020f, 0.024f, metalR, metalG, metalB) // rear aperture sight
                    muzzleZ = 0.65f; muzzleY = 0.035f
                }
                WeaponMeshStyle.MP40, WeaponMeshStyle.STEN -> {
                    setSteel()
                    addCylinder(0f, 0.022f, 0.06f, 0.028f, 0.028f, 0.38f, 8, metalR, metalG, metalB, axis = 2) // tubular receiver
                    addBox(0.026f, 0.028f, 0.08f, 0.008f, 0.018f, 0.065f, metalR * 0.55f, metalG * 0.55f, metalB * 0.55f) // ejection port
                    addRotatedBox(0f, -0.072f, -0.05f, 0.034f, 0.105f, 0.044f, pitchDeg = -14f, r = 0.16f, g = 0.16f, b = 0.17f)
                    addBox(0f, -0.028f, 0.01f, 0.014f, 0.024f, 0.05f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                    if (spec.meshStyle == WeaponMeshStyle.MP40) {
                        // Ribbed Bakelite lower handguard + folding stock bars + resting bar
                        setLeather()
                        addBox(0f, -0.004f, 0.05f, 0.052f, 0.038f, 0.22f, 0.20f, 0.14f, 0.11f)
                        setSteel()
                        addBox(-0.022f, -0.026f, -0.20f, 0.008f, 0.014f, 0.24f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f)
                        addBox(0.022f, -0.026f, -0.20f, 0.008f, 0.014f, 0.24f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f)
                        addBox(0f, -0.030f, -0.32f, 0.044f, 0.076f, 0.016f, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f) // buttplate
                        addBox(0f, -0.035f, 0.13f, 0.042f, 0.045f, 0.065f, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f) // magwell
                        addBox(0f, 0.004f, 0.34f, 0.016f, 0.018f, 0.14f, metalR * 0.78f, metalG * 0.78f, metalB * 0.78f) // underbarrel resting bar
                    } else {
                        // Sten perforated cooling shroud & skeletonized T-stock
                        addBox(0f, 0.022f, 0.26f, 0.038f, 0.038f, 0.16f, metalR * 0.90f, metalG * 0.90f, metalB * 0.90f)
                        for (vz in listOf(0.21f, 0.26f, 0.31f)) {
                            addBox(0f, 0.022f, vz, 0.042f, 0.016f, 0.020f, metalR * 0.55f, metalG * 0.55f, metalB * 0.55f)
                        }
                        addBox(-0.045f, 0.022f, 0.14f, 0.065f, 0.044f, 0.056f, metalR * 0.84f, metalG * 0.84f, metalB * 0.84f) // side mag housing
                        addBox(0f, -0.008f, -0.22f, 0.016f, 0.018f, 0.24f, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f)
                        addBox(0f, -0.016f, -0.34f, 0.032f, 0.11f, 0.016f, metalR * 0.86f, metalG * 0.86f, metalB * 0.86f)
                    }
                    addCylinder(0f, 0.025f, 0.35f, 0.015f, 0.014f, 0.28f, 8, metalR, metalG, metalB, axis = 2)
                    addBox(0f, 0.056f, 0.44f, 0.012f, 0.025f, 0.016f, metalR, metalG, metalB)
                    addBox(0f, 0.054f, -0.06f, 0.020f, 0.018f, 0.016f, metalR, metalG, metalB) // rear sight
                    muzzleZ = 0.49f; muzzleY = 0.025f
                }
                WeaponMeshStyle.THOMPSON, WeaponMeshStyle.TYPE100 -> {
                    setWood()
                    addRotatedBox(0f, -0.032f, -0.22f, 0.042f, 0.095f, 0.28f, pitchDeg = -7f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.078f, -0.03f, 0.034f, 0.105f, 0.044f, pitchDeg = -14f, r = wr, g = wg, b = wb)
                    addBox(0f, -0.028f, 0.24f, 0.044f, 0.054f, 0.18f, wr, wg, wb)
                    setSteel()
                    addBox(0f, -0.034f, -0.36f, 0.043f, 0.098f, 0.014f, 0.16f, 0.17f, 0.18f) // buttplate
                    addChamferedPrism(0f, 0.02f, 0.06f, 0.054f, 0.32f, 0.050f, 0.32f, 0.072f, 0.2f, metalR, metalG, metalB)
                    addBox(0f, -0.028f, 0.01f, 0.014f, 0.024f, 0.048f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                    addCylinder(0f, 0.03f, 0.36f, 0.016f, 0.015f, 0.28f, 8, metalR, metalG, metalB, axis = 2)
                    // Barrel cooling fins (Thompson) or perforated barrel jacket (Type 100)
                    for (fz in listOf(0.24f, 0.27f, 0.30f, 0.33f, 0.36f)) {
                        addCylinder(0f, 0.03f, fz, 0.021f, 0.021f, 0.014f, 8, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f, axis = 2)
                    }
                    addCylinder(0f, 0.03f, 0.48f, 0.020f, 0.019f, 0.055f, 8, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f, axis = 2) // Cutts compensator
                    addBox(0f, 0.062f, 0.48f, 0.012f, 0.024f, 0.016f, metalR, metalG, metalB) // front sight
                    addBox(0f, 0.064f, -0.04f, 0.026f, 0.022f, 0.024f, metalR, metalG, metalB) // Lyman rear sight
                    muzzleZ = 0.51f; muzzleY = 0.03f
                }
                WeaponMeshStyle.BREN_TOP_MAG, WeaponMeshStyle.MG42_BELT, WeaponMeshStyle.BAR_BOX -> {
                    setWood()
                    addRotatedBox(0f, -0.032f, -0.26f, 0.048f, 0.115f, 0.30f, pitchDeg = -4f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.080f, -0.05f, 0.036f, 0.105f, 0.048f, pitchDeg = -16f, r = 0.20f, g = 0.16f, b = 0.12f) // pistol grip
                    setSteel()
                    addBox(0f, -0.034f, -0.41f, 0.050f, 0.12f, 0.018f, 0.15f, 0.16f, 0.17f)
                    addChamferedPrism(0f, 0.02f, 0.08f, 0.070f, 0.44f, 0.064f, 0.44f, 0.088f, 0.22f, metalR, metalG, metalB)
                    if (spec.meshStyle == WeaponMeshStyle.MG42_BELT) {
                        // Perforated square cooling shroud & muzzle booster
                        addBox(0f, 0.03f, 0.44f, 0.054f, 0.056f, 0.36f, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f)
                        for (vz in listOf(0.30f, 0.36f, 0.42f, 0.48f, 0.54f)) {
                            addBox(0f, 0.03f, vz, 0.058f, 0.022f, 0.028f, metalR * 0.52f, metalG * 0.52f, metalB * 0.52f)
                        }
                        addCylinder(0f, 0.03f, 0.67f, 0.024f, 0.016f, 0.11f, 8, metalR * 0.84f, metalG * 0.84f, metalB * 0.84f, axis = 2)
                    } else {
                        addCylinder(0f, 0.03f, 0.49f, 0.022f, 0.017f, 0.46f, 8, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f, axis = 2)
                        addCylinder(0f, 0.03f, 0.70f, 0.022f, 0.026f, 0.06f, 8, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f, axis = 2) // conical flash hider
                    }
                    // Carry handle & folded bipod with skid feet
                    addBox(0f, 0.09f, 0.26f, 0.016f, 0.045f, 0.09f, 0.18f, 0.16f, 0.14f)
                    addCylinder(-0.044f, -0.02f, 0.44f, 0.009f, 0.009f, 0.28f, 6, 0.15f, 0.15f, 0.16f, axis = 2)
                    addCylinder(0.044f, -0.02f, 0.44f, 0.009f, 0.009f, 0.28f, 6, 0.15f, 0.15f, 0.16f, axis = 2)
                    addBox(-0.044f, -0.028f, 0.30f, 0.026f, 0.014f, 0.034f, 0.14f, 0.14f, 0.15f)
                    addBox(0.044f, -0.028f, 0.30f, 0.026f, 0.014f, 0.034f, 0.14f, 0.14f, 0.15f)
                    addBox(0f, 0.078f, 0.64f, 0.014f, 0.030f, 0.018f, metalR, metalG, metalB) // front sight
                    muzzleZ = 0.72f; muzzleY = 0.03f
                }
                WeaponMeshStyle.SHOTGUN_PUMP -> {
                    setWood()
                    addRotatedBox(0f, -0.032f, -0.22f, 0.044f, 0.105f, 0.30f, pitchDeg = -7f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.052f, -0.05f, 0.038f, 0.064f, 0.08f, pitchDeg = -22f, r = wr * 0.94f, g = wg * 0.94f, b = wb * 0.94f)
                    setSteel()
                    addBox(0f, -0.035f, -0.37f, 0.045f, 0.106f, 0.015f, 0.16f, 0.17f, 0.18f)
                    addChamferedPrism(0f, 0.02f, 0.04f, 0.054f, 0.24f, 0.050f, 0.24f, 0.074f, 0.22f, metalR, metalG, metalB)
                    addBox(0f, -0.028f, -0.01f, 0.014f, 0.026f, 0.048f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                    addCylinder(0f, 0.042f, 0.38f, 0.017f, 0.016f, 0.48f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.008f, 0.34f, 0.014f, 0.014f, 0.40f, 8, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f, axis = 2)
                    addBox(0f, 0.025f, 0.54f, 0.028f, 0.052f, 0.020f, metalR * 0.86f, metalG * 0.86f, metalB * 0.86f) // tube clamp + bayonet lug
                    addBox(0f, 0.062f, 0.60f, 0.009f, 0.014f, 0.012f, 0.86f, 0.72f, 0.28f) // brass bead sight
                    muzzleZ = 0.62f; muzzleY = 0.042f
                }
                WeaponMeshStyle.BOLT_SNIPER -> {
                    setWood()
                    addRotatedBox(0f, -0.025f, -0.24f, 0.042f, 0.098f, 0.34f, pitchDeg = -6f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.048f, -0.05f, 0.036f, 0.062f, 0.08f, pitchDeg = -20f, r = wr * 0.94f, g = wg * 0.94f, b = wb * 0.94f)
                    addChamferedPrism(0f, 0.014f, 0.18f, 0.046f, 0.54f, 0.040f, 0.52f, 0.058f, 0.25f, wr, wg, wb)
                    setSteel()
                    addBox(0f, -0.028f, -0.41f, 0.043f, 0.10f, 0.014f, 0.17f, 0.18f, 0.19f) // buttplate
                    addBox(0f, 0.042f, 0.04f, 0.042f, 0.044f, 0.22f, metalR, metalG, metalB)
                    addBox(0f, 0.018f, 0.24f, 0.050f, 0.062f, 0.022f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f) // barrel band
                    addBox(0f, 0.020f, 0.42f, 0.046f, 0.056f, 0.022f, metalR * 0.85f, metalG * 0.85f, metalB * 0.85f) // nose cap band
                    addBox(0f, -0.024f, -0.01f, 0.014f, 0.026f, 0.05f, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f)
                    addCylinder(0f, 0.04f, 0.57f, 0.013f, 0.011f, 0.40f, 8, metalR, metalG, metalB, axis = 2)
                    addCylinder(0f, 0.014f, 0.54f, 0.005f, 0.005f, 0.26f, 6, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f, axis = 2) // cleaning rod
                    addBox(0f, 0.065f, 0.72f, 0.012f, 0.026f, 0.016f, metalR, metalG, metalB)
                    muzzleZ = 0.77f; muzzleY = 0.04f
                }
                WeaponMeshStyle.PISTOL_AUTO, WeaponMeshStyle.REVOLVER -> {
                    setWood()
                    addRotatedBox(0f, -0.055f, -0.02f, 0.032f, 0.11f, 0.048f, pitchDeg = -16f, r = wr, g = wg, b = wb)
                    addRotatedBox(0f, -0.058f, -0.02f, 0.035f, 0.088f, 0.038f, pitchDeg = -16f, r = wr * 0.86f, g = wg * 0.86f, b = wb * 0.86f) // grip checkering panel
                    setSteel()
                    addBox(0f, 0.005f, 0.05f, 0.030f, 0.024f, 0.17f, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f) // frame
                    addBox(0f, -0.024f, 0.025f, 0.012f, 0.022f, 0.042f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f) // trigger guard
                    addRotatedBox(0f, -0.018f, 0.025f, 0.007f, 0.016f, 0.007f, pitchDeg = 16f, r = metalR * 1.15f, g = metalG * 1.15f, b = metalB * 1.15f)
                    addRotatedBox(0f, 0.028f, -0.04f, 0.008f, 0.016f, 0.012f, pitchDeg = -28f, r = metalR * 1.1f, g = metalG * 1.1f, b = metalB * 1.1f) // hammer spur
                    addCylinder(0f, 0.025f, 0.17f, 0.012f, 0.011f, 0.13f, 8, metalR, metalG, metalB, axis = 2)
                    if (spec.meshStyle == WeaponMeshStyle.REVOLVER) {
                        addBox(0f, 0.042f, 0.14f, 0.014f, 0.018f, 0.11f, metalR * 0.94f, metalG * 0.94f, metalB * 0.94f) // top strap rib
                        addCylinder(0f, 0.006f, 0.16f, 0.006f, 0.006f, 0.09f, 6, metalR * 0.88f, metalG * 0.88f, metalB * 0.88f, axis = 2) // ejector rod
                        addBox(0f, 0.054f, 0.21f, 0.007f, 0.016f, 0.012f, metalR, metalG, metalB) // front blade sight
                    }
                    muzzleZ = 0.24f; muzzleY = 0.025f
                }
                WeaponMeshStyle.KNIFE -> {
                    setLeather()
                    addCylinder(0f, 0f, 0f, 0.018f, 0.017f, 0.12f, 8, wr, wg, wb, axis = 2)
                    for (hz in listOf(-0.036f, -0.012f, 0.012f, 0.036f)) {
                        addCylinder(0f, 0f, hz, 0.020f, 0.020f, 0.006f, 8, wr * 0.72f, wg * 0.72f, wb * 0.72f, axis = 2)
                    }
                    setSteel()
                    addBox(0f, 0f, -0.064f, 0.024f, 0.024f, 0.014f, 0.54f, 0.46f, 0.28f) // brass pommel cap
                    addBox(0f, 0f, 0.065f, 0.058f, 0.016f, 0.012f, 0.54f, 0.46f, 0.28f) // brass crossguard
                    addTaperedBox(0f, 0f, 0.18f, 0.008f, 0.22f, 0.003f, 0.22f, 0.032f, 0.78f, 0.80f, 0.84f)
                    addBox(0f, 0f, 0.15f, 0.010f, 0.008f, 0.12f, 0.48f, 0.50f, 0.54f) // blade fuller spine
                    muzzleZ = 0.30f; muzzleY = 0f
                }
                WeaponMeshStyle.LAUNCHER_AT -> {
                    setPaintedMetal()
                    addCylinder(0f, 0.03f, 0.08f, 0.046f, 0.046f, 0.86f, 10, 0.34f, 0.38f, 0.26f, axis = 2)
                    addCylinder(0f, 0.03f, -0.36f, 0.058f, 0.046f, 0.10f, 10, 0.26f, 0.28f, 0.22f, axis = 2) // rear venturi blast bell
                    setWood()
                    addRotatedBox(0f, -0.035f, 0.16f, 0.034f, 0.095f, 0.042f, pitchDeg = -14f, r = 0.36f, g = 0.24f, b = 0.14f)
                    setSteel()
                    addBox(0f, 0.08f, 0.14f, 0.016f, 0.048f, 0.02f, 0.18f, 0.18f, 0.19f) // flip ladder sight
                    addBox(0f, 0.085f, 0.50f, 0.012f, 0.024f, 0.016f, 0.18f, 0.18f, 0.19f)
                    setPaintedMetal()
                    addCylinder(0f, 0.03f, 0.56f, 0.046f, 0.098f, 0.16f, 10, 0.26f, 0.30f, 0.21f, axis = 2)
                    addCylinder(0f, 0.03f, 0.69f, 0.098f, 0.028f, 0.12f, 10, 0.28f, 0.32f, 0.22f, axis = 2) // shaped-charge nose cone
                    muzzleZ = 0.72f; muzzleY = 0.03f
                }
            }

            // Optic attachment on top rail with turret knobs & glass objective glint
            if (spec.meshStyle != WeaponMeshStyle.KNIFE && spec.meshStyle != WeaponMeshStyle.LAUNCHER_AT) {
                setSteel()
                when (optic) {
                    OpticType.LATTEY_1_5X, OpticType.NYDAR_REFLEX -> {
                        addBox(0f, 0.072f, 0.04f, 0.024f, 0.020f, 0.056f, 0.15f, 0.16f, 0.18f)
                        addCylinder(0f, 0.092f, 0.04f, 0.019f, 0.019f, 0.096f, 8, 0.14f, 0.15f, 0.17f, axis = 2)
                        addCylinder(0f, 0.092f, 0.088f, 0.022f, 0.022f, 0.016f, 8, 0.18f, 0.19f, 0.21f, axis = 2) // hood collar
                        setGlass()
                        addCylinder(0f, 0.092f, 0.086f, 0.015f, 0.015f, 0.008f, 8, 0.38f, 0.68f, 0.80f, axis = 2)
                    }
                    OpticType.ZF4_3X, OpticType.LONG_6X -> {
                        val len = if (optic == OpticType.LONG_6X) 0.27f else 0.19f
                        addBox(0f, 0.074f, 0.01f, 0.026f, 0.024f, 0.022f, 0.15f, 0.16f, 0.18f)
                        addBox(0f, 0.074f, 0.08f, 0.026f, 0.024f, 0.022f, 0.15f, 0.16f, 0.18f)
                        addCylinder(0f, 0.096f, 0.045f, 0.020f, 0.026f, len, 8, 0.13f, 0.14f, 0.16f, axis = 2)
                        // Elevation & windage adjustment turrets
                        addCylinder(0f, 0.120f, 0.045f, 0.009f, 0.009f, 0.014f, 6, 0.22f, 0.23f, 0.25f)
                        addCylinder(0.024f, 0.096f, 0.045f, 0.009f, 0.009f, 0.014f, 6, 0.22f, 0.23f, 0.25f, axis = 0)
                        setGlass()
                        addCylinder(0f, 0.096f, 0.045f - len * 0.5f, 0.017f, 0.017f, 0.008f, 8, 0.34f, 0.58f, 0.72f, axis = 2)
                        addCylinder(0f, 0.096f, 0.045f + len * 0.5f, 0.021f, 0.021f, 0.008f, 8, 0.30f, 0.52f, 0.66f, axis = 2)
                    }
                    OpticType.IRON_SIGHTS -> Unit
                }
            }
        }.build()

        // Independent Magazine / Pump Forend Mesh (animates down/forward during reload or pump!)
        val magMesh: GpuMesh? = when (spec.meshStyle) {
            WeaponMeshStyle.STG_STYLE -> MeshBuilder(384).apply {
                setSteel()
                // Curved 3-segment banana magazine + floorplate
                addRotatedBox(0f, -0.070f, 0.106f, 0.032f, 0.062f, 0.056f, pitchDeg = 6f, r = metalR * 0.85f, g = metalG * 0.85f, b = metalB * 0.85f)
                addRotatedBox(0f, -0.122f, 0.118f, 0.032f, 0.062f, 0.054f, pitchDeg = 16f, r = metalR * 0.82f, g = metalG * 0.82f, b = metalB * 0.82f)
                addRotatedBox(0f, -0.170f, 0.138f, 0.032f, 0.058f, 0.052f, pitchDeg = 26f, r = metalR * 0.78f, g = metalG * 0.78f, b = metalB * 0.78f)
                addRotatedBox(0f, -0.198f, 0.152f, 0.036f, 0.010f, 0.058f, pitchDeg = 26f, r = metalR * 0.92f, g = metalG * 0.92f, b = metalB * 0.92f)
            }.build()
            WeaponMeshStyle.M1_CARBINE -> MeshBuilder(256).apply {
                setSteel()
                addBox(0f, -0.075f, 0.12f, 0.028f, 0.13f, 0.048f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                addBox(0f, -0.142f, 0.12f, 0.032f, 0.010f, 0.052f, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f)
            }.build()
            WeaponMeshStyle.MP40 -> MeshBuilder(256).apply {
                setSteel()
                addRotatedBox(0f, -0.125f, 0.135f, 0.030f, 0.185f, 0.044f, pitchDeg = 4f, r = metalR * 0.8f, g = metalG * 0.8f, b = metalB * 0.8f)
                addRotatedBox(0f, -0.218f, 0.142f, 0.034f, 0.010f, 0.048f, pitchDeg = 4f, r = metalR * 0.9f, g = metalG * 0.9f, b = metalB * 0.9f)
            }.build()
            WeaponMeshStyle.STEN -> MeshBuilder(256).apply {
                setSteel()
                addBox(-0.12f, 0.022f, 0.14f, 0.18f, 0.036f, 0.044f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                addBox(-0.21f, 0.022f, 0.14f, 0.010f, 0.040f, 0.048f, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f)
            }.build()
            WeaponMeshStyle.THOMPSON -> MeshBuilder(256).apply {
                setSteel()
                addBox(0f, -0.11f, 0.12f, 0.032f, 0.165f, 0.046f, metalR * 0.8f, metalG * 0.8f, metalB * 0.8f)
                addBox(0f, -0.192f, 0.12f, 0.036f, 0.010f, 0.050f, metalR * 0.9f, metalG * 0.9f, metalB * 0.9f)
            }.build()
            WeaponMeshStyle.TYPE100 -> MeshBuilder(320).apply {
                setSteel()
                addRotatedBox(-0.085f, 0.022f, 0.14f, 0.10f, 0.036f, 0.044f, yawDeg = 10f, r = metalR * 0.8f, g = metalG * 0.8f, b = metalB * 0.8f)
                addRotatedBox(-0.165f, 0.022f, 0.162f, 0.09f, 0.036f, 0.044f, yawDeg = 22f, r = metalR * 0.78f, g = metalG * 0.78f, b = metalB * 0.78f)
            }.build()
            WeaponMeshStyle.BREN_TOP_MAG -> MeshBuilder(320).apply {
                setSteel()
                addRotatedBox(0f, 0.105f, 0.115f, 0.034f, 0.09f, 0.056f, pitchDeg = 6f, r = metalR * 0.82f, g = metalG * 0.82f, b = metalB * 0.82f)
                addRotatedBox(0f, 0.185f, 0.132f, 0.034f, 0.09f, 0.054f, pitchDeg = 18f, r = metalR * 0.80f, g = metalG * 0.80f, b = metalB * 0.80f)
            }.build()
            WeaponMeshStyle.MG42_BELT -> MeshBuilder(512).apply {
                setPaintedMetal()
                addCylinder(-0.072f, -0.01f, 0.12f, 0.064f, 0.064f, 0.095f, 10, 0.34f, 0.38f, 0.25f, axis = 0)
                // Cascading brass ammo belt links feeding from drum into feed tray
                setSteel()
                for (bi in 0..3) {
                    val bx = -0.056f + bi * 0.013f
                    val by = 0.018f + bi * 0.008f
                    addBox(bx, by, 0.115f, 0.010f, 0.009f, 0.042f, 0.78f, 0.62f, 0.24f)
                }
            }.build()
            WeaponMeshStyle.BAR_BOX -> MeshBuilder(256).apply {
                setSteel()
                addBox(0f, -0.088f, 0.12f, 0.034f, 0.135f, 0.056f, metalR * 0.82f, metalG * 0.82f, metalB * 0.82f)
                addBox(0f, -0.156f, 0.12f, 0.038f, 0.010f, 0.060f, metalR * 0.90f, metalG * 0.90f, metalB * 0.90f)
            }.build()
            WeaponMeshStyle.GARAND -> MeshBuilder(256).apply {
                setSteel()
                addBox(0f, 0.045f, 0.08f, 0.024f, 0.045f, 0.052f, 0.36f, 0.34f, 0.24f)
                addBox(0f, 0.066f, 0.08f, 0.018f, 0.010f, 0.046f, 0.80f, 0.66f, 0.26f) // visible brass round tips
            }.build()
            WeaponMeshStyle.REVOLVER -> MeshBuilder(256).apply {
                setSteel()
                addCylinder(0f, 0.022f, 0.05f, 0.026f, 0.026f, 0.065f, 8, metalR * 0.92f, metalG * 0.92f, metalB * 0.92f, axis = 2)
                addCylinder(0f, 0.022f, 0.017f, 0.021f, 0.021f, 0.006f, 6, 0.78f, 0.64f, 0.24f, axis = 2) // brass cartridge rims
            }.build()
            WeaponMeshStyle.SHOTGUN_PUMP -> MeshBuilder(256).apply {
                setWood()
                addBox(0f, 0.005f, 0.28f, 0.048f, 0.045f, 0.16f, wr, wg, wb)
                for (rz in listOf(0.22f, 0.25f, 0.28f, 0.31f, 0.34f)) {
                    addBox(0f, 0.005f, rz, 0.050f, 0.047f, 0.010f, wr * 0.82f, wg * 0.82f, wb * 0.82f) // grip grooves
                }
            }.build()
            else -> null
        }

        // Independent Bolt / Reciprocating Slide Mesh (animates backward on fire & rotates on bolt-action!)
        val boltMesh: GpuMesh? = when (spec.meshStyle) {
            WeaponMeshStyle.KNIFE, WeaponMeshStyle.LAUNCHER_AT, WeaponMeshStyle.REVOLVER -> null
            WeaponMeshStyle.PISTOL_AUTO -> MeshBuilder(256).apply {
                setSteel()
                addBox(0f, 0.028f, 0.05f, 0.034f, 0.028f, 0.18f, metalR * 1.08f, metalG * 1.08f, metalB * 1.08f)
                addBox(0f, 0.044f, -0.025f, 0.018f, 0.010f, 0.012f, metalR * 1.15f, metalG * 1.15f, metalB * 1.15f) // rear sight
                addBox(0f, 0.044f, 0.130f, 0.008f, 0.010f, 0.010f, metalR * 1.15f, metalG * 1.15f, metalB * 1.15f) // front sight
            }.build()
            WeaponMeshStyle.BOLT_SNIPER -> MeshBuilder(256).apply {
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

    fun buildVehicleSet(
        spec: VehicleSpec,
        paintR: Float,
        paintG: Float,
        paintB: Float,
        wearLevel: Float = 0.30f,
        exteriorKitIndex: Int = 0
    ): VehicleModelSet {
        val wear = wearLevel.coerceIn(0f, 1f)
        val wearScale = 1f - wear * 0.22f
        val rustTint = wear * 0.045f
        val effR = (paintR * wearScale + rustTint).coerceIn(0.08f, 0.95f)
        val effG = (paintG * wearScale + rustTint * 0.55f).coerceIn(0.08f, 0.95f)
        val effB = (paintB * wearScale).coerceIn(0.08f, 0.95f)
        val kit = exteriorKitIndex.coerceIn(0, 2)

        return when {
            spec.category.isTank() -> {
                val w = spec.width; val l = spec.length; val h = spec.height * 0.5f
                val hull = MeshBuilder(3400).apply {
                    setPaintedMetal(ao = 0.94f)
                    // Sloped lower & upper front glacis + beveled main hull
                    addChamferedPrism(0f, h * 0.65f, 0f, w * 0.74f, l * 0.96f, w * 0.66f, l * 0.82f, h * 0.85f, 0.14f, effR, effG, effB)
                    addRotatedBox(0f, h * 0.50f, l * 0.44f, w * 0.62f, 0.14f, 0.44f, pitchDeg = 32f, r = effR * 0.94f, g = effG * 0.94f, b = effB * 0.94f)
                    // Driver armored visor slit + hull bow MG ball mount & barrel
                    setSteel(ao = 0.80f)
                    addBox(-w * 0.18f, h * 0.96f, l * 0.34f, 0.34f, 0.12f, 0.14f, 0.16f, 0.17f, 0.18f)
                    addFacetedSphere(w * 0.19f, h * 0.76f, l * 0.43f, 0.12f, 0.12f, 0.12f, 2, 6, 0.19f, 0.20f, 0.21f)
                    addCylinder(w * 0.19f, h * 0.76f, l * 0.56f, 0.028f, 0.024f, 0.28f, 6, 0.16f, 0.17f, 0.18f, axis = 2)
                    // Engine deck louver grille + dual exhaust mufflers + rear tow shackles
                    addBox(0f, h * 1.09f, -l * 0.28f, w * 0.44f, 0.06f, l * 0.24f, 0.16f, 0.16f, 0.17f)
                    addCylinder(-w * 0.24f, h * 0.72f, -l * 0.49f, 0.09f, 0.09f, 0.55f, 8, 0.22f, 0.18f, 0.16f)
                    addCylinder(w * 0.24f, h * 0.72f, -l * 0.49f, 0.09f, 0.09f, 0.55f, 8, 0.22f, 0.18f, 0.16f)
                    addBox(-w * 0.24f, h * 0.46f, -l * 0.49f, 0.10f, 0.12f, 0.14f, 0.18f, 0.18f, 0.19f)
                    addBox(w * 0.24f, h * 0.46f, -l * 0.49f, 0.10f, 0.12f, 0.14f, 0.18f, 0.18f, 0.19f)
                    // Armored Track Pods, Drive Sprockets, Return Rollers & Mudguards
                    addBox(-w * 0.39f, h * 0.48f, 0f, w * 0.20f, h * 0.56f, l * 0.94f, 0.15f, 0.14f, 0.13f)
                    addBox(w * 0.39f, h * 0.48f, 0f, w * 0.20f, h * 0.56f, l * 0.94f, 0.15f, 0.14f, 0.13f)
                    addCylinder(-w * 0.44f, h * 0.58f, l * 0.42f, h * 0.24f, h * 0.24f, 0.18f, 8, 0.19f, 0.18f, 0.17f, axis = 0)
                    addCylinder(w * 0.44f, h * 0.58f, l * 0.42f, h * 0.24f, h * 0.24f, 0.18f, 8, 0.19f, 0.18f, 0.17f, axis = 0)
                    addCylinder(-w * 0.44f, h * 0.58f, -l * 0.42f, h * 0.22f, h * 0.22f, 0.18f, 8, 0.19f, 0.18f, 0.17f, axis = 0)
                    addCylinder(w * 0.44f, h * 0.58f, -l * 0.42f, h * 0.22f, h * 0.22f, 0.18f, 8, 0.19f, 0.18f, 0.17f, axis = 0)
                    setPaintedMetal()
                    addBox(-w * 0.39f, h * 0.84f, 0f, w * 0.26f, 0.09f, l * 1.02f, effR * 0.9f, effG * 0.9f, effB * 0.9f)
                    addBox(w * 0.39f, h * 0.84f, 0f, w * 0.26f, 0.09f, l * 1.02f, effR * 0.9f, effG * 0.9f, effB * 0.9f)
                    if (wear >= 0.55f) {
                        setSteel(ao = 0.78f)
                        addBox(-w * 0.16f, h * 0.94f, l * 0.30f, w * 0.24f, 0.03f, l * 0.14f, 0.28f, 0.22f, 0.18f)
                    }
                    if (kit >= 1) {
                        // Armored side skirts (Schurzen) + front spare track links
                        setPaintedMetal(ao = 0.90f)
                        addBox(-w * 0.53f, h * 0.56f, 0f, 0.06f, h * 0.44f, l * 0.84f, effR * 0.86f, effG * 0.86f, effB * 0.86f)
                        addBox(w * 0.53f, h * 0.56f, 0f, 0.06f, h * 0.44f, l * 0.84f, effR * 0.86f, effG * 0.86f, effB * 0.86f)
                        setSteel(ao = 0.82f)
                        addBox(0f, h * 0.68f, l * 0.47f, w * 0.46f, 0.18f, 0.09f, 0.20f, 0.19f, 0.18f)
                    }
                    if (kit >= 2) {
                        // Rear auxiliary fuel drum & wood stowage crates
                        setPaintedMetal(ao = 0.86f)
                        addCylinder(0f, h * 0.96f, -l * 0.47f, 0.20f, 0.20f, w * 0.48f, 8, effR * 0.78f, effG * 0.78f, effB * 0.78f, axis = 0)
                        setWood()
                        addBox(-w * 0.28f, h * 1.04f, -l * 0.12f, 0.34f, 0.18f, 0.46f, 0.42f, 0.30f, 0.18f)
                    }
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
                    addCylinder(0f, 0f, 0f, wheelR * 0.72f, wheelR * 0.72f, 0.19f, 8, effR * 0.86f, effG * 0.86f, effB * 0.86f, axis = 0)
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
                val turret = MeshBuilder(1600).apply {
                    setPaintedMetal(ao = 0.96f)
                    addChamferedPrism(0f, turretY, 0f, tw, tl, tw * 0.80f, tl * 0.78f, th, 0.26f, effR * 1.05f, effG * 1.05f, effB * 1.05f)
                    // Commander Cupola + Periscope Hatch Rim + Gunner Optic + Stowage Bin + Gun Mantlet + Coaxial MG
                    addCylinder(-tw * 0.2f, turretY + th * 0.58f, -tl * 0.14f, 0.28f, 0.26f, 0.22f, 8, effR * 0.95f, effG * 0.95f, effB * 0.95f)
                    addCylinder(-tw * 0.2f, turretY + th * 0.70f, -tl * 0.14f, 0.30f, 0.28f, 0.06f, 8, effR * 0.85f, effG * 0.85f, effB * 0.85f)
                    addBox(tw * 0.22f, turretY + th * 0.54f, tl * 0.16f, 0.14f, 0.10f, 0.18f, 0.18f, 0.19f, 0.20f) // gunner periscope
                    addBox(0f, turretY + 0.04f, -tl * 0.56f, tw * 0.62f, th * 0.55f, 0.36f, effR * 0.88f, effG * 0.88f, effB * 0.88f)
                    addBox(0f, turretY + 0.02f, tl * 0.46f, tw * 0.44f, th * 0.48f, 0.44f, effR * 0.84f, effG * 0.84f, effB * 0.84f)
                    setSteel(ao = 0.82f)
                    addCylinder(tw * 0.16f, turretY + 0.03f, tl * 0.68f, 0.026f, 0.022f, 0.32f, 6, 0.17f, 0.18f, 0.19f, axis = 2) // coaxial MG
                    if (kit >= 2) {
                        // Turret spare track armor + smoke dischargers
                        addBox(-tw * 0.50f, turretY + 0.05f, 0f, 0.08f, th * 0.42f, tl * 0.55f, 0.20f, 0.20f, 0.21f)
                        addBox(tw * 0.50f, turretY + 0.05f, 0f, 0.08f, th * 0.42f, tl * 0.55f, 0.20f, 0.20f, 0.21f)
                    }
                }.build()

                val barrelY = turretY + 0.02f
                val barrelZ = tl * 0.46f
                val barrel = MeshBuilder(640).apply {
                    setSteel(ao = 0.94f)
                    val bLen = l * 0.72f
                    addCylinder(0f, 0f, bLen * 0.16f, 0.14f, 0.13f, bLen * 0.26f, 10, 0.22f, 0.23f, 0.24f, axis = 2) // recoil sleeve
                    addCylinder(0f, 0f, bLen * 0.5f, 0.105f, 0.086f, bLen, 10, 0.20f, 0.21f, 0.22f, axis = 2)
                    // Dual-baffle WW2 muzzle brake
                    addBox(0f, 0f, bLen + 0.04f, 0.24f, 0.20f, 0.10f, 0.17f, 0.18f, 0.19f)
                    addBox(0f, 0f, bLen + 0.16f, 0.24f, 0.20f, 0.10f, 0.16f, 0.17f, 0.18f)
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

                val airframe = MeshBuilder(3400).apply {
                    setPaintedMetal(ao = 0.96f)
                    // Tapered fuselage + cowling + chin radiator scoop + exhaust stubs + spinner cone
                    addCylinder(0f, 0f, 0f, 0.52f, 0.24f, l * 0.86f, 10, effR, effG, effB, axis = 2)
                    addCylinder(0f, 0f, l * 0.43f, 0.42f, 0.48f, l * 0.16f, 10, effR * 0.82f, effG * 0.82f, effB * 0.82f, axis = 2)
                    addBox(0f, -0.44f, l * 0.22f, 0.36f, 0.22f, 0.62f, effR * 0.78f, effG * 0.78f, effB * 0.78f) // radiator chin scoop
                    setSteel(ao = 0.84f)
                    for (ez in listOf(l * 0.36f, l * 0.42f, l * 0.48f)) {
                        addCylinder(-0.44f, 0.04f, ez, 0.045f, 0.045f, 0.12f, 6, 0.20f, 0.18f, 0.17f, axis = 0)
                        addCylinder(0.44f, 0.04f, ez, 0.045f, 0.045f, 0.12f, 6, 0.20f, 0.18f, 0.17f, axis = 0)
                    }
                    // Faction nose stripe (yellow/gold Axis, invasion white/red Allies)
                    val nr = if (isAllies) 0.82f else 0.86f
                    val ng = if (isAllies) 0.26f else 0.70f
                    val nb = if (isAllies) 0.22f else 0.20f
                    setPaintedMetal(ao = 0.96f)
                    addCylinder(0f, 0f, l * 0.51f, 0.34f, 0.06f, 0.35f, 10, nr, ng, nb, axis = 2)

                    // Cockpit pilot silhouette + headrest under Glass Canopy greenhouse
                    setLeather(ao = 0.88f)
                    addBox(0f, 0.30f, 0.02f, 0.26f, 0.24f, 0.26f, 0.24f, 0.18f, 0.14f) // pilot jacket
                    addFacetedSphere(0f, 0.48f, 0.06f, 0.13f, 0.14f, 0.13f, 2, 6, 0.28f, 0.21f, 0.15f) // leather flight helmet
                    setGlass(ao = 1.0f)
                    addChamferedPrism(0f, 0.46f, 0.15f, 0.48f, 1.55f, 0.30f, 1.0f, 0.38f, 0.28f, 0.52f, 0.70f, 0.82f)

                    // Main Wings (gull-wing bend for Corsair/Stuka, straight tapered otherwise)
                    setPaintedMetal()
                    if (isGullWing) {
                        addRotatedBox(-span * 0.15f, -0.14f, 0.25f, span * 0.30f, 0.14f, 1.40f, rollDeg = 12f, r = effR * 1.03f, g = effG * 1.03f, b = effB * 1.03f)
                        addRotatedBox(span * 0.15f, -0.14f, 0.25f, span * 0.30f, 0.14f, 1.40f, rollDeg = -12f, r = effR * 1.03f, g = effG * 1.03f, b = effB * 1.03f)
                        addRotatedBox(-span * 0.38f, -0.02f, 0.25f, span * 0.28f, 0.12f, 1.05f, rollDeg = -6f, r = effR, g = effG, b = effB)
                        addRotatedBox(span * 0.38f, -0.02f, 0.25f, span * 0.28f, 0.12f, 1.05f, rollDeg = 6f, r = effR, g = effG, b = effB)
                    } else {
                        addTaperedBox(0f, -0.05f, 0.28f, span, 1.45f, span * 0.90f, 1.12f, 0.14f, effR * 1.04f, effG * 1.04f, effB * 1.04f)
                    }

                    // Octagonal wing insignia roundels + wingtip navigation lights
                    addCylinder(-span * 0.34f, 0.04f, 0.28f, 0.42f, 0.42f, 0.03f, 8, nr, ng, nb)
                    addCylinder(span * 0.34f, 0.04f, 0.28f, 0.42f, 0.42f, 0.03f, 8, nr, ng, nb)
                    setEmissive(1.5f)
                    addBox(-span * 0.48f, -0.02f, 0.34f, 0.12f, 0.08f, 0.18f, 0.96f, 0.24f, 0.20f) // port red nav light
                    addBox(span * 0.48f, -0.02f, 0.34f, 0.12f, 0.08f, 0.18f, 0.22f, 0.92f, 0.36f) // starboard green nav light
                    setPaintedMetal()

                    if (isTwinEngine) {
                        addCylinder(-span * 0.22f, -0.04f, 0.65f, 0.30f, 0.26f, 1.8f, 8, effR * 0.85f, effG * 0.85f, effB * 0.85f, axis = 2)
                        addCylinder(span * 0.22f, -0.04f, 0.65f, 0.30f, 0.26f, 1.8f, 8, effR * 0.85f, effG * 0.85f, effB * 0.85f, axis = 2)
                    }
                    if (kit >= 1) {
                        // Belly drop tank
                        setSteel(ao = 0.86f)
                        addCylinder(0f, -0.52f, 0.25f, 0.18f, 0.14f, 1.45f, 8, 0.30f, 0.31f, 0.32f, axis = 2)
                    }
                    if (kit >= 2) {
                        // Underwing rocket/ordnance racks
                        addCylinder(-span * 0.26f, -0.24f, 0.30f, 0.11f, 0.09f, 0.95f, 6, 0.24f, 0.26f, 0.24f, axis = 2)
                        addCylinder(span * 0.26f, -0.24f, 0.30f, 0.11f, 0.09f, 0.95f, 6, 0.24f, 0.26f, 0.24f, axis = 2)
                    }

                    // Tailplane, Rudder & Tailwheel
                    setPaintedMetal()
                    addTaperedBox(0f, 0.08f, -l * 0.40f, span * 0.36f, 0.75f, span * 0.32f, 0.6f, 0.10f, effR, effG, effB)
                    addTaperedBox(0f, 0.55f, -l * 0.40f, 0.12f, 0.85f, 0.08f, 0.55f, 0.95f, effR * 0.95f, effG * 0.95f, effB * 0.95f)
                    setLeather(ao = 0.82f)
                    addCylinder(0f, -0.34f, -l * 0.39f, 0.13f, 0.13f, 0.08f, 8, 0.13f, 0.13f, 0.14f, axis = 0)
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
                    addBox(0f, 0.08f, -l * 0.46f, span * 0.32f, 0.07f, 0.26f, effR * 0.86f, effG * 0.86f, effB * 0.86f)
                    addBox(-span * 0.36f, -0.04f, -0.45f, span * 0.20f, 0.07f, 0.24f, effR * 0.90f, effG * 0.90f, effB * 0.90f)
                    addBox(span * 0.36f, -0.04f, -0.45f, span * 0.20f, 0.07f, 0.24f, effR * 0.90f, effG * 0.90f, effB * 0.90f)
                }.build()

                // Centered 3-blade pitched propeller + nose spinner around local (0,0,0)
                val bladeLen = if (isTwinEngine) 0.92f else 1.12f
                val bladeThick = if (isTwinEngine) 0.13f else 0.15f
                val prop = MeshBuilder(320).apply {
                    setPaintedMetal(ao = 0.95f)
                    addCylinder(0f, 0f, 0.08f, 0.22f, 0.04f, 0.26f, 8, effR * 0.92f, effG * 0.92f, effB * 0.92f, axis = 2)
                    setSteel(ao = 0.90f)
                    for (bi in 0..2) {
                        val bAng = bi * 120f
                        val bRad = Math.toRadians(bAng.toDouble()).toFloat()
                        val bx = cos(bRad) * (bladeLen * 0.46f)
                        val by = sin(bRad) * (bladeLen * 0.46f)
                        addRotatedBox(bx, by, 0f, bladeLen, bladeThick, 0.04f, rollDeg = bAng, pitchDeg = 14f, r = 0.18f, g = 0.19f, b = 0.20f)
                    }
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
                val boat = MeshBuilder(1600).apply {
                    setPaintedMetal()
                    addTaperedBox(0f, 0.55f, 0f, w * 0.76f, l * 0.88f, w, l, 0.95f, effR, effG, effB)
                    // Raised gunwales, structural frame ribs & interior wood decking
                    addBox(-w * 0.44f, 1.15f, 0f, 0.18f, 0.45f, l * 0.86f, effR * 0.92f, effG * 0.92f, effB * 0.92f)
                    addBox(w * 0.44f, 1.15f, 0f, 0.18f, 0.45f, l * 0.86f, effR * 0.92f, effG * 0.92f, effB * 0.92f)
                    for (rz in listOf(-l * 0.22f, 0f, l * 0.22f)) {
                        addBox(-w * 0.40f, 1.05f, rz, 0.08f, 0.36f, 0.12f, effR * 0.82f, effG * 0.82f, effB * 0.82f)
                        addBox(w * 0.40f, 1.05f, rz, 0.08f, 0.36f, 0.12f, effR * 0.82f, effG * 0.82f, effB * 0.82f)
                    }
                    setWood()
                    addBox(0f, 0.68f, 0f, w * 0.72f, 0.12f, l * 0.70f, 0.42f, 0.28f, 0.16f)
                    if (kit >= 1) {
                        addBox(-w * 0.24f, 0.90f, -l * 0.10f, 0.50f, 0.35f, 0.60f, 0.46f, 0.34f, 0.20f)
                    }
                    setSteel()
                    addBox(0f, 0.85f, l * 0.47f, w * 0.84f, 1.05f, 0.16f, 0.26f, 0.27f, 0.28f) // Bow ramp
                    addBox(-w * 0.30f, 0.90f, l * 0.50f, 0.08f, 0.78f, 0.08f, 0.19f, 0.20f, 0.21f) // ramp brace
                    addBox(w * 0.30f, 0.90f, l * 0.50f, 0.08f, 0.78f, 0.08f, 0.19f, 0.20f, 0.21f)
                    addBox(0f, 1.15f, -l * 0.36f, w * 0.65f, 0.75f, 1.1f, effR * 0.88f, effG * 0.88f, effB * 0.88f)
                    addCylinder(0f, 1.56f, -l * 0.22f, 0.22f, 0.22f, 0.06f, 8, 0.20f, 0.20f, 0.21f, axis = 2) // helm wheel
                    if (kit >= 2) {
                        addBox(w * 0.26f, 1.48f, -l * 0.20f, 0.36f, 0.32f, 0.24f, 0.22f, 0.24f, 0.20f)
                    }
                }.build()
                VehicleModelSet(boat, null, null, null)
            }

            spec.category == VehicleCategory.STATIONARY -> {
                val base = MeshBuilder(768).apply {
                    setSteel()
                    addCylinder(0f, 0.35f, 0f, 0.65f, 0.25f, 0.7f, 8, 0.24f, 0.25f, 0.26f)
                    // Split outrigger trail legs + ground recoil spades
                    addRotatedBox(-0.6f, 0.12f, -0.5f, 0.18f, 0.12f, 1.2f, yawDeg = 35f, r = 0.22f, g = 0.23f, b = 0.24f)
                    addRotatedBox(0.6f, 0.12f, -0.5f, 0.18f, 0.12f, 1.2f, yawDeg = -35f, r = 0.22f, g = 0.23f, b = 0.24f)
                    addBox(-0.95f, 0.08f, -0.95f, 0.26f, 0.22f, 0.14f, 0.18f, 0.19f, 0.20f)
                    addBox(0.95f, 0.08f, -0.95f, 0.26f, 0.22f, 0.14f, 0.18f, 0.19f, 0.20f)
                    if (spec.id != "mounted_mg") {
                        // Spoked carriage wheels for AT / AA artillery
                        addCylinder(-0.68f, 0.42f, 0.12f, 0.40f, 0.40f, 0.14f, 10, 0.16f, 0.16f, 0.17f, axis = 0)
                        addCylinder(0.68f, 0.42f, 0.12f, 0.40f, 0.40f, 0.14f, 10, 0.16f, 0.16f, 0.17f, axis = 0)
                    }
                    if (kit >= 1) {
                        setCloth()
                        addBox(0f, 0.22f, 0.78f, 1.15f, 0.44f, 0.32f, 0.52f, 0.47f, 0.36f)
                    }
                }.build()
                val gun = MeshBuilder(640).apply {
                    setPaintedMetal()
                    addRotatedBox(0f, 0.85f, 0.2f, 0.90f, 0.62f, 0.08f, pitchDeg = -14f, r = effR, g = effG, b = effB)
                    setSteel()
                    addBox(0f, 0.82f, -0.10f, 0.22f, 0.20f, 0.46f, 0.19f, 0.20f, 0.21f) // breech block
                    addCylinder(-0.22f, 0.80f, -0.05f, 0.14f, 0.14f, 0.04f, 8, 0.24f, 0.25f, 0.26f, axis = 0) // handwheel
                    addCylinder(0f, 0.95f, 0.65f, 0.065f, 0.052f, 1.6f, 8, 0.18f, 0.19f, 0.20f, axis = 2)
                    if (spec.id == "at_pak40") {
                        addBox(0f, 0.95f, 1.46f, 0.18f, 0.15f, 0.14f, 0.16f, 0.17f, 0.18f) // AT muzzle brake
                    }
                }.build()
                VehicleModelSet(base, gun, null, null)
            }

            spec.id == "ketter_moto" -> {
                // Military Reconnaissance Motorcycle: inline forks, fuel tank, leather saddle & twin centered wheels
                val w = spec.width; val l = spec.length; val h = spec.height
                val bike = MeshBuilder(1200).apply {
                    setPaintedMetal(ao = 0.94f)
                    addRotatedBox(0f, h * 0.44f, 0f, 0.24f, 0.26f, l * 0.58f, pitchDeg = -4f, r = effR, g = effG, b = effB) // main frame spine
                    addChamferedPrism(0f, h * 0.66f, l * 0.12f, 0.34f, 0.46f, 0.26f, 0.36f, 0.24f, 0.10f, effR * 1.06f, effG * 1.06f, effB * 1.06f) // teardrop fuel tank
                    setSteel(ao = 0.86f)
                    // Front telescopic fork + handlebars
                    addRotatedBox(-0.11f, h * 0.58f, l * 0.30f, 0.06f, h * 0.56f, 0.06f, pitchDeg = -22f, r = 0.20f, g = 0.21f, b = 0.22f)
                    addRotatedBox(0.11f, h * 0.58f, l * 0.30f, 0.06f, h * 0.56f, 0.06f, pitchDeg = -22f, r = 0.20f, g = 0.21f, b = 0.22f)
                    addBox(0f, h * 0.84f, l * 0.20f, 0.68f, 0.05f, 0.05f, 0.18f, 0.19f, 0.20f)
                    addCylinder(0.16f, h * 0.32f, -l * 0.18f, 0.045f, 0.045f, 0.72f, 6, 0.22f, 0.20f, 0.19f, axis = 2) // exhaust pipe
                    setLeather(ao = 0.88f)
                    addBox(0f, h * 0.68f, -l * 0.14f, 0.30f, 0.12f, 0.38f, 0.22f, 0.15f, 0.10f) // saddle
                    if (kit >= 1) {
                        setPaintedMetal(ao = 0.88f)
                        addBox(-0.22f, h * 0.48f, -l * 0.26f, 0.16f, 0.28f, 0.34f, effR * 0.82f, effG * 0.82f, effB * 0.82f) // saddlebag
                        addBox(0.22f, h * 0.48f, -l * 0.26f, 0.16f, 0.28f, 0.34f, effR * 0.82f, effG * 0.82f, effB * 0.82f)
                    }
                    if (kit >= 2) {
                        setWood()
                        addBox(0f, h * 0.76f, -l * 0.32f, 0.36f, 0.22f, 0.32f, 0.44f, 0.32f, 0.19f)
                    }
                    setEmissive(1.5f)
                    addCylinder(0f, h * 0.72f, l * 0.34f, 0.09f, 0.08f, 0.10f, 8, 0.96f, 0.92f, 0.72f, axis = 2)
                }.build()

                val singleTire = MeshBuilder(384).apply {
                    setLeather(ao = 0.82f)
                    addCylinder(0f, 0f, 0f, 0.33f, 0.33f, 0.16f, 10, 0.12f, 0.12f, 0.13f, axis = 0)
                    setPaintedMetal(ao = 0.95f)
                    addCylinder(0f, 0f, 0f, 0.18f, 0.18f, 0.18f, 8, effR * 0.92f, effG * 0.92f, effB * 0.92f, axis = 0)
                    setSteel(ao = 0.80f)
                    addBox(0f, 0f, 0f, 0.20f, 0.34f, 0.04f, 0.20f, 0.20f, 0.21f)
                    addBox(0f, 0f, 0f, 0.20f, 0.04f, 0.34f, 0.20f, 0.20f, 0.21f)
                }.build()

                VehicleModelSet(
                    hull = bike,
                    turretOrProp = null,
                    barrel = null,
                    wheelsOrTracks = singleTire,
                    wheelOffsetX = 0f,
                    wheelCenterY = 0.33f,
                    wheelOffsetsZ = floatArrayOf(-l * 0.34f, l * 0.34f),
                    frontWheelZ = l * 0.20f
                )
            }

            spec.id == "sdkfz_251" || spec.id == "m3_halftrack" -> {
                // Armored Halftrack: sloped nose louvers, driver visor, open troop bay, rear track pods + front steerable wheels
                val w = spec.width; val l = spec.length; val h = spec.height
                val halftrack = MeshBuilder(2200).apply {
                    setPaintedMetal(ao = 0.94f)
                    // Lower chassis & sloped front armored hood
                    addChamferedPrism(0f, h * 0.42f, -l * 0.04f, w * 0.86f, l * 0.86f, w * 0.78f, l * 0.82f, h * 0.38f, 0.14f, effR, effG, effB)
                    addChamferedPrism(0f, h * 0.68f, l * 0.24f, w * 0.68f, l * 0.34f, w * 0.54f, l * 0.30f, h * 0.28f, 0.12f, effR * 1.04f, effG * 1.04f, effB * 1.04f)
                    // Sloped armored troop compartment walls (open-top)
                    addRotatedBox(-w * 0.40f, h * 0.72f, -l * 0.14f, 0.12f, h * 0.40f, l * 0.56f, rollDeg = 14f, r = effR * 0.95f, g = effG * 0.95f, b = effB * 0.95f)
                    addRotatedBox(w * 0.40f, h * 0.72f, -l * 0.14f, 0.12f, h * 0.40f, l * 0.56f, rollDeg = -14f, r = effR * 0.95f, g = effG * 0.95f, b = effB * 0.95f)
                    addBox(0f, h * 0.72f, -l * 0.42f, w * 0.76f, h * 0.38f, 0.12f, effR * 0.90f, effG * 0.90f, effB * 0.90f) // rear armored doors
                    // Driver armored cab windshield & visor slits
                    addBox(0f, h * 0.84f, l * 0.08f, w * 0.72f, h * 0.26f, 0.10f, effR * 0.98f, effG * 0.98f, effB * 0.98f)
                    setSteel(ao = 0.80f)
                    addBox(-w * 0.18f, h * 0.86f, l * 0.13f, 0.32f, 0.08f, 0.04f, 0.12f, 0.12f, 0.13f)
                    addBox(w * 0.18f, h * 0.86f, l * 0.13f, 0.32f, 0.08f, 0.04f, 0.12f, 0.12f, 0.13f)
                    // Front grille & pintle MG mount
                    addBox(0f, h * 0.64f, l * 0.41f, w * 0.42f, h * 0.20f, 0.06f, 0.17f, 0.18f, 0.19f)
                    addCylinder(0f, h * 1.02f, l * 0.04f, 0.03f, 0.025f, 0.44f, 6, 0.16f, 0.17f, 0.18f, axis = 2)
                    // Rear armored track pods & interior wooden troop benches
                    addBox(-w * 0.39f, h * 0.24f, -l * 0.18f, w * 0.20f, h * 0.30f, l * 0.48f, 0.15f, 0.14f, 0.14f)
                    addBox(w * 0.39f, h * 0.24f, -l * 0.18f, w * 0.20f, h * 0.30f, l * 0.48f, 0.15f, 0.14f, 0.14f)
                    setWood()
                    addBox(-w * 0.26f, h * 0.56f, -l * 0.16f, 0.22f, 0.08f, l * 0.46f, 0.40f, 0.29f, 0.18f)
                    addBox(w * 0.26f, h * 0.56f, -l * 0.16f, 0.22f, 0.08f, l * 0.46f, 0.40f, 0.29f, 0.18f)
                    if (kit >= 1) {
                        setPaintedMetal(ao = 0.88f)
                        addBox(-w * 0.46f, h * 0.58f, -l * 0.05f, 0.12f, 0.34f, 0.36f, effR * 0.80f, effG * 0.80f, effB * 0.80f)
                        addBox(w * 0.46f, h * 0.58f, -l * 0.05f, 0.12f, 0.34f, 0.36f, effR * 0.80f, effG * 0.80f, effB * 0.80f)
                    }
                    if (kit >= 2) {
                        setSteel(ao = 0.82f)
                        addBox(0f, h * 0.36f, l * 0.46f, w * 0.84f, 0.16f, 0.14f, 0.20f, 0.20f, 0.21f)
                        setWood()
                        addBox(0f, h * 0.72f, -l * 0.24f, w * 0.46f, 0.24f, 0.44f, 0.44f, 0.32f, 0.19f)
                    }
                    setEmissive(1.5f)
                    addCylinder(-w * 0.34f, h * 0.62f, l * 0.39f, 0.08f, 0.07f, 0.08f, 6, 0.96f, 0.90f, 0.70f, axis = 2)
                    addCylinder(w * 0.34f, h * 0.62f, l * 0.39f, 0.08f, 0.07f, 0.08f, 6, 0.96f, 0.90f, 0.70f, axis = 2)
                }.build()

                val singleTire = MeshBuilder(384).apply {
                    setLeather(ao = 0.82f)
                    addCylinder(0f, 0f, 0f, 0.38f, 0.38f, 0.20f, 10, 0.12f, 0.12f, 0.13f, axis = 0)
                    setPaintedMetal(ao = 0.95f)
                    addCylinder(0f, 0f, 0f, 0.22f, 0.22f, 0.23f, 8, effR * 0.92f, effG * 0.92f, effB * 0.92f, axis = 0)
                    setSteel(ao = 0.80f)
                    addBox(0f, 0f, 0f, 0.25f, 0.38f, 0.05f, 0.18f, 0.18f, 0.19f)
                    addBox(0f, 0f, 0f, 0.25f, 0.05f, 0.38f, 0.18f, 0.18f, 0.19f)
                }.build()

                VehicleModelSet(
                    hull = halftrack,
                    turretOrProp = null,
                    barrel = null,
                    wheelsOrTracks = singleTire,
                    wheelOffsetX = w * 0.44f,
                    wheelCenterY = 0.38f,
                    wheelOffsetsZ = floatArrayOf(l * 0.34f),
                    frontWheelZ = l * 0.25f
                )
            }

            else -> {
                // Jeep / Kubelwagen: radiator grille slats, seats, steering wheel, windshield & rollbar
                val w = spec.width; val l = spec.length; val h = spec.height
                val transport = MeshBuilder(1800).apply {
                    setPaintedMetal(ao = 0.94f)
                    addChamferedPrism(0f, h * 0.45f, 0f, w * 0.86f, l * 0.92f, w * 0.82f, l * 0.88f, h * 0.42f, 0.15f, effR, effG, effB)
                    addChamferedPrism(0f, h * 0.72f, l * 0.24f, w * 0.78f, l * 0.35f, w * 0.70f, l * 0.32f, h * 0.30f, 0.15f, effR * 1.05f, effG * 1.05f, effB * 1.05f)
                    // Front grille vertical slats + fender flares
                    setSteel(ao = 0.82f)
                    for (gx in listOf(-0.22f, -0.11f, 0f, 0.11f, 0.22f)) {
                        addBox(gx, h * 0.64f, l * 0.41f, 0.04f, h * 0.20f, 0.04f, 0.16f, 0.17f, 0.18f)
                    }
                    // Bucket seats & steering wheel
                    setLeather(ao = 0.88f)
                    addBox(-w * 0.22f, h * 0.74f, -l * 0.06f, 0.38f, 0.34f, 0.12f, 0.25f, 0.21f, 0.15f)
                    addBox(w * 0.22f, h * 0.74f, -l * 0.06f, 0.38f, 0.34f, 0.12f, 0.25f, 0.21f, 0.15f)
                    setSteel(ao = 0.84f)
                    addCylinder(-w * 0.22f, h * 0.78f, l * 0.06f, 0.16f, 0.16f, 0.03f, 8, 0.16f, 0.16f, 0.17f, axis = 2)
                    // Windshield frame + glass
                    addRotatedBox(0f, h * 0.92f, l * 0.06f, w * 0.80f, h * 0.36f, 0.04f, pitchDeg = -12f, r = effR * 0.9f, g = effG * 0.9f, b = effB * 0.9f)
                    setGlass()
                    addRotatedBox(0f, h * 0.92f, l * 0.065f, w * 0.72f, h * 0.28f, 0.05f, pitchDeg = -12f, r = 0.45f, g = 0.58f, b = 0.66f)
                    setCloth()
                    addCylinder(0f, h * 0.62f, -l * 0.45f, 0.28f, 0.28f, 0.18f, 8, 0.15f, 0.15f, 0.16f, axis = 2) // spare tire on back
                    if (kit >= 1) {
                        // Side jerrycan + spare pack
                        setPaintedMetal(ao = 0.88f)
                        addBox(-w * 0.46f, h * 0.56f, -l * 0.12f, 0.14f, 0.38f, 0.28f, effR * 0.78f, effG * 0.78f, effB * 0.78f)
                        addBox(w * 0.46f, h * 0.56f, -l * 0.12f, 0.14f, 0.38f, 0.28f, effR * 0.78f, effG * 0.78f, effB * 0.78f)
                    }
                    if (kit >= 2) {
                        // Reinforced bumper + rear ammo crates
                        setSteel(ao = 0.82f)
                        addBox(0f, h * 0.42f, l * 0.49f, w * 0.88f, 0.18f, 0.14f, 0.20f, 0.20f, 0.21f)
                        setWood()
                        addBox(0f, h * 0.74f, -l * 0.22f, w * 0.56f, 0.28f, 0.42f, 0.44f, 0.32f, 0.19f)
                    }
                    setEmissive(1.5f)
                    addCylinder(-w * 0.30f, h * 0.58f, l * 0.45f, 0.09f, 0.08f, 0.08f, 6, 0.96f, 0.90f, 0.70f, axis = 2)
                    addCylinder(w * 0.30f, h * 0.58f, l * 0.45f, 0.09f, 0.08f, 0.08f, 6, 0.96f, 0.90f, 0.70f, axis = 2)
                }.build()

                // Single centered tire + painted hub rim + cross spokes (instanced at all 4 wheels; front pair steers + all spin)
                val singleTire = MeshBuilder(384).apply {
                    setLeather(ao = 0.82f)
                    addCylinder(0f, 0f, 0f, 0.38f, 0.38f, 0.20f, 10, 0.12f, 0.12f, 0.13f, axis = 0)
                    setPaintedMetal(ao = 0.95f)
                    addCylinder(0f, 0f, 0f, 0.22f, 0.22f, 0.23f, 8, effR * 0.92f, effG * 0.92f, effB * 0.92f, axis = 0)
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
