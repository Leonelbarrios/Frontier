package com.example.game.core.systems

import com.example.game.core.Vec3
import com.example.game.core.VehicleEntity
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class ArmorHitZone {
    FRONT,
    SIDE,
    REAR,
    TOP,
    TURRET
}

data class ArmorHitResult(
    val zone: ArmorHitZone,
    val effectiveArmor: Float,
    val damageMultiplier: Float,
    val engineCritChance: Float,
    val trackCritChance: Float,
    val turretCritChance: Float,
    val fireChance: Float
)

/**
 * Evaluates directional armor zones (front, side, rear, top, turret) and subsystem crit chances.
 */
object CombatDamageSystem {

    fun classifyVehicleHit(
        v: VehicleEntity,
        hitPos: Vec3,
        incomingVel: Vec3,
        isExplosive: Boolean,
        weaponPenetration: Float
    ): ArmorHitResult {
        val spec = v.spec
        val relY = hitPos.y - v.position.y
        val velHoriz = sqrt(incomingVel.x * incomingVel.x + incomingVel.z * incomingVel.z)
        val steepDown = incomingVel.y < -velHoriz * 0.65f && relY >= spec.height * 0.72f

        // Direction from vehicle center toward the hit surface (or opposite incoming velocity if hit is near center)
        var dirX = hitPos.x - v.position.x
        var dirZ = hitPos.z - v.position.z
        val dLen = sqrt(dirX * dirX + dirZ * dirZ)
        if (dLen > 0.12f) {
            dirX /= dLen
            dirZ /= dLen
        } else if (velHoriz > 0.01f) {
            dirX = -incomingVel.x / velHoriz
            dirZ = -incomingVel.z / velHoriz
        } else {
            dirX = 0f
            dirZ = 1f
        }

        val zone: ArmorHitZone
        val effectiveArmor: Float

        if (steepDown || relY >= spec.height * 0.90f) {
            zone = ArmorHitZone.TOP
            effectiveArmor = spec.armorTop
        } else if (spec.hasTurret && relY >= spec.height * 0.56f) {
            zone = ArmorHitZone.TURRET
            val tyr = Math.toRadians(v.turretYawDeg.toDouble()).toFloat()
            val tFwdX = sin(tyr)
            val tFwdZ = cos(tyr)
            val tDot = dirX * tFwdX + dirZ * tFwdZ
            effectiveArmor = if (tDot < -0.45f) spec.armorTurret * 0.72f else spec.armorTurret
        } else {
            val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
            val fwdX = sin(yr)
            val fwdZ = cos(yr)
            val dot = dirX * fwdX + dirZ * fwdZ
            when {
                dot > 0.55f -> {
                    zone = ArmorHitZone.FRONT
                    effectiveArmor = spec.armorFront
                }
                dot < -0.55f -> {
                    zone = ArmorHitZone.REAR
                    effectiveArmor = spec.armorRear
                }
                else -> {
                    zone = ArmorHitZone.SIDE
                    effectiveArmor = spec.armorSide
                }
            }
        }

        val baseZoneMult = when (zone) {
            ArmorHitZone.FRONT -> 0.78f
            ArmorHitZone.TURRET -> 0.92f
            ArmorHitZone.SIDE -> 1.05f
            ArmorHitZone.REAR -> 1.45f
            ArmorHitZone.TOP -> 1.50f
        }

        val damageMultiplier = if (isExplosive) {
            (baseZoneMult * (1.05f - effectiveArmor * 0.68f)).coerceIn(0.22f, 1.55f)
        } else {
            val armorDefeat = (weaponPenetration / effectiveArmor.coerceAtLeast(0.18f)).coerceIn(0.08f, 1.35f)
            val unarmoredBoost = if (effectiveArmor < 0.28f) 0.85f else 0.24f
            (unarmoredBoost * baseZoneMult * armorDefeat * (1f - effectiveArmor * 0.55f)).coerceIn(0.04f, 1.15f)
        }

        val engineCrit = when (zone) {
            ArmorHitZone.REAR -> 0.55f
            ArmorHitZone.TOP -> 0.40f
            ArmorHitZone.SIDE -> 0.18f
            else -> 0.06f
        }
        val trackCrit = when (zone) {
            ArmorHitZone.SIDE -> 0.42f
            ArmorHitZone.FRONT, ArmorHitZone.REAR -> 0.20f
            else -> 0.05f
        }
        val turretCrit = if (spec.hasTurret && zone == ArmorHitZone.TURRET) 0.48f else 0.08f
        val fireChance = when (zone) {
            ArmorHitZone.REAR, ArmorHitZone.TOP -> 0.35f
            ArmorHitZone.SIDE -> 0.12f
            else -> 0.04f
        }

        return ArmorHitResult(
            zone = zone,
            effectiveArmor = effectiveArmor,
            damageMultiplier = damageMultiplier,
            engineCritChance = engineCrit,
            trackCritChance = trackCrit,
            turretCritChance = turretCrit,
            fireChance = fireChance
        )
    }
}
