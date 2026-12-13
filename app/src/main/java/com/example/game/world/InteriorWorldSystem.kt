package com.example.game.world

import com.example.game.core.StructureState
import com.example.game.core.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

fun BuildingArchStyle.isEnterable(): Boolean =
    this == BuildingArchStyle.EUROPEAN_TOWNHOUSE || this == BuildingArchStyle.HARBOR_WAREHOUSE

data class LocalBox(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float,
    val role: BoxRole = BoxRole.EXTERIOR_WALL
) {
    val cx: Float get() = (minX + maxX) * 0.5f
    val cy: Float get() = (minY + maxY) * 0.5f
    val cz: Float get() = (minZ + maxZ) * 0.5f
    val sx: Float get() = maxX - minX
    val sy: Float get() = maxY - minY
    val sz: Float get() = maxZ - minZ
}

enum class BoxRole {
    EXTERIOR_WALL,
    UPPER_WALL,
    FLOOR_SLAB,
    WOOD_TRIM,
    INTERIOR_CRATE,
    SANDBAG_COVER
}

data class StaircaseSpec(
    val minX: Float,
    val maxX: Float,
    val startZ: Float, // Bottom of stairs (+Z side, y = floor1Y)
    val endZ: Float,   // Top of stairs (-Z side, y = floor2Y)
    val bottomY: Float,
    val topY: Float,
    val stepCount: Int = 10
) {
    fun heightAtZ(lz: Float): Float {
        val span = (startZ - endZ).coerceAtLeast(0.5f)
        val t = ((startZ - lz) / span).coerceIn(0f, 1f)
        return bottomY + t * (topY - bottomY)
    }
}

data class InteriorBuildingLayout(
    val sizeX: Float,
    val sizeY: Float,
    val sizeZ: Float,
    val hasSecondFloor: Boolean,
    val floor1Y: Float,
    val floor2Y: Float,
    val doorHalfW: Float,
    val wallBoxes: List<LocalBox>,
    val stair: StaircaseSpec?,
    val stairHoleMinX: Float,
    val stairHoleMaxX: Float,
    val stairHoleMinZ: Float,
    val stairHoleMaxZ: Float,
    // Local-space AI waypoints for entering, climbing, taking window cover, and exiting
    val frontDoorOutside: Vec3,
    val frontDoorInside: Vec3,
    val backDoorOutside: Vec3,
    val backDoorInside: Vec3,
    val stairBottomNav: Vec3?,
    val stairTopNav: Vec3?,
    val window2FNav: Vec3?,
    val cover1FNav: Vec3
)

object InteriorWorldSystem {

    private val layoutCache = HashMap<String, InteriorBuildingLayout>(16)

    fun worldToLocal(st: StructureState, wx: Float, wy: Float, wz: Float): Vec3 {
        val dx = wx - st.position.x
        val dy = wy - st.position.y
        val dz = wz - st.position.z
        val rad = Math.toRadians(st.rotationDeg.toDouble()).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(dx * c - dz * s, dy, dx * s + dz * c)
    }

    fun localToWorld(st: StructureState, local: Vec3): Vec3 {
        val rad = Math.toRadians(st.rotationDeg.toDouble()).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        return Vec3(
            st.position.x + local.x * c + local.z * s,
            st.position.y + local.y,
            st.position.z - local.x * s + local.z * c
        )
    }

    fun getLayout(style: BuildingArchStyle, sizeX: Float, sizeY: Float, sizeZ: Float): InteriorBuildingLayout? {
        if (!style.isEnterable()) return null
        val key = "${style.name}_${sizeX}_${sizeY}_${sizeZ}"
        return layoutCache.getOrPut(key) {
            buildLayout(style, sizeX, sizeY, sizeZ)
        }
    }

