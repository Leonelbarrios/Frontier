package com.example.game.render

import android.opengl.Matrix
import com.example.game.weapons.WeaponMeshStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-data articulated skeleton pose across 15 blended combat animations:
 * idle, walk, run, sprint, crouch, prone, jump, land, ads, fire, reload,
 * weapon_switch, throw_grenade, hit_reaction, death_fall.
 */
data class SoldierPose(
    val pelvisY: Float,
    val pelvisPitchDeg: Float,
    val pelvisRollDeg: Float,
    val pelvisZ: Float,
    val chestPitchDeg: Float,
    val chestYawDeg: Float,
    val chestRollDeg: Float,
    val headPitchDeg: Float,
    val headYawDeg: Float,
    val thighLeftPitchDeg: Float,
    val shinLeftPitchDeg: Float,
    val thighRightPitchDeg: Float,
    val shinRightPitchDeg: Float,
    val upperArmLeftPitchDeg: Float,
    val upperArmLeftRollDeg: Float,
    val upperArmLeftYawDeg: Float,
    val forearmLeftPitchDeg: Float,
    val upperArmRightPitchDeg: Float,
    val upperArmRightRollDeg: Float,
    val upperArmRightYawDeg: Float,
    val forearmRightPitchDeg: Float,
    val weaponOffsetX: Float,
    val weaponOffsetY: Float,
    val weaponOffsetZ: Float,
    val weaponPitchDeg: Float,
    val weaponYawDeg: Float,
    val weaponRollDeg: Float
)

data class MutableSoldierPose(
    var pelvisY: Float = 0.72f,
    var pelvisPitchDeg: Float = 0f,
    var pelvisRollDeg: Float = 0f,
    var pelvisZ: Float = 0f,
    var chestPitchDeg: Float = 0f,
    var chestYawDeg: Float = 0f,
    var chestRollDeg: Float = 0f,
    var headPitchDeg: Float = 0f,
    var headYawDeg: Float = 0f,
    var thighLeftPitchDeg: Float = 0f,
    var shinLeftPitchDeg: Float = 0f,
    var thighRightPitchDeg: Float = 0f,
    var shinRightPitchDeg: Float = 0f,
    var upperArmLeftPitchDeg: Float = 0f,
    var upperArmLeftRollDeg: Float = 0f,
    var upperArmLeftYawDeg: Float = 0f,
    var forearmLeftPitchDeg: Float = 0f,
    var upperArmRightPitchDeg: Float = 0f,
    var upperArmRightRollDeg: Float = 0f,
    var upperArmRightYawDeg: Float = 0f,
    var forearmRightPitchDeg: Float = 0f,
    var weaponOffsetX: Float = 0f,
    var weaponOffsetY: Float = 0f,
    var weaponOffsetZ: Float = 0f,
    var weaponPitchDeg: Float = 0f,
    var weaponYawDeg: Float = 0f,
    var weaponRollDeg: Float = 0f
) {
    fun toImmutable(): SoldierPose = SoldierPose(
        pelvisY = pelvisY,
        pelvisPitchDeg = pelvisPitchDeg,
        pelvisRollDeg = pelvisRollDeg,
        pelvisZ = pelvisZ,
        chestPitchDeg = chestPitchDeg,
        chestYawDeg = chestYawDeg,
        chestRollDeg = chestRollDeg,
        headPitchDeg = headPitchDeg,
        headYawDeg = headYawDeg,
        thighLeftPitchDeg = thighLeftPitchDeg,
        shinLeftPitchDeg = shinLeftPitchDeg,
        thighRightPitchDeg = thighRightPitchDeg,
        shinRightPitchDeg = shinRightPitchDeg,
        upperArmLeftPitchDeg = upperArmLeftPitchDeg,
        upperArmLeftRollDeg = upperArmLeftRollDeg,
        upperArmLeftYawDeg = upperArmLeftYawDeg,
        forearmLeftPitchDeg = forearmLeftPitchDeg,
        upperArmRightPitchDeg = upperArmRightPitchDeg,
        upperArmRightRollDeg = upperArmRightRollDeg,
        upperArmRightYawDeg = upperArmRightYawDeg,
        forearmRightPitchDeg = forearmRightPitchDeg,
        weaponOffsetX = weaponOffsetX,
        weaponOffsetY = weaponOffsetY,
        weaponOffsetZ = weaponOffsetZ,
        weaponPitchDeg = weaponPitchDeg,
        weaponYawDeg = weaponYawDeg,
        weaponRollDeg = weaponRollDeg
    )
}

