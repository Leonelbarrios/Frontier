package com.example.game.core

import com.example.game.weapons.WeaponCatalog
import com.example.game.world.InteriorWorldSystem
import com.example.game.world.isEnterable
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Tactical squad & combat AI controller:
 * - No wallhacks: uses distance, angle, and interior-aware structure occlusion checks.
 * - Allies follow squad orders, revive downed allies, drop ammo/meds, flank objectives, and board vehicles.
 * - Interior-aware navigation: enters townhouses through doorways, climbs staircases to 2F windows, exits cleanly,
 *   and slides tangentially around exterior walls without getting stuck.
 */
class BotAiController {

    private val tmpEyeFrom = Vec3()
    private val tmpEyeTo = Vec3()

    companion object {
        // Horizontal half-FOV cos(65 deg) ~= 0.4226f (130 deg total visual cone)
        private const val VISION_HALF_FOV_COS = 0.4226f
        private const val CLOSE_PROXIMITY_SENSE_DIST_SQ = 4.5f * 4.5f
        private const val MEMORY_DURATION_SEC = 2.6f
    }

    fun updateBot(sim: GameSimulation, bot: SoldierEntity, dt: Float) {
        if (!bot.alive || bot.isDowned) return
        if (bot.aiLastKnownEnemyTimer > 0f) {
            bot.aiLastKnownEnemyTimer = (bot.aiLastKnownEnemyTimer - dt).coerceAtLeast(0f)
        }

        // If inside a vehicle, drive toward objective (seat 0) and operate turret/weapon (designated gunner)
        if (bot.inVehicleId > 0) {
            val v = sim.vehicles.firstOrNull { it.id == bot.inVehicleId && it.alive }
            if (v == null) {
                sim.exitVehicle(bot)
                return
            }
            bot.position.copyFrom(v.position)
            if (v.spec.category.isPlane()) {
                updateBotPlane(sim, bot, v, dt)
            } else {
                updateBotInGroundVehicle(sim, bot, v, dt)
            }
            return
        }

        bot.aiThinkTimer -= dt
        if (bot.aiThinkTimer <= 0f) {
            bot.aiThinkTimer = sim.config.difficulty.reactionSec * (0.85f + Random.nextFloat() * 0.35f)
            chooseBotGoal(sim, bot)
        }

        // Compute interior-aware intermediate waypoint when entering/exiting/climbing a building
        val navTarget = resolveInteriorWaypoint(sim, bot, bot.aiTargetPos)

        // Move toward active navigation waypoint
        val dx = navTarget.x - bot.position.x
        val dz = navTarget.z - bot.position.z
        val distToGoal = kotlin.math.sqrt(dx * dx + dz * dz)

        var enemy = if (bot.aiTargetEnemyId != -1) {
            sim.soldiers.firstOrNull { it.id == bot.aiTargetEnemyId && it.alive && !it.isDowned && it.inVehicleId <= 0 }
        } else null
        if (enemy != null && !hasLineOfSight(sim, bot, enemy)) {
            bot.aiLastKnownEnemyPos.copyFrom(enemy.position)
            if (bot.aiLastKnownEnemyTimer <= 0f) bot.aiLastKnownEnemyTimer = MEMORY_DURATION_SEC
            bot.aiTargetEnemyId = -1
            enemy = null
        }

        // Anti-armor & low-altitude anti-air priority: Assault bots fire Panzerfaust at visible enemy ground vehicles or low planes
        val targetVehicle = if (bot.combatClass == CombatClass.ASSAULT && bot.gadgetCharges > 0 && bot.aiTargetVehicleId != -1) {
            sim.vehicles.firstOrNull {
                it.id == bot.aiTargetVehicleId && it.alive && it.team != bot.team && it.team != -1 &&
                    (!it.spec.category.isPlane() || it.position.y - sim.surfaceHeightAt(it.position.x, it.position.z) < 24f)
            }
        } else null

        if (targetVehicle != null && bot.fireCooldownSec <= 0f) {
            tmpEyeFrom.set(bot.position.x, bot.position.y + bot.stance.eyeHeight, bot.position.z)
            tmpEyeTo.set(targetVehicle.position.x, targetVehicle.position.y + targetVehicle.spec.height * 0.55f, targetVehicle.position.z)
            val vx = tmpEyeTo.x - tmpEyeFrom.x
            val vy = tmpEyeTo.y - tmpEyeFrom.y
            val vz = tmpEyeTo.z - tmpEyeFrom.z
            val vDist = kotlin.math.sqrt(vx * vx + vz * vz).coerceAtLeast(0.5f)
            if (vDist < 48f && sim.hasClearLineOfSight(tmpEyeFrom, tmpEyeTo)) {
                val aimYaw = Math.toDegrees(atan2(vx.toDouble(), vz.toDouble())).toFloat()
                val aimPitch = Math.toDegrees(atan2(vy.toDouble(), vDist.toDouble())).toFloat().coerceIn(-45f, 45f)
                bot.yawDeg = moveAngleToward(bot.yawDeg, aimYaw, 260f * dt)
                bot.pitchDeg = aimPitch
                val yawErr = kotlin.math.abs(((aimYaw - bot.yawDeg + 540f) % 360f) - 180f)
                if (yawErr < 10f) {
                    bot.stance = SoldierStance.CROUCH
                    sim.useClassGadget(bot)
                }
            } else {
                bot.aiTargetVehicleId = -1
            }
        } else if (enemy != null) {
            bot.aiLastKnownEnemyPos.copyFrom(enemy.position)
            bot.aiLastKnownEnemyTimer = MEMORY_DURATION_SEC
            val ex = enemy.position.x - bot.position.x
            val ez = enemy.position.z - bot.position.z
            val ey = (enemy.position.y + enemy.stance.eyeHeight) - (bot.position.y + bot.stance.eyeHeight)
            val eDist = kotlin.math.sqrt(ex * ex + ez * ez).coerceAtLeast(0.5f)
            val aimYaw = Math.toDegrees(atan2(ex.toDouble(), ez.toDouble())).toFloat()
            val aimPitch = Math.toDegrees(atan2(ey.toDouble(), eDist.toDouble())).toFloat()

            val jitter = sim.config.difficulty.aimSpreadMult * 3.8f
            bot.yawDeg = moveAngleToward(bot.yawDeg, aimYaw + (Random.nextFloat() - 0.5f) * jitter, 220f * dt)
            bot.pitchDeg = (aimPitch + (Random.nextFloat() - 0.5f) * jitter).coerceIn(-60f, 60f)

            val weaponRange = WeaponCatalog.byId(bot.primaryWeaponId).effectiveRangeM * 1.3f
            if (eDist < weaponRange) {
                bot.isAds = eDist > 18f
                bot.stance = when {
                    bot.hp < 26f && distToGoal < 2.2f -> SoldierStance.PRONE
                    bot.suppression > 0.38f || bot.hp < 45f -> SoldierStance.CROUCH
                    eDist > 36f && bot.combatClass == CombatClass.RECON -> SoldierStance.CROUCH
                    else -> SoldierStance.STANDING
                }
                if (bot.fireCooldownSec <= 0f && Random.nextFloat() < 0.72f) {
                    sim.tryFireWeapon(bot)
                }
                if (bot.grenades > 0 && eDist in 10f..26f && Random.nextFloat() < 0.008f) {
                    bot.grenades--
                    sim.throwGrenade(bot, isSmoke = bot.combatClass == CombatClass.MEDIC)
                }
            }
        } else {
            if (bot.stance != SoldierStance.STANDING) bot.stance = SoldierStance.STANDING
            // Tactical reload during combat lull when magazine is below 35%
            val maxMag = WeaponCatalog.byId(bot.primaryWeaponId).magSize
            if (!bot.isReloading && bot.magAmmo < (maxMag * 0.35f).toInt().coerceAtLeast(1) && bot.reserveAmmo > 0) {
                sim.startReload(bot)
            }
            if (distToGoal > 1.2f) {
                val moveYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                bot.yawDeg = moveAngleToward(bot.yawDeg, moveYaw, 180f * dt)
                bot.pitchDeg = 0f
                bot.isAds = false
            }
        }

        if (distToGoal > 1.35f) {
            val speed = 4.6f * bot.combatClass.speedMult * (if (bot.hp < 35f) 1.25f else 1f)
            val inv = 1f / distToGoal
            var dirX = dx * inv
            var dirZ = dz * inv

            // Tangential wall-slide steering if blocked ahead by an exterior/interior wall corner
            val probeX = bot.position.x + dirX * 0.85f
            val probeZ = bot.position.z + dirZ * 0.85f
            var blocked = false
            for (i in sim.structures.indices) {
                val st = sim.structures[i]
                if (!st.damaged && InteriorWorldSystem.collidesBody(st, probeX, bot.position.y, probeZ, 0.42f)) {
                    blocked = true
                    break
                }
            }
            if (blocked) {
                val side = if (bot.id % 2 == 0) 1f else -1f
                val tx = -dirZ * side
                val tz = dirX * side
                dirX = (dirX * 0.25f + tx * 0.92f)
                dirZ = (dirZ * 0.25f + tz * 0.92f)
            }

            bot.velocity.x += (dirX * speed - bot.velocity.x) * min(1f, dt * 8f)
            bot.velocity.z += (dirZ * speed - bot.velocity.z) * min(1f, dt * 8f)
        } else {
            bot.velocity.x *= 0.85f
            bot.velocity.z *= 0.85f
        }
    }

