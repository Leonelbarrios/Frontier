package com.example.game.render

import com.example.game.core.MapPropType
import com.example.game.world.BoxRole
import com.example.game.world.BuildingArchStyle
import com.example.game.world.FortificationKind
import com.example.game.world.InteriorWorldSystem
import com.example.game.world.MapDefinition
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class TreeStyle {
    NORDIC_SNOW_PINE,
    FOREST_PINE,
    TROPICAL_PALM,
    MEDITERRANEAN_CYPRESS
}

object LowPolyWorldModels {

    // === ARCHITECTURE (INTACT & RUINED DESTRUCTION VARIANTS) ===
    fun buildStructureMesh(
        style: BuildingArchStyle,
        sizeX: Float,
        sizeY: Float,
        sizeZ: Float,
        damaged: Boolean
    ): GpuMesh {
        val h = if (damaged) sizeY * 0.45f else sizeY
        return MeshBuilder(4096).apply {
            if (damaged && style != BuildingArchStyle.BRIDGE_SPAN) {
                // Collapsed ruins: jagged broken brick/stone walls, exposed charred rafters & rubble mounds
                setBrick(ao = 0.78f)
                addChamferedPrism(-sizeX * 0.28f, h * 0.45f, -sizeZ * 0.25f, sizeX * 0.44f, sizeZ * 0.48f, sizeX * 0.30f, sizeZ * 0.35f, h * 0.9f, 0.2f, 0.42f, 0.32f, 0.28f)
                setStone(ao = 0.78f)
                addChamferedPrism(sizeX * 0.25f, h * 0.35f, sizeZ * 0.22f, sizeX * 0.42f, sizeZ * 0.44f, sizeX * 0.25f, sizeZ * 0.28f, h * 0.7f, 0.25f, 0.34f, 0.32f, 0.30f)
                addFacetedSphere(0f, 0.45f, 0f, sizeX * 0.38f, 0.75f, sizeZ * 0.36f, 3, 7, 0.30f, 0.28f, 0.26f)
                setBark(ao = 0.65f)
                addRotatedBox(-0.4f, h * 0.55f, 0.3f, sizeX * 0.65f, 0.22f, 0.24f, pitchDeg = 18f, rollDeg = -22f, r = 0.22f, g = 0.16f, b = 0.12f)
                addRotatedBox(0.5f, h * 0.45f, -0.2f, sizeX * 0.52f, 0.20f, 0.22f, yawDeg = 35f, rollDeg = 16f, r = 0.20f, g = 0.15f, b = 0.11f)
                return@apply
            }

            // Enterable multi-floor buildings & open-bay warehouses driven directly by InteriorWorldSystem
            val interiorLayout = InteriorWorldSystem.getLayout(style, sizeX, sizeY, sizeZ)
            if (interiorLayout != null) {
                val isTownhouse = style == BuildingArchStyle.EUROPEAN_TOWNHOUSE
                for (box in interiorLayout.wallBoxes) {
                    when (box.role) {
                        BoxRole.EXTERIOR_WALL -> {
                            if (isTownhouse) {
                                setBrick(ao = 0.92f)
                                addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.54f, 0.42f, 0.36f)
                            } else {
                                setPaintedMetal(ao = 0.90f)
                                addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.36f, 0.39f, 0.42f)
                            }
                        }
                        BoxRole.UPPER_WALL -> {
                            setStone(ao = 0.95f)
                            addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.64f, 0.59f, 0.51f)
                        }
                        BoxRole.FLOOR_SLAB -> {
                            if (box.minY < 0.2f) {
                                setCobble(ao = 0.88f)
                                addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.40f, 0.39f, 0.37f)
                            } else {
                                setWood(ao = 0.90f)
                                addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.46f, 0.32f, 0.20f)
                            }
                        }
                        BoxRole.WOOD_TRIM -> {
                            setWood(ao = 0.86f)
                            addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.40f, 0.27f, 0.17f)
                        }
                        BoxRole.INTERIOR_CRATE -> {
                            setWood(ao = 0.92f)
                            addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.50f, 0.38f, 0.24f)
                        }
                        BoxRole.SANDBAG_COVER -> {
                            setCanvas(ao = 0.90f)
                            addBox(box.cx, box.cy, box.cz, box.sx, box.sy, box.sz, 0.64f, 0.56f, 0.42f)
                        }
                    }
                }

                // Interior staircase treads & side rail connecting 1st floor -> 2nd floor
                interiorLayout.stair?.let { stair ->
                    val steps = stair.stepCount
                    val stepDepth = (stair.startZ - stair.endZ) / steps
                    val stepRise = (stair.topY - stair.bottomY) / steps
                    val sw = stair.maxX - stair.minX
                    val sxMid = (stair.minX + stair.maxX) * 0.5f
                    setWood(ao = 0.90f)
                    for (si in 0 until steps) {
                        val szMid = stair.startZ - (si + 0.5f) * stepDepth
                        val syTop = stair.bottomY + (si + 1) * stepRise
                        addBox(sxMid, syTop - stepRise * 0.5f, szMid, sw, stepRise, stepDepth * 1.06f, 0.45f, 0.32f, 0.20f)
                    }
                    // Sloped wooden stair stringer/handrail on inner side
                    val railLen = kotlin.math.sqrt((stair.startZ - stair.endZ) * (stair.startZ - stair.endZ) + (stair.topY - stair.bottomY) * (stair.topY - stair.bottomY))
                    val slopeDeg = Math.toDegrees(kotlin.math.atan2((stair.topY - stair.bottomY).toDouble(), (stair.startZ - stair.endZ).toDouble())).toFloat()
                    addRotatedBox(stair.maxX - 0.06f, (stair.bottomY + stair.topY) * 0.5f + 0.72f, (stair.startZ + stair.endZ) * 0.5f, 0.08f, 0.08f, railLen, pitchDeg = slopeDeg, r = 0.36f, g = 0.24f, b = 0.14f)
                }

                // Exterior architectural corner pilasters / columns (never obstructing doorways or windows)
                val hx = sizeX * 0.5f
                val hz = sizeZ * 0.5f
                if (isTownhouse) {
                    setStone(ao = 0.90f)
                    for (cx in listOf(-hx + 0.12f, hx - 0.12f)) {
                        for (cz in listOf(-hz + 0.12f, hz - 0.12f)) {
                            addBox(cx, sizeY * 0.5f, cz, 0.38f, sizeY, 0.38f, 0.58f, 0.54f, 0.48f) // stone quoins
                        }
                    }
                    // Mid-floor belt cornice ledge around exterior
                    val f2y = interiorLayout.floor2Y
                    addBox(0f, f2y - 0.06f, hz + 0.05f, sizeX + 0.18f, 0.18f, 0.14f, 0.56f, 0.52f, 0.46f)
                    addBox(0f, f2y - 0.06f, -hz - 0.05f, sizeX + 0.18f, 0.18f, 0.14f, 0.56f, 0.52f, 0.46f)
                    addBox(-hx - 0.05f, f2y - 0.06f, 0f, 0.14f, 0.18f, sizeZ + 0.18f, 0.56f, 0.52f, 0.46f)
                    addBox(hx + 0.05f, f2y - 0.06f, 0f, 0.14f, 0.18f, sizeZ + 0.18f, 0.56f, 0.52f, 0.46f)
                } else {
                    setSteel(ao = 0.86f)
                    for (cx in listOf(-hx + 0.10f, hx - 0.10f)) {
                        for (cz in listOf(-hz + 0.10f, 0f, hz - 0.10f)) {
                            if (abs(cz) > 0.1f || abs(cx) > hx - 0.3f) {
                                addBox(cx, sizeY * 0.5f, cz, 0.32f, sizeY, 0.32f, 0.26f, 0.28f, 0.30f) // steel I-beam columns
                            }
                        }
                    }
                }

                // Door frames / wooden lintel accents & terracotta/industrial roof
                setWood(ao = 0.88f)
                val dw = interiorLayout.doorHalfW
                val doorH = if (isTownhouse) 2.70f else 3.35f
                for (dzSide in listOf(sizeZ * 0.5f - 0.22f, -sizeZ * 0.5f + 0.22f)) {
                    addBox(-dw - 0.12f, doorH * 0.5f, dzSide, 0.22f, doorH, 0.50f, 0.32f, 0.22f, 0.14f)
                    addBox(dw + 0.12f, doorH * 0.5f, dzSide, 0.22f, doorH, 0.50f, 0.32f, 0.22f, 0.14f)
                    addBox(0f, doorH + 0.12f, dzSide, dw * 2.2f, 0.24f, 0.50f, 0.32f, 0.22f, 0.14f)
                }
                // Roof & interior ceiling soffit beams
                addBox(0f, sizeY - 0.14f, 0f, sizeX - 0.3f, 0.24f, sizeZ - 0.3f, 0.36f, 0.26f, 0.17f)
                if (isTownhouse) {
                    setRoofTile(ao = 0.98f)
                    addTaperedBox(0f, sizeY + 0.95f, 0f, sizeX + 0.7f, sizeZ + 0.7f, sizeX * 0.32f, sizeZ * 0.62f, 1.9f, 0.58f, 0.28f, 0.21f)
                    addBox(0f, sizeY + 1.92f, 0f, sizeX * 0.34f, 0.16f, sizeZ * 0.66f, 0.52f, 0.24f, 0.18f) // terracotta ridge cap
                    setBrick(ao = 0.90f)
                    addBox(sizeX * 0.28f, sizeY + 1.85f, -sizeZ * 0.22f, 0.85f, 1.4f, 0.85f, 0.46f, 0.32f, 0.26f)
                    setStone(ao = 0.88f)
                    addBox(sizeX * 0.28f, sizeY + 2.60f, -sizeZ * 0.22f, 0.98f, 0.16f, 0.98f, 0.54f, 0.50f, 0.46f) // chimney crown
                } else {
                    setPaintedMetal(ao = 0.92f)
                    addTaperedBox(0f, sizeY + 0.7f, 0f, sizeX + 0.4f, sizeZ + 0.4f, sizeX * 0.65f, sizeZ + 0.3f, 1.4f, 0.26f, 0.28f, 0.30f)
                    setSteel(ao = 0.85f)
                    addBox(0f, sizeY + 1.48f, 0f, sizeX * 0.22f, 0.28f, sizeZ * 0.60f, 0.22f, 0.24f, 0.26f) // roof vent monitor
                    addCylinder(sizeX * 0.32f, sizeY + 2.2f, -sizeZ * 0.28f, 0.65f, 0.45f, 3.6f, 8, 0.20f, 0.21f, 0.22f)
                }
                return@apply
            }

            when (style) {
                BuildingArchStyle.NORDIC_WOOD_CABIN, BuildingArchStyle.SAWMILL_LODGE -> {
                    setCobble(ao = 0.85f)
                    addBox(0f, 0.45f, 0f, sizeX + 0.3f, 0.9f, sizeZ + 0.3f, 0.36f, 0.37f, 0.38f) // Stone plinth
                    setBark(ao = 0.95f)
                    addBox(0f, h * 0.52f, 0f, sizeX, h * 0.92f, sizeZ, 0.45f, 0.31f, 0.20f)
                    // Timber corner posts, porch beam & door frame
                    setWood(ao = 0.90f)
                    addBox(-sizeX * 0.48f, h * 0.5f, sizeZ * 0.48f, 0.38f, h, 0.38f, 0.24f, 0.17f, 0.12f)
                    addBox(sizeX * 0.48f, h * 0.5f, sizeZ * 0.48f, 0.38f, h, 0.38f, 0.24f, 0.17f, 0.12f)
                    addBox(-sizeX * 0.48f, h * 0.5f, -sizeZ * 0.48f, 0.38f, h, 0.38f, 0.24f, 0.17f, 0.12f)
                    addBox(sizeX * 0.48f, h * 0.5f, -sizeZ * 0.48f, 0.38f, h, 0.38f, 0.24f, 0.17f, 0.12f)
                    addBox(0f, h * 0.36f, sizeZ * 0.51f, 1.5f, h * 0.65f, 0.16f, 0.20f, 0.14f, 0.10f)
                    addBox(0f, h * 0.72f, sizeZ * 0.54f, 1.9f, 0.22f, 0.32f, 0.26f, 0.18f, 0.12f) // porch lintel
                    // Warm lit windows with timber sills + shutters
                    setEmissive(1.5f)
                    addBox(-sizeX * 0.27f, h * 0.58f, sizeZ * 0.51f, 1.1f, 1.2f, 0.12f, 0.92f, 0.68f, 0.32f)
                    addBox(sizeX * 0.27f, h * 0.58f, sizeZ * 0.51f, 1.1f, 1.2f, 0.12f, 0.92f, 0.68f, 0.32f)
                    setWood(ao = 0.88f)
                    addBox(-sizeX * 0.27f, h * 0.58f - 0.66f, sizeZ * 0.53f, 1.32f, 0.14f, 0.20f, 0.28f, 0.20f, 0.14f)
                    addBox(sizeX * 0.27f, h * 0.58f - 0.66f, sizeZ * 0.53f, 1.32f, 0.14f, 0.20f, 0.28f, 0.20f, 0.14f)
                    setStone(ao = 1.0f)
                    addTaperedBox(0f, h + 1.15f, 0f, sizeX + 0.9f, sizeZ + 0.9f, 0.45f, sizeZ + 0.9f, 2.3f, 0.85f, 0.88f, 0.92f)
                    addBox(0f, h + 2.32f, 0f, 0.55f, 0.18f, sizeZ + 0.95f, 0.90f, 0.92f, 0.95f) // snow ridge
                    setBrick(ao = 0.92f)
                    addBox(sizeX * 0.28f, h + 1.9f, -sizeZ * 0.22f, 0.9f, 1.6f, 0.9f, 0.42f, 0.38f, 0.36f) // Chimney
                    setStone(ao = 0.88f)
                    addBox(sizeX * 0.28f, h + 2.75f, -sizeZ * 0.22f, 1.04f, 0.16f, 1.04f, 0.48f, 0.48f, 0.50f)
                }

                BuildingArchStyle.DESERT_HANGAR -> {
                    setPaintedMetal(ao = 0.92f)
                    addBox(-sizeX * 0.45f, h * 0.5f, 0f, sizeX * 0.10f, h, sizeZ, 0.48f, 0.44f, 0.37f)
                    addBox(sizeX * 0.45f, h * 0.5f, 0f, sizeX * 0.10f, h, sizeZ, 0.48f, 0.44f, 0.37f)
                    // Arched steel truss ribs & exterior buttresses along roof
                    addTaperedBox(0f, h * 0.92f, 0f, sizeX, sizeZ, sizeX * 0.72f, sizeZ, h * 0.24f, 0.56f, 0.49f, 0.39f)
                    setSteel(ao = 0.85f)
                    for (rz in listOf(-sizeZ * 0.4f, 0f, sizeZ * 0.4f)) {
                        addBox(0f, h * 0.85f, rz, sizeX * 0.86f, 0.35f, 0.35f, 0.30f, 0.28f, 0.25f)
                        addBox(-sizeX * 0.51f, h * 0.48f, rz, 0.34f, h * 0.94f, 0.42f, 0.34f, 0.32f, 0.28f)
                        addBox(sizeX * 0.51f, h * 0.48f, rz, 0.34f, h * 0.94f, 0.42f, 0.34f, 0.32f, 0.28f)
                    }
                    addBox(0f, h * 1.06f, 0f, sizeX * 0.24f, 0.32f, sizeZ * 0.72f, 0.36f, 0.34f, 0.30f) // roof vent spine
                }

                BuildingArchStyle.STONE_MONASTERY -> {
                    setStone(ao = 0.92f)
                    addBox(0f, h * 0.28f, 0f, sizeX, h * 0.56f, sizeZ, 0.54f, 0.48f, 0.39f)
                    addBox(0f, h * 0.76f, 0f, sizeX * 0.98f, h * 0.44f, sizeZ * 0.98f, 0.62f, 0.54f, 0.44f)
                    addBox(-sizeX * 0.52f, h * 0.45f, 0f, 0.9f, h * 0.88f, sizeZ * 0.7f, 0.52f, 0.45f, 0.37f)
                    addBox(sizeX * 0.52f, h * 0.45f, 0f, 0.9f, h * 0.88f, sizeZ * 0.7f, 0.52f, 0.45f, 0.37f)
                    // Bell tower + recessed belfry & parapet corner piers
                    addBox(-sizeX * 0.32f, h + 2.2f, -sizeZ * 0.25f, 3.6f, 4.4f, 3.6f, 0.59f, 0.51f, 0.42f)
                    addBox(-sizeX * 0.32f, h + 3.6f, -sizeZ * 0.25f + 1.82f, 1.25f, 1.45f, 0.22f, 0.14f, 0.12f, 0.11f) // belfry opening
                    setRoofTile(ao = 0.98f)
                    addTaperedBox(-sizeX * 0.32f, h + 5.2f, -sizeZ * 0.25f, 4.0f, 4.0f, 0.6f, 0.6f, 1.8f, 0.56f, 0.26f, 0.20f)
                    addTaperedBox(0f, h + 0.95f, 0f, sizeX + 0.6f, sizeZ + 0.6f, sizeX * 0.32f, sizeZ * 0.62f, 1.9f, 0.56f, 0.26f, 0.20f)
                    addBox(0f, h + 1.92f, 0f, sizeX * 0.34f, 0.18f, sizeZ * 0.64f, 0.50f, 0.23f, 0.18f) // terracotta ridge cap
                }

                BuildingArchStyle.CONCRETE_PILLBOX, BuildingArchStyle.PACIFIC_BUNKER -> {
                    setConcrete(ao = 0.86f)
                    addChamferedPrism(0f, h * 0.46f, 0f, sizeX, sizeZ, sizeX * 0.86f, sizeZ * 0.86f, h * 0.92f, 0.18f, 0.43f, 0.44f, 0.41f)
                    // Armored blast roof cap + ventilation periscope
                    addBox(0f, h * 0.96f, 0f, sizeX * 0.92f, 0.45f, sizeZ * 0.92f, 0.36f, 0.37f, 0.35f)
                    setSteel(ao = 0.82f)
                    addCylinder(-sizeX * 0.22f, h * 1.24f, -sizeZ * 0.18f, 0.16f, 0.16f, 0.42f, 8, 0.22f, 0.23f, 0.24f)
                    // Firing slit embrasure & stepped visor
                    addBox(0f, h * 0.62f, sizeZ * 0.46f, sizeX * 0.64f, h * 0.20f, 0.42f, 0.08f, 0.08f, 0.09f)
                    setConcrete(ao = 0.84f)
                    addBox(0f, h * 0.76f, sizeZ * 0.48f, sizeX * 0.70f, 0.18f, 0.36f, 0.38f, 0.39f, 0.36f)
                    // Sandbag base apron
                    setCanvas(ao = 0.88f)
                    addChamferedPrism(0f, 0.36f, sizeZ * 0.48f, sizeX * 0.82f, 0.72f, sizeX * 0.70f, 0.52f, 0.72f, 0.14f, 0.60f, 0.54f, 0.40f)
                }

                BuildingArchStyle.BRIDGE_SPAN -> {
                    setCobble(ao = 0.92f)
                    addBox(0f, sizeY * 0.4f, 0f, sizeX, 0.75f, sizeZ, 0.43f, 0.43f, 0.45f)
                    // Support piers plunging deep into riverbed + angled cutwater buttresses
                    setConcrete(ao = 0.86f)
                    addBox(-sizeX * 0.36f, -2.6f, 0f, 2.2f, 6.4f, sizeZ * 0.92f, 0.34f, 0.34f, 0.35f)
                    addBox(sizeX * 0.36f, -2.6f, 0f, 2.2f, 6.4f, sizeZ * 0.92f, 0.34f, 0.34f, 0.35f)
                    addChamferedPrism(0f, sizeY * 0.14f, 0f, sizeX * 0.74f, sizeZ * 0.84f, sizeX * 0.64f, sizeZ * 0.84f, 0.52f, 0.12f, 0.32f, 0.33f, 0.34f)
                    // Steel truss girders, vertical stanchions & parapet guardrails
                    setSteel(ao = 0.94f)
                    addBox(0f, sizeY * 0.92f, sizeZ * 0.46f, sizeX, 1.0f, 0.36f, 0.28f, 0.30f, 0.32f)
                    addBox(0f, sizeY * 0.92f, -sizeZ * 0.46f, sizeX, 1.0f, 0.36f, 0.28f, 0.30f, 0.32f)
                    addBox(0f, sizeY * 1.42f, sizeZ * 0.46f, sizeX * 0.8f, 0.28f, 0.28f, 0.26f, 0.28f, 0.30f)
                    addBox(0f, sizeY * 1.42f, -sizeZ * 0.46f, sizeX * 0.8f, 0.28f, 0.28f, 0.26f, 0.28f, 0.30f)
                    for (px in listOf(-sizeX * 0.46f, -sizeX * 0.22f, 0f, sizeX * 0.22f, sizeX * 0.46f)) {
                        addBox(px, sizeY * 1.18f, sizeZ * 0.46f, 0.34f, 1.15f, 0.42f, 0.25f, 0.27f, 0.29f)
                        addBox(px, sizeY * 1.18f, -sizeZ * 0.46f, 0.34f, 1.15f, 0.42f, 0.25f, 0.27f, 0.29f)
                    }
                }

                BuildingArchStyle.CRANE_TOWER -> {
                    setSteel(ao = 0.90f)
                    addBox(-sizeX * 0.14f, h * 0.5f, -sizeZ * 0.14f, 0.65f, h, 0.65f, 0.46f, 0.32f, 0.20f)
                    addBox(sizeX * 0.14f, h * 0.5f, -sizeZ * 0.14f, 0.65f, h, 0.65f, 0.46f, 0.32f, 0.20f)
                    addBox(-sizeX * 0.14f, h * 0.5f, sizeZ * 0.14f, 0.65f, h, 0.65f, 0.46f, 0.32f, 0.20f)
                    addBox(sizeX * 0.14f, h * 0.5f, sizeZ * 0.14f, 0.65f, h, 0.65f, 0.46f, 0.32f, 0.20f)
                    // Horizontal collar rings & diagonal lattice bracing
                    for (cy in listOf(h * 0.25f, h * 0.50f, h * 0.75f)) {
                        addBox(0f, cy, sizeZ * 0.14f, sizeX * 0.32f, 0.26f, 0.26f, 0.42f, 0.30f, 0.19f)
                        addBox(0f, cy, -sizeZ * 0.14f, sizeX * 0.32f, 0.26f, 0.26f, 0.42f, 0.30f, 0.19f)
                        addRotatedBox(0f, cy + h * 0.12f, sizeZ * 0.14f, sizeX * 0.34f, 0.18f, 0.18f, rollDeg = 38f, r = 0.40f, g = 0.28f, b = 0.18f)
                    }
                    // Jib boom, rear counterweight, operator cab & hanging hoist cable
                    addBox(sizeX * 0.35f, h * 0.94f, 0f, sizeX * 1.5f, 0.9f, sizeZ * 0.32f, 0.52f, 0.36f, 0.22f)
                    addBox(-sizeX * 0.38f, h * 0.92f, 0f, 1.8f, 1.4f, 1.8f, 0.26f, 0.26f, 0.28f)
                    setConcrete(ao = 0.84f)
                    addBox(-sizeX * 0.42f, h * 0.94f, 0f, 1.1f, 1.2f, 1.6f, 0.34f, 0.35f, 0.36f)
                    setSteel(ao = 0.85f)
                    addCylinder(sizeX * 0.90f, h * 0.76f, 0f, 0.06f, 0.06f, h * 0.34f, 6, 0.18f, 0.18f, 0.20f)
                }

                BuildingArchStyle.STILT_SWAMP_HUT -> {
                    setBark(ao = 0.86f)
                    for (sx in listOf(-sizeX * 0.42f, sizeX * 0.42f)) {
                        for (sz in listOf(-sizeZ * 0.42f, sizeZ * 0.42f)) {
                            addCylinder(sx, h * 0.22f, sz, 0.22f, 0.18f, h * 0.6f, 6, 0.30f, 0.21f, 0.13f)
                        }
                    }
                    setWood(ao = 0.90f)
                    addBox(0f, h * 0.42f, 0f, sizeX, 0.35f, sizeZ, 0.42f, 0.30f, 0.18f)
                    addBox(0f, h * 0.68f, 0f, sizeX * 0.86f, h * 0.48f, sizeZ * 0.86f, 0.46f, 0.35f, 0.22f)
                    // Front porch step & bamboo railing
                    addRotatedBox(0f, h * 0.22f, sizeZ * 0.56f, 1.3f, 0.16f, 1.5f, pitchDeg = 32f, r = 0.38f, g = 0.27f, b = 0.16f)
                    setCanvas()
                    addTaperedBox(0f, h * 1.05f, 0f, sizeX + 0.8f, sizeZ + 0.8f, 0.5f, sizeZ + 0.4f, 1.6f, 0.60f, 0.52f, 0.34f)
                }

                else -> {
                    // MINE_PROCESSING_PLANT, RURAL_BARN
                    setWood(ao = 0.90f)
                    addBox(0f, h * 0.5f, 0f, sizeX, h, sizeZ, 0.42f, 0.32f, 0.24f)
                    // Timber side buttresses
                    for (bz in listOf(-sizeZ * 0.35f, sizeZ * 0.35f)) {
                        addBox(-sizeX * 0.51f, h * 0.48f, bz, 0.26f, h * 0.92f, 0.34f, 0.34f, 0.25f, 0.17f)
                        addBox(sizeX * 0.51f, h * 0.48f, bz, 0.26f, h * 0.92f, 0.34f, 0.34f, 0.25f, 0.17f)
                    }
                    setRoofTile(ao = 0.94f)
                    addTaperedBox(0f, h + 0.7f, 0f, sizeX + 0.4f, sizeZ + 0.4f, sizeX * 0.65f, sizeZ + 0.3f, 1.4f, 0.48f, 0.28f, 0.22f)
                    setSteel()
                    addCylinder(sizeX * 0.32f, h + 2.2f, -sizeZ * 0.28f, 0.65f, 0.45f, 3.6f, 8, 0.20f, 0.21f, 0.22f)
                    addCylinder(sizeX * 0.32f, h + 3.2f, -sizeZ * 0.28f, 0.54f, 0.54f, 0.18f, 8, 0.15f, 0.16f, 0.17f)
                    setWood()
                    addBox(0f, h * 0.28f, sizeZ * 0.51f, sizeX * 0.34f, h * 0.55f, 0.18f, 0.32f, 0.24f, 0.16f)
                }
            }
        }.build()
    }

    fun buildFortificationMesh(kind: FortificationKind): GpuMesh = MeshBuilder(1400).apply {
        when (kind) {
            FortificationKind.SANDBAGS -> {
                setWood(ao = 0.84f)
                addBox(0f, 0.03f, 0f, 3.2f, 0.06f, 0.72f, 0.36f, 0.25f, 0.15f) // duckboard base
                for (row in 0..2) {
                    val shift = if (row == 1) 0.35f else 0f
                    for (col in -1..1) {
                        val bx = col * 1.02f + shift
                        val by = 0.22f + row * 0.38f
                        setCanvas(ao = 0.90f)
                        addChamferedPrism(bx, by, 0f, 0.98f, 0.62f, 0.84f, 0.50f, 0.38f, 0.25f, 0.64f, 0.57f, 0.42f)
                        setLeather(ao = 0.80f)
                        addBox(bx, by, 0f, 0.07f, 0.37f, 0.56f, 0.42f, 0.35f, 0.24f) // cinched seam strap
                    }
                }
            }
            FortificationKind.BARBED_WIRE -> {
                setBark()
                for (sx in listOf(-1.15f, 0f, 1.15f)) {
                    addRotatedBox(sx, 0.55f, 0f, 0.14f, 1.1f, 0.14f, pitchDeg = 30f, r = 0.35f, g = 0.25f, b = 0.17f)
                    addRotatedBox(sx, 0.55f, 0f, 0.14f, 1.1f, 0.14f, pitchDeg = -30f, r = 0.35f, g = 0.25f, b = 0.17f)
                }
                setSteel()
                for (wx in listOf(-1.2f, -0.6f, 0f, 0.6f, 1.2f)) {
                    addRing(wx, 0.64f, 0f, 0.32f, 0.39f, 0.08f, 8, 0.42f, 0.44f, 0.47f)
                }
                addCylinder(0f, 0.65f, 0f, 0.06f, 0.06f, 3.2f, 6, 0.38f, 0.40f, 0.43f, axis = 0)
            }
            FortificationKind.WOOD_BARRICADE -> {
                setWood(ao = 0.88f)
                addBox(-1.3f, 0.65f, 0f, 0.22f, 1.3f, 0.22f, 0.38f, 0.26f, 0.15f)
                addBox(1.3f, 0.65f, 0f, 0.22f, 1.3f, 0.22f, 0.38f, 0.26f, 0.15f)
                addRotatedBox(-1.3f, 0.48f, -0.45f, 0.16f, 1.1f, 0.16f, pitchDeg = 34f, r = 0.34f, g = 0.23f, b = 0.14f)
                addRotatedBox(1.3f, 0.48f, -0.45f, 0.16f, 1.1f, 0.16f, pitchDeg = 34f, r = 0.34f, g = 0.23f, b = 0.14f)
                for (py in listOf(0.32f, 0.68f, 1.04f)) {
                    addBox(0f, py, 0f, 3.4f, 0.28f, 0.24f, 0.48f, 0.34f, 0.21f)
                }
            }
            FortificationKind.MG_NEST -> {
                setCanvas()
                addChamferedPrism(0f, 0.55f, 0f, 2.6f, 1.0f, 2.4f, 0.8f, 1.1f, 0.2f, 0.60f, 0.54f, 0.40f)
                setSteel()
                addCylinder(0f, 1.25f, 0.32f, 0.06f, 0.05f, 1.25f, 8, 0.20f, 0.21f, 0.22f, axis = 2)
                addBox(0f, 1.24f, 0.05f, 0.18f, 0.14f, 0.45f, 0.16f, 0.17f, 0.18f)
                addBox(-0.26f, 1.20f, 0.08f, 0.24f, 0.18f, 0.30f, 0.30f, 0.35f, 0.22f) // ammo feed box
                addBox(-0.10f, 1.24f, 0.08f, 0.12f, 0.06f, 0.08f, 0.78f, 0.64f, 0.24f) // brass belt
            }
            FortificationKind.AT_POSITION -> {
                setPaintedMetal()
                addRotatedBox(0f, 0.65f, 0f, 2.8f, 1.2f, 0.18f, pitchDeg = -16f, r = 0.34f, g = 0.36f, b = 0.32f)
                setSteel()
                addCylinder(-1.12f, 0.42f, -0.15f, 0.40f, 0.40f, 0.14f, 10, 0.18f, 0.19f, 0.20f, axis = 0)
                addCylinder(1.12f, 0.42f, -0.15f, 0.40f, 0.40f, 0.14f, 10, 0.18f, 0.19f, 0.20f, axis = 0)
                addCylinder(0f, 0.92f, 0.65f, 0.085f, 0.072f, 1.9f, 8, 0.22f, 0.23f, 0.24f, axis = 2)
                addBox(0f, 0.92f, 1.62f, 0.22f, 0.18f, 0.16f, 0.18f, 0.19f, 0.20f) // muzzle brake
            }
            FortificationKind.AMMO_STATION -> {
                setWood()
                addBox(0f, 0.45f, 0f, 1.25f, 0.9f, 0.85f, 0.30f, 0.38f, 0.24f)
                addBox(0f, 0.45f, 0.44f, 1.18f, 0.14f, 0.06f, 0.22f, 0.28f, 0.18f) // batten slat
                setSteel()
                addBox(0f, 0.96f, 0f, 0.62f, 0.16f, 0.42f, 0.84f, 0.68f, 0.22f)
                addBox(0f, 0.96f, 0.23f, 0.18f, 0.10f, 0.06f, 0.22f, 0.23f, 0.24f) // latch
            }
            FortificationKind.MED_STATION -> {
                setPaintedMetal()
                addBox(0f, 0.45f, 0f, 1.25f, 0.9f, 0.85f, 0.86f, 0.86f, 0.86f)
                addBox(0f, 0.96f, 0f, 0.58f, 0.16f, 0.20f, 0.78f, 0.20f, 0.20f)
                addBox(0f, 0.96f, 0f, 0.20f, 0.16f, 0.58f, 0.78f, 0.20f, 0.20f)
                addBox(0f, 0.52f, 0.44f, 0.38f, 0.12f, 0.04f, 0.78f, 0.20f, 0.20f) // front medical cross
                addBox(0f, 0.52f, 0.44f, 0.12f, 0.38f, 0.04f, 0.78f, 0.20f, 0.20f)
            }
        }
    }.build()

    fun buildTreeMesh(style: TreeStyle, highDetail: Boolean = true): GpuMesh = MeshBuilder(1600).apply {
        val segs = if (highDetail) 7 else 5
        setBark(ao = 0.88f)
        when (style) {
            TreeStyle.TROPICAL_PALM -> {
                // Curved 3-segment trunk + root flare + coconut cluster + arched two-part palm fronds
                addCylinder(0f, 0.22f, 0f, 0.46f, 0.30f, 0.44f, segs, 0.38f, 0.27f, 0.17f) // root flare
                addCylinder(-0.12f, 1.3f, 0f, 0.31f, 0.24f, 2.5f, segs, 0.42f, 0.30f, 0.19f)
                addCylinder(-0.34f, 3.2f, 0.08f, 0.23f, 0.16f, 2.0f, segs, 0.44f, 0.32f, 0.21f)
                if (highDetail) {
                    addFacetedSphere(-0.24f, 3.92f, 0.06f, 0.16f, 0.16f, 0.16f, 2, 5, 0.34f, 0.24f, 0.14f) // coconuts
                    addFacetedSphere(-0.44f, 3.90f, 0.18f, 0.15f, 0.15f, 0.15f, 2, 5, 0.32f, 0.22f, 0.13f)
                }
                setFoliage(ao = 1.0f)
                val fronds = if (highDetail) 6 else 4
                for (a in 0 until fronds) {
                    val ang = a * (360f / fronds)
                    val rad = Math.toRadians(ang.toDouble()).toFloat()
                    val tone = 0.92f + (a % 2) * 0.12f
                    addRotatedBox(-0.34f + cos(rad) * 1.05f, 4.18f, 0.08f + sin(rad) * 1.05f, 1.55f, 0.12f, 0.64f, yawDeg = -ang, rollDeg = -14f, r = 0.20f * tone, g = 0.46f * tone, b = 0.18f * tone)
                    if (highDetail) {
                        addRotatedBox(-0.34f + cos(rad) * 2.15f, 3.74f, 0.08f + sin(rad) * 2.15f, 1.10f, 0.10f, 0.48f, yawDeg = -ang, rollDeg = -34f, r = 0.22f * tone, g = 0.49f * tone, b = 0.19f * tone)
                    }
                }
            }
            TreeStyle.NORDIC_SNOW_PINE -> {
                addCylinder(0f, 0.24f, 0f, 0.52f, 0.32f, 0.48f, segs, 0.30f, 0.20f, 0.13f) // root flare
                addCylinder(0f, 1.5f, 0f, 0.34f, 0.20f, 3.0f, segs, 0.34f, 0.22f, 0.14f)
                setFoliage(ao = 0.98f)
                addCylinder(0f, 2.8f, 0f, 1.95f, 0.22f, 2.3f, segs, 0.16f, 0.28f, 0.20f)
                addCylinder(0.18f, 3.4f, -0.14f, 1.52f, 0.18f, 1.8f, segs, 0.18f, 0.32f, 0.22f)
                addCylinder(0f, 4.2f, 0f, 1.48f, 0.16f, 2.0f, segs, 0.78f, 0.84f, 0.88f) // Snow-laden boughs
                if (highDetail) {
                    addCylinder(-0.12f, 5.2f, 0.10f, 0.98f, 0.08f, 1.6f, segs, 0.84f, 0.88f, 0.92f)
                    addFacetedSphere(0.75f, 2.5f, 0.45f, 0.82f, 0.42f, 0.78f, 2, 5, 0.76f, 0.82f, 0.86f)
                }
            }
            TreeStyle.MEDITERRANEAN_CYPRESS -> {
                addCylinder(0f, 0.22f, 0f, 0.42f, 0.28f, 0.44f, segs, 0.35f, 0.24f, 0.15f)
                addCylinder(0f, 1.2f, 0f, 0.28f, 0.18f, 2.4f, segs, 0.38f, 0.26f, 0.16f)
                setFoliage(ao = 0.96f)
                addFacetedSphere(0f, 2.75f, 0f, 1.12f, 1.55f, 1.12f, 4, segs, 0.20f, 0.32f, 0.16f)
                addFacetedSphere(0.10f, 3.85f, -0.08f, 0.82f, 1.35f, 0.82f, 3, segs, 0.23f, 0.36f, 0.19f)
                if (highDetail) {
                    addFacetedSphere(-0.08f, 4.75f, 0.06f, 0.46f, 0.85f, 0.46f, 3, segs, 0.25f, 0.38f, 0.21f)
                }
            }
            TreeStyle.FOREST_PINE -> {
                addCylinder(0f, 0.24f, 0f, 0.52f, 0.34f, 0.48f, segs, 0.32f, 0.21f, 0.13f)
                addCylinder(0f, 1.6f, 0f, 0.35f, 0.22f, 3.2f, segs, 0.36f, 0.24f, 0.14f)
                setFoliage(ao = 0.95f)
                addCylinder(0f, 3.1f, 0f, 1.9f, 0.18f, 2.4f, segs, 0.16f, 0.30f, 0.16f)
                addCylinder(-0.15f, 4.35f, 0.12f, 1.45f, 0.14f, 2.0f, segs, 0.19f, 0.35f, 0.18f)
                if (highDetail) {
                    addCylinder(0.10f, 5.5f, -0.08f, 0.88f, 0.06f, 1.4f, segs, 0.22f, 0.38f, 0.20f)
                    addFacetedSphere(0.78f, 2.8f, -0.45f, 0.86f, 0.46f, 0.82f, 2, 5, 0.17f, 0.33f, 0.17f)
                }
            }
        }
    }.build()

    fun buildPropMesh(kind: MapPropType, map: MapDefinition): GpuMesh = MeshBuilder(768).apply {
        when (kind) {
            MapPropType.ROCK_BOULDER -> {
                setConcrete(ao = 0.88f)
                val rr = (map.groundR * 0.72f).coerceIn(0.28f, 0.58f)
                val rg = (map.groundG * 0.70f).coerceIn(0.28f, 0.54f)
                val rb = (map.groundB * 0.68f).coerceIn(0.26f, 0.50f)
                addFacetedSphere(0f, 0.55f, 0f, 1.45f, 0.88f, 1.22f, 3, 7, rr, rg, rb)
                addFacetedSphere(0.95f, 0.35f, 0.55f, 0.85f, 0.55f, 0.78f, 3, 6, rr * 0.9f, rg * 0.9f, rb * 0.9f)
                addFacetedSphere(-0.78f, 0.28f, -0.48f, 0.70f, 0.45f, 0.66f, 2, 6, rr * 0.84f, rg * 0.84f, rb * 0.84f)
            }
            MapPropType.SUPPLY_CRATE -> {
                setWood(ao = 0.90f)
                addBox(0f, 0.48f, 0f, 1.1f, 0.96f, 1.1f, 0.48f, 0.36f, 0.22f)
                addBox(0f, 0.48f, 0.56f, 1.05f, 0.14f, 0.06f, 0.34f, 0.24f, 0.14f)
                addRotatedBox(0f, 0.48f, 0.56f, 1.16f, 0.12f, 0.05f, rollDeg = 38f, r = 0.36f, g = 0.26f, b = 0.16f)
                addBox(0.95f, 0.35f, 0.2f, 0.75f, 0.70f, 0.75f, 0.32f, 0.38f, 0.24f)
                setSteel(ao = 0.82f)
                addBox(0.95f, 0.72f, 0.2f, 0.24f, 0.06f, 0.16f, 0.20f, 0.21f, 0.22f)
            }
            MapPropType.FUEL_BARREL -> {
                setPaintedMetal(ao = 0.92f)
                addCylinder(0f, 0.55f, 0f, 0.38f, 0.38f, 1.1f, 8, 0.42f, 0.22f, 0.18f)
                addCylinder(0f, 0.36f, 0f, 0.40f, 0.40f, 0.06f, 8, 0.34f, 0.18f, 0.15f) // rolling hoop
                addCylinder(0f, 0.74f, 0f, 0.40f, 0.40f, 0.06f, 8, 0.34f, 0.18f, 0.15f)
                addCylinder(0.75f, 0.52f, 0.2f, 0.36f, 0.36f, 1.04f, 8, 0.28f, 0.34f, 0.24f)
                addCylinder(0.75f, 0.35f, 0.2f, 0.38f, 0.38f, 0.06f, 8, 0.22f, 0.27f, 0.20f)
                addCylinder(0.75f, 0.70f, 0.2f, 0.38f, 0.38f, 0.06f, 8, 0.22f, 0.27f, 0.20f)
            }
            MapPropType.CZECH_HEDGEHOG -> {
                setSteel(ao = 0.88f)
                addRotatedBox(0f, 0.65f, 0f, 0.18f, 1.8f, 0.18f, pitchDeg = 42f, yawDeg = 15f, r = 0.24f, g = 0.24f, b = 0.25f)
                addRotatedBox(0f, 0.65f, 0f, 0.18f, 1.8f, 0.18f, pitchDeg = -42f, yawDeg = 135f, r = 0.24f, g = 0.24f, b = 0.25f)
                addRotatedBox(0f, 0.65f, 0f, 0.18f, 1.8f, 0.18f, rollDeg = 42f, yawDeg = 255f, r = 0.24f, g = 0.24f, b = 0.25f)
                addBox(0f, 0.65f, 0f, 0.34f, 0.34f, 0.34f, 0.19f, 0.20f, 0.21f) // central bolted gusset hub
            }
            MapPropType.TIMBER_FENCE -> {
                setBark(ao = 0.88f)
                addBox(-1.1f, 0.5f, 0f, 0.16f, 1.0f, 0.16f, 0.38f, 0.27f, 0.17f)
                addBox(1.1f, 0.5f, 0f, 0.16f, 1.0f, 0.16f, 0.38f, 0.27f, 0.17f)
                addBox(0f, 0.40f, 0f, 2.5f, 0.12f, 0.08f, 0.44f, 0.32f, 0.20f)
                addBox(0f, 0.78f, 0f, 2.5f, 0.12f, 0.08f, 0.44f, 0.32f, 0.20f)
                addRotatedBox(0f, 0.58f, 0.03f, 2.25f, 0.09f, 0.06f, rollDeg = 10f, r = 0.42f, g = 0.30f, b = 0.18f) // diagonal rail brace
            }
            MapPropType.SHRUB_BUSH -> {
                setBark(ao = 0.82f)
                addCylinder(0f, 0.18f, 0f, 0.14f, 0.08f, 0.36f, 5, 0.30f, 0.20f, 0.12f)
                setFoliage(ao = 0.92f)
                val gr = (map.groundR * 0.55f + 0.08f).coerceIn(0.14f, 0.40f)
                val gg = (map.groundG * 0.85f + 0.08f).coerceIn(0.22f, 0.52f)
                val gb = (map.groundB * 0.55f + 0.06f).coerceIn(0.12f, 0.35f)
                addFacetedSphere(0f, 0.44f, 0f, 1.05f, 0.65f, 1.05f, 3, 6, gr, gg, gb)
                addFacetedSphere(0.55f, 0.34f, 0.35f, 0.75f, 0.50f, 0.75f, 3, 6, gr * 1.08f, gg * 1.08f, gb * 1.08f)
                addFacetedSphere(-0.48f, 0.32f, -0.32f, 0.72f, 0.46f, 0.72f, 3, 6, gr * 0.94f, gg * 1.02f, gb * 0.94f)
            }
        }
    }.build()

    // === ATMOSPHERE, GROUND SHADOWS & SPECIALIZED MESHES ===
    fun buildSkyDomeMesh(
        zenithR: Float, zenithG: Float, zenithB: Float,
        horizonR: Float, horizonG: Float, horizonB: Float,
        sunDir: com.example.game.core.Vec3 = com.example.game.core.Vec3(0.55f, 0.72f, 0.40f),
        sunR: Float = 1.0f, sunG: Float = 0.92f, sunB: Float = 0.76f
    ): GpuMesh = MeshBuilder(3072).apply {
        val radius = 1.0f
        val latSteps = 7
        val lonSteps = 18
        val sn = sunDir.normalized()

        for (i in 0 until latSteps) {
            val t0 = (Math.PI * 0.5 * i / latSteps).toFloat()
            val t1 = (Math.PI * 0.5 * (i + 1) / latSteps).toFloat()
            val y0 = sin(t0) * radius; val r0 = cos(t0) * radius
            val y1 = sin(t1) * radius; val r1 = cos(t1) * radius
            val f0 = (i.toFloat() / latSteps)
            val f1 = ((i + 1).toFloat() / latSteps)

            for (j in 0 until lonSteps) {
                val p0 = (2.0 * Math.PI * j / lonSteps).toFloat()
                val p1 = (2.0 * Math.PI * (j + 1) / lonSteps).toFloat()
                val x00 = cos(p0) * r0; val z00 = sin(p0) * r0
                val x10 = cos(p1) * r0; val z10 = sin(p1) * r0
                val x01 = cos(p0) * r1; val z01 = sin(p0) * r1
                val x11 = cos(p1) * r1; val z11 = sin(p1) * r1

                val sunAlign0 = ((x00 * sn.x + y0 * sn.y + z00 * sn.z).coerceIn(0f, 1f))
                val sunAlign1 = ((x01 * sn.x + y1 * sn.y + z01 * sn.z).coerceIn(0f, 1f))
                val glow0 = sunAlign0 * sunAlign0 * sunAlign0 * 0.28f
                val glow1 = sunAlign1 * sunAlign1 * sunAlign1 * 0.28f

                val c0r = (horizonR + (zenithR - horizonR) * f0 + sunR * glow0).coerceIn(0f, 1f)
                val c0g = (horizonG + (zenithG - horizonG) * f0 + sunG * glow0).coerceIn(0f, 1f)
                val c0b = (horizonB + (zenithB - horizonB) * f0 + sunB * glow0).coerceIn(0f, 1f)
                val c1r = (horizonR + (zenithR - horizonR) * f1 + sunR * glow1).coerceIn(0f, 1f)
                val c1g = (horizonG + (zenithG - horizonG) * f1 + sunG * glow1).coerceIn(0f, 1f)
                val c1b = (horizonB + (zenithB - horizonB) * f1 + sunB * glow1).coerceIn(0f, 1f)

                // Inside-facing winding so dome renders around camera cleanly
                addVertex(x00, y0, z00, 0f, -1f, 0f, c0r, c0g, c0b)
                addVertex(x11, y1, z11, 0f, -1f, 0f, c1r, c1g, c1b)
                addVertex(x10, y0, z10, 0f, -1f, 0f, c0r, c0g, c0b)

                addVertex(x00, y0, z00, 0f, -1f, 0f, c0r, c0g, c0b)
                addVertex(x01, y1, z01, 0f, -1f, 0f, c1r, c1g, c1b)
                addVertex(x11, y1, z11, 0f, -1f, 0f, c1r, c1g, c1b)
            }
        }

        // Stylized low-poly sun disc + corona inside dome
        val sx = sn.x * 0.91f
        val sy = sn.y.coerceAtLeast(0.18f) * 0.91f
        val sz = sn.z * 0.91f
        addFacetedSphere(sx, sy, sz, 0.045f, 0.045f, 0.045f, 2, 7, sunR.coerceAtMost(1f), sunG.coerceAtMost(1f), sunB.coerceAtMost(1f))

        // Stylized low-poly cloud strata ring (subtle atmospheric depth)
        val cloudR = (horizonR * 0.65f + sunR * 0.35f + 0.14f).coerceIn(0.25f, 0.96f)
        val cloudG = (horizonG * 0.65f + sunG * 0.35f + 0.14f).coerceIn(0.25f, 0.96f)
        val cloudB = (horizonB * 0.65f + sunB * 0.35f + 0.15f).coerceIn(0.25f, 0.98f)
        for (ci in 0 until 8) {
            val ang = (ci * 45f + 18f) * (Math.PI / 180.0).toFloat()
            val dist = 0.86f
            val cy = 0.28f + (ci % 3) * 0.07f
            val cx = cos(ang) * dist
            val cz = sin(ang) * dist
            addFacetedSphere(cx, cy, cz, 0.14f + (ci % 2) * 0.04f, 0.036f, 0.09f, 2, 6, cloudR, cloudG, cloudB)
            addFacetedSphere(cx + cos(ang + 0.6f) * 0.08f, cy + 0.015f, cz + sin(ang + 0.6f) * 0.08f, 0.09f, 0.030f, 0.07f, 2, 5, cloudR * 0.96f, cloudG * 0.96f, cloudB * 0.97f)
        }

        // Distant horizon ridge silhouette ring around base of dome
        val ridgeR = (horizonR * 0.80f + zenithR * 0.12f).coerceIn(0.06f, 0.85f)
        val ridgeG = (horizonG * 0.80f + zenithG * 0.12f).coerceIn(0.06f, 0.85f)
        val ridgeB = (horizonB * 0.82f + zenithB * 0.14f).coerceIn(0.08f, 0.88f)
        val ridgeSegs = 24
        val ridgeRad = 0.95f
        for (k in 0 until ridgeSegs) {
            val a0 = (2.0 * Math.PI * k / ridgeSegs).toFloat()
            val a1 = (2.0 * Math.PI * (k + 1) / ridgeSegs).toFloat()
            val am = (a0 + a1) * 0.5f
            val peakH = 0.055f + 0.065f * abs(sin(k * 2.1f + 0.5f))
            val x0 = cos(a0) * ridgeRad; val z0 = sin(a0) * ridgeRad
            val x1 = cos(a1) * ridgeRad; val z1 = sin(a1) * ridgeRad
            val xm = cos(am) * (ridgeRad - 0.02f); val zm = sin(am) * (ridgeRad - 0.02f)
            addVertex(x0, -0.02f, z0, 0f, 1f, 0f, ridgeR * 0.92f, ridgeG * 0.92f, ridgeB * 0.94f)
            addVertex(xm, peakH, zm, 0f, 1f, 0f, ridgeR, ridgeG, ridgeB)
            addVertex(x1, -0.02f, z1, 0f, 1f, 0f, ridgeR * 0.92f, ridgeG * 0.92f, ridgeB * 0.94f)
        }
    }.build()

    fun buildShadowBlobMesh(): GpuMesh = MeshBuilder(256).apply {
        setMaterial(1.0f, 0.0f, 0.35f)
        val segs = 10
        for (i in 0 until segs) {
            val a0 = (2.0 * Math.PI * i / segs).toFloat()
            val a1 = (2.0 * Math.PI * (i + 1) / segs).toFloat()
            addTri(0f, 0f, 0f, cos(a1) * 0.5f, 0f, sin(a1) * 0.5f, cos(a0) * 0.5f, 0f, sin(a0) * 0.5f, 0.06f, 0.07f, 0.08f)
        }
    }.build()

    fun buildParachuteMesh(): GpuMesh = MeshBuilder(512).apply {
        setCanvas()
        addFacetedSphere(0f, 3.2f, 0f, 1.85f, 0.85f, 1.85f, 3, 10, 0.72f, 0.72f, 0.68f)
        setLeather()
        for (ang in listOf(45f, 135f, 225f, 315f)) {
            val r = Math.toRadians(ang.toDouble()).toFloat()
            addRotatedBox(cos(r) * 0.75f, 2.05f, sin(r) * 0.75f, 0.03f, 2.1f, 0.03f, pitchDeg = -sin(r) * 24f, rollDeg = cos(r) * 24f, r = 0.25f, g = 0.24f, b = 0.22f)
        }
    }.build()

    // === MULTI-STAGE LOW-POLY PARTICLE & FX MESHES ===
    data class FxMeshBank(
        val fireball: GpuMesh,
        val smokePuff: GpuMesh,
        val debrisShard: GpuMesh,
        val sparkStreak: GpuMesh,
        val brassCasing: GpuMesh,
        val muzzleFlash: GpuMesh,
        val shockwaveRing: GpuMesh,
        val tracer: GpuMesh
    )

    fun buildFxMeshBank(): FxMeshBank {
        val fireball = MeshBuilder(384).apply {
            setEmissive(2.2f)
            addFacetedSphere(0f, 0f, 0f, 0.55f, 0.55f, 0.55f, 3, 7, 1.0f, 0.88f, 0.65f)
        }.build()

        val smoke = MeshBuilder(384).apply {
            setCloth(ao = 0.92f)
            addFacetedSphere(0f, 0f, 0f, 0.60f, 0.54f, 0.60f, 3, 6, 0.88f, 0.88f, 0.88f)
        }.build()

        val debris = MeshBuilder(192).apply {
            setBrick()
            addTaperedBox(0f, 0f, 0f, 0.45f, 0.35f, 0.15f, 0.20f, 0.40f, 0.62f, 0.56f, 0.48f)
        }.build()

        val spark = MeshBuilder(128).apply {
            setEmissive(2.5f)
            addTaperedBox(0f, 0f, 0f, 0.08f, 0.08f, 0.02f, 0.02f, 0.55f, 1.0f, 0.86f, 0.42f)
        }.build()

        val casing = MeshBuilder(128).apply {
            setSteel()
            addCylinder(0f, 0f, 0f, 0.03f, 0.03f, 0.14f, 6, 0.88f, 0.72f, 0.26f, axis = 2)
        }.build()

        val muzzleFlash = MeshBuilder(256).apply {
            setEmissive(2.8f)
            addCylinder(0f, 0f, 0.25f, 0.08f, 0.01f, 0.48f, 6, 1.0f, 0.82f, 0.34f, axis = 2)
            addBox(0f, 0f, 0.06f, 0.36f, 0.07f, 0.06f, 1.0f, 0.90f, 0.45f)
            addBox(0f, 0f, 0.06f, 0.07f, 0.36f, 0.06f, 1.0f, 0.90f, 0.45f)
        }.build()

        val shockwave = MeshBuilder(256).apply {
            setEmissive(1.8f)
            addRing(0f, 0f, 0f, 0.72f, 1.0f, 0.08f, 12, 0.95f, 0.82f, 0.60f)
        }.build()

        val tracer = MeshBuilder(128).apply {
            setEmissive(2.4f)
            addCylinder(0f, 0f, 0f, 0.06f, 0.04f, 0.75f, 6, 1.0f, 0.88f, 0.42f, axis = 2)
        }.build()

        return FxMeshBank(fireball, smoke, debris, spark, casing, muzzleFlash, shockwave, tracer)
    }

    fun buildFlagPole(r: Float, g: Float, b: Float): GpuMesh = MeshBuilder(384).apply {
        setSteel()
        addCylinder(0f, 4.5f, 0f, 0.10f, 0.07f, 9f, 8, 0.72f, 0.72f, 0.74f)
        addBox(0f, 0.25f, 0f, 0.8f, 0.5f, 0.8f, 0.26f, 0.27f, 0.28f)
        setCloth()
        addRotatedBox(1.1f, 8.0f, 0f, 2.2f, 1.25f, 0.10f, yawDeg = 5f, r = r, g = g, b = b)
    }.build()

    fun buildTerrainMesh(map: MapDefinition, gridStep: Int = 56): GpuMesh {
        val half = map.mapHalfSize
        val step = (half * 2f) / gridStep
        val mb = MeshBuilder(gridStep * gridStep * 72 + 4096)

        for (ix in 0 until gridStep) {
            for (iz in 0 until gridStep) {
                val x0 = -half + ix * step
                val x1 = x0 + step
                val z0 = -half + iz * step
                val z1 = z0 + step

                val y00 = map.terrainHeightAt(x0, z0)
                val y10 = map.terrainHeightAt(x1, z0)
                val y11 = map.terrainHeightAt(x1, z1)
                val y01 = map.terrainHeightAt(x0, z1)

                val avgY = (y00 + y10 + y11 + y01) * 0.25f
                val cx = (x0 + x1) * 0.5f
                val cz = (z0 + z1) * 0.5f
                val slope = maxOf(abs(y10 - y00), abs(y01 - y00)) / step

                var r = map.groundR
                var g = map.groundG
                var b = map.groundB
                val patchWave = sin(cx * 0.11f) * cos(cz * 0.11f) * 0.035f

                // Map-specific terrain material detail + AtlasTile selection
                if (map.id == "sahara" && cx in -24f..24f && cz in -72f..72f) {
                    mb.setConcrete(ao = 0.94f)
                    r = 0.34f; g = 0.33f; b = 0.31f
                } else if (map.id == "meridian" && (abs(cz) < 6.2f || abs(cz + 45f) < 5.2f) && abs(cx) > 15f) {
                    // Cobblestone boulevard avenues leading straight onto the river bridges
                    mb.setCobble(ao = 0.95f)
                    r = 0.43f; g = 0.42f; b = 0.41f
                } else if (map.id == "meridian" && abs(cx) > 16f) {
                    mb.setCobble(ao = 0.92f)
                    val facetTint = if ((ix + iz) % 2 == 0) 1.03f else 0.96f
                    r = (r * facetTint).coerceAtMost(1f)
                    g = (g * facetTint).coerceAtMost(1f)
                    b = (b * facetTint).coerceAtMost(1f)
                } else if (map.id == "drowned_causeway" && (abs(cz) < 6.5f || abs(cx) < 6.5f)) {
                    mb.setCobble(ao = 0.94f)
                    r = 0.44f; g = 0.42f; b = 0.39f
                } else if (slope > 0.42f) {
                    mb.setConcrete(ao = 0.88f)
                    r = (r * 0.70f + patchWave * 0.5f).coerceIn(0.05f, 1f)
                    g = (g * 0.68f + patchWave * 0.5f).coerceIn(0.05f, 1f)
                    b = (b * 0.66f + patchWave * 0.5f).coerceIn(0.05f, 1f)
                } else if (avgY < map.waterLevel + 0.65f) {
                    mb.setEarth(ao = 0.88f)
                    r = (r * 0.78f).coerceIn(0.05f, 1f)
                    g = (g * 0.75f).coerceIn(0.05f, 1f)
                    b = (b * 0.68f).coerceIn(0.05f, 1f)
                } else {
                    mb.setEarth(ao = 0.96f)
                    val facetTint = (if ((ix + iz) % 2 == 0) 1.025f else 0.97f) + patchWave
                    r = (r * facetTint).coerceIn(0.05f, 1f)
                    g = (g * facetTint).coerceIn(0.05f, 1f)
                    b = (b * facetTint).coerceIn(0.05f, 1f)
                }

                mb.addQuad(x0, y00, z0, x0, y01, z1, x1, y11, z1, x1, y10, z0, r, g, b)
            }
        }

        // Subdivided stylized specular water plane with shoreline depth tinting
        if (map.waterLevel > -5f) {
            val wy = map.waterLevel
            val wGrid = 18
            val wStep = (half * 2f) / wGrid
            mb.setGlass(ao = 1.0f)
            for (wx in 0 until wGrid) {
                for (wz in 0 until wGrid) {
                    val x0 = -half + wx * wStep
                    val x1 = x0 + wStep
                    val z0 = -half + wz * wStep
                    val z1 = z0 + wStep
                    val groundY = map.terrainHeightAt((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
                    val depth = (wy - groundY).coerceIn(0f, 3.5f)
                    val shallow = 1f - (depth / 3.5f)
                    val facet = if ((wx + wz) % 2 == 0) 1.04f else 0.96f
                    val wr = ((0.11f + shallow * 0.14f) * facet).coerceIn(0.05f, 0.65f)
                    val wg = ((0.30f + shallow * 0.18f) * facet).coerceIn(0.10f, 0.75f)
                    val wb = ((0.42f + shallow * 0.14f) * facet).coerceIn(0.14f, 0.85f)
                    mb.addQuad(x0, wy, z0, x0, wy, z1, x1, wy, z1, x1, wy, z0, wr, wg, wb)
                }
            }
        }
        return mb.build()
    }
}
