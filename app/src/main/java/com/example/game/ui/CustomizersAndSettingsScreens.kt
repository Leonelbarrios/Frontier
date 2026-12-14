package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.core.AppLanguage
import com.example.game.core.ColorblindMode
import com.example.game.core.CombatClass
import com.example.game.core.CombatRole
import com.example.game.core.Faction
import com.example.game.core.GraphicsProfile
import com.example.game.core.HardwareCapabilities
import com.example.game.core.L10n
import com.example.game.core.ProgressionCatalog
import com.example.game.render.RenderDiagnostics
import com.example.game.render.ViewerPreviewConfig
import com.example.game.save.GameSettings
import com.example.game.save.MatchHistoryEntity
import com.example.game.save.PlayerProfileEntity
import com.example.game.save.SoldierRecordEntity
import com.example.game.save.VehicleCustomizationEntity
import com.example.game.save.WeaponCustomizationEntity
import com.example.game.vehicles.VehicleCatalog
import com.example.game.vehicles.VehiclePaint
import com.example.game.weapons.OpticType
import com.example.game.weapons.WeaponCatalog
import com.example.game.weapons.WeaponCategory
import com.example.game.weapons.WeaponFinish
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
import kotlin.math.roundToInt

@Composable
private fun Orbit3DControlsOverlay(
    viewer: ViewerPreviewConfig,
    onUpdateViewer: ((ViewerPreviewConfig) -> ViewerPreviewConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures { change, drag ->
                change.consume()
                onUpdateViewer { v ->
                    v.copy(
                        yawDeg = (v.yawDeg - drag.x * 0.45f) % 360f,
                        pitchDeg = (v.pitchDeg + drag.y * 0.25f).coerceIn(-25f, 45f)
                    )
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = { onUpdateViewer { it.copy(zoomDist = (it.zoomDist - 0.35f).coerceAtLeast(0.75f)) } },
                modifier = Modifier.size(44.dp).clip(CircleShape).background(IronSurface.copy(alpha = 0.8f))
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = BrassAmber)
            }
            IconButton(
                onClick = { onUpdateViewer { it.copy(zoomDist = (it.zoomDist + 0.35f).coerceAtMost(5.5f)) } },
                modifier = Modifier.size(44.dp).clip(CircleShape).background(IronSurface.copy(alpha = 0.8f))
            ) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = BrassAmber)
            }
        }
    }
}