data class SoldierBoneMatrices(
    val pelvis: FloatArray = FloatArray(16),
    val chest: FloatArray = FloatArray(16),
    val head: FloatArray = FloatArray(16),
    val upperArmLeft: FloatArray = FloatArray(16),
    val forearmLeft: FloatArray = FloatArray(16),
    val upperArmRight: FloatArray = FloatArray(16),
    val forearmRight: FloatArray = FloatArray(16),
    val thighLeft: FloatArray = FloatArray(16),
    val shinLeft: FloatArray = FloatArray(16),
    val thighRight: FloatArray = FloatArray(16),
    val shinRight: FloatArray = FloatArray(16),
    val weapon: FloatArray = FloatArray(16),
    internal val scratch: FloatArray = FloatArray(16)
)

object SoldierAnimator {

    fun computePose(
        pitchDeg: Float,
        walkPhase: Float,
        speedRatio: Float, // 0=idle, ~0.5=walk, ~1.0=run, >1.1=sprint
        breathOffset: Float,
        crouchBlend: Float, // 0=stand, 0.5=crouch, 1.0=prone
        sprintBlend: Float,
        adsBlend: Float,
        jumpAirBlend: Float,
        landAnimTimer: Float,
        fireAnimTimer: Float,
        meleeAnimTimer: Float,
        throwAnimTimer: Float,
        switchAnimTimer: Float,
        boltCycleTimer: Float,
        hitFlashTimer: Float,
        reloadProgress: Float, // 0 = not reloading, 0..1 = progress
        isTacticalReload: Boolean,
        isDowned: Boolean,
        alive: Boolean,
        deathAnimTimer: Float,
        deathRollDir: Float,
        weaponStyle: WeaponMeshStyle
    ): SoldierPose {
        val tmp = MutableSoldierPose()
        computePoseInto(
            pitchDeg, walkPhase, speedRatio, breathOffset, crouchBlend, sprintBlend, adsBlend,
            jumpAirBlend, landAnimTimer, fireAnimTimer, meleeAnimTimer, throwAnimTimer,
            switchAnimTimer, boltCycleTimer, hitFlashTimer, reloadProgress, isTacticalReload,
            isDowned, alive, deathAnimTimer, deathRollDir, weaponStyle, tmp
        )
        return tmp.toImmutable()
    }

    fun computePoseInto(
        pitchDeg: Float,
        walkPhase: Float,
        speedRatio: Float, // 0=idle, ~0.5=walk, ~1.0=run, >1.1=sprint
        breathOffset: Float,
        crouchBlend: Float, // 0=stand, 0.5=crouch, 1.0=prone
        sprintBlend: Float,
        adsBlend: Float,
        jumpAirBlend: Float,
        landAnimTimer: Float,
        fireAnimTimer: Float,
        meleeAnimTimer: Float,
        throwAnimTimer: Float,
        switchAnimTimer: Float,
        boltCycleTimer: Float,
        hitFlashTimer: Float,
        reloadProgress: Float, // 0 = not reloading, 0..1 = progress
        isTacticalReload: Boolean,
        isDowned: Boolean,
        alive: Boolean,
        deathAnimTimer: Float,
        deathRollDir: Float,
        weaponStyle: WeaponMeshStyle,
        out: MutableSoldierPose
    ) {
        // 15. Death Collapse Animation (body stays fallen on battlefield!)
        if (!alive) {
            val t = (deathAnimTimer / 0.65f).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - t) * (1f - t)
            val kneeBuckle = sin(t * PI.toFloat()).coerceAtLeast(0f)
            val dir = if (deathRollDir >= 0f) 1f else -1f
            out.pelvisY = 0.72f - 0.57f * easeOut - 0.08f * kneeBuckle
            out.pelvisPitchDeg = -84f * easeOut
            out.pelvisRollDeg = dir * 18f * easeOut
            out.pelvisZ = -0.25f * easeOut
            out.chestPitchDeg = -6f * easeOut
            out.chestYawDeg = dir * 10f * easeOut
            out.chestRollDeg = dir * 8f * easeOut
            out.headPitchDeg = -18f * easeOut
            out.headYawDeg = -dir * 16f * easeOut
            out.thighLeftPitchDeg = -28f * kneeBuckle + 6f * easeOut
            out.shinLeftPitchDeg = 68f * kneeBuckle + 12f * easeOut
            out.thighRightPitchDeg = -20f * kneeBuckle - 8f * easeOut
            out.shinRightPitchDeg = 55f * kneeBuckle + 8f * easeOut
            out.upperArmLeftPitchDeg = -25f * easeOut
            out.upperArmLeftRollDeg = -42f * easeOut
            out.upperArmLeftYawDeg = -18f * easeOut
            out.forearmLeftPitchDeg = -24f * easeOut
            out.upperArmRightPitchDeg = -18f * easeOut
            out.upperArmRightRollDeg = 46f * easeOut
            out.upperArmRightYawDeg = 22f * easeOut
            out.forearmRightPitchDeg = -32f * easeOut
            out.weaponOffsetX = 0.34f * easeOut
            out.weaponOffsetY = -0.18f * easeOut
            out.weaponOffsetZ = 0.22f
            out.weaponPitchDeg = 18f * easeOut
            out.weaponYawDeg = dir * 48f * easeOut
            out.weaponRollDeg = 82f * easeOut
            return
        }