    private fun updateBotInGroundVehicle(sim: GameSimulation, bot: SoldierEntity, v: VehicleEntity, dt: Float) {
        // Bail out of critically burning vehicle so crew survives and fights on foot
        if (v.onFire && v.hp < v.spec.maxHp * 0.16f) {
            sim.exitVehicle(bot)
            return
        }

        val targetFlag = sim.objectives.firstOrNull { it.activeInSector && it.ownerTeam != bot.team } ?: sim.objectives.firstOrNull()
        var desiredYaw = v.yawDeg

        if (bot.seatIndex == 0 && v.spec.maxSpeed > 0f && targetFlag != null) {
            val dx = targetFlag.position.x - v.position.x
            val dz = targetFlag.position.z - v.position.z
            desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val yawDiff = ((desiredYaw - v.yawDeg + 540f) % 360f) - 180f
            val trackMult = if (v.trackDamaged) 0.45f else 1f
            val engineMult = if (v.engineDamaged) 0.6f else 1f
            v.steerAngleDeg += ((-yawDiff * 0.55f).coerceIn(-28f, 28f) - v.steerAngleDeg) * min(1f, dt * 8f)
            v.yawDeg = moveAngleToward(v.yawDeg, desiredYaw, v.spec.turnRateDeg * trackMult * dt)
            val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
            val speed = if (v.position.horizontalDistTo(targetFlag.position) > 22f) {
                v.spec.maxSpeed * 0.72f * trackMult * engineMult
            } else {
                0f
            }
            v.velocity.x = sin(yr) * speed
            v.velocity.z = cos(yr) * speed
        }

        // Designate a single active gunner per vehicle so multi-crew vehicles don't double-fire
        val isDesignatedGunner = if (v.spec.seats <= 1 || v.driverSeatSoldierIds.size < 2) {
            bot.seatIndex == 0
        } else {
            bot.seatIndex == 1
        }
        if (!isDesignatedGunner || v.spec.mainDamage <= 0f) return

        val isAaGun = v.spec.id == "aa_flak38"
        val combatRange = when {
            isAaGun -> 135f
            v.spec.category.isTank() || v.spec.id == "at_pak40" -> 92f
            else -> 64f
        }
        val combatRangeSq = combatRange * combatRange
        tmpEyeFrom.set(v.position.x, v.position.y + v.spec.height * 0.78f, v.position.z)

        var targetX = 0f
        var targetY = 0f
        var targetZ = 0f
        var hasTarget = false
        var bestThreatSq = Float.MAX_VALUE

        // 1. Scan enemy armored vehicles / aircraft with threat priority weight (0.55x distance-sq)
        val prefersArmor = v.spec.category.isTank() || v.spec.id == "at_pak40" || v.spec.id == "aa_flak38"
        if (prefersArmor) {
            for (i in sim.vehicles.indices) {
                val candV = sim.vehicles[i]
                if (!candV.alive || candV.team == bot.team || candV.team == -1) continue
                if (v.spec.id != "aa_flak38" && candV.spec.category.isPlane()) continue
                val vdx = candV.position.x - tmpEyeFrom.x
                val vdy = (candV.position.y + candV.spec.height * 0.55f) - tmpEyeFrom.y
                val vdz = candV.position.z - tmpEyeFrom.z
                val dSq = vdx * vdx + vdy * vdy + vdz * vdz
                val threatSq = dSq * 0.55f
                if (dSq < combatRangeSq && threatSq < bestThreatSq) {
                    tmpEyeTo.set(candV.position.x, candV.position.y + candV.spec.height * 0.55f, candV.position.z)
                    if (sim.hasClearLineOfSight(tmpEyeFrom, tmpEyeTo)) {
                        bestThreatSq = threatSq
                        targetX = tmpEyeTo.x; targetY = tmpEyeTo.y; targetZ = tmpEyeTo.z
                        hasTarget = true
                    }
                }
            }
        }

        // 2. Compare against visible enemy infantry (close infantry threats still take precedence)
        for (i in sim.soldiers.indices) {
            val cand = sim.soldiers[i]
            if (!cand.alive || cand.isDowned || cand.team == bot.team || cand.inVehicleId > 0) continue
            val edx = cand.position.x - tmpEyeFrom.x
            val edy = (cand.position.y + cand.stance.eyeHeight * 0.8f) - tmpEyeFrom.y
            val edz = cand.position.z - tmpEyeFrom.z
            val dSq = edx * edx + edy * edy + edz * edz
            if (dSq < combatRangeSq && dSq < bestThreatSq) {
                tmpEyeTo.set(cand.position.x, cand.position.y + cand.stance.eyeHeight * 0.8f, cand.position.z)
                if (sim.hasClearLineOfSight(tmpEyeFrom, tmpEyeTo)) {
                    bestThreatSq = dSq
                    targetX = tmpEyeTo.x; targetY = tmpEyeTo.y; targetZ = tmpEyeTo.z
                    hasTarget = true
                }
            }
        }

        val traverseRate = when {
            v.turretDamaged -> 34f
            v.spec.hasTurret -> 78f
            else -> 96f
        }

        if (hasTarget) {
            val ex = targetX - tmpEyeFrom.x
            val ey = targetY - tmpEyeFrom.y
            val ez = targetZ - tmpEyeFrom.z
            val horiz = kotlin.math.sqrt(ex * ex + ez * ez).coerceAtLeast(0.5f)
            val aimYaw = Math.toDegrees(atan2(ex.toDouble(), ez.toDouble())).toFloat()
            val maxElev = if (isAaGun) 75f else 28f
            val aimPitch = Math.toDegrees(atan2(ey.toDouble(), horiz.toDouble())).toFloat().coerceIn(-10f, maxElev)

            v.turretYawDeg = moveAngleToward(v.turretYawDeg, aimYaw, traverseRate * dt)
            val pitchDiff = (aimPitch - v.barrelPitchDeg).coerceIn(-55f * dt, 55f * dt)
            v.barrelPitchDeg = (v.barrelPitchDeg + pitchDiff).coerceIn(-10f, maxElev)
            bot.yawDeg = v.turretYawDeg

            val yawError = kotlin.math.abs(((aimYaw - v.turretYawDeg + 540f) % 360f) - 180f)
            if (yawError < 9f && v.ammo > 0) {
                sim.fireVehicleWeapon(v, bot)
            }
        } else {
            v.turretYawDeg = moveAngleToward(v.turretYawDeg, desiredYaw, traverseRate * 0.7f * dt)
            val pitchBack = (2f - v.barrelPitchDeg).coerceIn(-24f * dt, 24f * dt)
            v.barrelPitchDeg += pitchBack
            bot.yawDeg = v.turretYawDeg
        }
    }

