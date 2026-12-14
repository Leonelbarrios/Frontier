package com.example.game.core.systems

import com.example.game.core.StructureState
import com.example.game.core.VehicleEntity
import com.example.game.world.BuildingArchStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Handles ground/naval vehicle collisions against world structures and other vehicles
 * with mass-weighted depenetration and smooth tangential wall sliding.
 */
object VehiclePhysicsSystem {

    fun effectiveRadius(v: VehicleEntity): Float {
        return (v.spec.width * 0.36f + v.spec.length * 0.24f).coerceAtLeast(0.85f)
    }

    fun resolveStructureCollisions(v: VehicleEntity, structures: List<StructureState>) {
        if (!v.alive || v.spec.category.isPlane() || v.spec.maxSpeed <= 0f) return
        val radius = (v.spec.width * 0.46f).coerceAtLeast(0.85f)
        val halfLenProbe = (v.spec.length * 0.28f).coerceAtLeast(0.4f)
        val yawRad = Math.toRadians(v.yawDeg.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)

        for (i in structures.indices) {
            val st = structures[i]
            if (st.damaged || st.style == BuildingArchStyle.BRIDGE_SPAN) continue
            if (v.position.y >= st.position.y + st.size.y - 0.1f) continue

            if (st.style == BuildingArchStyle.DESERT_HANGAR) {
                // Desert hangars allow driving straight along the Z tunnel while blocking side walls
                resolveHangarSideWalls(v, st, radius)
                continue
            }

            // Check center and front/rear probes so long hulls don't clip corners
            pushCircleOutOfStructure(v, st, 0f, 0f, radius)
            pushCircleOutOfStructure(v, st, fwdX * halfLenProbe, fwdZ * halfLenProbe, radius * 0.88f)
            pushCircleOutOfStructure(v, st, -fwdX * halfLenProbe, -fwdZ * halfLenProbe, radius * 0.88f)
        }
    }

    private fun resolveHangarSideWalls(v: VehicleEntity, st: StructureState, radius: Float) {
        val rad = Math.toRadians(st.rotationDeg.toDouble()).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        val dx = v.position.x - st.position.x
        val dz = v.position.z - st.position.z
        val lx = dx * c - dz * s
        val lz = dx * s + dz * c

        val hx = st.size.x * 0.5f
        val hz = st.size.z * 0.5f
        if (abs(lz) > hz + radius || abs(lx) > hx + radius) return

        val wallThickness = 1.0f
        val innerHalfX = (hx - wallThickness).coerceAtLeast(2.5f)
        if (abs(lx) > innerHalfX - radius) {
            val sign = if (lx >= 0f) 1f else -1f
            val pushLocalX = if (abs(lx) < hx) {
                // Inside hangar: push inward away from side wall
                sign * (innerHalfX - radius) - lx
            } else {
                // Outside hangar: push outward away from side wall
                sign * (hx + radius) - lx
            }
            if (abs(pushLocalX) > 0.0001f && abs(pushLocalX) < 3.5f) {
                val wx = pushLocalX * c
                val wz = -pushLocalX * s
                v.position.x += wx
                v.position.z += wz
                cancelInwardVelocity(v, if (wx >= 0f) 1f else -1f, if (wz >= 0f) 1f else -1f, c, s)
            }
        }
    }

    private fun cancelInwardVelocity(v: VehicleEntity, signX: Float, signZ: Float, c: Float, s: Float) {
        val nx = c * signX
        val nz = -s * signZ
        val len = sqrt(nx * nx + nz * nz).coerceAtLeast(1e-4f)
        val unx = nx / len
        val unz = nz / len
        val vn = v.velocity.x * unx + v.velocity.z * unz
        if (vn < 0f) {
            v.velocity.x -= unx * vn
            v.velocity.z -= unz * vn
        }
    }

