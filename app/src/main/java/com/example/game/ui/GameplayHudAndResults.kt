package com.example.game.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.core.AppLanguage
import com.example.game.core.ColorblindMode
import com.example.game.core.CombatClass
import com.example.game.core.GameMode
import com.example.game.core.GameSimulation
import com.example.game.core.HudSnapshot
import com.example.game.core.L10n
import com.example.game.core.PlayerInputState
import com.example.game.core.ProgressionCatalog
import com.example.game.core.SoldierStance
import com.example.game.core.SquadOrder
import com.example.game.core.SquadReinforcement
import com.example.game.render.RenderDiagnostics
import com.example.game.save.GameSettings
import com.example.ui.theme.AlliedCyan
import com.example.ui.theme.AxisCrimson
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.IronBackground
import com.example.ui.theme.IronSurface
import com.example.ui.theme.IronSurfaceVariant
import com.example.ui.theme.SquadEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal data class HudLayoutSpec(
    val fingerPreset: Int,
    val hasClawTopLeftFire: Boolean,
    val hasClawTopRightAds: Boolean,
    val buttonSpacingDp: Float
)

internal fun resolveHudLayout(settings: GameSettings): HudLayoutSpec {
    val preset = settings.fingerLayoutPreset.coerceIn(2, 4)
    val spacing = 8f * settings.hudButtonSpacing.coerceIn(0.6f, 1.6f)
    return HudLayoutSpec(
        fingerPreset = preset,
        hasClawTopLeftFire = preset >= 3,
        hasClawTopRightAds = preset >= 4,
        buttonSpacingDp = spacing
    )
}

internal fun computeJoystickMove(knobX: Float, knobY: Float, radiusPx: Float): Pair<Float, Float> {
    val r = radiusPx.coerceAtLeast(1f)
    val mx = (knobX / r).coerceIn(-1f, 1f)
    val my = (-knobY / r).coerceIn(-1f, 1f)
    return mx to my
}

internal fun hasGyroscopeSensor(context: Context): Boolean {
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
    return sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
}

internal fun applyGyroDelta(
    gx: Float,
    gy: Float,
    dtSec: Float,
    sensitivity: Float,
    input: PlayerInputState
) {
    val dt = dtSec.coerceIn(0.001f, 0.05f)
    val yawRate = if (kotlin.math.abs(gy) > 0.015f) gy else 0f
    val pitchRate = if (kotlin.math.abs(gx) > 0.015f) gx else 0f
    if (yawRate == 0f && pitchRate == 0f) return
    val scale = dt * 115f * sensitivity.coerceIn(0.2f, 3.0f)
    input.lookDeltaX += -yawRate * scale
    input.lookDeltaY += -pitchRate * scale
}