@Composable
fun CompanyScreen(
    lang: AppLanguage,
    soldiers: List<SoldierRecordEntity>,
    activeSoldierId: Int,
    viewer: ViewerPreviewConfig,
    onUpdateViewer: ((ViewerPreviewConfig) -> ViewerPreviewConfig) -> Unit,
    onSelectActive: (Int) -> Unit,
    onSaveSoldier: (SoldierRecordEntity) -> Unit,
    onDeleteSoldier: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val selected = soldiers.firstOrNull { it.id == activeSoldierId } ?: soldiers.firstOrNull() ?: return
    val faction = Faction.entries.firstOrNull { it.id == selected.factionId } ?: Faction.UK
    val cls = CombatClass.entries.firstOrNull { it.id == selected.combatClassId } ?: CombatClass.ASSAULT
    val role = CombatRole.entries.firstOrNull { it.id == selected.combatRoleId } ?: CombatRole.GRENADIER

    LaunchedEffect(selected) {
        onUpdateViewer {
            it.copy(
                faction = faction,
                combatClass = cls,
                uniformStyle = selected.uniformStyle,
                helmetStyle = selected.helmetStyle,
                facePaint = selected.facePaintIndex,
                backpackStyle = selected.backpackStyle,
                weaponId = selected.primaryWeaponId
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
        val isWide = maxWidth >= 560.dp

        @Composable
        fun InspectorCard(cardModifier: Modifier) {
            Card(
                colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.90f)),
                modifier = cardModifier.border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
            ) {
                Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(soldiers) { s ->
                                val isAct = s.id == selected.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isAct) BrassAmber else IronSurfaceVariant)
                                        .clickable { onSelectActive(s.id) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text(s.name, color = if (isAct) IronBackground else TextPrimary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        if (soldiers.size > 1) {
                            IconButton(
                                onClick = { onDeleteSoldier(selected.id) },
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFD85148).copy(alpha = 0.85f)).testTag("delete_soldier_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = L10n.t(lang, "Eliminar recluta", "Delete recruit"), tint = TextPrimary)
                            }
                        }
                        IconButton(
                            onClick = {
                                onSaveSoldier(
                                    SoldierRecordEntity(
                                        name = "Recluta #${soldiers.size + 1}",
                                        factionId = Faction.USA.id,
                                        combatClassId = CombatClass.ASSAULT.id,
                                        combatRoleId = CombatRole.GRENADIER.id,
                                        primaryWeaponId = "m1_garand",
                                        secondaryWeaponId = "m1911"
                                    )
                                )
                            },
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(SquadEmerald).testTag("add_soldier_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = L10n.t(lang, "Nuevo recluta", "New recruit"), tint = IronBackground)
                        }
                    }

                    // Faction & Class
                    Text(L10n.t(lang, "FACCIÓN Y CLASE", "FACTION & CLASS"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Faction.entries.forEach { f ->
                            val sel = f == faction
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) AlliedCyan else IronSurfaceVariant)
                                    .clickable { onSaveSoldier(selected.copy(factionId = f.id)) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(f.title(lang).take(8), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CombatClass.entries.forEach { c ->
                            val sel = c == cls
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) BrassAmber else IronSurfaceVariant)
                                    .clickable {
                                        val firstRole = CombatRole.entries.first { it.parentClass == c }
                                        onSaveSoldier(selected.copy(combatClassId = c.id, combatRoleId = firstRole.id, primaryWeaponId = c.defaultPrimaryId))
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(c.title(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                            }
                        }
                    }

                    // Combat Role
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CombatRole.entries.filter { it.parentClass == cls }.forEach { r ->
                            val sel = r == role
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) SquadEmerald.copy(alpha = 0.25f) else IronSurfaceVariant)
                                    .border(1.dp, if (sel) SquadEmerald else BorderSteel, RoundedCornerShape(4.dp))
                                    .clickable { onSaveSoldier(selected.copy(combatRoleId = r.id)) }
                                    .padding(8.dp)
                            ) {
                                Column {
                                    Text(r.title(lang), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Text(r.perk(lang), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }

                    // Visual Appearance: Uniform, Helmet, Facepaint, Backpack
                    Text(L10n.t(lang, "UNIFORME · CASCO · PINTURA · MOCHILA", "UNIFORM · HELMET · FACEPAINT · PACK"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onSaveSoldier(selected.copy(uniformStyle = (selected.uniformStyle + 1) % 4)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = IronSurfaceElevated, contentColor = TextPrimary)
                        ) { Text("${L10n.t(lang, "Uniforme", "Uniform")} #${selected.uniformStyle + 1}", style = MaterialTheme.typography.labelSmall) }
                        Button(
                            onClick = { onSaveSoldier(selected.copy(helmetStyle = (selected.helmetStyle + 1) % 4)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = IronSurfaceElevated, contentColor = TextPrimary)
                        ) { Text("${L10n.t(lang, "Casco", "Helmet")} #${selected.helmetStyle + 1}", style = MaterialTheme.typography.labelSmall) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onSaveSoldier(selected.copy(facePaintIndex = (selected.facePaintIndex + 1) % 3)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = IronSurfaceElevated, contentColor = TextPrimary)
                        ) { Text("${L10n.t(lang, "Pintura", "Facepaint")} #${selected.facePaintIndex}", style = MaterialTheme.typography.labelSmall) }
                        Button(
                            onClick = { onSaveSoldier(selected.copy(backpackStyle = (selected.backpackStyle + 1) % 2)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = IronSurfaceElevated, contentColor = TextPrimary)
                        ) { Text("${L10n.t(lang, "Mochila", "Pack")} #${selected.backpackStyle + 1}", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ScreenTopBar(L10n.t(lang, "COMPAÑÍA · PERSONALIZACIÓN 3D", "COMPANY · 3D SOLDIER"), onBack)
                    Orbit3DControlsOverlay(viewer, onUpdateViewer, Modifier.fillMaxSize())
                }
                InspectorCard(Modifier.width(360.dp).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScreenTopBar(L10n.t(lang, "COMPAÑÍA · 3D", "COMPANY · 3D"), onBack)
                Orbit3DControlsOverlay(viewer, onUpdateViewer, Modifier.fillMaxWidth().weight(0.36f))
                InspectorCard(Modifier.fillMaxWidth().weight(0.64f))
            }
        }
    }
}

@Composable
private fun StatProgressRow(label: String, valueText: String, fraction: Float, barColor: Color = BrassAmber) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(66.dp))
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0.05f, 1f) },
            modifier = Modifier.weight(1f).height(5.dp),
            color = barColor,
            trackColor = IronSurfaceVariant
        )
        Text(valueText, style = MaterialTheme.typography.labelSmall, color = TextPrimary, modifier = Modifier.width(46.dp))
    }
}

@Composable
fun ArmoryScreen(
    lang: AppLanguage,
    profile: PlayerProfileEntity?,
    customizations: List<WeaponCustomizationEntity>,
    activeSoldier: SoldierRecordEntity?,
    viewer: ViewerPreviewConfig,
    onUpdateViewer: ((ViewerPreviewConfig) -> ViewerPreviewConfig) -> Unit,
    onSaveWeaponCust: (WeaponCustomizationEntity) -> Unit,
    onUnlockWeapon: (String, Int) -> Unit,
    onEquipWeaponToSoldier: (SoldierRecordEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val initialWeaponId = activeSoldier?.primaryWeaponId ?: "stg_44"
    val initialCat = WeaponCatalog.byId(initialWeaponId).category.let {
        if (it == WeaponCategory.MELEE || it == WeaponCategory.EXPLOSIVE) WeaponCategory.ASSAULT_RIFLE else it
    }
    var selectedCategory by remember(initialCat) { mutableStateOf(initialCat) }
    var selectedWeaponId by remember(initialWeaponId) { mutableStateOf(initialWeaponId) }
    val spec = WeaponCatalog.byId(selectedWeaponId)
    val unlockedSet = profile?.unlockedWeapons() ?: emptySet()
    val warBonds = profile?.warBonds ?: 0
    val isUnlocked = spec.id in unlockedSet || spec.unlockCost == 0
    val canAfford = warBonds >= spec.unlockCost
    val isEquipped = activeSoldier != null && (activeSoldier.primaryWeaponId == spec.id || activeSoldier.secondaryWeaponId == spec.id)
    val cust = customizations.firstOrNull { it.weaponId == spec.id } ?: WeaponCustomizationEntity(spec.id)
    val finish = WeaponFinish.entries.firstOrNull { it.id == cust.finishId } ?: WeaponFinish.FACTORY_BLUED
    val optic = OpticType.entries.firstOrNull { it.id == cust.opticId } ?: OpticType.IRON_SIGHTS

    LaunchedEffect(spec.id, finish, optic) {
        onUpdateViewer { it.copy(weaponId = spec.id, weaponFinish = finish, weaponOptic = optic) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
        val isWide = maxWidth >= 560.dp

        @Composable
        fun ArmoryInspector(cardModifier: Modifier) {
            Card(
                colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.91f)),
                modifier = cardModifier.border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
            ) {
                Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(WeaponCategory.entries.filter { it != WeaponCategory.MELEE && it != WeaponCategory.EXPLOSIVE }) { cat ->
                            val sel = cat == selectedCategory
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) BrassAmber else IronSurfaceVariant)
                                    .clickable {
                                        selectedCategory = cat
                                        WeaponCatalog.allWeapons.firstOrNull { it.category == cat }?.let { selectedWeaponId = it.id }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(cat.label(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(WeaponCatalog.allWeapons.filter { it.category == selectedCategory }) { w ->
                            val sel = w.id == spec.id
                            val owned = w.id in unlockedSet || w.unlockCost == 0
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) AlliedCyan.copy(alpha = 0.25f) else IronSurfaceVariant)
                                    .border(1.dp, if (sel) AlliedCyan else BorderSteel, RoundedCornerShape(4.dp))
                                    .clickable { selectedWeaponId = w.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(if (owned) w.name else "${w.name} (${w.unlockCost} WB)", style = MaterialTheme.typography.labelMedium, color = if (owned) TextPrimary else BrassAmber)
                            }
                        }
                    }

                    // Stats & Equip / Unlock
                    val activeSpecs = remember(cust.activeSpecsCsv) { WeaponCatalog.validateSpecializations(cust.activeSpecs()) }
                    val effStats = remember(spec, activeSpecs) { WeaponCatalog.computeEffectiveStats(spec, activeSpecs) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${spec.name} · Nv ${cust.weaponLevel}", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                            Text(
                                "MAG ${effStats.magSize} · ${effStats.rpm} RPM · ADS ${(effStats.adsTimeSec * 1000).toInt()}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeSpecs.isNotEmpty()) SquadEmerald else TextSecondary
                            )
                        }
                        if (!isUnlocked) {
                            Button(
                                onClick = { onUnlockWeapon(spec.id, spec.unlockCost) },
                                enabled = canAfford,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassAmber,
                                    contentColor = IronBackground,
                                    disabledContainerColor = IronSurfaceVariant,
                                    disabledContentColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("unlock_weapon_button")
                            ) {
                                Text(
                                    if (canAfford) "${L10n.t(lang, "DESBLOQUEAR", "UNLOCK")} (${spec.unlockCost} WB)"
                                    else "${spec.unlockCost} WB"
                                )
                            }
                        } else if (activeSoldier != null) {
                            Button(
                                onClick = {
                                    if (!isEquipped) {
                                        val updated = if (spec.category == WeaponCategory.PISTOL) activeSoldier.copy(secondaryWeaponId = spec.id)
                                        else activeSoldier.copy(primaryWeaponId = spec.id)
                                        onEquipWeaponToSoldier(updated)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isEquipped) AlliedCyan else SquadEmerald,
                                    contentColor = IronBackground
                                ),
                                modifier = Modifier.testTag("equip_weapon_button")
                            ) {
                                Text(if (isEquipped) L10n.t(lang, "EQUIPADA", "EQUIPPED") else L10n.t(lang, "EQUIPAR", "EQUIP"))
                            }
                        }
                    }

                    StatProgressRow(L10n.t(lang, "DAÑO", "DAMAGE"), "${effStats.damage.toInt()}", effStats.damage / 110f, BrassAmber)
                    StatProgressRow(L10n.t(lang, "CADENCIA", "FIRE RATE"), "${effStats.rpm}", effStats.rpm / 1200f, AlliedCyan)
                    StatProgressRow(L10n.t(lang, "CONTROL", "CONTROL"), "${(100f - effStats.verticalRecoil * 22f).toInt().coerceIn(10, 99)}", 1f - (effStats.verticalRecoil / 4.5f), SquadEmerald)
                    StatProgressRow(L10n.t(lang, "MOVILIDAD", "MOBILITY"), "${(100f - effStats.adsTimeSec * 160f).toInt().coerceIn(15, 99)}", 1f - (effStats.adsTimeSec / 0.55f), BrassAmber)

                    // Optics & Finish
                    Text(L10n.t(lang, "MIRAS Y ACABADOS", "OPTICS & FINISHES"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OpticType.entries) { op ->
                            val sel = op == optic
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) BrassAmber else IronSurfaceVariant)
                                    .clickable { onSaveWeaponCust(cust.copy(opticId = op.id)) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) { Text(op.label(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary) }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(WeaponFinish.entries) { fin ->
                            val sel = fin == finish
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) AlliedCyan else IronSurfaceVariant)
                                    .clickable { onSaveWeaponCust(cust.copy(finishId = fin.id)) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) { Text(fin.label(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary) }
                        }
                    }

                    // Specialization Tree with trade-offs & Reset
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(L10n.t(lang, "ESPECIALIZACIONES (EQUILIBRADAS)", "SPECIALIZATIONS (TRADE-OFFS)"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                        Text(
                            L10n.t(lang, "Reiniciar", "Reset"),
                            style = MaterialTheme.typography.labelSmall,
                            color = AlliedCyan,
                            modifier = Modifier.clickable { onSaveWeaponCust(cust.copy(activeSpecsCsv = "")) }
                        )
                    }
                    WeaponCatalog.specializations.forEach { node ->
                        val active = node.id in activeSpecs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) SquadEmerald.copy(alpha = 0.2f) else IronSurfaceVariant)
                                .border(1.dp, if (active) SquadEmerald else BorderSteel, RoundedCornerShape(4.dp))
                                .clickable {
                                    val next = WeaponCatalog.toggleSpecialization(activeSpecs, node.id)
                                    onSaveWeaponCust(cust.copy(activeSpecsCsv = next.joinToString(",")))
                                }
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("T${node.tier} · ${L10n.t(lang, node.nameEs, node.nameEn)}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            Text("+${L10n.t(lang, node.prosEs, node.prosEn)} / ${L10n.t(lang, node.consEs, node.consEn)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            ScreenTopBar(L10n.t(lang, "ARMERÍA 3D", "3D ARMORY"), onBack)
                        }
                        Text("$warBonds WB", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                    }
                    Orbit3DControlsOverlay(viewer, onUpdateViewer, Modifier.fillMaxSize())
                }
                ArmoryInspector(Modifier.width(365.dp).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { ScreenTopBar(L10n.t(lang, "ARMERÍA 3D", "3D ARMORY"), onBack) }
                    Text("$warBonds WB", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                }
                Orbit3DControlsOverlay(viewer, onUpdateViewer, Modifier.fillMaxWidth().weight(0.35f))
                ArmoryInspector(Modifier.fillMaxWidth().weight(0.65f))
            }
        }
    }
}

