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

    fun updateBot(sim: GameSimulation, bot: SoldierEntity, dt: Float) {
        if (!bot.alive || bot.isDowned) return

        // If inside a vehicle, drive toward objective, steer wheels & aim/fire turret
        if (bot.inVehicleId > 0) {
            val v = sim.vehicles.firstOrNull { it.id == bot.inVehicleId && it.alive }
            if (v == null) {
                sim.exitVehicle(bot)
                return
            }
            bot.position.copyFrom(v.position)
            val targetFlag = sim.objectives.firstOrNull { it.activeInSector && it.ownerTeam != bot.team } ?: sim.objectives.firstOrNull()
            if (targetFlag != null && !v.spec.category.isPlane()) {
                val dx = targetFlag.position.x - v.position.x
                val dz = targetFlag.position.z - v.position.z
                val desiredYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val yawDiff = ((desiredYaw - v.yawDeg + 540f) % 360f) - 180f
                v.steerAngleDeg += ((-yawDiff * 0.55f).coerceIn(-28f, 28f) - v.steerAngleDeg) * min(1f, dt * 8f)
                v.yawDeg = moveAngleToward(v.yawDeg, desiredYaw, v.spec.turnRateDeg * dt)
                val yr = Math.toRadians(v.yawDeg.toDouble()).toFloat()
                val speed = if (v.position.horizontalDistTo(targetFlag.position) > 22f) v.spec.maxSpeed * 0.72f else 0f
                v.velocity.x = sin(yr) * speed
                v.velocity.z = cos(yr) * speed

                val enemyTarget = sim.soldiers.firstOrNull {
                    it.alive && !it.isDowned && it.team != bot.team && it.position.distTo(v.position) < 68f
                }
                v.turretYawDeg = if (enemyTarget != null) {
                    Math.toDegrees(atan2((enemyTarget.position.x - v.position.x).toDouble(), (enemyTarget.position.z - v.position.z).toDouble())).toFloat()
                } else {
                    desiredYaw
                }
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

        val enemy = sim.soldiers.firstOrNull { it.id == bot.aiTargetEnemyId && it.alive && !it.isDowned }
        if (enemy != null) {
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
            if (eDist < weaponRange && hasLineOfSight(sim, bot, enemy)) {
                bot.isAds = eDist > 18f
                bot.stance = if (eDist > 38f && bot.combatClass == CombatClass.RECON) SoldierStance.CROUCH else SoldierStance.STANDING
                if (bot.fireCooldownSec <= 0f && Random.nextFloat() < 0.72f) {
                    sim.tryFireWeapon(bot)
                }
                if (bot.grenades > 0 && eDist in 10f..26f && Random.nextFloat() < 0.008f) {
                    bot.grenades--
                    sim.throwGrenade(bot, isSmoke = bot.combatClass == CombatClass.MEDIC)
                }
            }
        } else if (distToGoal > 1.2f) {
            val moveYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            bot.yawDeg = moveAngleToward(bot.yawDeg, moveYaw, 180f * dt)
            bot.pitchDeg = 0f
            bot.isAds = false
        }

        if (distToGoal > 1.35f) {
            val speed = 4.6f * bot.combatClass.speedMult * (if (bot.hp < 35f) 1.25f else 1f)
            val inv = 1f / distToGoal
            var dirX = dx * inv
            var dirZ = dz * inv

            // Tangential wall-slide steering if blocked ahead by an exterior/interior wall corner
            val probeX = bot.position.x + dirX * 0.85f
            val probeZ = bot.position.z + dirZ * 0.85f
            val blocked = sim.structures.any { !it.damaged && InteriorWorldSystem.collidesBody(it, probeX, bot.position.y, probeZ, 0.42f) }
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

        // 3. Find visible enemy within tactical detection range (respects doors & windows!)
        val detectRange = if (bot.combatClass == CombatClass.RECON) 92f else 62f
        val visibleEnemy = sim.soldiers
            .filter { it.alive && !it.isDowned && it.team != bot.team && it.position.distTo(bot.position) < detectRange }
            .filter { hasLineOfSight(sim, bot, it) }
            .minByOrNull { it.position.distTo(bot.position) }
        bot.aiTargetEnemyId = visibleEnemy?.id ?: -1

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

        // 6. Board nearby empty friendly/neutral ground vehicle occasionally
        val freeVehicle = sim.vehicles.firstOrNull {
            it.alive && !it.spec.category.isPlane() && it.driverSeatSoldierIds.isEmpty() && it.position.distTo(bot.position) < 12f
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

        // 8. Capture / Defend strategic objective with flanking offset
        val obj = sim.objectives.filter { it.activeInSector }
            .sortedBy { if (it.ownerTeam != bot.team) 0 else 1 }
            .firstOrNull()
        if (obj != null) {
            val flankAngle = if (Random.nextFloat() < sim.config.difficulty.flankProb) (bot.id % 5 - 2) * 0.5f else 0f
            val ox = obj.position.x + sin(flankAngle) * 7f
            val oz = obj.position.z + cos(flankAngle) * 7f
            bot.aiTargetPos.set(ox, obj.position.y, oz)
        } else if (visibleEnemy != null) {
            bot.aiTargetPos.copyFrom(visibleEnemy.position)
        }
    }

    private fun hasLineOfSight(sim: GameSimulation, from: SoldierEntity, to: SoldierEntity): Boolean {
        return sim.hasClearLineOfSight(
            Vec3(from.position.x, from.position.y + from.stance.eyeHeight, from.position.z),
            Vec3(to.position.x, to.position.y + to.stance.eyeHeight * 0.85f, to.position.z)
        )
    }

    private fun moveAngleToward(current: Float, target: Float, maxDelta: Float): Float {
        var diff = ((target - current + 540f) % 360f) - 180f
        if (diff > maxDelta) diff = maxDelta
        if (diff < -maxDelta) diff = -maxDelta
        return (current + diff + 360f) % 360f
    }
}