    private fun buildLayout(style: BuildingArchStyle, sizeX: Float, sizeY: Float, sizeZ: Float): InteriorBuildingLayout {
        val hx = sizeX * 0.5f
        val hz = sizeZ * 0.5f
        val wt = 0.44f
        val floor1Y = 0.14f
        val has2F = style == BuildingArchStyle.EUROPEAN_TOWNHOUSE
        val floor2Y = if (has2F) (sizeY * 0.44f).coerceIn(3.2f, 3.85f) else sizeY
        val doorHalfW = if (has2F) 1.45f else 2.05f
        val doorTop = if (has2F) 2.70f else 3.35f
        val boxes = ArrayList<LocalBox>(36)

        // 1F Stone plinth floor slab
        boxes += LocalBox(-hx, hx, -0.35f, floor1Y, -hz, hz, BoxRole.FLOOR_SLAB)

        // Helper for walls along Z = zMid with central doorway or waist-high window
        fun addWallZ(zMid: Float, yMin: Float, yMax: Float, openingHalfW: Float, openYMin: Float, openYMax: Float, role: BoxRole) {
            val z0 = zMid - wt * 0.5f
            val z1 = zMid + wt * 0.5f
            if (-hx < -openingHalfW) boxes += LocalBox(-hx, -openingHalfW, yMin, yMax, z0, z1, role)
            if (openingHalfW < hx) boxes += LocalBox(openingHalfW, hx, yMin, yMax, z0, z1, role)
            if (openYMin > yMin) boxes += LocalBox(-openingHalfW, openingHalfW, yMin, openYMin, z0, z1, role)
            if (openYMax < yMax) boxes += LocalBox(-openingHalfW, openingHalfW, openYMax, yMax, z0, z1, role)
        }

        // Helper for walls along X = xMid with waist-high firing window
        fun addWallX(xMid: Float, yMin: Float, yMax: Float, winHalfZ: Float, openYMin: Float, openYMax: Float, role: BoxRole) {
            val x0 = xMid - wt * 0.5f
            val x1 = xMid + wt * 0.5f
            val innerZ0 = -hz + wt
            val innerZ1 = hz - wt
            if (innerZ0 < -winHalfZ) boxes += LocalBox(x0, x1, yMin, yMax, innerZ0, -winHalfZ, role)
            if (winHalfZ < innerZ1) boxes += LocalBox(x0, x1, yMin, yMax, winHalfZ, innerZ1, role)
            if (openYMin > yMin) boxes += LocalBox(x0, x1, yMin, openYMin, -winHalfZ, winHalfZ, role)
            if (openYMax < yMax) boxes += LocalBox(x0, x1, openYMax, yMax, -winHalfZ, winHalfZ, role)
        }

        val wall1FTop = if (has2F) floor2Y else sizeY
        // 1F Front (+Z) & Back (-Z) open doorways
        addWallZ(hz - wt * 0.5f, floor1Y, wall1FTop, doorHalfW, floor1Y, doorTop, BoxRole.EXTERIOR_WALL)
        addWallZ(-hz + wt * 0.5f, floor1Y, wall1FTop, doorHalfW, floor1Y, doorTop, BoxRole.EXTERIOR_WALL)

        // 1F Side walls (±X) with waist-high firing windows (sill 1.05m above 1F floor)
        val winHalfZ = (hz * 0.34f).coerceIn(1.2f, 2.0f)
        addWallX(-hx + wt * 0.5f, floor1Y, wall1FTop, winHalfZ, floor1Y + 1.02f, floor1Y + 2.52f, BoxRole.EXTERIOR_WALL)
        addWallX(hx - wt * 0.5f, floor1Y, wall1FTop, winHalfZ, floor1Y + 1.02f, floor1Y + 2.52f, BoxRole.EXTERIOR_WALL)

        // Interior ground-floor tactical cover crates/tables on east half (leaving center corridor & stairs wide open)
        boxes += LocalBox(hx - 2.6f, hx - 1.3f, floor1Y, floor1Y + 0.95f, -0.9f, 0.4f, BoxRole.INTERIOR_CRATE)

        var stair: StaircaseSpec? = null
        val stairMinX = -hx + wt + 0.12f
        val stairMaxX = stairMinX + 2.05f
        val stairStartZ = hz - 2.2f
        val stairEndZ = -hz + 2.0f

        if (has2F) {
            stair = StaircaseSpec(
                minX = stairMinX,
                maxX = stairMaxX,
                startZ = stairStartZ,
                endZ = stairEndZ,
                bottomY = floor1Y,
                topY = floor2Y,
                stepCount = 10
            )

            // Under-stair storage bulkhead under the upper (-Z) half, strictly below stair soffit so climbers pass freely
            val midStairZ = (stairStartZ + stairEndZ) * 0.5f
            val soffitMidY = (stair.heightAtZ(midStairZ) - 0.42f).coerceAtLeast(floor1Y + 0.6f)
            boxes += LocalBox(stairMinX, stairMaxX, floor1Y, soffitMidY, stairEndZ, midStairZ, BoxRole.WOOD_TRIM)

            // 2nd Floor Slab split cleanly around the stairwell opening (stairMinX..stairMaxX, stairEndZ..stairStartZ)
            val slabBot = floor2Y - 0.24f
            // Right of stairwell
            boxes += LocalBox(stairMaxX, hx - wt * 0.2f, slabBot, floor2Y, -hz + wt * 0.2f, hz - wt * 0.2f, BoxRole.FLOOR_SLAB)
            // Top landing behind stairwell (-Z)
            boxes += LocalBox(-hx + wt * 0.2f, stairMaxX, slabBot, floor2Y, -hz + wt * 0.2f, stairEndZ, BoxRole.FLOOR_SLAB)
            // Front landing ahead of stair bottom (+Z)
            boxes += LocalBox(-hx + wt * 0.2f, stairMaxX, slabBot, floor2Y, stairStartZ, hz - wt * 0.2f, BoxRole.FLOOR_SLAB)

            // Safety handrail along the open edge of the 2F stairwell (between stairs/landing and 2F room)
            boxes += LocalBox(stairMaxX - 0.08f, stairMaxX + 0.08f, floor2Y, floor2Y + 0.92f, stairEndZ + 0.2f, stairStartZ, BoxRole.WOOD_TRIM)

            // 2nd Floor Exterior Walls with commanding waist-high firing windows on all 4 facades
            val win2FHalfX = (hx * 0.36f).coerceIn(1.4f, 2.6f)
            val win2FMinY = floor2Y + 1.02f
            val win2FMaxY = floor2Y + 2.58f
            addWallZ(hz - wt * 0.5f, floor2Y, sizeY, win2FHalfX, win2FMinY, win2FMaxY, BoxRole.UPPER_WALL)
            addWallZ(-hz + wt * 0.5f, floor2Y, sizeY, win2FHalfX, win2FMinY, win2FMaxY, BoxRole.UPPER_WALL)
            addWallX(-hx + wt * 0.5f, floor2Y, sizeY, winHalfZ, win2FMinY, win2FMaxY, BoxRole.UPPER_WALL)
            addWallX(hx - wt * 0.5f, floor2Y, sizeY, winHalfZ, win2FMinY, win2FMaxY, BoxRole.UPPER_WALL)

            // 2F interior crate / sandbag firing step near front-right window
            boxes += LocalBox(1.2f, 2.8f, floor2Y, floor2Y + 0.72f, hz - 2.1f, hz - 1.2f, BoxRole.SANDBAG_COVER)
        } else {
            // Warehouse interior side crate stack
            boxes += LocalBox(-hx + 1.2f, -hx + 2.6f, floor1Y, floor1Y + 1.15f, -1.8f, 1.2f, BoxRole.INTERIOR_CRATE)
        }

        return InteriorBuildingLayout(
            sizeX = sizeX,
            sizeY = sizeY,
            sizeZ = sizeZ,
            hasSecondFloor = has2F,
            floor1Y = floor1Y,
            floor2Y = floor2Y,
            doorHalfW = doorHalfW,
            wallBoxes = boxes,
            stair = stair,
            stairHoleMinX = stairMinX,
            stairHoleMaxX = stairMaxX,
            stairHoleMinZ = stairEndZ,
            stairHoleMaxZ = stairStartZ,
            frontDoorOutside = Vec3(0f, floor1Y, hz + 1.55f),
            frontDoorInside = Vec3(0f, floor1Y, hz - 1.35f),
            backDoorOutside = Vec3(0f, floor1Y, -hz - 1.55f),
            backDoorInside = Vec3(0f, floor1Y, -hz + 1.35f),
            stairBottomNav = if (has2F) Vec3((stairMinX + stairMaxX) * 0.5f, floor1Y, stairStartZ + 0.45f) else null,
            stairTopNav = if (has2F) Vec3((stairMinX + stairMaxX) * 0.5f, floor2Y, stairEndZ - 0.55f) else null,
            window2FNav = if (has2F) Vec3(0.4f, floor2Y, hz - 1.35f) else null,
            cover1FNav = Vec3(hx - 3.2f, floor1Y, 0.6f)
        )
    }