@Composable
fun InGameHudOverlay(
    sim: GameSimulation,
    hud: HudSnapshot,
    settings: GameSettings,
    diagnostics: RenderDiagnostics,
    thirdPerson: Boolean,
    onToggleThirdPerson: () -> Unit,
    onChangeClass: (CombatClass) -> Unit,
    onIssueSquadOrder: (SquadOrder) -> Unit,
    onCallReinforcement: (SquadReinforcement) -> Unit,
    onVibrate: () -> Unit,
    onQuitMatch: () -> Unit
) {
    val lang = settings.language
    val context = LocalContext.current
    var showPauseMenu by remember { mutableStateOf(false) }
    var showSquadPanel by remember { mutableStateOf(false) }
    var showTacticalMap by remember { mutableStateOf(false) }
    var joyKnobX by remember { mutableFloatStateOf(0f) }
    var joyKnobY by remember { mutableFloatStateOf(0f) }
    var floatBaseX by remember { mutableFloatStateOf(0f) }
    var floatBaseY by remember { mutableFloatStateOf(0f) }

    val layoutSpec = remember(settings.fingerLayoutPreset, settings.hudButtonSpacing) {
        resolveHudLayout(settings)
    }
    val btnGap = layoutSpec.buttonSpacingDp.dp
    val hudAlpha = if (settings.highContrastHud) (settings.hudOpacity + 0.16f).coerceAtMost(1f) else settings.hudOpacity

    val allyColor = when (settings.colorblindMode) {
        ColorblindMode.NONE -> AlliedCyan
        ColorblindMode.DEUTERANOPIA -> Color(0xFF4FB3FF)
        ColorblindMode.PROTANOPIA -> Color(0xFF56C2FF)
        ColorblindMode.TRITANOPIA -> Color(0xFF3CD4B5)
    }
    val enemyColor = when (settings.colorblindMode) {
        ColorblindMode.NONE -> AxisCrimson
        ColorblindMode.DEUTERANOPIA -> Color(0xFFE69F00)
        ColorblindMode.PROTANOPIA -> Color(0xFFF0C419)
        ColorblindMode.TRITANOPIA -> Color(0xFFFF5E7E)
    }

    val hudOffsets = remember(settings.hudOffsetsJson) { parseHudOffsets(settings.hudOffsetsJson) }

    LaunchedEffect(sim, showPauseMenu) {
        sim.isPaused = showPauseMenu
    }
    DisposableEffect(sim) {
        onDispose { sim.isPaused = false }
    }
    DisposableEffect(context, sim, settings.gyroEnabled, showPauseMenu) {
        val sm = if (settings.gyroEnabled && !showPauseMenu) {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } else null
        val gyro = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        var lastTs = 0L
        val listener = if (sm != null && gyro != null) {
            object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val ts = event.timestamp
                    if (lastTs != 0L) {
                        val dtSec = (ts - lastTs) / 1_000_000_000f
                        applyGyroDelta(event.values[0], event.values[1], dtSec, settings.lookSensitivity, sim.input)
                    }
                    lastTs = ts
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }.also { l ->
                sm.registerListener(l, gyro, SensorManager.SENSOR_DELAY_GAME)
            }
        } else null
        onDispose {
            if (listener != null) sm?.unregisterListener(listener)
        }
    }

    BackHandler { showPauseMenu = !showPauseMenu }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // 1. Damage / Suppression Vignette
        if (hud.damageFlashTimer > 0f || hud.suppression > 0.1f) {
            val alpha = maxOf(hud.damageFlashTimer * 0.8f, hud.suppression * 0.35f).coerceAtMost(0.45f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border((14 * alpha + 4).dp, AxisCrimson.copy(alpha = alpha))
            )
        }

        // 2. Fullscreen Right-Half Touch Look Pad (behind buttons)
        Box(
            modifier = Modifier
                .align(if (settings.leftHandedMode) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxWidth(0.55f)
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        sim.input.lookDeltaX += drag.x
                        sim.input.lookDeltaY += drag.y
                    }
                }
        )

        // 3. Center Spread-Aware Crosshair & Critical Hitmarkers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val stanceTight = when (hud.stance) {
                SoldierStance.PRONE -> -4f
                SoldierStance.CROUCH -> -2f
                else -> 0f
            }
            val suppExpand = hud.suppression * 14f
            val spreadGap = (if (hud.isAds) 6f else (18f + stanceTight + suppExpand)).coerceIn(5f, 34f)
            val arm = if (hud.isAds) 10f else 13f
            if (hud.activeVehicle != null || !hud.isAds) {
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx - spreadGap - arm, cy), Offset(cx - spreadGap, cy), 2.5f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx + spreadGap, cy), Offset(cx + spreadGap + arm, cy), 2.5f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy - spreadGap - arm), Offset(cx, cy - spreadGap), 2.5f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy + spreadGap), Offset(cx, cy + spreadGap + arm), 2.5f)
            } else {
                drawCircle(Color.White.copy(alpha = 0.75f), radius = 2.2f, center = Offset(cx, cy))
            }

            if (hud.hitmarkerTimer > 0f) {
                val hmColor = when {
                    hud.hitmarkerKill -> enemyColor
                    hud.hitmarkerHeadshot -> BrassAmber
                    hud.hitmarkerArmor -> AlliedCyan
                    else -> Color.White
                }
                val d1 = 8f; val d2 = if (hud.hitmarkerHeadshot || hud.hitmarkerKill) 23f else 19f
                val stroke = if (hud.hitmarkerHeadshot || hud.hitmarkerKill) 4f else 3.2f
                drawLine(hmColor, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), stroke)
                drawLine(hmColor, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), stroke)
                drawLine(hmColor, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), stroke)
                drawLine(hmColor, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), stroke)
                if (hud.hitmarkerHeadshot) {
                    val hd = 13f
                    drawLine(hmColor, Offset(cx, cy - hd), Offset(cx + hd, cy), 2f)
                    drawLine(hmColor, Offset(cx + hd, cy), Offset(cx, cy + hd), 2f)
                    drawLine(hmColor, Offset(cx, cy + hd), Offset(cx - hd, cy), 2f)
                    drawLine(hmColor, Offset(cx - hd, cy), Offset(cx, cy - hd), 2f)
                }
            }
        }

        // 4. Safe-Area Overlaid HUD Controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(10.dp)
        ) {
            // TOP-LEFT: Tactical Minimap + Squad Status
            Column(modifier = Modifier.align(Alignment.TopStart), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TacticalMinimap(
                    hud = hud,
                    allyColor = allyColor,
                    enemyColor = enemyColor,
                    modifier = Modifier
                        .size(96.dp)
                        .clickable { showTacticalMap = !showTacticalMap }
                        .testTag("hud_minimap_button")
                )
                hud.squadMembers.take(4).forEach { member ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(IronBackground.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (member.isDowned) BrassAmber else if (member.alive) SquadEmerald else AxisCrimson))
                        Text(member.name, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }

            // TOP-CENTER: Compass, Tickets, Timer, Objectives & Active Capture Progress
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TacticalCompassStrip(yawDeg = hud.yawDeg)

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(IronBackground.copy(alpha = 0.72f))
                        .border(1.dp, BorderSteel, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${hud.alliesTickets}", style = MaterialTheme.typography.titleMedium, color = allyColor, fontWeight = FontWeight.Bold)
                    val mins = hud.remainingTimeSec / 60
                    val secs = hud.remainingTimeSec % 60
                    Text("%02d:%02d".format(mins, secs), style = MaterialTheme.typography.labelMedium, color = BrassAmber)
                    Text("${hud.axisTickets}", style = MaterialTheme.typography.titleMedium, color = enemyColor, fontWeight = FontWeight.Bold)
                }

                // Objective Flags A B C D
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    hud.objectives.filter { it.activeInSector }.forEach { obj ->
                        val bg = when (obj.ownerTeam) {
                            0 -> allyColor.copy(alpha = 0.75f)
                            1 -> enemyColor.copy(alpha = 0.75f)
                            else -> IronSurface.copy(alpha = 0.78f)
                        }
                        val isActiveHere = obj.code == hud.activeObjectiveCode
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(bg)
                                .border(if (isActiveHere) 2.dp else 1.dp, if (isActiveHere) BrassAmber else Color.White.copy(alpha = 0.45f), RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(obj.code, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }

                // Active Objective Capture Progress Bar
                val capCode = hud.activeObjectiveCode
                if (capCode != null) {
                    val prog = ((hud.activeObjectiveProgress + 1f) * 0.5f).coerceIn(0f, 1f)
                    val capPct = (kotlin.math.abs(hud.activeObjectiveProgress) * 100f).roundToInt().coerceIn(0, 100)
                    val capColor = if (hud.activeObjectiveProgress >= 0f) allyColor else enemyColor
                    Column(
                        modifier = Modifier
                            .width(154.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(IronBackground.copy(alpha = 0.76f))
                            .border(1.dp, BorderSteel, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("hud_capture_progress"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val capLabel = if (hud.activeObjectiveOwner == 0 && hud.activeObjectiveProgress >= 0.99f) {
                            L10n.t(lang, "SECTOR $capCode ASEGURADO", "SECTOR $capCode SECURED")
                        } else {
                            L10n.t(lang, "OBJETIVO $capCode · $capPct%", "OBJECTIVE $capCode · $capPct%")
                        }
                        Text(capLabel, style = MaterialTheme.typography.labelSmall, color = capColor)
                        LinearProgressIndicator(
                            progress = { prog },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = capColor,
                            trackColor = IronSurfaceVariant
                        )
                    }
                }

                // Firestorm Ring Warning (Final Stand / Survival)
                if (hud.mode == GameMode.FINAL_STAND || hud.mode == GameMode.SURVIVAL) {
                    val distFromCenter = sqrt(hud.playerPos.x * hud.playerPos.x + hud.playerPos.z * hud.playerPos.z)
                    if (distFromCenter > hud.ringRadius - 6f) {
                        val outside = distFromCenter > hud.ringRadius
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background((if (outside) AxisCrimson else BrassAmber).copy(alpha = 0.90f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                .testTag("hud_fire_ring_warning")
                        ) {
                            Text(
                                if (outside) L10n.t(lang, "¡FUERA DE ZONA SEGURA!", "OUTSIDE SAFE ZONE!")
                                else L10n.t(lang, "ANILLO DE FUEGO CERCANO", "FIRE RING CLOSING"),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (outside) TextPrimary else IronBackground,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Radio Alert Banner (gated by subtitlesEnabled)
                val alert = L10n.t(lang, hud.radioAlertEs ?: "", hud.radioAlertEn ?: "")
                if (settings.subtitlesEnabled && alert.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(BrassAmber.copy(alpha = 0.85f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .testTag("hud_radio_subtitle")
                    ) {
                        Text(alert, style = MaterialTheme.typography.labelSmall, color = IronBackground)
                    }
                }
            }

            // TOP-RIGHT: Tactical Map/Scoreboard, Camera Toggle, Pause, Kill Feed, Optional Performance Diagnostics
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    HudPillButton(
                        label = L10n.t(lang, "MARCAR", "PING"),
                        active = false,
                        opacity = hudAlpha,
                        modifier = Modifier.testTag("hud_spot_ping_button")
                    ) { sim.input.pingPressed = true }
                    IconButton(
                        onClick = { showTacticalMap = !showTacticalMap },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(IronSurface.copy(alpha = 0.75f)).testTag("hud_scoreboard_button")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = L10n.t(lang, "Mapa Táctico", "Tactical Map"), tint = if (showTacticalMap) BrassAmber else TextPrimary)
                    }
                    IconButton(
                        onClick = onToggleThirdPerson,
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(IronSurface.copy(alpha = 0.75f)).testTag("hud_camera_toggle")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Toggle Camera", tint = if (thirdPerson) BrassAmber else TextPrimary)
                    }
                    IconButton(
                        onClick = { showPauseMenu = true },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(IronSurface.copy(alpha = 0.75f)).testTag("hud_pause_button")
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause", tint = BrassAmber)
                    }
                }
                if (hud.playerKillstreak >= 2) {
                    Text(
                        "${L10n.t(lang, "RACHA", "STREAK")} x${hud.playerKillstreak}",
                        style = MaterialTheme.typography.labelSmall,
                        color = IronBackground,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(BrassAmber)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("hud_killstreak_badge")
                    )
                }
                if (settings.showPerformanceOverlay) {
                    Text(
                        "${diagnostics.fps} FPS · ${"%.1f".format(diagnostics.frameTimeMs)}ms · ${diagnostics.usedRamMb}MB · x${"%.2f".format(diagnostics.activeRenderScale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SquadEmerald,
                        modifier = Modifier.background(IronBackground.copy(alpha = 0.7f)).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                hud.killFeed.take(3).forEach { kf ->
                    Text(
                        "${kf.killerName} [${kf.weaponName}] ${kf.victimName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (kf.killerTeam == 0) allyColor else enemyColor,
                        modifier = Modifier.background(IronBackground.copy(alpha = 0.55f)).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // CENTER-BOTTOM: Health, Weapon Ammo, Vehicle Bar & Contextual Action Prompt
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val prompt = L10n.t(lang, hud.contextPromptEs ?: "", hud.contextPromptEn ?: "")
                if (prompt.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HudHoldButton(
                            label = prompt,
                            color = BrassAmber,
                            onTap = { sim.input.interactPressed = true },
                            onHold = { held ->
                                sim.input.reviveHeld = held
                                sim.input.buildHeld = held
                                sim.input.repairHeld = held
                            }
                        )
                    }
                }

                // Weapon / Vehicle HUD Status Bar
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(IronBackground.copy(alpha = 0.78f))
                        .border(1.dp, BorderSteel, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.width(96.dp)) {
                        Text("HP ${hud.playerHp.toInt()}", style = MaterialTheme.typography.labelSmall, color = if (hud.playerHp < 35f) AxisCrimson else SquadEmerald)
                        LinearProgressIndicator(
                            progress = { (hud.playerHp / hud.playerMaxHp).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp),
                            color = if (hud.playerHp < 35f) AxisCrimson else SquadEmerald,
                            trackColor = IronSurfaceVariant
                        )
                    }
                    if (hud.activeVehicle != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(hud.activeVehicle.name, style = MaterialTheme.typography.labelMedium, color = BrassAmber)
                            Text("HP ${hud.vehicleHp.toInt()} · AMMO ${hud.vehicleAmmo}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            if (hud.activeVehicle.category.isPlane()) {
                                Text(
                                    "ALT ${hud.vehicleAltitudeM}m · ${hud.vehicleSpeedKmh} km/h",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AlliedCyan,
                                    modifier = Modifier.testTag("hud_plane_telemetry")
                                )
                            }
                            if (hud.vehicleEngineDamaged || hud.vehicleTrackDamaged || hud.vehicleTurretDamaged || hud.vehicleOnFire) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.testTag("hud_vehicle_damage_badges")) {
                                    if (hud.vehicleOnFire) Text(L10n.t(lang, "FUEGO", "FIRE"), style = MaterialTheme.typography.labelSmall, color = AxisCrimson, fontWeight = FontWeight.Bold)
                                    if (hud.vehicleEngineDamaged) Text(L10n.t(lang, "MOTOR", "ENGINE"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                                    if (hud.vehicleTrackDamaged) Text(L10n.t(lang, "ORUGAS", "TRACKS"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                                    if (hud.vehicleTurretDamaged) Text(L10n.t(lang, "TORRETA", "TURRET"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                                }
                            }
                        }
                    } else {
                        Column {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("[${hud.activeSlot + 1}] ${hud.weaponName}", style = MaterialTheme.typography.labelMedium, color = BrassAmber)
                                if (hud.isBipodMounted) {
                                    Text(
                                        L10n.t(lang, "BÍPODE", "BIPOD"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = IronBackground,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(SquadEmerald)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                            .testTag("hud_bipod_badge")
                                    )
                                }
                            }
                            Text(
                                if (hud.isReloading) L10n.t(lang, "RECARGANDO...", "RELOADING...")
                                else "${hud.magAmmo} / ${hud.reserveAmmo} · ${hud.combatClass.title(lang).uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // CLAW PRESET TRIGGERS (3-Finger / 4-Finger Ergonomic Clusters)
            if (layoutSpec.hasClawTopLeftFire) {
                val clawAlign = if (settings.leftHandedMode) Alignment.CenterEnd else Alignment.CenterStart
                Box(
                    modifier = Modifier
                        .align(clawAlign)
                        .offset(y = (-24).dp)
                        .size((62 * settings.hudScale).dp)
                        .clip(CircleShape)
                        .background(BrassAmber.copy(alpha = hudAlpha * 0.80f))
                        .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    sim.input.firing = true
                                    onVibrate()
                                    tryAwaitRelease()
                                    sim.input.firing = false
                                }
                            )
                        }
                        .testTag("hud_claw_fire_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(L10n.t(lang, "FUEGO", "FIRE"), style = MaterialTheme.typography.labelSmall, color = IronBackground, fontWeight = FontWeight.Bold)
                }
            }
            if (layoutSpec.hasClawTopRightAds && hud.activeVehicle == null) {
                val adsAlign = if (settings.leftHandedMode) Alignment.CenterStart else Alignment.CenterEnd
                Column(
                    modifier = Modifier
                        .align(adsAlign)
                        .offset(y = (-24).dp),
                    verticalArrangement = Arrangement.spacedBy(btnGap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HudPillButton(
                        if (hud.isAds) "ADS ON" else "MIRA",
                        hud.isAds,
                        hudAlpha,
                        modifier = Modifier.testTag("hud_claw_ads_button")
                    ) { sim.input.adsHeld = !sim.input.adsHeld }
                    HudPillButton(
                        if (hud.stance == SoldierStance.CROUCH) "AGACH" else "PIE",
                        hud.stance == SoldierStance.CROUCH,
                        hudAlpha
                    ) { sim.input.crouchToggled = true }
                }
            }

            // LEFT SIDE: Virtual Joystick + Stance + Squad Radio
            Column(
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.BottomEnd else Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(btnGap),
                horizontalAlignment = Alignment.Start
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(btnGap)) {
                    HudPillButton("SPRINT", sim.input.sprintHeld, hudAlpha) { sim.input.sprintHeld = !sim.input.sprintHeld }
                    HudPillButton(
                        if (hud.stance == SoldierStance.CROUCH) "AGACH" else "PIE",
                        hud.stance == SoldierStance.CROUCH,
                        hudAlpha
                    ) { sim.input.crouchToggled = true }
                    HudPillButton("TUMB", hud.stance == SoldierStance.PRONE, hudAlpha) { sim.input.proneToggled = true }
                    if (hud.activeVehicle == null) {
                        HudPillButton(
                            "◀",
                            hud.leanAmount < -0.3f,
                            hudAlpha,
                            modifier = Modifier.testTag("hud_lean_left")
                        ) { sim.input.leanDir = if (sim.input.leanDir < -0.5f) 0f else -1f }
                        HudPillButton(
                            "▶",
                            hud.leanAmount > 0.3f,
                            hudAlpha,
                            modifier = Modifier.testTag("hud_lean_right")
                        ) { sim.input.leanDir = if (sim.input.leanDir > 0.5f) 0f else 1f }
                    }
                    IconButton(
                        onClick = { showSquadPanel = !showSquadPanel },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(IronSurface.copy(alpha = hudAlpha)).testTag("hud_squad_button")
                    ) {
                        Icon(Icons.Default.Radio, contentDescription = "Squad Orders", tint = BrassAmber)
                    }
                }

                // Virtual Joystick Circle (Supports both Floating Anchor & Fixed Anchor)
                val joyRadiusPx = 95f
                val joyDiameterDp = (118 * settings.hudScale).dp
                Box(
                    modifier = Modifier
                        .offset { IntOffset(hudOffsets.joyX.roundToInt(), hudOffsets.joyY.roundToInt()) }
                        .size(width = (152 * settings.hudScale).dp, height = (134 * settings.hudScale).dp)
                        .pointerInput(settings.floatingJoystick) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                if (settings.floatingJoystick) {
                                    floatBaseX = (down.position.x - cx).coerceIn(-46f, 46f)
                                    floatBaseY = (down.position.y - cy).coerceIn(-36f, 36f)
                                    joyKnobX = 0f
                                    joyKnobY = 0f
                                } else {
                                    floatBaseX = 0f
                                    floatBaseY = 0f
                                    val dx = down.position.x - cx
                                    val dy = down.position.y - cy
                                    val dist = sqrt(dx * dx + dy * dy)
                                    if (dist > joyRadiusPx) {
                                        joyKnobX = (dx / dist) * joyRadiusPx
                                        joyKnobY = (dy / dist) * joyRadiusPx
                                    } else {
                                        joyKnobX = dx
                                        joyKnobY = dy
                                    }
                                    val (mx, my) = computeJoystickMove(joyKnobX, joyKnobY, joyRadiusPx)
                                    sim.input.moveX = mx
                                    sim.input.moveY = my
                                }
                                drag(down.id) { change ->
                                    val delta = change.positionChange()
                                    change.consume()
                                    val nx = joyKnobX + delta.x
                                    val ny = joyKnobY + delta.y
                                    val dist = sqrt(nx * nx + ny * ny)
                                    if (dist > joyRadiusPx) {
                                        joyKnobX = (nx / dist) * joyRadiusPx
                                        joyKnobY = (ny / dist) * joyRadiusPx
                                    } else {
                                        joyKnobX = nx
                                        joyKnobY = ny
                                    }
                                    val (mx, my) = computeJoystickMove(joyKnobX, joyKnobY, joyRadiusPx)
                                    sim.input.moveX = mx
                                    sim.input.moveY = my
                                }
                                floatBaseX = 0f
                                floatBaseY = 0f
                                joyKnobX = 0f
                                joyKnobY = 0f
                                sim.input.moveX = 0f
                                sim.input.moveY = 0f
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(floatBaseX.roundToInt(), floatBaseY.roundToInt()) }
                            .size(joyDiameterDp)
                            .clip(CircleShape)
                            .background(IronBackground.copy(alpha = hudAlpha * 0.45f))
                            .border(2.dp, allyColor.copy(alpha = hudAlpha), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(joyKnobX.roundToInt(), joyKnobY.roundToInt()) }
                                .size((44 * settings.hudScale).dp)
                                .clip(CircleShape)
                                .background(allyColor.copy(alpha = hudAlpha * 0.85f))
                        )
                    }
                }
            }

            // RIGHT SIDE: Fire, ADS, Reload, Jump, Grenade, Gadget, Switch Weapon / Seat
            Column(
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(btnGap)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(btnGap)) {
                    if (hud.activeVehicle != null) {
                        if (hud.activeVehicle.category.isPlane()) {
                            HudHoldButton(L10n.t(lang, "SUBIR", "CLIMB"), AlliedCyan, onTap = {}, onHold = { held -> sim.input.pitchInput = if (held) 1f else 0f })
                            HudHoldButton(L10n.t(lang, "BAJAR", "DIVE"), AlliedCyan, onTap = {}, onHold = { held -> sim.input.pitchInput = if (held) -1f else 0f })
                            HudPillButton("BOMBA", false, hudAlpha) { sim.input.grenadePressed = true }
                            HudPillButton("TURBO", sim.input.throttle > 0.5f, hudAlpha) {
                                sim.input.throttle = if (sim.input.throttle > 0.5f) 0f else 1f
                            }
                        }
                        HudIconAction(Icons.Default.SwapHoriz, "Seat", hudAlpha) { sim.input.switchSeatPressed = true }
                        HudIconAction(Icons.Default.DirectionsCar, "Exit", hudAlpha) { sim.input.interactPressed = true }
                    } else {
                        HudPillButton("GRN(${hud.grenades})", false, hudAlpha) { sim.input.grenadePressed = true }
                        HudPillButton("SMOKE(${hud.smokeGrenades})", false, hudAlpha) { sim.input.smokePressed = true }
                        HudPillButton(
                            "GADGET(${hud.gadgetCharges})",
                            false,
                            if (hud.gadgetCharges > 0) hudAlpha else hudAlpha * 0.45f,
                            modifier = Modifier.testTag("hud_gadget_button")
                        ) { sim.input.gadgetPressed = true }
                        HudIconAction(Icons.Default.SwapHoriz, "Switch", hudAlpha) { sim.input.switchWeaponPressed = true }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(btnGap), verticalAlignment = Alignment.CenterVertically) {
                    if (hud.activeVehicle == null) {
                        HudPillButton(L10n.t(lang, "SALTAR", "JUMP"), false, hudAlpha) { sim.input.jumpPressed = true }
                        HudIconAction(Icons.Default.Refresh, "Reload", hudAlpha) { sim.input.reloadPressed = true }
                        HudPillButton(
                            if (hud.isAds) "ADS ON" else "MIRA",
                            hud.isAds,
                            hudAlpha
                        ) { sim.input.adsHeld = !sim.input.adsHeld }
                    }

                    // Primary Fire Trigger
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(hudOffsets.fireX.roundToInt(), hudOffsets.fireY.roundToInt()) }
                            .size((76 * settings.hudScale).dp)
                            .clip(CircleShape)
                            .background(BrassAmber.copy(alpha = hudAlpha * 0.82f))
                            .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        sim.input.firing = true
                                        onVibrate()
                                        tryAwaitRelease()
                                        sim.input.firing = false
                                    }
                                )
                            }
                            .testTag("hud_fire_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(L10n.t(lang, "FUEGO", "FIRE"), style = MaterialTheme.typography.labelMedium, color = IronBackground, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Squad Orders & Reinforcements Popup
            if (showSquadPanel) {
                Card(
                    modifier = Modifier.align(Alignment.CenterStart).width(250.dp),
                    colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.94f))
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${L10n.t(lang, "ESCUADRA", "SQUAD")} · ${hud.squadPoints} PTS", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(SquadOrder.ATTACK, SquadOrder.DEFEND, SquadOrder.REGROUP, SquadOrder.HOLD).forEach { ord ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (hud.currentSquadOrder == ord) BrassAmber else IronSurfaceVariant)
                                        .clickable { onIssueSquadOrder(ord); showSquadPanel = false }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text(ord.name.take(4), style = MaterialTheme.typography.labelSmall, color = if (hud.currentSquadOrder == ord) IronBackground else TextPrimary) }
                            }
                        }
                        Text(L10n.t(lang, "REFUERZOS DE ESCUADRA", "SQUAD REINFORCEMENTS"), style = MaterialTheme.typography.labelSmall, color = AlliedCyan)
                        SquadReinforcement.entries.forEach { r ->
                            val canAfford = hud.squadPoints >= r.cost
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (canAfford) SquadEmerald.copy(alpha = 0.22f) else IronSurfaceVariant)
                                    .clickable(enabled = canAfford) { onCallReinforcement(r); showSquadPanel = false }
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(r.label(lang), style = MaterialTheme.typography.labelSmall, color = if (canAfford) TextPrimary else TextSecondary)
                                Text("${r.cost}", style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                            }
                        }
                    }
                }
            }

            // Downed / Respawn Overlay
            if (hud.isDowned) {
                Card(
                    modifier = Modifier.align(Alignment.Center),
                    colors = CardDefaults.cardColors(containerColor = IronBackground.copy(alpha = 0.88f))
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MedicalServices, contentDescription = null, tint = AxisCrimson, modifier = Modifier.size(36.dp))
                        Text(L10n.t(lang, "HERIDO — SOLICITANDO MÉDICO", "DOWNED — CALLING FOR MEDIC"), style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                        Text("${hud.downedTimerSec.toInt()}s", style = MaterialTheme.typography.displayMedium, color = AxisCrimson)
                    }
                }
            } else if (hud.isDead) {
                Card(
                    modifier = Modifier.align(Alignment.Center),
                    colors = CardDefaults.cardColors(containerColor = IronBackground.copy(alpha = 0.90f))
                ) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(L10n.t(lang, "REAPARECIENDO EN ${hud.respawnTimerSec.toInt() + 1}s", "REDEPLOYING IN ${hud.respawnTimerSec.toInt() + 1}s"), style = MaterialTheme.typography.titleLarge, color = BrassAmber)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CombatClass.entries.forEach { c ->
                                val sel = c == hud.combatClass
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (sel) BrassAmber else IronSurfaceVariant)
                                        .clickable { onChangeClass(c) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) { Text(c.title(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary) }
                            }
                        }
                    }
                }
            }

            // Tactical Overview Map & Live Scoreboard Modal
            if (showTacticalMap && !showPauseMenu) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(IronBackground.copy(alpha = 0.86f))
                        .clickable { showTacticalMap = false },
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = IronSurface),
                        modifier = Modifier
                            .widthIn(max = 700.dp)
                            .fillMaxWidth(0.94f)
                            .border(1.dp, BorderSteel, RoundedCornerShape(10.dp))
                            .clickable(enabled = false) {}
                            .testTag("tactical_map_dialog")
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("${hud.mode.title(lang).uppercase()} · ${L10n.t(lang, "MAPA Y MARCADOR", "TACTICAL MAP & SCOREBOARD")}", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                                    Text(hud.mode.desc(lang), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                IconButton(onClick = { showTacticalMap = false }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = L10n.t(lang, "Cerrar", "Close"), tint = BrassAmber)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TacticalMinimap(
                                    hud = hud,
                                    allyColor = allyColor,
                                    enemyColor = enemyColor,
                                    modifier = Modifier.size(180.dp)
                                )
                                LazyColumn(
                                    modifier = Modifier.weight(1f).height(180.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    item {
                                        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(L10n.t(lang, "SOLDADO", "SOLDIER"), style = MaterialTheme.typography.labelSmall, color = BrassAmber, modifier = Modifier.weight(1f))
                                            Text("K/D/A", style = MaterialTheme.typography.labelSmall, color = BrassAmber, modifier = Modifier.width(64.dp))
                                            Text("PTS", style = MaterialTheme.typography.labelSmall, color = BrassAmber, modifier = Modifier.width(42.dp))
                                        }
                                    }
                                    items(hud.scoreboard) { row ->
                                        val rowColor = if (row.team == 0) allyColor else enemyColor
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(if (row.isPlayer) BrassAmber.copy(alpha = 0.22f) else IronSurfaceVariant)
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                row.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (row.isPlayer) BrassAmber else rowColor,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text("${row.kills}/${row.deaths}/${row.assists}", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(64.dp))
                                            Text("${row.score}", style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(42.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pause & Class Switch Dialog
            if (showPauseMenu) {
                Box(
                    modifier = Modifier.fillMaxSize().background(IronBackground.copy(alpha = 0.82f)),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = IronSurface),
                        modifier = Modifier.width(340.dp).border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(L10n.t(lang, "PAUSA TÁCTICA", "TACTICAL PAUSE"), style = MaterialTheme.typography.headlineMedium, color = BrassAmber)
                            Text("K: ${hud.playerKills} · D: ${hud.playerDeaths} · A: ${hud.playerAssists} · CAP: ${hud.playerCaptures} · PTS: ${hud.playerScore}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Text(L10n.t(lang, "CAMBIAR DE CLASE", "SWITCH COMBAT CLASS"), style = MaterialTheme.typography.labelSmall, color = AlliedCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CombatClass.entries.forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (c == hud.combatClass) BrassAmber else IronSurfaceVariant)
                                            .clickable { onChangeClass(c) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) { Text(c.title(lang).take(5), style = MaterialTheme.typography.labelSmall, color = if (c == hud.combatClass) IronBackground else TextPrimary) }
                                }
                            }
                            Button(
                                onClick = { showPauseMenu = false },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = SquadEmerald, contentColor = IronBackground)
                            ) { Text(L10n.t(lang, "REANUDAR COMBATE", "RESUME BATTLE")) }
                            Button(
                                onClick = onQuitMatch,
                                modifier = Modifier.fillMaxWidth().testTag("quit_match_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = AxisCrimson, contentColor = TextPrimary)
                            ) { Text(L10n.t(lang, "ABANDONAR PARTIDA", "LEAVE MATCH")) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalMinimap(
    hud: HudSnapshot,
    allyColor: Color,
    enemyColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(IronBackground.copy(alpha = 0.78f))
            .border(1.dp, BorderSteel, RoundedCornerShape(6.dp))
    ) {
        val half = hud.mapHalfSize.coerceAtLeast(50f)
        fun toMap(wx: Float, wz: Float): Offset {
            val nx = ((wx / half) * 0.45f + 0.5f) * size.width
            val ny = ((wz / half) * 0.45f + 0.5f) * size.height
            return Offset(nx, ny)
        }

        // Fire ring if active
        val ringPx = (hud.ringRadius / half) * size.width * 0.45f
        if (ringPx < size.width * 0.5f) {
            drawCircle(BrassAmber.copy(alpha = 0.45f), radius = ringPx, style = Stroke(2f))
        }

        // Objectives
        hud.objectives.filter { it.activeInSector }.forEach { obj ->
            val p = toMap(obj.position.x, obj.position.z)
            val c = when (obj.ownerTeam) {
                0 -> allyColor
                1 -> enemyColor
                else -> Color.White
            }
            drawCircle(c, radius = 5f, center = p)
        }

        // Soldiers (allies + spotted enemies)
        hud.allSoldiersForMinimap.forEach { s ->
            if (s.team == 0 || s.spottedTimer > 0f) {
                val p = toMap(s.x, s.z)
                drawCircle(if (s.team == 0) allyColor else enemyColor, radius = 2.8f, center = p)
            }
        }

        // Player arrow
        val pp = toMap(hud.playerPos.x, hud.playerPos.z)
        val yr = Math.toRadians(hud.yawDeg.toDouble()).toFloat()
        drawCircle(BrassAmber, radius = 4f, center = pp)
        drawLine(BrassAmber, pp, Offset(pp.x + sin(yr) * 10f, pp.y + cos(yr) * 10f), strokeWidth = 2f)
    }
}

@Composable
private fun TacticalCompassStrip(yawDeg: Float) {
    val heading = ((yawDeg % 360f) + 360f) % 360f
    val cardinal = when {
        heading < 22.5f || heading >= 337.5f -> "N"
        heading < 67.5f -> "NE"
        heading < 112.5f -> "E"
        heading < 157.5f -> "SE"
        heading < 202.5f -> "S"
        heading < 247.5f -> "SW"
        heading < 292.5f -> "W"
        else -> "NW"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(IronBackground.copy(alpha = 0.65f))
            .border(1.dp, BorderSteel, RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${heading.roundToInt()}°", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text("▼ $cardinal", style = MaterialTheme.typography.labelSmall, color = BrassAmber, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HudPillButton(
    label: String,
    active: Boolean,
    opacity: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background((if (active) BrassAmber else IronSurface).copy(alpha = opacity))
            .border(1.dp, if (active) BrassAmber else BorderSteel, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) IronBackground else TextPrimary)
    }
}

@Composable
private fun HudIconAction(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, opacity: Float, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).clip(CircleShape).background(IronSurface.copy(alpha = opacity))
    ) {
        Icon(icon, contentDescription = desc, tint = TextPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun HudHoldButton(
    label: String,
    color: Color,
    onTap: () -> Unit,
    onHold: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.88f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onPress = {
                        onHold(true)
                        tryAwaitRelease()
                        onHold(false)
                    }
                )
            }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = IronBackground, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PostMatchScreen(
    lang: AppLanguage,
    summary: PostMatchSummary,
    onNextOperationDay: () -> Unit,
    onPlayAgain: () -> Unit = {},
    onReturnMenu: () -> Unit
) {
    val op = summary.activeOperation
    val hasNextOpDay = op != null && summary.operationDayIndex + 1 < op.days.size
    val promoted = summary.newRank > summary.previousRank
    val rankTitle = ProgressionCatalog.rankTitle(summary.newRank, lang)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = IronSurface),
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .border(1.dp, BorderSteel, RoundedCornerShape(10.dp))
        ) {
            Column(
                Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (summary.victory) L10n.t(lang, "VICTORIA TÁCTICA", "TACTICAL VICTORY")
                    else L10n.t(lang, "DERROTA EN EL SECTOR", "SECTOR DEFEAT"),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (summary.victory) SquadEmerald else AxisCrimson
                )
                Text("${summary.config.mode.title(lang)} · ${summary.alliesTickets} vs ${summary.axisTickets}", style = MaterialTheme.typography.titleMedium, color = BrassAmber)

                if (promoted) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(BrassAmber)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "${L10n.t(lang, "¡ASCENSO!", "PROMOTED!")} · R${summary.newRank} $rankTitle",
                            style = MaterialTheme.typography.labelLarge,
                            color = IronBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        "${L10n.t(lang, "Rango actual", "Current Rank")}: R${summary.newRank} $rankTitle",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatCell(L10n.t(lang, "BAJAS", "KILLS"), "${summary.kills}")
                    StatCell(L10n.t(lang, "MUERTES", "DEATHS"), "${summary.deaths}")
                    StatCell(L10n.t(lang, "ASIST.", "ASSISTS"), "${summary.assists}")
                    StatCell(L10n.t(lang, "VEH.", "ARMOR"), "${summary.vehiclesDestroyed}")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatCell(L10n.t(lang, "REVIVIDOS", "REVIVES"), "${summary.revives}")
                    StatCell(L10n.t(lang, "CAPTURAS", "CAPTURES"), "${summary.captures}")
                    StatCell(L10n.t(lang, "RACHA", "STREAK"), "${summary.bestKillstreak}")
                    StatCell(L10n.t(lang, "PUNTOS", "SCORE"), "${summary.score}")
                }

                val xpEarned = summary.score + if (summary.victory) 250 else 90
                val bondsEarned = (summary.score / 12) + if (summary.victory) 120 else 50
                Text("+${xpEarned} XP · +${bondsEarned} WB", style = MaterialTheme.typography.titleLarge, color = AlliedCyan)

                if (hasNextOpDay) {
                    Button(
                        onClick = onNextOperationDay,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
                    ) {
                        Text(L10n.t(lang, "AVANZAR AL DÍA ${summary.operationDayIndex + 2}", "ADVANCE TO DAY ${summary.operationDayIndex + 2}"))
                    }
                } else {
                    Button(
                        onClick = onPlayAgain,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("post_match_replay_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
                    ) {
                        Text(L10n.t(lang, "JUGAR DE NUEVO", "PLAY AGAIN"))
                    }
                }
                Button(
                    onClick = onReturnMenu,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("post_match_menu_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SquadEmerald, contentColor = IronBackground)
                ) {
                    Text(L10n.t(lang, "VOLVER AL MENÚ PRINCIPAL", "RETURN TO MAIN MENU"))
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
