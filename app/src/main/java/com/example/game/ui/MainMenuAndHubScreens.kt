package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.AppLanguage
import com.example.game.core.BotDifficulty
import com.example.game.core.CombatClass
import com.example.game.core.CombatRole
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.L10n
import com.example.game.core.MatchConfig
import com.example.game.core.ProgressionCatalog
import com.example.game.network.NetworkMatchDirectory
import com.example.game.render.RenderDiagnostics
import com.example.game.save.PlayerProfileEntity
import com.example.game.save.SoldierRecordEntity
import com.example.game.world.CampaignCatalog
import com.example.game.world.MapCatalog
import com.example.ui.theme.AlliedCyan
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BrassAmber
import com.example.ui.theme.IronBackground
import com.example.ui.theme.IronSurface
import com.example.ui.theme.IronSurfaceElevated
import com.example.ui.theme.IronSurfaceVariant
import com.example.ui.theme.SquadEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuOverlay(
    lang: AppLanguage,
    profile: PlayerProfileEntity?,
    activeSoldier: SoldierRecordEntity?,
    diagnostics: RenderDiagnostics,
    onNavigate: (AppScreen) -> Unit,
    onQuickPlay: () -> Unit,
    onFiringRange: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(IronBackground.copy(alpha = 0.88f), Color.Transparent, IronBackground.copy(alpha = 0.65f))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        val isWide = maxWidth >= 540.dp

        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            // Top Header: Branding + Player Profile + War Bonds + FPS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("FRONTLINE", style = MaterialTheme.typography.displayMedium, color = BrassAmber)
                    Text("IRON ECHOES", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    profile?.let { p ->
                        ProfileChip(p, lang, onClick = { onNavigate(AppScreen.PROGRESSION) })
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(IronSurface.copy(alpha = 0.85f))
                            .border(1.dp, BorderSteel, RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("${diagnostics.fps} FPS · ${diagnostics.usedRamMb}MB", style = MaterialTheme.typography.labelSmall, color = SquadEmerald)
                    }
                }
            }

            // Middle: Menu Actions + Right Profile/News Card
            if (isWide) {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MenuButtonList(
                        lang = lang,
                        modifier = Modifier.width(280.dp).fillMaxHeight(),
                        onNavigate = onNavigate,
                        onQuickPlay = onQuickPlay,
                        onFiringRange = onFiringRange
                    )
                    Spacer(Modifier.weight(1f))
                    RightSummaryColumn(
                        lang = lang,
                        profile = profile,
                        activeSoldier = activeSoldier,
                        modifier = Modifier.width(270.dp),
                        onQuickPlay = onQuickPlay
                    )
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    MenuButtonList(
                        lang = lang,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onNavigate = onNavigate,
                        onQuickPlay = onQuickPlay,
                        onFiringRange = onFiringRange
                    )
                    Spacer(Modifier.height(8.dp))
                    RightSummaryColumn(
                        lang = lang,
                        profile = profile,
                        activeSoldier = activeSoldier,
                        modifier = Modifier.fillMaxWidth(),
                        onQuickPlay = onQuickPlay
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuButtonList(
    lang: AppLanguage,
    modifier: Modifier,
    onNavigate: (AppScreen) -> Unit,
    onQuickPlay: () -> Unit,
    onFiringRange: () -> Unit
) {
    val entries = listOf(
        Triple(L10n.t(lang, "JUGAR / DESPLEGAR", "PLAY / DEPLOY"), Icons.Default.PlayArrow, "menu_play") to { onNavigate(AppScreen.PLAY_SETUP) },
        Triple(L10n.t(lang, "CAMPAÑA INDIVIDUAL", "WAR STORIES CAMPAIGN"), Icons.Default.MenuBook, "menu_campaign") to { onNavigate(AppScreen.CAMPAIGN) },
        Triple(L10n.t(lang, "GRANDES OPERACIONES", "GRAND OPERATIONS"), Icons.Default.MilitaryTech, "menu_operations") to { onNavigate(AppScreen.OPERATIONS) },
        Triple(L10n.t(lang, "MULTIJUGADOR Y SALAS", "MULTIPLAYER & LOBBIES"), Icons.Default.Public, "menu_multiplayer") to { onNavigate(AppScreen.MULTIPLAYER) },
        Triple(L10n.t(lang, "COOPERATIVO 4-IA", "SQUAD CO-OP"), Icons.Default.Groups, "menu_coop") to { onNavigate(AppScreen.COOP) },
        Triple(L10n.t(lang, "CAMPO DE ENTRENAMIENTO", "FIRING RANGE"), Icons.Default.TrackChanges, "menu_range") to onFiringRange,
        Triple(L10n.t(lang, "COMPAÑÍA (3D)", "COMPANY (3D)"), Icons.Default.Shield, "menu_company") to { onNavigate(AppScreen.COMPANY) },
        Triple(L10n.t(lang, "ARMERÍA (3D)", "ARMORY (3D)"), Icons.Default.Build, "menu_armory") to { onNavigate(AppScreen.ARMORY) },
        Triple(L10n.t(lang, "VEHÍCULOS (3D)", "VEHICLES (3D)"), Icons.Default.DirectionsCar, "menu_vehicles") to { onNavigate(AppScreen.VEHICLE_HANGAR) },
        Triple(L10n.t(lang, "PROGRESIÓN Y MEDALLAS", "PROGRESSION & STATS"), Icons.Default.EmojiEvents, "menu_progression") to { onNavigate(AppScreen.PROGRESSION) },
        Triple(L10n.t(lang, "AJUSTES Y CONTROLES", "SETTINGS & HUD"), Icons.Default.Settings, "menu_settings") to { onNavigate(AppScreen.SETTINGS) }
    )

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(entries) { (meta, action) ->
            val (label, icon, tag) = meta
            val isPrimary = tag == "menu_play"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isPrimary) BrassAmber else IronSurface.copy(alpha = 0.85f))
                    .border(1.dp, if (isPrimary) BrassAmber else BorderSteel, RoundedCornerShape(6.dp))
                    .clickable(onClick = action)
                    .padding(horizontal = 12.dp)
                    .testTag(tag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = if (isPrimary) IronBackground else BrassAmber, modifier = Modifier.size(20.dp))
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isPrimary) IronBackground else TextPrimary
                )
            }
        }
    }
}