    internal fun updateBotPlane(sim: GameSimulation, bot: SoldierEntity, v: VehicleEntity, dt: Float) {
        // Emergency bailout if critically burning -> deploys parachute automatically above 8m
        if (v.onFire && v.hp < v.spec.maxHp * 0.16f) {
            sim.exitVehicle(bot)
            return
        }
        if (bot.seatIndex != 0) return

        val groundBase = kotlin.math.max(sim.surfaceHeightAt(v.position.x, v.position.z), sim.map.waterLevel)
        val altAGL = v.position.y - groundBase

        // Select high-value air/ground target: enemy tank or AA gun, else enemy plane, else contested objective
        var targetX = 0f
        var targetY = groundBase + 2f
        var targetZ = 0f
        var hasTarget = false
        var isAirTarget = false

        var bestVehDistSq = Float.MAX_VALUE
        for (i in sim.vehicles.indices) {
            val cand = sim.vehicles[i]
            if (!cand.alive || cand.team == bot.team || cand.team == -1) continue
            val dx = cand.position.x - v.position.x
            val dz = cand.position.z - v.position.z
            val dSq = dx * dx + dz * dz
            val weight = if (cand.spec.id == "aa_flak38" || cand.spec.category.isTank()) 0.6f else 1f
            if (dSq * weight < bestVehDistSq) {
                bestVehDistSq = dSq * weight
                targetX = cand.position.x
                targetY = cand.position.y + cand.spec.height * 0.5f
                targetZ = cand.position.z
                hasTarget = true
                isAirTarget = cand.spec.category.isPlane()
            }
        }
        if (!hasTarget) {
            val obj = sim.objectives.firstOrNull { it.activeInSector && it.ownerTeam != bot.team } ?: sim.objectives.firstOrNull()
            if (obj != null) {
                targetX = obj.position.x
                targetY = obj.position.y + 1.5f
                targetZ = obj.position.z
                hasTarget = true
            }
        }

        val dx = targetX - v.position.x
        val dz = targetZ - v.position.z
        val horizDist = kotlin.math.sqrt(dx * dx + dz * dz).coerceAtLeast(1f)
        val desiredYaw = if (hasTarget) Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat() else (v.yawDeg + 20f * dt) % 360f
        val yawDiff = ((desiredYaw - v.yawDeg + 540f) % 360f) - 180f

        val speedMult = if (v.engineDamaged) 0.65f else 1f
        v.throttleFrac = if (hasTarget && horizDist < 95f) 0.88f else 0.75f
        val fwdSpeed = (18f + v.throttleFrac * 28f) * speedMult

        val desiredPitch = when {
            altAGL < 22f -> 20f
            altAGL > 72f -> -12f
            hasTarget && isAirTarget && horizDist < 120f -> {
                val dy = targetY - v.position.y
                Math.toDegrees(atan2(dy.toDouble(), horizDist.toDouble())).toFloat().coerceIn(-25f, 25f)
            }
            hasTarget && horizDist in 22f..92f && altAGL > 24f -> {
                val dy = targetY - v.position.y
                Math.toDegrees(atan2(dy.toDouble(), horizDist.toDouble())).toFloat().coerceIn(-24f, 8f)
            }
            else -> 2f
        }

        v.yawDeg = moveAngleToward(v.yawDeg, desiredYaw, v.spec.turnRateDeg * 0.85f * dt)
        val pitchStep = (desiredPitch - v.pitchDeg).coerceIn(-36f * dt, 36f * dt)
        v.pitchDeg = (v.pitchDeg + pitchStep).coerceIn(-38f, 38f)
        val targetRoll = (-yawDiff * 0.65f).coerceIn(-40f, 40f)
        v.rollDeg += (targetRoll - v.rollDeg) * min(1f, dt * 5f)

        val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
        val pr = Math.toRadians(v.pitchDeg.toDouble()).toFloat()
        v.velocity.set(
            sin(yr) * kotlin.math.cos(pr) * fwdSpeed,
            sin(pr) * fwdSpeed,
            kotlin.math.cos(yr) * kotlin.math.cos(pr) * fwdSpeed
        )
        bot.yawDeg = v.yawDeg
        bot.pitchDeg = v.pitchDeg

        if (hasTarget && altAGL > 14f && kotlin.math.abs(yawDiff) < 12f) {
            if (horizDist < 95f) {
                sim.firePlaneGuns(v, bot)
            }
            if (!isAirTarget && horizDist < 24f && v.ammo > 0) {
                sim.dropPlaneBomb(v, bot)
            }
        }
    }