    private fun pushCircleOutOfStructure(
        v: VehicleEntity,
        st: StructureState,
        offsetX: Float,
        offsetZ: Float,
        radius: Float
    ) {
        val px = v.position.x + offsetX
        val pz = v.position.z + offsetZ
        val rad = Math.toRadians(st.rotationDeg.toDouble()).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        val dx = px - st.position.x
        val dz = pz - st.position.z
        val lx = dx * c - dz * s
        val lz = dx * s + dz * c

        val hx = st.size.x * 0.5f
        val hz = st.size.z * 0.5f
        if (abs(lx) > hx + radius || abs(lz) > hz + radius) return

        val closestX = lx.coerceIn(-hx, hx)
        val closestZ = lz.coerceIn(-hz, hz)
        var diffX = lx - closestX
        var diffZ = lz - closestZ
        val distSq = diffX * diffX + diffZ * diffZ

        var pushLx = 0f
        var pushLz = 0f
        var normLx = 0f
        var normLz = 0f

        if (distSq > 1e-6f) {
            if (distSq >= radius * radius) return
            val dist = sqrt(distSq)
            val pen = radius - dist
            normLx = diffX / dist
            normLz = diffZ / dist
            pushLx = normLx * pen
            pushLz = normLz * pen
        } else {
            // Center is inside the box; push out along shortest axis
            val penX = hx - abs(lx)
            val penZ = hz - abs(lz)
            if (penX < penZ) {
                val sign = if (lx >= 0f) 1f else -1f
                normLx = sign
                pushLx = sign * (penX + radius)
            } else {
                val sign = if (lz >= 0f) 1f else -1f
                normLz = sign
                pushLz = sign * (penZ + radius)
            }
        }

        // Rotate local push-out and normal back to world XZ
        val pushWx = pushLx * c + pushLz * s
        val pushWz = -pushLx * s + pushLz * c
        v.position.x += pushWx
        v.position.z += pushWz

        val normWx = normLx * c + normLz * s
        val normWz = -normLx * s + normLz * c
        val vn = v.velocity.x * normWx + v.velocity.z * normWz
        if (vn < 0f) {
            v.velocity.x -= normWx * vn
            v.velocity.z -= normWz * vn
        }
    }

    fun resolveVehicleCollisions(vehicles: List<VehicleEntity>) {
        val n = vehicles.size
        for (i in 0 until n) {
            val a = vehicles[i]
            if (!a.alive) continue
            for (j in i + 1 until n) {
                val b = vehicles[j]
                if (!b.alive) continue

                // Skip airborne aircraft vs ground vehicles unless vertically overlapping
                val vertDist = abs(a.position.y - b.position.y)
                val maxVertOverlap = (a.spec.height + b.spec.height) * 0.7f
                if (vertDist > maxVertOverlap) continue
                if ((a.spec.category.isPlane() || b.spec.category.isPlane()) && vertDist > 3.5f) continue

                val ra = effectiveRadius(a)
                val rb = effectiveRadius(b)
                val minDist = ra + rb
                var dx = b.position.x - a.position.x
                var dz = b.position.z - a.position.z
                val distSq = dx * dx + dz * dz
                if (distSq >= minDist * minDist) continue

                val invMassA = if (a.spec.maxSpeed <= 0f) 0f else 1f / a.spec.maxHp.coerceAtLeast(80f)
                val invMassB = if (b.spec.maxSpeed <= 0f) 0f else 1f / b.spec.maxHp.coerceAtLeast(80f)
                val invTotal = invMassA + invMassB
                if (invTotal <= 1e-6f) continue

                val dist = sqrt(distSq)
                val nx: Float
                val nz: Float
                if (dist > 1e-4f) {
                    nx = dx / dist
                    nz = dz / dist
                } else {
                    nx = 1f
                    nz = 0f
                }

                val overlap = minDist - dist
                val shareA = invMassA / invTotal
                val shareB = invMassB / invTotal

                a.position.x -= nx * overlap * shareA
                a.position.z -= nz * overlap * shareA
                b.position.x += nx * overlap * shareB
                b.position.z += nz * overlap * shareB

                // Resolve approaching relative normal velocity with gentle inelastic damping
                val rvx = b.velocity.x - a.velocity.x
                val rvz = b.velocity.z - a.velocity.z
                val velAlongNormal = rvx * nx + rvz * nz
                if (velAlongNormal < 0f) {
                    val restitution = 0.08f
                    val impulse = -(1f + restitution) * velAlongNormal / invTotal
                    a.velocity.x -= impulse * invMassA * nx
                    a.velocity.z -= impulse * invMassA * nz
                    b.velocity.x += impulse * invMassB * nx
                    b.velocity.z += impulse * invMassB * nz
                }
            }
        }
    }
}