    fun isInsideFootprint(st: StructureState, wx: Float, wz: Float, margin: Float = 0.2f): Boolean {
        val local = worldToLocal(st, wx, st.position.y, wz)
        return abs(local.x) <= st.size.x * 0.5f + margin && abs(local.z) <= st.size.z * 0.5f + margin
    }

    fun surfaceHeightAt(st: StructureState, wx: Float, wz: Float, currentWorldY: Float): Float? {
        if (st.damaged) return null
        if (st.style == BuildingArchStyle.BRIDGE_SPAN) {
            val local = worldToLocal(st, wx, currentWorldY, wz)
            if (abs(local.x) <= st.size.x * 0.5f && abs(local.z) <= st.size.z * 0.5f) {
                return st.position.y + st.size.y * 0.4f + 0.375f
            }
            return null
        }

        val layout = getLayout(st.style, st.size.x, st.size.y, st.size.z) ?: return null
        val local = worldToLocal(st, wx, currentWorldY, wz)
        val hx = layout.sizeX * 0.5f
        val hz = layout.sizeZ * 0.5f
        if (abs(local.x) > hx + 0.15f || abs(local.z) > hz + 0.15f) return null

        val localY = currentWorldY - st.position.y
        val baseFloorWorldY = st.position.y + layout.floor1Y

        if (!layout.hasSecondFloor || layout.stair == null) {
            return baseFloorWorldY
        }

        val stair = layout.stair
        // On staircase ramp X-Z footprint
        if (local.x in (stair.minX - 0.18f)..(stair.maxX + 0.18f) &&
            local.z in (stair.endZ - 0.25f)..(stair.startZ + 0.35f)
        ) {
            val stairLocalY = stair.heightAtZ(local.z)
            // Prevent snapping onto high section of stairs from 1st floor underneath
            if (localY + 1.05f >= stairLocalY) {
                return st.position.y + stairLocalY
            }
            return baseFloorWorldY
        }

        // On 2nd floor deck (outside stairwell hole) when already at upper level
        val inHole = local.x in layout.stairHoleMinX..layout.stairHoleMaxX &&
            local.z in layout.stairHoleMinZ..layout.stairHoleMaxZ
        if (!inHole && localY >= layout.floor2Y - 0.92f) {
            return st.position.y + layout.floor2Y
        }

        return baseFloorWorldY
    }

