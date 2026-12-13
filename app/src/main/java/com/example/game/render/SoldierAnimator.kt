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
    val weapon: FloatArray = FloatArray(16)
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
        // 15. Death Collapse Animation (body stays fallen on battlefield!)
        if (!alive) {
            val t = (deathAnimTimer / 0.65f).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - t) * (1f - t)
            val kneeBuckle = sin(t * PI.toFloat()).coerceAtLeast(0f)
            val dir = if (deathRollDir >= 0f) 1f else -1f
            return SoldierPose(
                pelvisY = 0.72f - 0.57f * easeOut - 0.08f * kneeBuckle,
                pelvisPitchDeg = -84f * easeOut,
                pelvisRollDeg = dir * 18f * easeOut,
                pelvisZ = -0.25f * easeOut,
                chestPitchDeg = -6f * easeOut,
                chestYawDeg = dir * 10f * easeOut,
                chestRollDeg = dir * 8f * easeOut,
                headPitchDeg = -18f * easeOut,
                headYawDeg = -dir * 16f * easeOut,
                thighLeftPitchDeg = -28f * kneeBuckle + 6f * easeOut,
                shinLeftPitchDeg = 68f * kneeBuckle + 12f * easeOut,
                thighRightPitchDeg = -20f * kneeBuckle - 8f * easeOut,
                shinRightPitchDeg = 55f * kneeBuckle + 8f * easeOut,
                upperArmLeftPitchDeg = -25f * easeOut,
                upperArmLeftRollDeg = -42f * easeOut,
                upperArmLeftYawDeg = -18f * easeOut,
                forearmLeftPitchDeg = -24f * easeOut,
                upperArmRightPitchDeg = -18f * easeOut,
                upperArmRightRollDeg = 46f * easeOut,
                upperArmRightYawDeg = 22f * easeOut,
                forearmRightPitchDeg = -32f * easeOut,
                weaponOffsetX = 0.34f * easeOut,
                weaponOffsetY = -0.18f * easeOut,
                weaponOffsetZ = 0.22f,
                weaponPitchDeg = 18f * easeOut,
                weaponYawDeg = dir * 48f * easeOut,
                weaponRollDeg = 82f * easeOut
            )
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

        // Pelvis base height (crouch bends knees cleanly so boots stay at ground Y=0!)
        val standHipY = 0.72f - abs(leftSwing) * 0.025f * moveWeight.coerceAtMost(1f) - landWave * 0.14f + jumpFactor * 0.05f
        val crouchHipY = 0.46f - abs(leftSwing) * 0.02f * moveWeight.coerceAtMost(1f)
        val proneHipY = 0.15f + (if (isDowned) 0.02f else 0f)
        val pelvisY = (standHipY * (1f - crouchOnly) + crouchHipY * crouchOnly) * (1f - proneBlend) + proneHipY * proneBlend + breathOffset * 0.4f

        val pelvisPitch = (crouchOnly * 16f + sprintBlend * 8f + landWave * 12f) * (1f - proneBlend) + 84f * proneBlend

        // 14. Hit reaction flinch
        val hitFlinch = if (hitFlashTimer > 0f) sin(((hitFlashTimer / 0.25f).coerceIn(0f, 1f)) * PI.toFloat()) else 0f

        // Spine / chest pitch & counter-twist
        val aimTilt = (pitchDeg * 0.38f).coerceIn(-20f, 20f)
        val chestPitch = (crouchOnly * 14f + sprintBlend * 12f + landWave * 10f) * (1f - proneBlend) +
            (-26f * proneBlend) + aimTilt * (1f - proneBlend * 0.6f) - hitFlinch * 14f
        val chestYaw = -leftSwing * 7f * moveWeight.coerceAtMost(1f) * (1f - adsBlend * 0.65f) * (1f - proneBlend)
        val chestRoll = hitFlinch * 8f

        // Head stabilization & look pitch
        val headPitch = (pitchDeg * 0.48f).coerceIn(-26f, 26f) * (1f - proneBlend) - 48f * proneBlend - hitFlinch * 16f
        val headYaw = -chestYaw * 0.6f + hitFlinch * 9f

        // Anatomical Leg Kinematics (Thigh + Knee/Shin so feet clear ground in swing and bend in crouch)
        fun computeLegAngles(swingSin: Float, isLeft: Boolean): Pair<Float, Float> {
            val strideThigh = -swingSin * strideAmp
            // Knee flexes backward (+deg) during forward swing lift and stays gently bent during push-off
            val swingLiftKnee = (swingSin.coerceAtLeast(0f) * 34f + (-swingSin).coerceAtLeast(0f) * 14f) * moveWeight.coerceAtMost(1.1f)
            val standThigh = strideThigh - jumpFactor * (if (isLeft) 34f else 18f) - landWave * 28f
            val standShin = swingLiftKnee + jumpFactor * (if (isLeft) 58f else 36f) + landWave * 52f

            val crouchThigh = -54f + (-swingSin * 18f * moveWeight.coerceAtMost(1f))
            val crouchShin = 98f + (swingSin.coerceAtLeast(0f) * 16f * moveWeight.coerceAtMost(1f))

            val proneThigh = if (isLeft) -4f else 4f
            val proneShin = 10f + sin(walkPhase + if (isLeft) 0f else 1.5f) * 8f * moveWeight.coerceAtMost(1f)

            val thigh = (standThigh * (1f - crouchOnly) + crouchThigh * crouchOnly) * (1f - proneBlend) + proneThigh * proneBlend
            val shin = (standShin * (1f - crouchOnly) + crouchShin * crouchOnly) * (1f - proneBlend) + proneShin * proneBlend
            return thigh to shin
        }

        val (thighLP, shinLP) = computeLegAngles(leftSwing, true)
        val (thighRP, shinRP) = computeLegAngles(rightSwing, false)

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

        var uArmLP = when {
            isKnife -> -22f + leftSwing * 14f * moveWeight
            isLauncher -> -62f
            isPistol -> -42f - adsBlend * 18f
            else -> -46f - adsBlend * 12f
        }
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
        }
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
                    // Left hand reaches UP over top receiver for top-mounted curved mag
                    uArmLP -= 36f * reach
                    fArmLP -= 24f * reach
                    uArmLYaw += 16f * reach
                }
                WeaponMeshStyle.STEN, WeaponMeshStyle.MG42_BELT -> {
                    // Left hand reaches OUT laterally (-X) to side magwell / belt drum
                    uArmLRoll -= 24f * reach
                    uArmLYaw -= 22f * reach
                    fArmLP += 14f * reach
                }
                else -> {
                    // Standard magwell reach down + bolt rack near end of empty reload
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

        return SoldierPose(
            pelvisY = pelvisY,
            pelvisPitchDeg = pelvisPitch,
            pelvisRollDeg = 0f,
            pelvisZ = 0f,
            chestPitchDeg = chestPitch,
            chestYawDeg = chestYaw,
            chestRollDeg = chestRoll,
            headPitchDeg = headPitch,
            headYawDeg = headYaw,
            thighLeftPitchDeg = thighLP,
            shinLeftPitchDeg = shinLP,
            thighRightPitchDeg = thighRP,
            shinRightPitchDeg = shinRP,
            upperArmLeftPitchDeg = uArmLP,
            upperArmLeftRollDeg = uArmLRoll,
            upperArmLeftYawDeg = uArmLYaw,
            forearmLeftPitchDeg = fArmLP,
            upperArmRightPitchDeg = uArmRP,
            upperArmRightRollDeg = uArmRRoll,
            upperArmRightYawDeg = uArmRYaw,
            forearmRightPitchDeg = fArmRP,
            weaponOffsetX = weaponX,
            weaponOffsetY = weaponY,
            weaponOffsetZ = weaponZ,
            weaponPitchDeg = weaponPitch,
            weaponYawDeg = weaponYaw,
            weaponRollDeg = weaponRoll
        )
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
    ): SoldierBoneMatrices {
        // 1. Pelvis root
        Matrix.setIdentityM(out.pelvis, 0)
        Matrix.translateM(out.pelvis, 0, x, y + pose.pelvisY, z)
        Matrix.rotateM(out.pelvis, 0, yawDeg, 0f, 1f, 0f)
        if (pose.pelvisRollDeg != 0f) Matrix.rotateM(out.pelvis, 0, pose.pelvisRollDeg, 0f, 0f, 1f)
        if (pose.pelvisPitchDeg != 0f) Matrix.rotateM(out.pelvis, 0, pose.pelvisPitchDeg, 1f, 0f, 0f)
        if (pose.pelvisZ != 0f) Matrix.translateM(out.pelvis, 0, 0f, 0f, pose.pelvisZ)

        // 2. Chest (lumbar pivot at Pelvis + (0, 0.10, 0))
        Matrix.setIdentityM(out.chest, 0)
        Matrix.translateM(out.chest, 0, 0f, 0.10f, 0f)
        if (pose.chestYawDeg != 0f) Matrix.rotateM(out.chest, 0, pose.chestYawDeg, 0f, 1f, 0f)
        if (pose.chestRollDeg != 0f) Matrix.rotateM(out.chest, 0, pose.chestRollDeg, 0f, 0f, 1f)
        if (pose.chestPitchDeg != 0f) Matrix.rotateM(out.chest, 0, pose.chestPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.chest, out.pelvis, out.chest)

        // 3. Head & Helmet (neck pivot at Chest + (0, 0.36, 0))
        Matrix.setIdentityM(out.head, 0)
        Matrix.translateM(out.head, 0, 0f, 0.36f, 0f)
        if (pose.headYawDeg != 0f) Matrix.rotateM(out.head, 0, pose.headYawDeg, 0f, 1f, 0f)
        if (pose.headPitchDeg != 0f) Matrix.rotateM(out.head, 0, pose.headPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.head, out.chest, out.head)

        // 4. Upper Arm Left & Forearm Left (shoulder at Chest + (-0.23, 0.30, 0), elbow at -0.24 Y)
        Matrix.setIdentityM(out.upperArmLeft, 0)
        Matrix.translateM(out.upperArmLeft, 0, -0.23f, 0.30f, 0f)
        if (pose.upperArmLeftYawDeg != 0f) Matrix.rotateM(out.upperArmLeft, 0, pose.upperArmLeftYawDeg, 0f, 1f, 0f)
        if (pose.upperArmLeftRollDeg != 0f) Matrix.rotateM(out.upperArmLeft, 0, pose.upperArmLeftRollDeg, 0f, 0f, 1f)
        if (pose.upperArmLeftPitchDeg != 0f) Matrix.rotateM(out.upperArmLeft, 0, pose.upperArmLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.upperArmLeft, out.chest, out.upperArmLeft)

        Matrix.setIdentityM(out.forearmLeft, 0)
        Matrix.translateM(out.forearmLeft, 0, 0f, -0.24f, 0f)
        if (pose.forearmLeftPitchDeg != 0f) Matrix.rotateM(out.forearmLeft, 0, pose.forearmLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.forearmLeft, out.upperArmLeft, out.forearmLeft)

        // 5. Upper Arm Right & Forearm Right (shoulder at Chest + (+0.23, 0.30, 0), elbow at -0.24 Y)
        Matrix.setIdentityM(out.upperArmRight, 0)
        Matrix.translateM(out.upperArmRight, 0, 0.23f, 0.30f, 0f)
        if (pose.upperArmRightYawDeg != 0f) Matrix.rotateM(out.upperArmRight, 0, pose.upperArmRightYawDeg, 0f, 1f, 0f)
        if (pose.upperArmRightRollDeg != 0f) Matrix.rotateM(out.upperArmRight, 0, pose.upperArmRightRollDeg, 0f, 0f, 1f)
        if (pose.upperArmRightPitchDeg != 0f) Matrix.rotateM(out.upperArmRight, 0, pose.upperArmRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.upperArmRight, out.chest, out.upperArmRight)

        Matrix.setIdentityM(out.forearmRight, 0)
        Matrix.translateM(out.forearmRight, 0, 0f, -0.24f, 0f)
        if (pose.forearmRightPitchDeg != 0f) Matrix.rotateM(out.forearmRight, 0, pose.forearmRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.forearmRight, out.upperArmRight, out.forearmRight)

        // 6. Thighs & Shins (hips at Pelvis + (±0.105, -0.02, 0), knees at -0.36 Y)
        Matrix.setIdentityM(out.thighLeft, 0)
        Matrix.translateM(out.thighLeft, 0, -0.105f, -0.02f, 0f)
        if (pose.thighLeftPitchDeg != 0f) Matrix.rotateM(out.thighLeft, 0, pose.thighLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.thighLeft, out.pelvis, out.thighLeft)

        Matrix.setIdentityM(out.shinLeft, 0)
        Matrix.translateM(out.shinLeft, 0, 0f, -0.36f, 0f)
        if (pose.shinLeftPitchDeg != 0f) Matrix.rotateM(out.shinLeft, 0, pose.shinLeftPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.shinLeft, out.thighLeft, out.shinLeft)

        Matrix.setIdentityM(out.thighRight, 0)
        Matrix.translateM(out.thighRight, 0, 0.105f, -0.02f, 0f)
        if (pose.thighRightPitchDeg != 0f) Matrix.rotateM(out.thighRight, 0, pose.thighRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.thighRight, out.pelvis, out.thighRight)

        Matrix.setIdentityM(out.shinRight, 0)
        Matrix.translateM(out.shinRight, 0, 0f, -0.36f, 0f)
        if (pose.shinRightPitchDeg != 0f) Matrix.rotateM(out.shinRight, 0, pose.shinRightPitchDeg, 1f, 0f, 0f)
        mulInPlace(out.shinRight, out.thighRight, out.shinRight)

        // 7. Weapon root attached to chest space
        Matrix.setIdentityM(out.weapon, 0)
        Matrix.translateM(out.weapon, 0, pose.weaponOffsetX, pose.weaponOffsetY, pose.weaponOffsetZ)
        if (pose.weaponYawDeg != 0f) Matrix.rotateM(out.weapon, 0, pose.weaponYawDeg, 0f, 1f, 0f)
        if (pose.weaponPitchDeg != 0f) Matrix.rotateM(out.weapon, 0, pose.weaponPitchDeg, 1f, 0f, 0f)
        if (pose.weaponRollDeg != 0f) Matrix.rotateM(out.weapon, 0, pose.weaponRollDeg, 0f, 0f, 1f)
        mulInPlace(out.weapon, out.chest, out.weapon)

        return out
    }

    private fun mulInPlace(dest: FloatArray, lhs: FloatArray, rhs: FloatArray) {
        val tmp = FloatArray(16)
        Matrix.multiplyMM(tmp, 0, lhs, 0, rhs, 0)
        System.arraycopy(tmp, 0, dest, 0, 16)
    }
}
