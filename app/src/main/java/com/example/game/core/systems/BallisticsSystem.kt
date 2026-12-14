package com.example.game.core.systems

import com.example.game.audio.SoundCue
import com.example.game.audio.SoundEngine
import com.example.game.core.CraterState
import com.example.game.core.GameSimulation
import com.example.game.core.MapPropType
import com.example.game.core.ProjectileEntity
import com.example.game.core.Vec3
import com.example.game.weapons.WeaponCatalog
import com.example.game.world.BuildingArchStyle
import com.example.game.world.InteriorWorldSystem
import com.example.game.world.SegmentHitInfo
import com.example.game.world.SurfaceMaterial
import kotlin.math.max
import kotlin.random.Random

/**
 * Handles projectile spawning, flight integration, material penetration,
 * directional vehicle armor hits, and explosive splash damage.
 */
internal class BallisticsSystem {
    private val tmpPrevPos = Vec3()
    private val tmpHitPos = Vec3()
    private val tmpDebrisPos = Vec3()
    private val tmpHitInfo = SegmentHitInfo()

    fun spawnProjectile(
        sim: GameSimulation,
        ownerId: Int,
        team: Int,
        pos: Vec3,
        vel: Vec3,
        damage: Float,
        splashRadius: Float,
        gravity: Float,
        isExplosive: Boolean,
        weaponId: String
    ) {
        val slot = sim.projectiles.firstOrNull { !it.active } ?: sim.projectiles[0]
        slot.active = true
        slot.ownerId = ownerId
        slot.team = team
        slot.position.copyFrom(pos)
        slot.velocity.copyFrom(vel)
        slot.damage = damage
        slot.splashRadius = splashRadius
        slot.gravityScale = gravity
        slot.lifeSec = if (isExplosive) 3.2f else 1.8f
        slot.isExplosive = isExplosive
        slot.weaponId = weaponId
        slot.remainingPenetration = if (isExplosive) {
            0f
        } else {
            WeaponCatalog.allWeapons.firstOrNull { it.id == weaponId }?.penetrationPower ?: 0.55f
        }
        slot.lastPenetratedStructureId = null
        slot.lastPenetratedBoxIndex = -1
    }