    internal fun resolveInteriorWaypoint(sim: GameSimulation, bot: SoldierEntity, goal: Vec3): Vec3 {
        // 1. If bot is currently inside an enterable building, route cleanly via stairs / doorway
        for (st in sim.structures) {
            if (st.damaged || !st.style.isEnterable()) continue
            if (InteriorWorldSystem.isInsideFootprint(st, bot.position.x, bot.position.z, margin = 0.25f)) {
                InteriorWorldSystem.routeWaypoint(st, bot.position, goal)?.let { return it }
            }
        }
        // 2. If bot's goal is inside an enterable building, route through its open door
        for (st in sim.structures) {
            if (st.damaged || !st.style.isEnterable()) continue
            if (InteriorWorldSystem.isInsideFootprint(st, goal.x, goal.z, margin = 0.25f)) {
                InteriorWorldSystem.routeWaypoint(st, bot.position, goal)?.let { return it }
            }
        }
        return goal
    }

    private fun chooseBotGoal(sim: GameSimulation, bot: SoldierEntity) {
        // 1. Medic / Allied squadmate revives downed allies
        val downedAlly = sim.soldiers.firstOrNull {
            it.team == bot.team && it.isDowned && it.position.distTo(bot.position) < 22f
        }
        if (downedAlly != null && (bot.combatClass == CombatClass.MEDIC || bot.squadId == downedAlly.squadId)) {
            bot.aiTargetPos.copyFrom(downedAlly.position)
            if (downedAlly.position.distTo(bot.position) < 3.4f) {
                downedAlly.reviveProgress += 0.6f * bot.combatClass.reviveSpeedMult
                if (downedAlly.reviveProgress >= 1.5f) {
                    downedAlly.isDowned = false
                    downedAlly.alive = true
                    downedAlly.hp = 75f
                    downedAlly.reviveProgress = 0f
                    bot.revives++
                }
            }
            return
        }

        // 2. Support drops ammo / Medic heals low-HP player
        if (bot.team == 0 && bot.gadgetCharges > 0 && sim.player.alive && sim.player.position.distTo(bot.position) < 10f) {
            if ((bot.combatClass == CombatClass.MEDIC && sim.player.hp < 65f) ||
                (bot.combatClass == CombatClass.SUPPORT && sim.player.reserveAmmo < 40)) {
                sim.useClassGadget(bot)
            }
        }

        // 3. Find visible enemy inside forward FOV cone (or unoccluded close proximity) with zero allocations
        val detectRange = if (bot.combatClass == CombatClass.RECON) 92f else 62f
        val detectRangeSq = detectRange * detectRange
        val yawRad = Math.toRadians(bot.yawDeg.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        var visibleEnemy: SoldierEntity? = null
        var bestDistSq = Float.MAX_VALUE
        for (i in sim.soldiers.indices) {
            val cand = sim.soldiers[i]
            if (!cand.alive || cand.isDowned || cand.team == bot.team) continue
            val edx = cand.position.x - bot.position.x
            val edy = cand.position.y - bot.position.y
            val edz = cand.position.z - bot.position.z
            val horizSq = edx * edx + edz * edz
            val dSq = horizSq + edy * edy
            if (dSq >= detectRangeSq || dSq >= bestDistSq) continue
            val inCloseProximity = dSq <= CLOSE_PROXIMITY_SENSE_DIST_SQ
            val inVisionCone = if (horizSq > 0.01f) {
                val invH = 1f / kotlin.math.sqrt(horizSq)
                val dot = (edx * fwdX + edz * fwdZ) * invH
                dot >= VISION_HALF_FOV_COS
            } else {
                true
            }
            if ((inVisionCone || inCloseProximity) && hasLineOfSight(sim, bot, cand)) {
                bestDistSq = dSq
                visibleEnemy = cand
            }
        }
        if (visibleEnemy != null) {
            bot.aiTargetEnemyId = visibleEnemy.id
            bot.aiLastKnownEnemyPos.copyFrom(visibleEnemy.position)
            bot.aiLastKnownEnemyTimer = MEMORY_DURATION_SEC
        } else {
            bot.aiTargetEnemyId = -1
        }

        // 3b. Assault bots acquire visible enemy ground vehicles or low-flying aircraft for Panzerfaust ambush
        bot.aiTargetVehicleId = -1
        if (bot.combatClass == CombatClass.ASSAULT && bot.gadgetCharges > 0) {
            var bestVDistSq = 50f * 50f
            tmpEyeFrom.set(bot.position.x, bot.position.y + bot.stance.eyeHeight, bot.position.z)
            for (i in sim.vehicles.indices) {
                val candV = sim.vehicles[i]
                if (!candV.alive || candV.team == bot.team || candV.team == -1) continue
                if (candV.spec.category.isPlane() && candV.position.y - sim.surfaceHeightAt(candV.position.x, candV.position.z) > 24f) continue
                val vdx = candV.position.x - bot.position.x
                val vdz = candV.position.z - bot.position.z
                val horizSq = vdx * vdx + vdz * vdz
                if (horizSq >= bestVDistSq) continue
                val inClose = horizSq <= CLOSE_PROXIMITY_SENSE_DIST_SQ
                val inCone = if (horizSq > 0.01f) {
                    val invH = 1f / kotlin.math.sqrt(horizSq)
                    ((vdx * fwdX + vdz * fwdZ) * invH) >= VISION_HALF_FOV_COS
                } else true
                if (inCone || inClose) {
                    tmpEyeTo.set(candV.position.x, candV.position.y + candV.spec.height * 0.55f, candV.position.z)
                    if (sim.hasClearLineOfSight(tmpEyeFrom, tmpEyeTo)) {
                        bestVDistSq = horizSq
                        bot.aiTargetVehicleId = candV.id
                    }
                }
            }
        }

        // 4. Retreat behind cover or inside nearby townhouse when critically hurt
        if (bot.hp < 28f && visibleEnemy != null) {
            val coverBldg = sim.structures.firstOrNull {
                !it.damaged && it.style.isEnterable() && it.position.distTo(bot.position) < 26f
            }
            if (coverBldg != null) {
                val layout = InteriorWorldSystem.getLayout(coverBldg.style, coverBldg.size.x, coverBldg.size.y, coverBldg.size.z)
                if (layout != null) {
                    bot.aiTargetPos.copyFrom(InteriorWorldSystem.localToWorld(coverBldg, layout.cover1FNav))
                    return
                }
            }
            val awayX = bot.position.x - (visibleEnemy.position.x - bot.position.x) * 0.5f
            val awayZ = bot.position.z - (visibleEnemy.position.z - bot.position.z) * 0.5f
            bot.aiTargetPos.set(awayX.coerceIn(-sim.map.mapHalfSize + 8f, sim.map.mapHalfSize - 8f), bot.position.y, awayZ.coerceIn(-sim.map.mapHalfSize + 8f, sim.map.mapHalfSize - 8f))
            return
        }

        // 5. Follow player's Squad Orders if in Squad 1 (follows player inside/upstairs too!)
        if (bot.team == 0 && bot.squadId == 1) {
            when (sim.currentSquadOrder) {
                SquadOrder.REGROUP, SquadOrder.FOLLOW -> {
                    bot.aiTargetPos.set(
                        sim.player.position.x + (Random.nextFloat() - 0.5f) * 4f,
                        sim.player.position.y,
                        sim.player.position.z + (Random.nextFloat() - 0.5f) * 4f
                    )
                    return
                }
                SquadOrder.HOLD -> {
                    bot.aiTargetPos.copyFrom(bot.position)
                    return
                }
                else -> Unit
            }
        }

        // 6. Board nearby empty friendly/neutral vehicle (including runway/orbit planes within reach)
        val freeVehicle = sim.vehicles.firstOrNull {
            it.alive && it.driverSeatSoldierIds.isEmpty() && (it.team == -1 || it.team == bot.team) &&
                it.position.horizontalDistTo(bot.position) < 14f &&
                kotlin.math.abs(it.position.y - bot.position.y) < 10f
        }
        if (freeVehicle != null && Random.nextFloat() < 0.25f) {
            sim.enterVehicle(bot, freeVehicle)
            return
        }

        // 7. Recon / tactical defenders occasionally occupy 2F firing windows overlooking approaches
        if (bot.combatClass == CombatClass.RECON && Random.nextFloat() < 0.35f) {
            val nearTownhouse = sim.structures.firstOrNull {
                !it.damaged && it.style.isEnterable() && it.position.distTo(bot.position) < 38f
            }
            val win2F = nearTownhouse?.let {
                InteriorWorldSystem.getLayout(it.style, it.size.x, it.size.y, it.size.z)?.window2FNav?.let { w ->
                    InteriorWorldSystem.localToWorld(it, w)
                }
            }
            if (win2F != null) {
                bot.aiTargetPos.copyFrom(win2F)
                return
            }
        }

        // 7b. Support engineers build nearby fortifications & low-HP/ammo bots seek active stations
        if (visibleEnemy == null && bot.combatClass == CombatClass.SUPPORT) {
            for (i in sim.fortifications.indices) {
                val fort = sim.fortifications[i]
                if (!fort.isBuilt && fort.position.horizontalDistTo(bot.position) < 9f) {
                    bot.aiTargetPos.copyFrom(fort.position)
                    if (fort.position.horizontalDistTo(bot.position) < 3.6f) {
                        fort.builtProgress = (fort.builtProgress + 0.30f).coerceAtMost(1f)
                        fort.ownerTeam = bot.team
                        fort.hp = fort.kind.maxHp
                    }
                    return
                }
            }
        }
        if (visibleEnemy == null && (bot.hp < 58f || bot.reserveAmmo < 25)) {
            val needMed = bot.hp < 58f
            for (i in sim.fortifications.indices) {
                val fort = sim.fortifications[i]
                if (!fort.isBuilt) continue
                val matches = (needMed && fort.kind == com.example.game.world.FortificationKind.MED_STATION) ||
                    (!needMed && fort.kind == com.example.game.world.FortificationKind.AMMO_STATION)
                if (matches && (fort.ownerTeam == -1 || fort.ownerTeam == bot.team) && fort.position.horizontalDistTo(bot.position) < 24f) {
                    bot.aiTargetPos.copyFrom(fort.position)
                    return
                }
            }
        }

        // 8. Investigate last known enemy position briefly after losing sight
        if (visibleEnemy == null && bot.aiLastKnownEnemyTimer > 0f) {
            bot.aiTargetPos.copyFrom(bot.aiLastKnownEnemyPos)
            return
        }

        // 9. Capture / Defend strategic objective with flanking offset (zero-allocation scan)
        var obj: ObjectiveState? = null
        for (i in sim.objectives.indices) {
            val cand = sim.objectives[i]
            if (!cand.activeInSector) continue
            if (cand.ownerTeam != bot.team) {
                obj = cand
                break
            }
            if (obj == null) obj = cand
        }
        if (obj != null) {
            val flankAngle = if (Random.nextFloat() < sim.config.difficulty.flankProb) (bot.id % 5 - 2) * 0.5f else 0f
            val ox = obj.position.x + sin(flankAngle) * 7f
            val oz = obj.position.z + cos(flankAngle) * 7f
            bot.aiTargetPos.set(ox, obj.position.y, oz)
        } else if (visibleEnemy != null) {
            bot.aiTargetPos.copyFrom(visibleEnemy.position)
        }
    }

    internal fun hasLineOfSight(sim: GameSimulation, from: SoldierEntity, to: SoldierEntity): Boolean {
        tmpEyeFrom.set(from.position.x, from.position.y + from.stance.eyeHeight, from.position.z)
        tmpEyeTo.set(to.position.x, to.position.y + to.stance.eyeHeight * 0.85f, to.position.z)
        return sim.hasClearLineOfSight(tmpEyeFrom, tmpEyeTo)
    }

    private fun moveAngleToward(current: Float, target: Float, maxDelta: Float): Float {
        var diff = ((target - current + 540f) % 360f) - 180f
        if (diff > maxDelta) diff = maxDelta
        if (diff < -maxDelta) diff = -maxDelta
        return (current + diff + 360f) % 360f
    }
}