@Composable
fun VehicleHangarScreen(
    lang: AppLanguage,
    profile: PlayerProfileEntity?,
    customizations: List<VehicleCustomizationEntity>,
    viewer: ViewerPreviewConfig,
    onUpdateViewer: ((ViewerPreviewConfig) -> ViewerPreviewConfig) -> Unit,
    onSaveVehicleCust: (VehicleCustomizationEntity) -> Unit,
    onUnlockVehicle: (String, Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedVehicleId by remember { mutableStateOf("sherman_m4") }
    val spec = VehicleCatalog.byId(selectedVehicleId)
    val cust = customizations.firstOrNull { it.vehicleId == spec.id } ?: VehicleCustomizationEntity(spec.id)
    val paint = VehiclePaint.entries.firstOrNull { it.id == cust.paintId } ?: VehiclePaint.FACTORY_OLIVE
    val unlockedSet = profile?.unlockedVehicles() ?: emptySet()
    val warBonds = profile?.warBonds ?: 0
    val unlocked = unlockedSet.contains(spec.id) || spec.unlockCost == 0
    val canAfford = warBonds >= spec.unlockCost

    LaunchedEffect(spec.id, paint, cust.wearLevel, cust.exteriorKitIndex) {
        onUpdateViewer {
            it.copy(
                vehicleId = spec.id,
                vehiclePaint = paint,
                vehicleWear = cust.wearLevel,
                vehicleExteriorKit = cust.exteriorKitIndex
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
        val isWide = maxWidth >= 560.dp

        @Composable
        fun HangarInspector(cardModifier: Modifier) {
            Card(
                colors = CardDefaults.cardColors(containerColor = IronSurface.copy(alpha = 0.91f)),
                modifier = cardModifier.border(1.dp, BorderSteel, RoundedCornerShape(8.dp))
            ) {
                Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VehicleCatalog.allVehicles) { v ->
                            val sel = v.id == spec.id
                            val owned = v.id in unlockedSet || v.unlockCost == 0
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) BrassAmber else IronSurfaceVariant)
                                    .clickable { selectedVehicleId = v.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    if (owned) v.name else "${v.name} (${v.unlockCost} WB)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) IronBackground else if (owned) TextPrimary else BrassAmber
                                )
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${spec.name} · Nv ${cust.vehicleLevel}", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                            Text("${spec.category.label(lang)} · ${L10n.t(lang, "Plazas", "Seats")}: ${spec.seats}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        if (!unlocked) {
                            Button(
                                onClick = { onUnlockVehicle(spec.id, spec.unlockCost) },
                                enabled = canAfford,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrassAmber,
                                    contentColor = IronBackground,
                                    disabledContainerColor = IronSurfaceVariant,
                                    disabledContentColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("unlock_vehicle_button")
                            ) {
                                Text(
                                    if (canAfford) "${L10n.t(lang, "DESBLOQUEAR", "UNLOCK")} (${spec.unlockCost} WB)"
                                    else "${spec.unlockCost} WB"
                                )
                            }
                        } else {
                            Text(L10n.t(lang, "EN SERVICIO", "IN SERVICE"), style = MaterialTheme.typography.labelMedium, color = SquadEmerald)
                        }
                    }

                    StatProgressRow(L10n.t(lang, "BLINDAJE", "ARMOR"), "${spec.maxHp.toInt()} HP", spec.maxHp / 1200f, SquadEmerald)
                    StatProgressRow(L10n.t(lang, "VELOCIDAD", "SPEED"), "${spec.maxSpeed.toInt()} m/s", spec.maxSpeed / 60f, AlliedCyan)
                    StatProgressRow(L10n.t(lang, "POTENCIA", "FIREPOWER"), "${spec.mainDamage.toInt()}", spec.mainDamage / 240f, BrassAmber)

                    Text(L10n.t(lang, "CAMUFLAJES HISTÓRICOS", "HISTORICAL PAINTS"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VehiclePaint.entries) { p ->
                            val sel = p == paint
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) AlliedCyan else IronSurfaceVariant)
                                    .clickable { onSaveVehicleCust(cust.copy(paintId = p.id)) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(p.label(lang), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                            }
                        }
                    }

                    Text("${L10n.t(lang, "Desgaste de batalla", "Battle wear")}: ${(cust.wearLevel * 100).toInt()}%")
                    Slider(
                        value = cust.wearLevel,
                        onValueChange = { onSaveVehicleCust(cust.copy(wearLevel = it)) },
                        colors = SliderDefaults.colors(thumbColor = BrassAmber, activeTrackColor = BrassAmber)
                    )

                    Text(L10n.t(lang, "KIT EXTERIOR", "EXTERIOR KIT"), style = MaterialTheme.typography.labelSmall, color = BrassAmber)
                    val kitLabels = listOf(
                        L10n.t(lang, "Kit #1 Estándar", "Kit #1 Standard"),
                        L10n.t(lang, "Kit #2 Faldones", "Kit #2 Armor Skirts"),
                        L10n.t(lang, "Kit #3 Suministros", "Kit #3 Field Pack")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        kitLabels.forEachIndexed { idx, label ->
                            val sel = cust.exteriorKitIndex == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sel) BrassAmber else IronSurfaceVariant)
                                    .clickable { onSaveVehicleCust(cust.copy(exteriorKitIndex = idx)) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { ScreenTopBar(L10n.t(lang, "HANGAR DE VEHÍCULOS 3D", "3D VEHICLE HANGAR"), onBack) }
                        Text("$warBonds WB", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                    }
                    Orbit3DControlsOverlay(viewer, onUpdateViewer, Modifier.fillMaxSize())
                }
                HangarInspector(Modifier.width(360.dp).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { ScreenTopBar(L10n.t(lang, "HANGAR DE VEHÍCULOS 3D", "3D VEHICLE HANGAR"), onBack) }
                    Text("$warBonds WB", style = MaterialTheme.typography.titleMedium, color = BrassAmber)
                }
                Orbit3DControlsOverlay(viewer, onUpdateViewer, Modifier.fillMaxWidth().weight(0.35f))
                HangarInspector(Modifier.fillMaxWidth().weight(0.65f))
            }
        }
    }
}