    fun updateProjectiles(sim: GameSimulation, soundEngine: SoundEngine, dt: Float) {
        val map = sim.map
        val structures = sim.structures
        val soldiers = sim.soldiers
        val vehicles = sim.vehicles

        for (proj in sim.projectiles) {
            if (!proj.active) continue
            proj.lifeSec -= dt
            if (proj.lifeSec <= 0f) {
                if (proj.isExplosive) explodeAt(sim, soundEngine, proj.position, proj.damage, proj.splashRadius, proj.ownerId, proj.weaponId)
                proj.active = false
                continue
            }

            tmpPrevPos.copyFrom(proj.position)
            proj.velocity.y -= 9.8f * proj.gravityScale * dt
            val nextX = proj.position.x + proj.velocity.x * dt
            val nextY = proj.position.y + proj.velocity.y * dt
            val nextZ = proj.position.z + proj.velocity.z * dt
            proj.position.set(nextX, nextY, nextZ)

            // Terrain, bridge deck, or water hit (zero-allocation loop)
            val terrainY = map.terrainHeightAt(nextX, nextZ)
            var bridgeTop = Float.NEGATIVE_INFINITY
            for (i in structures.indices) {
                val st = structures[i]
                if (st.style == BuildingArchStyle.BRIDGE_SPAN && !st.damaged) {
                    val sh = InteriorWorldSystem.surfaceHeightAt(st, nextX, nextZ, nextY)
                    if (sh != null && sh > bridgeTop) bridgeTop = sh
                }
            }
            val gy = if (bridgeTop > terrainY) bridgeTop else terrainY
            val waterHit = map.waterLevel > -5f && nextY <= map.waterLevel && gy < map.waterLevel
            if (waterHit || nextY <= gy) {
                val hitY = if (waterHit) map.waterLevel else gy
                tmpHitPos.set(nextX, hitY, nextZ)
                if (proj.isExplosive) {
                    explodeAt(sim, soundEngine, tmpHitPos, proj.damage, proj.splashRadius, proj.ownerId, proj.weaponId)
                } else if (waterHit) {
                    sim.spawnWaterSplash(tmpHitPos)
                } else {
                    sim.spawnDustImpact(tmpHitPos, map.groundR, map.groundG, map.groundB)
                }
                proj.active = false
                continue
            }

            // Structure hit, material penetration & dynamic destruction (zero duplicate hits on same surface)
            var hitStoppedProjectile = false
            for (i in structures.indices) {
                val st = structures[i]
                if (st.damaged) continue
                if (proj.lastPenetratedStructureId == st.id && proj.lastPenetratedBoxIndex == -1) continue
                val skipBox = if (proj.lastPenetratedStructureId == st.id) proj.lastPenetratedBoxIndex else -1
                if (InteriorWorldSystem.segmentHitDetail(st, tmpPrevPos, proj.position, skipBox, tmpHitInfo)) {
                    val mat = tmpHitInfo.material
                    if (st.destructible) {
                        st.hp -= proj.damage * (if (proj.isExplosive) 2.2f else 0.45f)
                        if (st.hp <= 0f) {
                            st.damaged = true
                            tmpDebrisPos.set(st.position.x, st.position.y + 2f, st.position.z)
                            sim.spawnMultiStageExplosion(tmpDebrisPos, 1.3f, isSmokeOnly = false)
                        } else if (mat == SurfaceMaterial.WOOD || mat == SurfaceMaterial.BRICK_MASONRY || mat == SurfaceMaterial.SANDBAG) {
                            sim.spawnDustImpact(proj.position, 0.58f, 0.45f, 0.36f)
                        } else {
                            sim.spawnArmorSparks(proj.position, 3)
                        }
                    } else if (mat == SurfaceMaterial.WOOD || mat == SurfaceMaterial.SANDBAG || mat == SurfaceMaterial.BRICK_MASONRY) {
                        sim.spawnDustImpact(proj.position, 0.54f, 0.46f, 0.38f)
                    } else {
                        sim.spawnArmorSparks(proj.position, 3)
                    }

                    if (!proj.isExplosive && proj.remainingPenetration > mat.penetrationResistance) {
                        proj.remainingPenetration -= mat.penetrationResistance
                        proj.damage *= mat.damageRetention
                        proj.velocity.x *= mat.velocityRetention
                        proj.velocity.y *= mat.velocityRetention
                        proj.velocity.z *= mat.velocityRetention
                        proj.lastPenetratedStructureId = st.id
                        proj.lastPenetratedBoxIndex = tmpHitInfo.boxIndex
                        if (proj.damage < 4f) {
                            proj.active = false
                            hitStoppedProjectile = true
                            break
                        }
                    } else {
                        if (proj.isExplosive) explodeAt(sim, soundEngine, proj.position, proj.damage, proj.splashRadius, proj.ownerId, proj.weaponId)
                        proj.active = false
                        hitStoppedProjectile = true
                        break
                    }
                }
            }
            if (hitStoppedProjectile) continue

            // Soldier hit check
            for (s in soldiers) {
                if (!s.alive || s.isDowned || s.team == proj.team || s.inVehicleId > 0) continue
                val dx = nextX - s.position.x
                val dz = nextZ - s.position.z
                if (dx * dx + dz * dz < 0.42f) {
                    val topY = s.position.y + s.stance.eyeHeight + 0.25f
                    if (nextY in (s.position.y - 0.1f)..topY) {
                        val isHead = nextY > s.position.y + s.stance.eyeHeight - 0.15f
                        val wSpec = WeaponCatalog.byId(proj.weaponId)
                        val finalDmg = if (isHead) proj.damage * wSpec.headshotMult else proj.damage
                        if (proj.isExplosive) {
                            explodeAt(sim, soundEngine, proj.position, proj.damage, proj.splashRadius, proj.ownerId, wSpec.name)
                        } else {
                            sim.applyDamage(s, finalDmg, proj.ownerId, wSpec.name, isHead)
                        }
                        proj.active = false
                        break
                    }
                } else if (dx * dx + dz * dz < 4.5f && s.isPlayer) {
                    s.suppression = (s.suppression + 0.12f).coerceAtMost(1f)
                }
            }
            if (!proj.active) continue

            // Vehicle hit check with directional armor zones (front, side, rear, top, turret)
            for (i in vehicles.indices) {
                val v = vehicles[i]
                if (!v.alive || v.team == proj.team) continue
                val hitRadius = max(v.spec.width, v.spec.length) * 0.55f
                val vdx = proj.position.x - v.position.x
                val vdz = proj.position.z - v.position.z
                if (vdx * vdx + vdz * vdz < hitRadius * hitRadius &&
                    proj.position.y in (v.position.y - 0.4f)..(v.position.y + v.spec.height + 0.6f)
                ) {
                    val wPen = projectilePenetration(proj)
                    val armorHit = CombatDamageSystem.classifyVehicleHit(v, proj.position, proj.velocity, proj.isExplosive, wPen)
                    sim.spawnArmorSparks(proj.position, 5)
                    sim.damageVehicle(v, proj.damage * armorHit.damageMultiplier, proj.ownerId, proj.weaponId, armorHit)
                    proj.active = false
                    break
                }
            }
            if (!proj.active) continue

            // Explosive fuel barrel prop hit check
            val props = sim.mapProps
            for (i in props.indices) {
                val prop = props[i]
                if (prop.type != MapPropType.FUEL_BARREL) continue
                val bdx = proj.position.x - prop.position.x
                val bdz = proj.position.z - prop.position.z
                val r = 0.85f * prop.scale
                if (bdx * bdx + bdz * bdz <= r * r &&
                    proj.position.y in (prop.position.y - 0.2f)..(prop.position.y + 1.55f * prop.scale)
                ) {
                    val barrelPos = prop.position.copy()
                    props.removeAt(i)
                    explodeAt(sim, soundEngine, barrelPos, 115f, 6.8f, proj.ownerId, "Bidón explosivo")
                    proj.active = false
                    break
                }
            }
        }
    }

