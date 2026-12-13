package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.core.AppLanguage
import com.example.game.core.ColorblindMode
import com.example.game.core.CombatClass
import com.example.game.core.GameSimulation
import com.example.game.core.HudSnapshot
import com.example.game.core.L10n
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
    var showPauseMenu by remember { mutableStateOf(false) }
    var showSquadPanel by remember { mutableStateOf(false) }
    var joyKnobX by remember { mutableFloatStateOf(0f) }
    var joyKnobY by remember { mutableFloatStateOf(0f) }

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

        // 3. Center Crosshair & Hitmarker
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val spreadGap = if (hud.isAds) 6f else 18f
            val arm = 12f
            drawLine(Color.White.copy(alpha = 0.85f), Offset(cx - spreadGap - arm, cy), Offset(cx - spreadGap, cy), 2.5f)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(cx + spreadGap, cy), Offset(cx + spreadGap + arm, cy), 2.5f)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy - spreadGap - arm), Offset(cx, cy - spreadGap), 2.5f)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy + spreadGap), Offset(cx, cy + spreadGap + arm), 2.5f)

            if (hud.hitmarkerTimer > 0f) {
                val hmColor = if (hud.hitmarkerKill) enemyColor else Color.White
                val d1 = 8f; val d2 = 20f
                drawLine(hmColor, Offset(cx - d2, cy - d2), Offset(cx - d1, cy - d1), 3.5f)
                drawLine(hmColor, Offset(cx + d1, cy - d1), Offset(cx + d2, cy - d2), 3.5f)
                drawLine(hmColor, Offset(cx - d2, cy + d2), Offset(cx - d1, cy + d1), 3.5f)
                drawLine(hmColor, Offset(cx + d1, cy + d1), Offset(cx + d2, cy + d2), 3.5f)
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
                TacticalMinimap(hud = hud, allyColor = allyColor, enemyColor = enemyColor, modifier = Modifier.size(96.dp))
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

            // TOP-CENTER: Compass, Tickets, Timer, Objectives
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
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
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(bg)
                                .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(4.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(obj.code, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }

                // Radio Alert Banner
                val alert = L10n.t(lang, hud.radioAlertEs ?: "", hud.radioAlertEn ?: "")
                if (alert.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(BrassAmber.copy(alpha = 0.85f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(alert, style = MaterialTheme.typography.labelSmall, color = IronBackground)
                    }
                }
            }

            // TOP-RIGHT: Camera Toggle, Pause, Kill Feed, Optional Performance Diagnostics
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Column {
                            Text(hud.activeVehicle.name, style = MaterialTheme.typography.labelMedium, color = BrassAmber)
                            Text("HP ${hud.vehicleHp.toInt()} · AMMO ${hud.vehicleAmmo}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    } else {
                        Column {
                            Text(hud.weaponName, style = MaterialTheme.typography.labelMedium, color = BrassAmber)
                            Text(
                                if (hud.isReloading) L10n.t(lang, "RECARGANDO...", "RELOADING...")
                                else "${hud.magAmmo} / ${hud.reserveAmmo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            // LEFT SIDE: Virtual Joystick + Stance + Squad Radio
            Column(
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.BottomEnd else Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HudPillButton("SPRINT", sim.input.sprintHeld, settings.hudOpacity) { sim.input.sprintHeld = !sim.input.sprintHeld }
                    HudPillButton(
                        if (hud.stance == SoldierStance.CROUCH) "AGACH" else "PIE",
                        hud.stance == SoldierStance.CROUCH,
                        settings.hudOpacity
                    ) { sim.input.crouchToggled = true }
                    HudPillButton("TUMB", hud.stance == SoldierStance.PRONE, settings.hudOpacity) { sim.input.proneToggled = true }
                    IconButton(
                        onClick = { showSquadPanel = !showSquadPanel },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(IronSurface.copy(alpha = settings.hudOpacity)).testTag("hud_squad_button")
                    ) {
                        Icon(Icons.Default.Radio, contentDescription = "Squad Orders", tint = BrassAmber)
                    }
                }

                // Virtual Joystick Circle
                val joyRadiusPx = 95f
                Box(
                    modifier = Modifier
                        .offset { IntOffset(hudOffsets.joyX.roundToInt(), hudOffsets.joyY.roundToInt()) }
                        .size((118 * settings.hudScale).dp)
                        .clip(CircleShape)
                        .background(IronBackground.copy(alpha = settings.hudOpacity * 0.45f))
                        .border(2.dp, allyColor.copy(alpha = settings.hudOpacity), CircleShape)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = {
                                    joyKnobX = 0f; joyKnobY = 0f
                                    sim.input.moveX = 0f; sim.input.moveY = 0f
                                },
                                onDragCancel = {
                                    joyKnobX = 0f; joyKnobY = 0f
                                    sim.input.moveX = 0f; sim.input.moveY = 0f
                                }
                            ) { change, drag ->
                                change.consume()
                                val nx = joyKnobX + drag.x
                                val ny = joyKnobY + drag.y
                                val dist = sqrt(nx * nx + ny * ny)
                                if (dist > joyRadiusPx) {
                                    joyKnobX = (nx / dist) * joyRadiusPx
                                    joyKnobY = (ny / dist) * joyRadiusPx
                                } else {
                                    joyKnobX = nx; joyKnobY = ny
                                }
                                sim.input.moveX = (joyKnobX / joyRadiusPx).coerceIn(-1f, 1f)
                                sim.input.moveY = (-joyKnobY / joyRadiusPx).coerceIn(-1f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(joyKnobX.roundToInt(), joyKnobY.roundToInt()) }
                            .size((44 * settings.hudScale).dp)
                            .clip(CircleShape)
                            .background(allyColor.copy(alpha = settings.hudOpacity * 0.85f))
                    )
                }
            }

            // RIGHT SIDE: Fire, ADS, Reload, Jump, Grenade, Gadget, Switch Weapon / Seat
            Column(
                modifier = Modifier
                    .align(if (settings.leftHandedMode) Alignment.BottomStart else Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hud.activeVehicle != null) {
                        if (hud.activeVehicle.category.isPlane()) {
                            HudHoldButton(L10n.t(lang, "SUBIR", "CLIMB"), AlliedCyan, onTap = {}, onHold = { held -> sim.input.pitchInput = if (held) 1f else 0f })
                            HudHoldButton(L10n.t(lang, "BAJAR", "DIVE"), AlliedCyan, onTap = {}, onHold = { held -> sim.input.pitchInput = if (held) -1f else 0f })
                            HudPillButton("BOMBA", false, settings.hudOpacity) { sim.input.grenadePressed = true }
                            HudPillButton("TURBO", sim.input.throttle > 0.5f, settings.hudOpacity) {
                                sim.input.throttle = if (sim.input.throttle > 0.5f) 0f else 1f
                            }
                        }
                        HudIconAction(Icons.Default.SwapHoriz, "Seat", settings.hudOpacity) { sim.input.switchSeatPressed = true }
                        HudIconAction(Icons.Default.DirectionsCar, "Exit", settings.hudOpacity) { sim.input.interactPressed = true }
                    } else {
                        HudPillButton("GRN(${hud.grenades})", false, settings.hudOpacity) { sim.input.grenadePressed = true }
                        HudPillButton("SMOKE(${hud.smokeGrenades})", false, settings.hudOpacity) { sim.input.smokePressed = true }
                        HudPillButton("GADGET", false, settings.hudOpacity) { sim.input.gadgetPressed = true }
                        HudIconAction(Icons.Default.SwapHoriz, "Switch", settings.hudOpacity) { sim.input.switchWeaponPressed = true }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hud.activeVehicle == null) {
                        HudPillButton(L10n.t(lang, "SALTAR", "JUMP"), false, settings.hudOpacity) { sim.input.jumpPressed = true }
                        HudIconAction(Icons.Default.Refresh, "Reload", settings.hudOpacity) { sim.input.reloadPressed = true }
                        HudPillButton(
                            if (hud.isAds) "ADS ON" else "MIRA",
                            hud.isAds,
                            settings.hudOpacity
                        ) { sim.input.adsHeld = !sim.input.adsHeld }
                    }

                    // Primary Fire Trigger
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(hudOffsets.fireX.roundToInt(), hudOffsets.fireY.roundToInt()) }
                            .size((76 * settings.hudScale).dp)
                            .clip(CircleShape)
                            .background(BrassAmber.copy(alpha = settings.hudOpacity * 0.82f))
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
                            Text("K: ${hud.playerKills} · D: ${hud.playerDeaths} · R: ${hud.playerRevives} · CAP: ${hud.playerCaptures} · PTS: ${hud.playerScore}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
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
                val p = toMap(s.position.x, s.position.z)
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
private fun HudPillButton(label: String, active: Boolean, opacity: Float, onClick: () -> Unit) {
    Box(
        modifier = Modifier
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
    onReturnMenu: () -> Unit
) {
    val op = summary.activeOperation
    val hasNextOpDay = op != null && summary.operationDayIndex + 1 < op.days.size

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = IronSurface),
            modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(10.dp))
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (summary.victory) L10n.t(lang, "VICTORIA TÁCTICA", "TACTICAL VICTORY")
                    else L10n.t(lang, "DERROTA EN EL SECTOR", "SECTOR DEFEAT"),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (summary.victory) SquadEmerald else AxisCrimson
                )
                Text("${summary.config.mode.title(lang)} · ${summary.alliesTickets} vs ${summary.axisTickets}", style = MaterialTheme.typography.titleMedium, color = BrassAmber)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatCell(L10n.t(lang, "BAJAS", "KILLS"), "${summary.kills}")
                    StatCell(L10n.t(lang, "MUERTES", "DEATHS"), "${summary.deaths}")
                    StatCell(L10n.t(lang, "REVIVIDOS", "REVIVES"), "${summary.revives}")
                    StatCell(L10n.t(lang, "CAPTURAS", "CAPTURES"), "${summary.captures}")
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