@Composable
private fun RightSummaryColumn(
    lang: AppLanguage,
    profile: PlayerProfileEntity?,
    activeSoldier: SoldierRecordEntity?,
    modifier: Modifier,
    onQuickPlay: () -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.86f)),
            modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    L10n.t(lang, "SOLDADO ACTIVO", "ACTIVE SOLDIER"),
                    style = MaterialTheme.typography.labelSmall,
                    color = BrassAmber
                )
                Text(activeSoldier?.name ?: "Vance", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                val cls = CombatClass.entries.firstOrNull { it.id == activeSoldier?.combatClassId } ?: CombatClass.ASSAULT
                Text("${cls.title(lang)} · ${activeSoldier?.primaryWeaponId?.uppercase() ?: "STG-44"}", style = MaterialTheme.typography.bodyMedium, color = AlliedCyan)
                Button(
                    onClick = onQuickPlay,
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("quick_deploy_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SquadEmerald, contentColor = IronBackground)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.size(4.dp))
                    Text(L10n.t(lang, "DESPLIEGUE RÁPIDO", "QUICK DEPLOY"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.84f)),
            modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(L10n.t(lang, "BOLETÍN DEL FRENTE", "LOCAL DISPATCH"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                Text(
                    L10n.t(
                        lang,
                        "10 teatros de combate activos, 4 historias de campaña, vehículos terrestres, aviación y escuadras IA.",
                        "10 active war maps, 4 War Stories, ground armor, aircraft, and tactical AI squads ready offline."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                profile?.let { p ->
                    val kd = if (p.deaths > 0) String.format("%.2f", p.kills.toFloat() / p.deaths.toFloat()) else "${p.kills}.00"
                    Text(
                        "${ProgressionCatalog.rankTitle(p.rank, lang)} · K/D $kd",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrassAmber
                    )
                    Text(
                        "${L10n.t(lang, "Bajas", "Kills")}: ${p.kills} · ${L10n.t(lang, "Capturas", "Captures")}: ${p.objectivesCaptured} · ${L10n.t(lang, "Victorias", "Wins")}: ${p.matchesWon}/${p.matchesPlayed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileChip(profile: PlayerProfileEntity, lang: AppLanguage, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(IronSurface.copy(alpha = 0.88f))
            .border(1.dp, BorderSteel, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                "${profile.callsign} · R${profile.rank} ${ProgressionCatalog.rankTitle(profile.rank, lang)}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            val xpInLevel = (profile.totalXp % 500L) / 500f
            LinearProgressIndicator(
                progress = { xpInLevel },
                modifier = Modifier.width(110.dp).height(4.dp),
                color = BrassAmber,
                trackColor = IronSurfaceVariant
            )
        }
        Text("${profile.warBonds} WB", style = MaterialTheme.typography.labelMedium, color = BrassAmber)
    }
}

@Composable
fun ScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrassAmber)
        }
        Text(title.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    }
}

@Composable
fun PlaySetupScreen(
    lang: AppLanguage,
    activeSoldier: SoldierRecordEntity?,
    onBack: () -> Unit,
    onStartMatch: (MatchConfig) -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedMap by remember { mutableStateOf(MapCatalog.allMaps.first()) }
    var selectedMode by remember { mutableStateOf(GameMode.CONQUEST) }
    var difficulty by remember { mutableStateOf(BotDifficulty.NORMAL) }
    var botCount by remember { mutableFloatStateOf(7f) }
    var durationMin by remember { mutableFloatStateOf(7f) }
    var vehiclesOn by remember { mutableStateOf(true) }
    var selectedClass by remember {
        mutableStateOf(CombatClass.entries.firstOrNull { it.id == activeSoldier?.combatClassId } ?: CombatClass.ASSAULT)
    }
    var selectedFaction by remember {
        mutableStateOf(Faction.entries.firstOrNull { it.id == activeSoldier?.factionId } ?: Faction.UK)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTopBar(L10n.t(lang, "CONFIGURAR PARTIDA PERSONALIZADA", "CUSTOM BATTLE SETUP"), onBack)

        Text(L10n.t(lang, "SELECCIONA MAPA (10 ESCENARIOS)", "SELECT MAP (10 DISTINCT THEATERS)"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MapCatalog.allMaps) { map ->
                val sel = map.id == selectedMap.id
                Card(
                    modifier = Modifier
                        .width(210.dp)
                        .clickable { selectedMap = map }
                        .border(1.dp, if (sel) BrassAmber else BorderSteel, RoundedCornerShape(6.dp)),
                    colors = CardDefaults.cardColors(containerColor = if (sel) IronSurfaceElevated else IronSurface)
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${map.index.toString().padStart(2, '0')} · ${map.title(lang)}", style = MaterialTheme.typography.titleMedium, color = if (sel) BrassAmber else TextPrimary)
                        Text(map.weather.label(lang), style = MaterialTheme.typography.labelSmall, color = AlliedCyan)
                        Text(map.subtitle(lang), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 2)
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = IronSurfaceElevated),
            modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(6.dp))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${selectedMap.title(lang)} · ${selectedMap.attackerFaction.title(lang)} vs ${selectedMap.defenderFaction.title(lang)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrassAmber
                )
                Text(L10n.t(lang, selectedMap.historySummaryEs, selectedMap.historySummaryEn), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    "${L10n.t(lang, "Consejo táctico", "Tactical tip")}: ${L10n.t(lang, selectedMap.combatTipEs, selectedMap.combatTipEn)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AlliedCyan
                )
                if (activeSoldier != null && activeSoldier.combatClassId == selectedClass.id) {
                    Text(
                        "${L10n.t(lang, "Equipamiento activo", "Active loadout")}: ${activeSoldier.primaryWeaponId.uppercase()} · ${activeSoldier.secondaryWeaponId.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SquadEmerald
                    )
                }
            }
        }

        Text(L10n.t(lang, "MODO DE JUEGO", "GAME MODE"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GameMode.entries) { mode ->
                val sel = mode == selectedMode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (sel) BrassAmber else IronSurface)
                        .border(1.dp, if (sel) BrassAmber else BorderSteel, RoundedCornerShape(6.dp))
                        .clickable { selectedMode = mode }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(mode.title(lang), color = if (sel) IronBackground else TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(selectedMode.desc(lang), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(L10n.t(lang, "FACCIÓN", "FACTION"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Faction.entries.forEach { f ->
                        val sel = f == selectedFaction
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) AlliedCyan else IronSurface)
                                .clickable { selectedFaction = f }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(f.id.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(L10n.t(lang, "CLASE", "CLASS"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CombatClass.entries.forEach { c ->
                        val sel = c == selectedClass
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) BrassAmber else IronSurface)
                                .clickable { selectedClass = c }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(c.title(lang).take(5).uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                        }
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = IronSurface)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L10n.t(lang, "DIFICULTAD IA", "AI DIFFICULTY"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BotDifficulty.entries.forEach { d ->
                        val sel = d == difficulty
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) BrassAmber else IronSurfaceVariant)
                                .clickable { difficulty = d }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(d.title(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                        }
                    }
                }
                Text("${L10n.t(lang, "Bots por equipo", "Bots per team")}: ${botCount.toInt()}")
                Slider(value = botCount, onValueChange = { botCount = it }, valueRange = 3f..12f, colors = SliderDefaults.colors(thumbColor = BrassAmber, activeTrackColor = BrassAmber))
                Text("${L10n.t(lang, "Duración", "Duration")}: ${durationMin.toInt()} min")
                Slider(value = durationMin, onValueChange = { durationMin = it }, valueRange = 3f..15f, colors = SliderDefaults.colors(thumbColor = BrassAmber, activeTrackColor = BrassAmber))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Vehículos y Aviación", "Vehicles & Aircraft"))
                    Switch(checked = vehiclesOn, onCheckedChange = { vehiclesOn = it })
                }
            }
        }

        Button(
            onClick = {
                val useSoldierWeapons = activeSoldier != null && activeSoldier.combatClassId == selectedClass.id
                onStartMatch(
                    MatchConfig(
                        mapId = selectedMap.id,
                        mode = selectedMode,
                        difficulty = difficulty,
                        botCountPerTeam = botCount.toInt(),
                        durationSec = durationMin.toInt() * 60,
                        vehiclesEnabled = vehiclesOn,
                        playerFaction = selectedFaction,
                        playerClass = selectedClass,
                        playerRole = CombatRole.entries.first { it.parentClass == selectedClass },
                        playerPrimaryId = if (useSoldierWeapons) activeSoldier!!.primaryWeaponId else selectedClass.defaultPrimaryId,
                        playerSecondaryId = if (useSoldierWeapons) activeSoldier!!.secondaryWeaponId else selectedClass.defaultSecondaryId
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("launch_custom_match"),
            colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
        ) {
            Text(L10n.t(lang, "INICIAR COMBATE", "DEPLOY TO BATTLE"), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun CampaignScreen(
    lang: AppLanguage,
    completedMissions: Set<String>,
    onBack: () -> Unit,
    onLaunchMission: (com.example.game.world.CampaignMission) -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTopBar(L10n.t(lang, "CAMPAÑA: HISTORIAS DE HIERRO", "CAMPAIGN: IRON ECHOES"), onBack)

        Image(
            painter = painterResource(id = R.drawable.img_campaign_briefing_1797079259705),
            contentDescription = "Campaign briefing table",
            modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

        val totalMissions = CampaignCatalog.warStories.sumOf { it.missions.size }.coerceAtLeast(1)
        val doneMissions = CampaignCatalog.warStories.sumOf { story -> story.missions.count { it.id in completedMissions } }
        Card(
            colors = CardDefaults.cardColors(containerColor = IronSurfaceElevated),
            modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "PROGRESO GLOBAL DE CAMPAÑA", "OVERALL CAMPAIGN PROGRESS"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                    Text("$doneMissions / $totalMissions", style = MaterialTheme.typography.labelLarge, color = SquadEmerald)
                }
                LinearProgressIndicator(
                    progress = { doneMissions.toFloat() / totalMissions.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = SquadEmerald,
                    trackColor = IronSurfaceVariant
                )
            }
        }

        CampaignCatalog.warStories.forEach { story ->
            val storyDone = story.missions.count { it.id in completedMissions }
            Card(
                colors = CardDefaults.cardColors(containerColor = IronSurface),
                modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(story.title(lang), style = MaterialTheme.typography.titleLarge, color = BrassAmber)
                        Text(
                            "${story.protagonistName} · ${story.faction.title(lang)} ($storyDone/${story.missions.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (storyDone == story.missions.size) SquadEmerald else AlliedCyan
                        )
                    }
                    Text(story.synopsis(lang), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    story.missions.forEach { m ->
                        val done = m.id in completedMissions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(IronSurfaceVariant)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${L10n.t(lang, m.titleEs, m.titleEn)} ${if (done) "✓" else ""}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (done) SquadEmerald else TextPrimary
                                )
                                Text(L10n.t(lang, m.primaryObjEs, m.primaryObjEn), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text(L10n.t(lang, m.briefingQuoteEs, m.briefingQuoteEn), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                            }
                            Button(
                                onClick = { onLaunchMission(m) },
                                colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
                            ) {
                                Text(L10n.t(lang, "JUGAR", "PLAY"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OperationsAndLobbiesScreen(
    lang: AppLanguage,
    modeTitle: String,
    isOperations: Boolean,
    isCoop: Boolean,
    onBack: () -> Unit,
    onLaunchOperation: (com.example.game.world.GrandOperationArc) -> Unit,
    onStartConfig: (MatchConfig) -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTopBar(modeTitle, onBack)

        if (isOperations) {
            CampaignCatalog.grandOperations.forEach { op ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = IronSurface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(op.title(lang), style = MaterialTheme.typography.titleLarge, color = BrassAmber)
                        Text(op.desc(lang), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        op.days.forEach { day ->
                            Text("• ${L10n.t(lang, day.titleEs, day.titleEn)} (${day.mode.title(lang)}) — ${L10n.t(lang, day.introEs, day.introEn)}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        Button(
                            onClick = { onLaunchOperation(op) },
                            colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(L10n.t(lang, "INICIAR DÍA 1 DE OPERACIÓN", "START OPERATION DAY 1"))
                        }
                    }
                }
            }
        } else {
            val lobbies = remember(isCoop) {
                NetworkMatchDirectory.listRegionalLobbies().filter { !isCoop || it.mode == GameMode.COOP }
            }
            Text(
                L10n.t(
                    lang,
                    "Salas tácticas listas con escuadras IA y arquitectura de red preparada para partidas locales/online.",
                    "Tactical lobbies backed by full AI squads and network-ready session architecture."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            lobbies.forEach { room ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = IronSurface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
                ) {
                    Row(
                        Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(room.serverName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${MapCatalog.byId(room.mapId).title(lang)} · ${room.mode.title(lang)} · ${room.playerCount}/${room.maxPlayers} · ${room.pingMs}ms", style = MaterialTheme.typography.labelSmall, color = AlliedCyan)
                        }
                        Button(
                            onClick = {
                                onStartConfig(
                                    MatchConfig(
                                        mapId = room.mapId,
                                        mode = room.mode,
                                        difficulty = BotDifficulty.NORMAL,
                                        botCountPerTeam = if (room.mode == GameMode.COOP) 4 else 7
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BrassAmber, contentColor = IronBackground)
                        ) {
                            Text(L10n.t(lang, "UNIRSE", "JOIN"))
                        }
                    }
                }
            }
        }
    }
}