    fun explodeAt(
        sim: GameSimulation,
        soundEngine: SoundEngine,
        center: Vec3,
        damage: Float,
        radius: Float,
        attackerId: Int,
        weaponName: String
    ) {
        if (weaponName == "smoke_grenade") {
            sim.spawnMultiStageExplosion(center, 1.2f, isSmokeOnly = true)
            if (sim.smokeClouds.size >= 12) sim.smokeClouds.removeAt(0)
            sim.smokeClouds += com.example.game.core.SmokeCloudState(position = center.copy(), radius = 7.5f, lifeSec = 14f)
            return
        }
        soundEngine.play(SoundCue.EXPLOSION, distanceMeters = center.distTo(sim.player.position))
        sim.spawnMultiStageExplosion(center, (radius / 5.5f).coerceIn(0.8f, 1.9f), isSmokeOnly = false)
        if (sim.craters.size >= 24) sim.craters.removeAt(0)
        sim.craters += CraterState(center.copy(), (radius * 0.45f).coerceIn(1.5f, 4.5f))

        // Topple nearby trees
        sim.treePositions.removeAll { it.distTo(center) < radius * 0.85f }

        // Damage structures & fortifications (spawn dramatic collapse burst on failure)
        for (st in sim.structures) {
            if (st.destructible && !st.damaged && st.position.distTo(center) < radius + 3f) {
                st.hp -= damage * 1.4f
                if (st.hp <= 0f) {
                    st.damaged = true
                    tmpDebrisPos.set(st.position.x, st.position.y + 1.8f, st.position.z)
                    sim.spawnMultiStageExplosion(tmpDebrisPos, 1.45f, isSmokeOnly = false)
                }
            }
        }
        for (fort in sim.fortifications) {
            if (fort.isBuilt && fort.position.distTo(center) < radius + 2f) {
                fort.hp -= damage
                if (fort.hp <= 0f) fort.builtProgress = 0f
            }
        }

        // Splash damage to soldiers & vehicles (prevent allied friendly fire; reduced self-damage)
        val attacker = sim.soldiers.firstOrNull { it.id == attackerId }
        for (s in sim.soldiers) {
            if (!s.alive || s.isDowned) continue
            if (attacker != null && attacker.team == s.team && attacker.id != s.id) continue
            val d = s.position.distTo(center)
            if (d < radius) {
                val factor = 1f - (d / radius)
                val selfMult = if (s.id == attackerId) 0.4f else 1f
                sim.applyDamage(s, damage * factor * selfMult, attackerId, weaponName, false)
            }
        }
        for (v in sim.vehicles) {
            if (!v.alive) continue
            if (attacker != null && attacker.team == v.team) continue
            val d = v.position.distTo(center)
            if (d < radius + 2f) {
                sim.damageVehicle(v, damage * 0.85f * (1f - d / (radius + 3f)), attackerId, weaponName)
            }
        }

        // Chain-detonate any fuel barrels caught in blast radius (remove before recursing)
        var chainBarrels: ArrayList<Vec3>? = null
        val propsIt = sim.mapProps.iterator()
        while (propsIt.hasNext()) {
            val prop = propsIt.next()
            if (prop.type == MapPropType.FUEL_BARREL && prop.position.distTo(center) < radius + 1.2f) {
                if (chainBarrels == null) chainBarrels = ArrayList(4)
                chainBarrels.add(prop.position.copy())
                propsIt.remove()
            }
        }
        if (chainBarrels != null) {
            for (bPos in chainBarrels) {
                explodeAt(sim, soundEngine, bPos, 115f, 6.8f, attackerId, "Bidón explosivo")
            }
        }
    }

    private fun projectilePenetration(proj: ProjectileEntity): Float {
        if (proj.isExplosive) return 0.95f
        val weapon = WeaponCatalog.allWeapons.firstOrNull { it.id == proj.weaponId }
        return weapon?.penetrationPower ?: 0.45f
    }
}