        val effCrouch = if (isDowned) 0.96f else crouchBlend.coerceIn(0f, 1f)
        val proneBlend = ((effCrouch - 0.65f) / 0.35f).coerceIn(0f, 1f)
        val crouchOnly = (effCrouch / 0.65f).coerceIn(0f, 1f) * (1f - proneBlend)

        // Move intensity clamped for locomotion blending
        val moveWeight = speedRatio.coerceIn(0f, 1.3f) * (1f - jumpAirBlend) * (1f - isDownedFlag(isDowned))
        val strideAmp = (28f + 14f * sprintBlend) * moveWeight.coerceAtMost(1.2f)
        val leftSwing = sin(walkPhase)
        val rightSwing = -leftSwing

        // 7-8. Jump & Land absorption
        val landWave = if (landAnimTimer > 0f) sin(((landAnimTimer / 0.28f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f
        val jumpFactor = jumpAirBlend.coerceIn(0f, 1f)

        // Pelvis base height & lateral stride weight shift (crouch bends knees cleanly so boots stay at ground Y=0!)
        val standHipY = 0.72f - abs(leftSwing) * 0.025f * moveWeight.coerceAtMost(1f) - landWave * 0.14f + jumpFactor * 0.05f
        val crouchHipY = 0.46f - abs(leftSwing) * 0.02f * moveWeight.coerceAtMost(1f)
        val proneHipY = 0.15f + (if (isDowned) 0.02f else 0f)
        val pelvisY = (standHipY * (1f - crouchOnly) + crouchHipY * crouchOnly) * (1f - proneBlend) + proneHipY * proneBlend + breathOffset * 0.4f

        val pelvisPitch = (crouchOnly * 16f + sprintBlend * 8f + landWave * 12f) * (1f - proneBlend) + 84f * proneBlend
        val pelvisRoll = leftSwing * 3.2f * moveWeight.coerceAtMost(1.1f) * (1f - adsBlend * 0.6f) * (1f - proneBlend)
        val pelvisZ = abs(leftSwing) * 0.018f * sprintBlend * (1f - proneBlend)

        // 14. Hit reaction flinch
        val hitFlinch = if (hitFlashTimer > 0f) sin(((hitFlashTimer / 0.25f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f

        // Spine / chest pitch, breathing & counter-twist
        val aimTilt = (pitchDeg * 0.38f).coerceIn(-20f, 20f)
        val breathPitch = breathOffset * 85f * (1f - sprintBlend * 0.6f)
        val chestPitch = (crouchOnly * 14f + sprintBlend * 12f + landWave * 10f) * (1f - proneBlend) +
            (-26f * proneBlend) + aimTilt * (1f - proneBlend * 0.6f) + breathPitch - hitFlinch * 14f
        val chestYaw = -leftSwing * 7f * moveWeight.coerceAtMost(1f) * (1f - adsBlend * 0.65f) * (1f - proneBlend)
        val chestRoll = hitFlinch * 8f - pelvisRoll * 0.55f

        // Head stabilization & look pitch (keeps eyes level during sprint lean)
        val headPitch = (pitchDeg * 0.48f).coerceIn(-26f, 26f) * (1f - proneBlend) - sprintBlend * 6f * (1f - proneBlend) - 48f * proneBlend - hitFlinch * 16f
        val headYaw = -chestYaw * 0.6f + hitFlinch * 9f

        // Anatomical Leg Kinematics (allocation-free direct writes to out)
        computeLegInto(leftSwing, true, strideAmp, moveWeight, sprintBlend, jumpFactor, landWave, crouchOnly, proneBlend, walkPhase, out)
        computeLegInto(rightSwing, false, strideAmp, moveWeight, sprintBlend, jumpFactor, landWave, crouchOnly, proneBlend, walkPhase, out)

        // Arms & Weapon Handling (9-13: ADS, Fire, Reload, Switch, Throw Grenade, Melee, Bolt/Pump)
        val fireKick = (fireAnimTimer / 0.14f).coerceIn(0f, 1f)
        val meleeWave = if (meleeAnimTimer > 0f) sin(((meleeAnimTimer / 0.30f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f
        val throwWave = if (throwAnimTimer > 0f) sin(((throwAnimTimer / 0.28f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f
        val switchDip = if (switchAnimTimer > 0f) sin(((switchAnimTimer / 0.34f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f
        val reloadWave = if (reloadProgress > 0f) sin(reloadProgress * PI.toFloat()) else 0f
        val boltCycleWave = if (boltCycleTimer > 0f) sin(((boltCycleTimer / 0.55f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f

        // Base combat stance arm angles (chest space, -pitch = forward)
        val isTwoHanded = weaponStyle != WeaponMeshStyle.PISTOL_AUTO &&
            weaponStyle != WeaponMeshStyle.REVOLVER &&
            weaponStyle != WeaponMeshStyle.KNIFE
        val isPistol = weaponStyle == WeaponMeshStyle.PISTOL_AUTO || weaponStyle == WeaponMeshStyle.REVOLVER
        val isKnife = weaponStyle == WeaponMeshStyle.KNIFE
        val isLauncher = weaponStyle == WeaponMeshStyle.LAUNCHER_AT

        val armBreath = breathOffset * 45f * (1f - sprintBlend * 0.6f)
        var uArmLP = when {
            isKnife -> -22f + leftSwing * 14f * moveWeight
            isLauncher -> -62f
            isPistol -> -42f - adsBlend * 18f
            else -> -46f - adsBlend * 12f
        } + armBreath
        var uArmLRoll = if (isTwoHanded) 16f else 6f
        var uArmLYaw = if (isTwoHanded) 26f else 10f
        var fArmLP = when {
            isKnife -> -32f
            isPistol -> -58f - adsBlend * 14f
            else -> -54f - adsBlend * 10f
        }

        var uArmRP = when {
            isKnife -> -38f - meleeWave * 54f
            isLauncher -> -86f
            isPistol -> -54f - adsBlend * 18f
            else -> -44f - adsBlend * 14f
        } + armBreath
        var uArmRRoll = -8f
        var uArmRYaw = if (isTwoHanded) -12f else -4f
        var fArmRP = when {
            isKnife -> -46f + meleeWave * 36f
            isLauncher -> -72f
            else -> -62f - adsBlend * 10f
        }

        // Sprint: rifle tucked diagonally across torso
        if (sprintBlend > 0.01f && !isDowned) {
            val sb = sprintBlend * (1f - adsBlend)
            uArmLP += 14f * sb
            uArmLYaw += 18f * sb
            fArmLP -= 24f * sb
            uArmRP += 18f * sb
            uArmRYaw -= 26f * sb
            fArmRP -= 20f * sb
        }

        // Prone: elbows planted forward supporting weapon
        if (proneBlend > 0.01f) {
            uArmLP -= 52f * proneBlend
            fArmLP -= 26f * proneBlend
            uArmRP -= 50f * proneBlend
            fArmRP -= 28f * proneBlend
        }

        // Fire recoil impulse
        uArmRP += fireKick * 9f
        fArmRP += fireKick * 8f
        uArmLP += fireKick * 5f

        // Reload animation by weapon family
        if (reloadProgress > 0f) {
            val magSpeed = if (isTacticalReload) 1.12f else 1.0f
            val reach = (reloadWave * magSpeed).coerceAtMost(1f)
            when (weaponStyle) {
                WeaponMeshStyle.BREN_TOP_MAG -> {
                    uArmLP -= 36f * reach
                    fArmLP -= 24f * reach
                    uArmLYaw += 16f * reach
                }
                WeaponMeshStyle.STEN, WeaponMeshStyle.MG42_BELT -> {
                    uArmLRoll -= 24f * reach
                    uArmLYaw -= 22f * reach
                    fArmLP += 14f * reach
                }
                else -> {
                    uArmLP += 26f * reach
                    fArmLP += 22f * reach
                    if (!isTacticalReload && reloadProgress > 0.68f) {
                        val rack = sin(((reloadProgress - 0.68f) / 0.32f) * PI.toFloat())
                        uArmRP -= 18f * rack
                        fArmRP -= 22f * rack
                    }
                }
            }
        }

        // Bolt-action / pump cycling between shots
        if (boltCycleWave > 0.01f) {
            if (weaponStyle == WeaponMeshStyle.BOLT_SNIPER) {
                uArmRP -= 22f * boltCycleWave
                uArmRRoll += 18f * boltCycleWave
                fArmRP -= 26f * boltCycleWave
            } else if (weaponStyle == WeaponMeshStyle.SHOTGUN_PUMP) {
                uArmLP += 14f * boltCycleWave
                fArmLP += 18f * boltCycleWave
            }
        }

        // Grenade throw whip (right arm winds behind head and snaps forward)
        if (throwWave > 0.01f) {
            uArmRP -= 95f * throwWave
            fArmRP += 35f * throwWave
        }

        // Weapon switch dip
        val switchOffsetY = -0.18f * switchDip
        val switchPitch = 34f * switchDip

        // Weapon anchor relative to chest center
        val weaponX = if (isPistol) 0.16f * (1f - adsBlend * 0.55f) else 0.14f * (1f - adsBlend * 0.45f) - sprintBlend * 0.10f
        val weaponY = (if (isLauncher) 0.34f else 0.22f + adsBlend * 0.06f) + switchOffsetY - reloadWave * 0.06f
        val weaponZ = 0.30f + adsBlend * 0.04f - fireKick * 0.045f + meleeWave * 0.18f
        val weaponPitch = -aimTilt * 0.45f + fireKick * 12f + switchPitch + meleeWave * 38f - (if (reloadProgress > 0f) reloadWave * 16f else 0f)
        val weaponYaw = sprintBlend * 38f * (1f - adsBlend) + meleeWave * 28f
        val weaponRoll = sprintBlend * -24f * (1f - adsBlend) + (if (weaponStyle == WeaponMeshStyle.REVOLVER && reloadProgress > 0f) reloadWave * 28f else 0f)

        out.pelvisY = pelvisY
        out.pelvisPitchDeg = pelvisPitch
        out.pelvisRollDeg = pelvisRoll
        out.pelvisZ = pelvisZ
        out.chestPitchDeg = chestPitch
        out.chestYawDeg = chestYaw
        out.chestRollDeg = chestRoll
        out.headPitchDeg = headPitch
        out.headYawDeg = headYaw
        out.upperArmLeftPitchDeg = uArmLP
        out.upperArmLeftRollDeg = uArmLRoll
        out.upperArmLeftYawDeg = uArmLYaw
        out.forearmLeftPitchDeg = fArmLP
        out.upperArmRightPitchDeg = uArmRP
        out.upperArmRightRollDeg = uArmRRoll
        out.upperArmRightYawDeg = uArmRYaw
        out.forearmRightPitchDeg = fArmRP
        out.weaponOffsetX = weaponX
        out.weaponOffsetY = weaponY
        out.weaponOffsetZ = weaponZ
        out.weaponPitchDeg = weaponPitch
        out.weaponYawDeg = weaponYaw
        out.weaponRollDeg = weaponRoll
    }

    private fun computeLegInto(
        swingSin: Float,
        isLeft: Boolean,
        strideAmp: Float,
        moveWeight: Float,
        sprintBlend: Float,
        jumpFactor: Float,
        landWave: Float,
        crouchOnly: Float,
        proneBlend: Float,
        walkPhase: Float,
        out: MutableSoldierPose
    ) {
        val strideThigh = -swingSin * strideAmp
        val swingLiftKnee = (swingSin.coerceAtLeast(0f) * (34f + sprintBlend * 12f) +
            (-swingSin).coerceAtLeast(0f) * (14f + sprintBlend * 10f)) * moveWeight.coerceAtMost(1.1f)
        val standThigh = strideThigh - jumpFactor * (if (isLeft) 34f else 18f) - landWave * 28f
        val standShin = swingLiftKnee + jumpFactor * (if (isLeft) 58f else 36f) + landWave * 52f

        val crouchThigh = -54f + (-swingSin * 18f * moveWeight.coerceAtMost(1f))
        val crouchShin = 98f + (swingSin.coerceAtLeast(0f) * 16f * moveWeight.coerceAtMost(1f))

        val proneThigh = if (isLeft) -4f else 4f
        val proneShin = 10f + sin(walkPhase + if (isLeft) 0f else 1.5f) * 8f * moveWeight.coerceAtMost(1f)

        val thigh = (standThigh * (1f - crouchOnly) + crouchThigh * crouchOnly) * (1f - proneBlend) + proneThigh * proneBlend
        val shin = (standShin * (1f - crouchOnly) + crouchShin * crouchOnly) * (1f - proneBlend) + proneShin * proneBlend
        if (isLeft) {
            out.thighLeftPitchDeg = thigh
            out.shinLeftPitchDeg = shin
        } else {
            out.thighRightPitchDeg = thigh
            out.shinRightPitchDeg = shin
        }
    }

    private fun isDownedFlag(downed: Boolean): Float = if (downed) 1f else 0f

    /**
     * Evaluates hierarchical parent->child world matrices for all 12 skeleton meshes + weapon root.
     */
    fun buildSkeletonMatrices(
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        pose: SoldierPose,
        out: SoldierBoneMatrices = SoldierBoneMatrices()
    ): SoldierBoneMatrices = buildSkeletonMatrices(
        x, y, z, yawDeg,
        pelvisY = pose.pelvisY, pelvisPitchDeg = pose.pelvisPitchDeg, pelvisRollDeg = pose.pelvisRollDeg, pelvisZ = pose.pelvisZ,
        chestPitchDeg = pose.chestPitchDeg, chestYawDeg = pose.chestYawDeg, chestRollDeg = pose.chestRollDeg,
        headPitchDeg = pose.headPitchDeg, headYawDeg = pose.headYawDeg,
        thighLeftPitchDeg = pose.thighLeftPitchDeg, shinLeftPitchDeg = pose.shinLeftPitchDeg,
        thighRightPitchDeg = pose.thighRightPitchDeg, shinRightPitchDeg = pose.shinRightPitchDeg,
        upperArmLeftPitchDeg = pose.upperArmLeftPitchDeg, upperArmLeftRollDeg = pose.upperArmLeftRollDeg, upperArmLeftYawDeg = pose.upperArmLeftYawDeg,
        forearmLeftPitchDeg = pose.forearmLeftPitchDeg,
        upperArmRightPitchDeg = pose.upperArmRightPitchDeg, upperArmRightRollDeg = pose.upperArmRightRollDeg, upperArmRightYawDeg = pose.upperArmRightYawDeg,
        forearmRightPitchDeg = pose.forearmRightPitchDeg,
        weaponOffsetX = pose.weaponOffsetX, weaponOffsetY = pose.weaponOffsetY, weaponOffsetZ = pose.weaponOffsetZ,
        weaponPitchDeg = pose.weaponPitchDeg, weaponYawDeg = pose.weaponYawDeg, weaponRollDeg = pose.weaponRollDeg,
        out = out
    )

    fun buildSkeletonMatrices(
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        pose: MutableSoldierPose,
        out: SoldierBoneMatrices = SoldierBoneMatrices()
    ): SoldierBoneMatrices = buildSkeletonMatrices(
        x, y, z, yawDeg,
        pelvisY = pose.pelvisY, pelvisPitchDeg = pose.pelvisPitchDeg, pelvisRollDeg = pose.pelvisRollDeg, pelvisZ = pose.pelvisZ,
        chestPitchDeg = pose.chestPitchDeg, chestYawDeg = pose.chestYawDeg, chestRollDeg = pose.chestRollDeg,
        headPitchDeg = pose.headPitchDeg, headYawDeg = pose.headYawDeg,
        thighLeftPitchDeg = pose.thighLeftPitchDeg, shinLeftPitchDeg = pose.shinLeftPitchDeg,
        thighRightPitchDeg = pose.thighRightPitchDeg, shinRightPitchDeg = pose.shinRightPitchDeg,
        upperArmLeftPitchDeg = pose.upperArmLeftPitchDeg, upperArmLeftRollDeg = pose.upperArmLeftRollDeg, upperArmLeftYawDeg = pose.upperArmLeftYawDeg,
        forearmLeftPitchDeg = pose.forearmLeftPitchDeg,
        upperArmRightPitchDeg = pose.upperArmRightPitchDeg, upperArmRightRollDeg = pose.upperArmRightRollDeg, upperArmRightYawDeg = pose.upperArmRightYawDeg,
        forearmRightPitchDeg = pose.forearmRightPitchDeg,
        weaponOffsetX = pose.weaponOffsetX, weaponOffsetY = pose.weaponOffsetY, weaponOffsetZ = pose.weaponOffsetZ,
        weaponPitchDeg = pose.weaponPitchDeg, weaponYawDeg = pose.weaponYawDeg, weaponRollDeg = pose.weaponRollDeg,
        out = out
    )

    private fun buildSkeletonMatrices(
        x: Float, y: Float, z: Float,
        yawDeg: Float,
        pelvisY: Float, pelvisPitchDeg: Float, pelvisRollDeg: Float, pelvisZ: Float,
        chestPitchDeg: Float, chestYawDeg: Float, chestRollDeg: Float,
        headPitchDeg: Float, headYawDeg: Float,
        thighLeftPitchDeg: Float, shinLeftPitchDeg: Float,
        thighRightPitchDeg: Float, shinRightPitchDeg: Float,
        upperArmLeftPitchDeg: Float, upperArmLeftRollDeg: Float, upperArmLeftYawDeg: Float,
        forearmLeftPitchDeg: Float,
        upperArmRightPitchDeg: Float, upperArmRightRollDeg: Float, upperArmRightYawDeg: Float,
        forearmRightPitchDeg: Float,
        weaponOffsetX: Float, weaponOffsetY: Float, weaponOffsetZ: Float,
        weaponPitchDeg: Float, weaponYawDeg: Float, weaponRollDeg: Float,
        out: SoldierBoneMatrices
    ): SoldierBoneMatrices {
        val scratch = out.scratch

        // 1. Pelvis root
        Matrix.setIdentityM(out.pelvis, 0)
        Matrix.translateM(out.pelvis, 0, x, y + pelvisY, z)
        Matrix.rotateM(out.pelvis, 0, yawDeg, 0f, 1f, 0f)
        if (pelvisRollDeg != 0f) Matrix.rotateM(out.pelvis, 0, pelvisRollDeg, 0f, 0f, 1f)
        if (pelvisPitchDeg != 0f) Matrix.rotateM(out.pelvis, 0, pelvisPitchDeg, 1f, 0f, 0f)
        if (pelvisZ != 0f) Matrix.translateM(out.pelvis, 0, 0f, 0f, pelvisZ)

        // 2. Chest (lumbar pivot at Pelvis + (0, 0.10, 0))
        Matrix.setIdentityM(out.chest, 0)
        Matrix.translateM(out.chest, 0, 0f, 0.10f, 0f)
        if (chestYawDeg != 0f) Matrix.rotateM(out.chest, 0, chestYawDeg, 0f, 1f, 0f)
        if (chestRollDeg != 0f) Matrix.rotateM(out.chest, 0, chestRollDeg, 0f, 0f, 1f)
        if (chestPitchDeg != 0f) Matrix.rotateM(out.chest, 0, chestPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.chest, out.pelvis, out.chest, scratch)

        // 3. Head & Helmet (neck pivot at Chest + (0, 0.36, 0))
        Matrix.setIdentityM(out.head, 0)
        Matrix.translateM(out.head, 0, 0f, 0.36f, 0f)
        if (headYawDeg != 0f) Matrix.rotateM(out.head, 0, headYawDeg, 0f, 1f, 0f)
        if (headPitchDeg != 0f) Matrix.rotateM(out.head, 0, headPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.head, out.chest, out.head, scratch)

        // 4. Upper Arm Left & Forearm Left (shoulder at Chest + (-0.23, 0.30, 0), elbow at -0.24 Y)
        Matrix.setIdentityM(out.upperArmLeft, 0)
        Matrix.translateM(out.upperArmLeft, 0, -0.23f, 0.30f, 0f)
        if (upperArmLeftYawDeg != 0f) Matrix.rotateM(out.upperArmLeft, 0, upperArmLeftYawDeg, 0f, 1f, 0f)
        if (upperArmLeftRollDeg != 0f) Matrix.rotateM(out.upperArmLeft, 0, upperArmLeftRollDeg, 0f, 0f, 1f)
        if (upperArmLeftPitchDeg != 0f) Matrix.rotateM(out.upperArmLeft, 0, upperArmLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.upperArmLeft, out.chest, out.upperArmLeft, scratch)

        Matrix.setIdentityM(out.forearmLeft, 0)
        Matrix.translateM(out.forearmLeft, 0, 0f, -0.24f, 0f)
        if (forearmLeftPitchDeg != 0f) Matrix.rotateM(out.forearmLeft, 0, forearmLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.forearmLeft, out.upperArmLeft, out.forearmLeft, scratch)

        // 5. Upper Arm Right & Forearm Right (shoulder at Chest + (+0.23, 0.30, 0), elbow at -0.24 Y)
        Matrix.setIdentityM(out.upperArmRight, 0)
        Matrix.translateM(out.upperArmRight, 0, 0.23f, 0.30f, 0f)
        if (upperArmRightYawDeg != 0f) Matrix.rotateM(out.upperArmRight, 0, upperArmRightYawDeg, 0f, 1f, 0f)
        if (upperArmRightRollDeg != 0f) Matrix.rotateM(out.upperArmRight, 0, upperArmRightRollDeg, 0f, 0f, 1f)
        if (upperArmRightPitchDeg != 0f) Matrix.rotateM(out.upperArmRight, 0, upperArmRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.upperArmRight, out.chest, out.upperArmRight, scratch)

        Matrix.setIdentityM(out.forearmRight, 0)
        Matrix.translateM(out.forearmRight, 0, 0f, -0.24f, 0f)
        if (forearmRightPitchDeg != 0f) Matrix.rotateM(out.forearmRight, 0, forearmRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.forearmRight, out.upperArmRight, out.forearmRight, scratch)

        // 6. Thighs & Shins (hips at Pelvis + (±0.105, -0.02, 0), knees at -0.36 Y)
        Matrix.setIdentityM(out.thighLeft, 0)
        Matrix.translateM(out.thighLeft, 0, -0.105f, -0.02f, 0f)
        if (thighLeftPitchDeg != 0f) Matrix.rotateM(out.thighLeft, 0, thighLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.thighLeft, out.pelvis, out.thighLeft, scratch)

        Matrix.setIdentityM(out.shinLeft, 0)
        Matrix.translateM(out.shinLeft, 0, 0f, -0.36f, 0f)
        if (shinLeftPitchDeg != 0f) Matrix.rotateM(out.shinLeft, 0, shinLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.shinLeft, out.thighLeft, out.shinLeft, scratch)

        Matrix.setIdentityM(out.thighRight, 0)
        Matrix.translateM(out.thighRight, 0, 0.105f, -0.02f, 0f)
        if (thighRightPitchDeg != 0f) Matrix.rotateM(out.thighRight, 0, thighRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.thighRight, out.pelvis, out.thighRight, scratch)

        Matrix.setIdentityM(out.shinRight, 0)
        Matrix.translateM(out.shinRight, 0, 0f, -0.36f, 0f)
        if (shinRightPitchDeg != 0f) Matrix.rotateM(out.shinRight, 0, shinRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.shinRight, out.thighRight, out.shinRight, scratch)

        // 7. Weapon root attached to chest space
        Matrix.setIdentityM(out.weapon, 0)
        Matrix.translateM(out.weapon, 0, weaponOffsetX, weaponOffsetY, weaponOffsetZ)
        if (weaponYawDeg != 0f) Matrix.rotateM(out.weapon, 0, weaponYawDeg, 0f, 1f, 0f)
        if (weaponPitchDeg != 0f) Matrix.rotateM(out.weapon, 0, weaponPitchDeg, 1f, 0f, 0f)
        if (weaponRollDeg != 0f) Matrix.rotateM(out.weapon, 0, weaponRollDeg, 0f, 0f, 1f)
        mulInPlace(out.weapon, out.chest, out.weapon, scratch)

        return out
    }

    private fun mulInPlace(dest: FloatArray, lhs: FloatArray, rhs: FloatArray, scratch: FloatArray) {
        Matrix.multiplyMM(scratch, 0, lhs, 0, rhs, 0)
        System.arraycopy(scratch, 0, dest, 0, 16)
    }
}