    fun collidesBody(
        st: StructureState,
        wx: Float,
        worldFeetY: Float,
        wz: Float,
        radius: Float,
        bodyHeight: Float = 1.70f
    ): Boolean {
        if (st.damaged) return false
        if (st.style == BuildingArchStyle.BRIDGE_SPAN || st.style == BuildingArchStyle.DESERT_HANGAR) return false

        val local = worldToLocal(st, wx, worldFeetY, wz)
        val layout = getLayout(st.style, st.size.x, st.size.y, st.size.z)
        if (layout == null) {
            val hx = st.size.x * 0.5f + radius
            val hz = st.size.z * 0.5f + radius
            return abs(local.x) < hx && abs(local.z) < hz && worldFeetY < st.position.y + st.size.y
        }

        // Quick bounding-box rejection
        if (abs(local.x) > layout.sizeX * 0.5f + radius || abs(local.z) > layout.sizeZ * 0.5f + radius) return false
        if (worldFeetY >= st.position.y + layout.sizeY) return false

        val minCheckY = local.y + 0.42f
        val maxCheckY = local.y + bodyHeight
        for (b in layout.wallBoxes) {
            if (b.role == BoxRole.FLOOR_SLAB) continue
            if (maxCheckY <= b.minY || minCheckY >= b.maxY) continue
            if (local.x + radius > b.minX && local.x - radius < b.maxX &&
                local.z + radius > b.minZ && local.z - radius < b.maxZ
            ) {
                return true
            }
        }
        return false
    }

