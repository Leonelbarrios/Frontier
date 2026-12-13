package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.AppLanguage
import com.example.game.core.GraphicsProfile
import com.example.game.core.HardwareCapabilities
import com.example.game.core.L10n
import com.example.game.world.MapCatalog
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
import kotlinx.coroutines.delay

@Composable
fun FirstBootWizardScreen(
    hardware: HardwareCapabilities,
    onComplete: (callsign: String, lang: AppLanguage, gfx: GraphicsProfile, fingerPreset: Int, volume: Float) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var lang by remember { mutableStateOf(AppLanguage.ES) }
    var selectedGfx by remember { mutableStateOf(hardware.recommendedProfile) }
    var callsign by remember { mutableStateOf("Vance") }
    var volume by remember { mutableFloatStateOf(0.85f) }
    var fingerPreset by remember { mutableIntStateOf(2) }
    var showLogo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(120)
        showLogo = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_frontline_1797079259957),
            contentDescription = "Frontline battlefield vista",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.28f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(IronBackground.copy(alpha = 0.72f), IronBackground.copy(alpha = 0.94f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(visible = showLogo, enter = fadeIn()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.img_app_emblem_1797079259828),
                        contentDescription = "Frontline emblem",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "FRONTLINE: IRON ECHOES",
                        style = MaterialTheme.typography.displayMedium,
                        color = BrassAmber
                    )
                    Text(
                        text = L10n.t(lang, "OPERACIONES TÁCTICAS DE GUERRA · 1940–1945", "TACTICAL WW2 COMBINED ARMS · 1940–1945"),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            when (step) {
                0 -> {
                    // Hardware & Language & Graphics Detection
                    Card(
                        colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.92f)),
                        modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Memory, contentDescription = null, tint = BrassAmber)
                                Text(L10n.t(lang, "DIAGNÓSTICO DE HARDWARE DETECTADO", "DETECTED HARDWARE PROFILE"), style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                "${hardware.deviceModel} · ${if (hardware.is64Bit) "ARM64 + 32-bit" else "32-bit ARM"} · GLES ${hardware.glEsVersionHex}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlliedCyan
                            )
                            Text(
                                L10n.t(
                                    lang,
                                    "RAM Total: ${hardware.totalRamMb} MB (${hardware.availableRamMb} MB libres) · ${hardware.cpuCores} núcleos CPU",
                                    "Total RAM: ${hardware.totalRamMb} MB (${hardware.availableRamMb} MB free) · ${hardware.cpuCores} CPU cores"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Text(L10n.t(lang, "IDIOMA / LANGUAGE", "LANGUAGE / IDIOMA"), style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppLanguage.entries.forEach { option ->
                                    val selected = lang == option
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (selected) BrassAmber else IronSurfaceVariant)
                                            .clickable { lang = option }
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            option.displayName,
                                            color = if (selected) IronBackground else TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Text(
                                L10n.t(lang, "PERFIL GRÁFICO RECOMENDADO", "RECOMMENDED GRAPHICS PROFILE"),
                                style = MaterialTheme.typography.titleMedium
                            )
                            GraphicsProfile.entries.forEach { gfx ->
                                val isRec = gfx == hardware.recommendedProfile
                                val isSel = gfx == selectedGfx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSel) BrassAmber.copy(alpha = 0.18f) else IronSurfaceVariant)
                                        .border(1.dp, if (isSel) BrassAmber else BorderSteel, RoundedCornerShape(6.dp))
                                        .clickable { selectedGfx = gfx }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(gfx.title(lang), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            if (isRec) {
                                                Text(
                                                    L10n.t(lang, "AUTO", "AUTO"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SquadEmerald
                                                )
                                            }
                                        }
                                        Text(gfx.desc(lang), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                    if (isSel) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = BrassAmber)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { step = 1 },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("first_boot_next"),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
                    ) {
                        Text(L10n.t(lang, "CONTINUAR", "CONTINUE"), style = MaterialTheme.typography.labelLarge)
                    }
                }

                else -> {
                    // Controls, Profile (No Sign-in Required), and Conflict Intro
                    Card(
                        colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.92f)),
                        modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = BrassAmber)
                                Text(L10n.t(lang, "PERFIL LOCAL Y CONTROLES", "LOCAL PROFILE & CONTROLS"), style = MaterialTheme.typography.titleLarge)
                            }
                            Text(
                                L10n.t(
                                    lang,
                                    "Juega sin iniciar sesión: todo tu progreso, compañía y armamento se guardan de forma segura en el dispositivo.",
                                    "Play offline with zero sign-in required: all progress, company soldiers, and unlocks are stored locally."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SquadEmerald
                            )
                            OutlinedTextField(
                                value = callsign,
                                onValueChange = { if (it.length <= 16) callsign = it },
                                label = { Text(L10n.t(lang, "Indicativo de Soldado", "Soldier Callsign")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("callsign_input")
                            )

                            Text("${L10n.t(lang, "Volumen General", "Master Volume")}: ${(volume * 100).toInt()}%")
                            Slider(
                                value = volume,
                                onValueChange = { volume = it },
                                colors = SliderDefaults.colors(thumbColor = BrassAmber, activeTrackColor = BrassAmber)
                            )

                            Text(L10n.t(lang, "Distribución Táctil Inicial", "Touch Finger Layout"), style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4).forEach { fingers ->
                                    val sel = fingerPreset == fingers
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) BrassAmber else IronSurfaceVariant)
                                            .clickable { fingerPreset = fingers }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "$fingers ${L10n.t(lang, "Dedos", "Fingers")}",
                                            color = if (sel) IronBackground else TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IronSurfaceVariant)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    L10n.t(
                                        lang,
                                        "CRÓNICA DEL CONFLICTO: De los fiordos árticos de Vardheim a las dunas del Sahara y los atolones del Pacífico, lidera tu escuadra de 4 clases entre blindados, aviación y fortificaciones.",
                                        "THEATER BRIEFING: From frozen Vardheim fjords to Sahara dunes and Pacific atolls, lead your 4-class squad across combined-arms armor, air support, and fortifications."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { step = 0 },
                            modifier = Modifier.weight(0.4f).height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IronSurfaceElevatedColor(), contentColor = TextPrimary)
                        ) {
                            Text(L10n.t(lang, "ATRÁS", "BACK"))
                        }
                        Button(
                            onClick = { onComplete(callsign, lang, selectedGfx, fingerPreset, volume) },
                            modifier = Modifier.weight(0.6f).height(50.dp).testTag("first_boot_finish"),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(L10n.t(lang, "ENTRAR AL FRENTE", "DEPLOY TO MENU"), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IronSurfaceElevatedColor() = Color(0xFF2B3530)

@Composable
fun MapLoadingScreen(
    loading: LoadingState,
    lang: AppLanguage
) {
    val map = remember(loading.config.mapId) { MapCatalog.byId(loading.config.mapId) }
    val animProgress by animateFloatAsState(targetValue = loading.progress, label = "loadProg")
    val bannerRes = when (map.id) {
        "vardheim", "furnace_harbor", "blackwood" -> R.drawable.img_loading_theater_1797079260724
        "sahara", "red_monastery", "glass_canyon" -> R.drawable.img_campaign_briefing_1797079259705
        else -> R.drawable.img_hero_frontline_1797079259957
    }

    Box(modifier = Modifier.fillMaxSize().background(IronBackground)) {
        Image(
            painter = painterResource(id = bannerRes),
            contentDescription = map.title(lang),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.45f
        )
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), IronBackground.copy(alpha = 0.96f)))
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Factions & Mode Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(loading.config.mode.title(lang).uppercase(), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                    Text(map.title(lang).uppercase(), style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                    Text(map.subtitle(lang), style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FactionBadge(map.attackerFaction.title(lang), AlliedCyan)
                    Text("VS", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                    FactionBadge(map.defenderFaction.title(lang), AxisCrimson)
                }
            }

            // Center Historical Briefing & Combat Tip & Active Class
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1.3f),
                    colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.88f))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(L10n.t(lang, "RESUMEN TÁCTICO", "THEATER BRIEFING"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                        Text(map.historySummary(lang), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${L10n.t(lang, "CONSEJO DE COMBATE", "COMBAT TIP")}: ${map.combatTip(lang)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SquadEmerald
                        )
                    }
                }
                Card(
                    modifier = Modifier.weight(0.7f),
                    colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.88f))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = BrassAmber)
                        Text(loading.config.playerClass.title(lang).uppercase(), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(loading.config.playerRole.title(lang), style = MaterialTheme.typography.labelMedium, color = AlliedCyan)
                        Text(loading.config.playerClass.desc(lang), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            // Bottom Authentic Loading Progress
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(L10n.t(lang, loading.stageEs, loading.stageEn), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text("${(animProgress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                }
                LinearProgressIndicator(
                    progress = { animProgress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = BrassAmber,
                    trackColor = IronSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FactionBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = color)
    }
}