@Composable
fun ProgressionScreen(
    lang: AppLanguage,
    profile: PlayerProfileEntity?,
    history: List<MatchHistoryEntity>,
    onBack: () -> Unit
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
        ScreenTopBar(L10n.t(lang, "PROGRESIÓN, MEDALLAS E HISTORIAL", "PROGRESSION & SERVICE RECORD"), onBack)

        profile?.let { p ->
            val rankTitle = ProgressionCatalog.rankTitle(p.rank, lang)
            val xpIntoRank = (p.totalXp % 500L)
            val kd = if (p.deaths > 0) String.format("%.2f", p.kills.toFloat() / p.deaths.toFloat()) else "${p.kills}.00"
            Card(colors = CardDefaults.cardColors(containerColor = IronSurface), modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${p.callsign} · R${p.rank} $rankTitle", style = MaterialTheme.typography.titleLarge, color = BrassAmber)
                        Text("${p.warBonds} WB", style = MaterialTheme.typography.titleMedium, color = SquadEmerald)
                    }
                    LinearProgressIndicator(
                        progress = { xpIntoRank / 500f },
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                        color = BrassAmber,
                        trackColor = IronSurfaceVariant
                    )
                    Text("${p.totalXp} XP · ${xpIntoRank}/500 ${L10n.t(lang, "para siguiente rango", "to next rank")}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        "${L10n.t(lang, "Bajas", "Kills")}: ${p.kills} | ${L10n.t(lang, "Muertes", "Deaths")}: ${p.deaths} (K/D $kd) | ${L10n.t(lang, "Vehículos", "Armor")}: ${p.vehiclesDestroyed}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        "${L10n.t(lang, "Reanimaciones", "Revives")}: ${p.revives} | ${L10n.t(lang, "Capturas", "Captures")}: ${p.objectivesCaptured} | ${L10n.t(lang, "Victorias", "Wins")}: ${p.matchesWon}/${p.matchesPlayed}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Text("Asalto XP: ${p.assaultXp} · Médico XP: ${p.medicXp} · Apoyo XP: ${p.supportXp} · Recon XP: ${p.reconXp}", style = MaterialTheme.typography.labelSmall, color = AlliedCyan)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = IronSurface), modifier = Modifier.fillMaxWidth().border(1.dp, BorderSteel, RoundedCornerShape(8.dp))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val earned = p.earnedMedals()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(L10n.t(lang, "MEDALLAS DE COMBATE", "SERVICE MEDALS"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                        Text("${earned.size}/${ProgressionCatalog.medals.size}", style = MaterialTheme.typography.labelLarge, color = SquadEmerald)
                    }
                    ProgressionCatalog.medals.forEach { medal ->
                        val isEarned = medal.id in earned
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isEarned) SquadEmerald.copy(alpha = 0.14f) else IronSurfaceVariant)
                                .border(1.dp, if (isEarned) SquadEmerald else BorderSteel, RoundedCornerShape(6.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isEarned) Icons.Default.CheckCircle else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (isEarned) SquadEmerald else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(medal.title(lang), style = MaterialTheme.typography.titleSmall, color = if (isEarned) SquadEmerald else TextPrimary)
                                Text(medal.desc(lang), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        Text(L10n.t(lang, "HISTORIAL DE PARTIDAS", "MATCH HISTORY"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
        if (history.isEmpty()) {
            Text(L10n.t(lang, "Aún no hay partidas registradas.", "No completed matches yet."), color = TextSecondary)
        } else {
            history.forEach { h ->
                Card(colors = CardDefaults.cardColors(containerColor = IronSurface)) {
                    Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("${h.mapId.uppercase()} · ${h.modeId.uppercase()}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("K/D/A: ${h.kills}/${h.deaths}/${h.assists} · ${L10n.t(lang, "Capturas", "Cap")}: ${h.captures}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Text(if (h.victory) L10n.t(lang, "VICTORIA", "VICTORY") else L10n.t(lang, "DERROTA", "DEFEAT"), color = if (h.victory) SquadEmerald else Color(0xFFD85148), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    lang: AppLanguage,
    settings: GameSettings,
    hardware: HardwareCapabilities,
    diagnostics: RenderDiagnostics,
    onApplyProfile: (GraphicsProfile) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onOpenHudEditor: () -> Unit,
    onBack: () -> Unit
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
        ScreenTopBar(L10n.t(lang, "AJUSTES COMPLETOS Y DIAGNÓSTICO", "SETTINGS & DIAGNOSTICS"), onBack)

        // Language & Graphics
        Card(colors = CardDefaults.cardColors(containerColor = IronSurface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L10n.t(lang, "GRÁFICOS Y RENDIMIENTO (32/64-BIT)", "GRAPHICS & PERFORMANCE"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                val glLabel = if (hardware.supportsGlEs3) "GL ES 3.0" else "GL ES 2.0"
                Text("${hardware.deviceModel} · $glLabel · ${diagnostics.fps} FPS · RAM ${diagnostics.usedRamMb}MB / ${hardware.totalRamMb}MB", style = MaterialTheme.typography.labelSmall, color = AlliedCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GraphicsProfile.entries.forEach { gfx ->
                        val sel = gfx == settings.graphicsProfile
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) BrassAmber else IronSurfaceVariant)
                                .clickable { onApplyProfile(gfx) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(gfx.id.uppercase(), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                        }
                    }
                }
                Text("${L10n.t(lang, "Escala de resolución", "Resolution scale")}: ${(settings.resolutionScale * 100).toInt()}%")
                Slider(value = settings.resolutionScale, onValueChange = { v -> onUpdateSettings { it.copy(resolutionScale = v) } }, valueRange = 0.5f..1.0f)
                Text("${L10n.t(lang, "Distancia de dibujado", "Draw distance")}: ${settings.drawDistance.toInt()}m")
                Slider(value = settings.drawDistance, onValueChange = { v -> onUpdateSettings { it.copy(drawDistance = v) } }, valueRange = 90f..280f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Resolución Dinámica Anti-Lag", "Dynamic Resolution Scaling"))
                    Switch(checked = settings.dynamicResolution, onCheckedChange = { c -> onUpdateSettings { it.copy(dynamicResolution = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Mostrar Diagnóstico FPS/RAM", "Show FPS/RAM Diagnostics"))
                    Switch(checked = settings.showPerformanceOverlay, onCheckedChange = { c -> onUpdateSettings { it.copy(showPerformanceOverlay = c) } })
                }
            }
        }

        // Controls + HUD Editor
        Card(colors = CardDefaults.cardColors(containerColor = IronSurface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L10n.t(lang, "CONTROLES Y EDITOR DE HUD", "CONTROLS & HUD EDITOR"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                Button(
                    onClick = onOpenHudEditor,
                    modifier = Modifier.fillMaxWidth().testTag("open_hud_editor"),
                    colors = ButtonDefaults.buttonColors(containerColor = AlliedCyan, contentColor = IronBackground)
                ) {
                    Text(L10n.t(lang, "ABRIR EDITOR INTERACTIVO DE HUD", "OPEN INTERACTIVE HUD EDITOR"))
                }
                Text("${L10n.t(lang, "Sensibilidad Cámara", "Look Sensitivity")}: ${"%.2f".format(settings.lookSensitivity)}")
                Slider(value = settings.lookSensitivity, onValueChange = { v -> onUpdateSettings { it.copy(lookSensitivity = v) } }, valueRange = 0.3f..2.5f)
                Text("${L10n.t(lang, "Sensibilidad Mira (ADS)", "ADS Sensitivity")}: ${"%.2f".format(settings.adsSensitivity)}")
                Slider(value = settings.adsSensitivity, onValueChange = { v -> onUpdateSettings { it.copy(adsSensitivity = v) } }, valueRange = 0.25f..1.5f)
                Text(L10n.t(lang, "Esquema de Dedos (HUD)", "Finger Layout Preset"), style = MaterialTheme.typography.labelMedium, color = AlliedCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(2, 3, 4).forEach { fingers ->
                        val sel = settings.fingerLayoutPreset == fingers
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) BrassAmber else IronSurfaceVariant)
                                .clickable { onUpdateSettings { it.copy(fingerLayoutPreset = fingers) } }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$fingers ${L10n.t(lang, "Dedos", "Fingers")}", style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary)
                        }
                    }
                }
                Text("${L10n.t(lang, "Espaciado Botones HUD", "HUD Button Spacing")}: ${(settings.hudButtonSpacing * 100).toInt()}%")
                Slider(value = settings.hudButtonSpacing, onValueChange = { v -> onUpdateSettings { it.copy(hudButtonSpacing = v) } }, valueRange = 0.6f..1.6f)
                val ctx = LocalContext.current
                val hasGyro = remember(ctx) { hasGyroscopeSensor(ctx) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(L10n.t(lang, "Apuntado con Giroscopio", "Gyroscope Aiming"))
                        if (!hasGyro) {
                            Text(
                                L10n.t(lang, "Sensor giroscopio no detectado en este dispositivo", "No gyroscope sensor detected on this device"),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(checked = settings.gyroEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(gyroEnabled = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Joystick Flotante", "Floating Joystick"))
                    Switch(checked = settings.floatingJoystick, onCheckedChange = { c -> onUpdateSettings { it.copy(floatingJoystick = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Modo Zurdos (Invertir Lados)", "Left-Handed Controls"))
                    Switch(checked = settings.leftHandedMode, onCheckedChange = { c -> onUpdateSettings { it.copy(leftHandedMode = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Disparo Automático Opcional", "Optional Auto-Fire"))
                    Switch(checked = settings.autoFireEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(autoFireEnabled = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Asistencia de Apuntado", "Aim Assist"))
                    Switch(checked = settings.aimAssistEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(aimAssistEnabled = c) } })
                }
            }
        }

        // Audio & Gameplay & Accessibility
        Card(colors = CardDefaults.cardColors(containerColor = IronSurface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(L10n.t(lang, "AUDIO, JUGABILIDAD Y ACCESIBILIDAD", "AUDIO, GAMEPLAY & ACCESSIBILITY"), style = MaterialTheme.typography.labelLarge, color = BrassAmber)
                Text("${L10n.t(lang, "Volumen General", "Master Volume")}: ${(settings.masterVolume * 100).toInt()}%")
                Slider(value = settings.masterVolume, onValueChange = { v -> onUpdateSettings { it.copy(masterVolume = v) } })
                Text("${L10n.t(lang, "Efectos (SFX)", "Effects")}: ${(settings.sfxVolume * 100).toInt()}%")
                Slider(value = settings.sfxVolume, onValueChange = { v -> onUpdateSettings { it.copy(sfxVolume = v) } })
                Text("${L10n.t(lang, "Voces y Radio", "Voices & Radio")}: ${(settings.voiceVolume * 100).toInt()}%")
                Slider(value = settings.voiceVolume, onValueChange = { v -> onUpdateSettings { it.copy(voiceVolume = v) } })
                Text("${L10n.t(lang, "Campo de Visión (FOV)", "Field of View")}: ${settings.fovDegrees.toInt()}°")
                Slider(value = settings.fovDegrees, onValueChange = { v -> onUpdateSettings { it.copy(fovDegrees = v) } }, valueRange = 55f..92f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Idioma / Language", "Language / Idioma"))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { l ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (settings.language == l) BrassAmber else IronSurfaceVariant)
                                    .clickable { onUpdateSettings { it.copy(language = l) } }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text(l.code.uppercase(), color = if (settings.language == l) IronBackground else TextPrimary) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Subtítulos y Alertas de Radio", "Subtitles & Radio Alerts"))
                    Switch(checked = settings.subtitlesEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(subtitlesEnabled = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Vibración Táctil", "Haptic Vibration"))
                    Switch(checked = settings.vibrationEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(vibrationEnabled = c) } })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(L10n.t(lang, "Alto Contraste HUD", "High Contrast HUD"))
                    Switch(checked = settings.highContrastHud, onCheckedChange = { c -> onUpdateSettings { it.copy(highContrastHud = c) } })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColorblindMode.entries.forEach { cb ->
                        val sel = cb == settings.colorblindMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) BrassAmber else IronSurfaceVariant)
                                .clickable { onUpdateSettings { it.copy(colorblindMode = cb) } }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(cb.label(lang).take(8), style = MaterialTheme.typography.labelSmall, color = if (sel) IronBackground else TextPrimary) }
                    }
                }
            }
        }
    }
}

data class HudOffsets(
    val joyX: Float = 0f,
    val joyY: Float = 0f,
    val fireX: Float = 0f,
    val fireY: Float = 0f
)

fun parseHudOffsets(json: String): HudOffsets {
    if (json.isBlank()) return HudOffsets()
    var jx = 0f
    var jy = 0f
    var fx = 0f
    var fy = 0f
    json.split(";").forEach { part ->
        when {
            part.startsWith("joy:") -> {
                val nums = part.removePrefix("joy:").split(",")
                jx = nums.getOrNull(0)?.toFloatOrNull() ?: 0f
                jy = nums.getOrNull(1)?.toFloatOrNull() ?: 0f
            }
            part.startsWith("fire:") -> {
                val nums = part.removePrefix("fire:").split(",")
                fx = nums.getOrNull(0)?.toFloatOrNull() ?: 0f
                fy = nums.getOrNull(1)?.toFloatOrNull() ?: 0f
            }
        }
    }
    return HudOffsets(
        joyX = jx.coerceIn(-220f, 220f),
        joyY = jy.coerceIn(-220f, 220f),
        fireX = fx.coerceIn(-220f, 220f),
        fireY = fy.coerceIn(-220f, 220f)
    )
}

@Composable
fun HudEditorScreen(
    lang: AppLanguage,
    settings: GameSettings,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val initialOffsets = remember(settings.hudOffsetsJson) { parseHudOffsets(settings.hudOffsetsJson) }
    var joyOffX by remember(settings.hudOffsetsJson) { mutableFloatStateOf(initialOffsets.joyX) }
    var joyOffY by remember(settings.hudOffsetsJson) { mutableFloatStateOf(initialOffsets.joyY) }
    var fireOffX by remember(settings.hudOffsetsJson) { mutableFloatStateOf(initialOffsets.fireX) }
    var fireOffY by remember(settings.hudOffsetsJson) { mutableFloatStateOf(initialOffsets.fireY) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScreenTopBar(L10n.t(lang, "EDITOR DE CONTROLES TÁCTILES", "TOUCH HUD LAYOUT EDITOR"), onBack)
            Text(L10n.t(lang, "Arrastra los controles y ajusta escala/opacidad", "Drag controls and tune scale & opacity"), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("${L10n.t(lang, "Tamaño", "Scale")}: ${(settings.hudScale * 100).toInt()}%")
                    Slider(value = settings.hudScale, onValueChange = { v -> onUpdateSettings { it.copy(hudScale = v) } }, valueRange = 0.75f..1.45f)
                }
                Column(Modifier.weight(1f)) {
                    Text("${L10n.t(lang, "Opacidad", "Opacity")}: ${(settings.hudOpacity * 100).toInt()}%")
                    Slider(value = settings.hudOpacity, onValueChange = { v -> onUpdateSettings { it.copy(hudOpacity = v) } }, valueRange = 0.35f..1.0f)
                }
                Column(Modifier.weight(1f)) {
                    Text("${L10n.t(lang, "Espaciado", "Spacing")}: ${(settings.hudButtonSpacing * 100).toInt()}%")
                    Slider(value = settings.hudButtonSpacing, onValueChange = { v -> onUpdateSettings { it.copy(hudButtonSpacing = v) } }, valueRange = 0.6f..1.6f)
                }
            }
        }

        // Draggable Joystick Preview
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset { IntOffset(joyOffX.roundToInt(), joyOffY.roundToInt()) }
                .size((110 * settings.hudScale).dp)
                .clip(CircleShape)
                .background(AlliedCyan.copy(alpha = settings.hudOpacity * 0.35f))
                .border(2.dp, AlliedCyan, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        joyOffX = (joyOffX + drag.x).coerceIn(-220f, 220f)
                        joyOffY = (joyOffY + drag.y).coerceIn(-220f, 220f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text("JOYSTICK", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }

        // Draggable Fire Preview
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset { IntOffset(fireOffX.roundToInt(), fireOffY.roundToInt()) }
                .size((84 * settings.hudScale).dp)
                .clip(CircleShape)
                .background(BrassAmber.copy(alpha = settings.hudOpacity * 0.55f))
                .border(2.dp, BrassAmber, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        fireOffX = (fireOffX + drag.x).coerceIn(-220f, 220f)
                        fireOffY = (fireOffY + drag.y).coerceIn(-220f, 220f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(L10n.t(lang, "DISPARAR", "FIRE"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
        }

        Row(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    joyOffX = 0f; joyOffY = 0f; fireOffX = 0f; fireOffY = 0f
                    onUpdateSettings { it.copy(hudOffsetsJson = "", hudScale = 1.0f, hudOpacity = 0.78f, hudButtonSpacing = 1.0f) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = IronSurfaceElevated, contentColor = TextPrimary)
            ) {
                Text(L10n.t(lang, "RESTABLECER", "RESET"))
            }
            Button(
                onClick = {
                    onUpdateSettings { it.copy(hudOffsetsJson = "joy:$joyOffX,$joyOffY;fire:$fireOffX,$fireOffY") }
                    onBack()
                },
                colors = ButtonDefaults.buttonColors(containerColor = SquadEmerald, contentColor = IronBackground)
            ) {
                Text(L10n.t(lang, "GUARDAR PERFIL HUD", "SAVE HUD PROFILE"))
            }
        }
    }
}