    fun hitsStructureGeometry(st: StructureState, wx: Float, wy: Float, wz: Float): Boolean {
        if (st.damaged) return false
        val local = worldToLocal(st, wx, wy, wz)
        if (st.style == BuildingArchStyle.BRIDGE_SPAN) {
            if (abs(local.x) < st.size.x * 0.5f && abs(local.z) < st.size.z * 0.5f) {
                val deckTop = st.size.y * 0.4f + 0.375f
                return local.y in (deckTop - 0.75f)..deckTop
            }
            return false
        }

        val layout = getLayout(st.style, st.size.x, st.size.y, st.size.z)
        if (layout == null) {
            return abs(local.x) < st.size.x * 0.5f && abs(local.z) < st.size.z * 0.5f && local.y in 0f..st.size.y
        }

        if (abs(local.x) > layout.sizeX * 0.5f + 0.1f || abs(local.z) > layout.sizeZ * 0.5f + 0.1f) return false
        if (local.y < 0f || local.y > layout.sizeY + 1.8f) return false

        // Pitched terracotta roof prism above wall top
        if (local.y > layout.sizeY) {
            return abs(local.x) < layout.sizeX * 0.46f && abs(local.z) < layout.sizeZ * 0.46f
        }

        for (b in layout.wallBoxes) {
            if (local.x in b.minX..b.maxX && local.y in b.minY..b.maxY && local.z in b.minZ..b.maxZ) {
                return true
            }
        }
        return false
    }

    /**
     * Exact slab ray-segment intersection in building-local space so fast bullets and AI LOS
     * never tunnel through 0.44m interior walls while passing cleanly through doorways and windows.
     */
    fun segmentHitsStructure(st: StructureState, fromWorld: Vec3, toWorld: Vec3): Boolean {
        if (st.damaged) return false
        val a = worldToLocal(st, fromWorld.x, fromWorld.y, fromWorld.z)
        val b = worldToLocal(st, toWorld.x, toWorld.y, toWorld.z)

        if (st.style == BuildingArchStyle.BRIDGE_SPAN) {
            val deckTop = st.size.y * 0.4f + 0.375f
            return segmentHitsBox(a, b, -st.size.x * 0.5f, st.size.x * 0.5f, deckTop - 0.75f, deckTop, -st.size.z * 0.5f, st.size.z * 0.5f)
        }

        val layout = getLayout(st.style, st.size.x, st.size.y, st.size.z)
        if (layout == null) {
            return segmentHitsBox(a, b, -st.size.x * 0.5f, st.size.x * 0.5f, 0f, st.size.y, -st.size.z * 0.5f, st.size.z * 0.5f)
        }

        // Fast broad-phase local AABB check
        if (!segmentHitsBox(a, b, -layout.sizeX * 0.5f - 0.1f, layout.sizeX * 0.5f + 0.1f, 0f, layout.sizeY + 1.8f, -layout.sizeZ * 0.5f - 0.1f, layout.sizeZ * 0.5f + 0.1f)) {
            return false
        }

        // Pitched terracotta roof prism above wall top
        if (segmentHitsBox(a, b, -layout.sizeX * 0.46f, layout.sizeX * 0.46f, layout.sizeY, layout.sizeY + 1.8f, -layout.sizeZ * 0.46f, layout.sizeZ * 0.46f)) {
            return true
        }

        for (box in layout.wallBoxes) {
            if (segmentHitsBox(a, b, box.minX, box.maxX, box.minY, box.maxY, box.minZ, box.maxZ)) {
                return true
            }
        }
        return false
    }

    private fun segmentHitsBox(
        a: Vec3, b: Vec3,
        minX: Float, maxX: Float,
        minY: Float, maxY: Float,
        minZ: Float, maxZ: Float
    ): Boolean {
        var tMin = 0f
        var tMax = 1f
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dz = b.z - a.z

        fun clipAxis(origin: Float, delta: Float, bMin: Float, bMax: Float): Boolean {
            if (abs(delta) < 1e-6f) {
                return origin in bMin..bMax
            }
            val inv = 1f / delta
            var t1 = (bMin - origin) * inv
            var t2 = (bMax - origin) * inv
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            if (t1 > tMin) tMin = t1
            if (t2 < tMax) tMax = t2
            return tMin <= tMax
        }

        if (!clipAxis(a.x, dx, minX, maxX)) return false
        if (!clipAxis(a.y, dy, minY, maxY)) return false
        if (!clipAxis(a.z, dz, minZ, maxZ)) return false
        return tMin <= tMax
    }

    /**
     * Computes the next world-space intermediate waypoint when a soldier/bot wants to enter,
     * climb stairs, or exit an enterable building cleanly through open doorways and stairs.
     */
    fun routeWaypoint(st: StructureState, fromWorld: Vec3, goalWorld: Vec3): Vec3? {
        val layout = getLayout(st.style, st.size.x, st.size.y, st.size.z) ?: return null
        val fromLocal = worldToLocal(st, fromWorld.x, fromWorld.y, fromWorld.z)
        val goalLocal = worldToLocal(st, goalWorld.x, goalWorld.y, goalWorld.z)
        val hx = layout.sizeX * 0.5f
        val hz = layout.sizeZ * 0.5f

        val fromInside = abs(fromLocal.x) <= hx - 0.15f && abs(fromLocal.z) <= hz - 0.15f
        val goalInside = abs(goalLocal.x) <= hx + 0.4f && abs(goalLocal.z) <= hz + 0.4f

        // 1. Inside -> Needs to go Outside
        if (fromInside && !goalInside) {
            if (layout.hasSecondFloor && fromLocal.y >= layout.floor2Y - 0.9f) {
                val top = layout.stairTopNav!!
                val bot = layout.stairBottomNav!!
                if (fromLocal.z > layout.stairHoleMinZ + 0.4f || fromLocal.x > layout.stairHoleMaxX + 0.4f) {
                    return localToWorld(st, top)
                }
                return localToWorld(st, bot)
            }
            val useFront = fromLocal.z >= 0f || goalLocal.z >= 0f
            val doorOut = if (useFront) layout.frontDoorOutside else layout.backDoorOutside
            val doorIn = if (useFront) layout.frontDoorInside else layout.backDoorInside
            val alignedWithDoor = abs(fromLocal.x) < layout.doorHalfW - 0.35f
            return localToWorld(st, if (alignedWithDoor) doorOut else doorIn)
        }

        // 2. Inside -> Climbing 1F to 2F
        if (fromInside && goalInside && layout.hasSecondFloor) {
            val bot = layout.stairBottomNav!!
            val top = layout.stairTopNav!!
            if (goalLocal.y >= layout.floor2Y - 0.9f && fromLocal.y < layout.floor2Y - 0.9f) {
                val alignedStair = fromLocal.x in layout.stairHoleMinX..layout.stairHoleMaxX &&
                    fromLocal.z <= layout.stairHoleMaxZ + 0.6f
                return localToWorld(st, if (alignedStair) top else bot)
            }
            if (goalLocal.y < layout.floor2Y - 0.9f && fromLocal.y >= layout.floor2Y - 0.9f) {
                return localToWorld(st, if (fromLocal.z > layout.stairHoleMinZ + 0.3f) top else bot)
            }
        }

        // 3. Outside -> Needs to go Inside
        if (!fromInside && goalInside) {
            val useFront = fromLocal.z >= 0f
            val doorOut = if (useFront) layout.frontDoorOutside else layout.backDoorOutside
            val doorIn = if (useFront) layout.frontDoorInside else layout.backDoorInside
            val distOut = fromLocal.horizontalDistTo(doorOut)
            if (distOut > 1.3f) {
                return localToWorld(st, doorOut)
            }
            return localToWorld(st, doorIn)
        }

        return null
    }
}
