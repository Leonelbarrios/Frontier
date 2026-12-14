package com.example.game.save

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.core.AppLanguage
import com.example.game.core.ColorblindMode
import com.example.game.core.CombatClass
import com.example.game.core.CombatRole
import com.example.game.core.Faction
import com.example.game.core.GraphicsProfile
import com.example.game.core.HardwareDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "frontline_settings")

data class GameSettings(
    val language: AppLanguage = AppLanguage.ES,
    val graphicsProfile: GraphicsProfile = GraphicsProfile.LOW,
    val resolutionScale: Float = 0.70f,
    val shadowsEnabled: Boolean = false,
    val drawDistance: Float = 155f,
    val vegetationDensity: Float = 0.55f,
    val targetFps: Int = 30,
    val dynamicResolution: Boolean = true,
    val fovDegrees: Float = 68f,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val musicVolume: Float = 0.55f,
    val voiceVolume: Float = 0.85f,
    val ambientVolume: Float = 0.70f,
    val lookSensitivity: Float = 1.0f,
    val adsSensitivity: Float = 0.72f,
    val gyroEnabled: Boolean = false,
    val aimAssistEnabled: Boolean = true,
    val autoFireEnabled: Boolean = false,
    val floatingJoystick: Boolean = true,
    val leftHandedMode: Boolean = false,
    val fingerLayoutPreset: Int = 2, // 2, 3, or 4 fingers
    val hudOpacity: Float = 0.78f,
    val hudScale: Float = 1.0f,
    val hudButtonSpacing: Float = 1.0f,
    val hudOffsetsJson: String = "",
    val subtitlesEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val colorblindMode: ColorblindMode = ColorblindMode.NONE,
    val highContrastHud: Boolean = false,
    val showPerformanceOverlay: Boolean = false
)

class FrontlineRepository(private val context: Context) {
    private val db = FrontlineDatabase.getInstance(context)
    private val dao = db.dao()

    private object Keys {
        val LANG = stringPreferencesKey("lang")
        val PROFILE = stringPreferencesKey("gfx_profile")
        val RES_SCALE = floatPreferencesKey("res_scale")
        val SHADOWS = booleanPreferencesKey("shadows")
        val DRAW_DIST = floatPreferencesKey("draw_dist")
        val VEG = floatPreferencesKey("veg_density")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val DYN_RES = booleanPreferencesKey("dyn_res")
        val FOV = floatPreferencesKey("fov")
        val VOL_MASTER = floatPreferencesKey("vol_master")
        val VOL_SFX = floatPreferencesKey("vol_sfx")
        val VOL_MUSIC = floatPreferencesKey("vol_music")
        val VOL_VOICE = floatPreferencesKey("vol_voice")
        val VOL_AMBIENT = floatPreferencesKey("vol_ambient")
        val LOOK_SENS = floatPreferencesKey("look_sens")
        val ADS_SENS = floatPreferencesKey("ads_sens")
        val GYRO = booleanPreferencesKey("gyro")
        val AIM_ASSIST = booleanPreferencesKey("aim_assist")
        val AUTO_FIRE = booleanPreferencesKey("auto_fire")
        val FLOAT_JOY = booleanPreferencesKey("float_joy")
        val LEFT_HANDED = booleanPreferencesKey("left_handed")
        val FINGER_PRESET = intPreferencesKey("finger_preset")
        val HUD_OPACITY = floatPreferencesKey("hud_opacity")
        val HUD_SCALE = floatPreferencesKey("hud_scale")
        val HUD_SPACING = floatPreferencesKey("hud_spacing")
        val HUD_OFFSETS = stringPreferencesKey("hud_offsets")
        val SUBTITLES = booleanPreferencesKey("subtitles")
        val VIBRATION = booleanPreferencesKey("vibration")
        val COLORBLIND = stringPreferencesKey("colorblind")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val PERF_OVERLAY = booleanPreferencesKey("perf_overlay")
    }

    val settingsFlow: Flow<GameSettings> = context.settingsDataStore.data.map { p ->
        val gfx = GraphicsProfile.entries.firstOrNull { it.id == p[Keys.PROFILE] } ?: GraphicsProfile.LOW
        GameSettings(
            language = AppLanguage.entries.firstOrNull { it.code == p[Keys.LANG] } ?: AppLanguage.ES,
            graphicsProfile = gfx,
            resolutionScale = p[Keys.RES_SCALE] ?: gfx.renderScale,
            shadowsEnabled = p[Keys.SHADOWS] ?: gfx.shadowsEnabled,
            drawDistance = p[Keys.DRAW_DIST] ?: gfx.drawDistance,
            vegetationDensity = p[Keys.VEG] ?: gfx.vegetationDensity,
            targetFps = p[Keys.TARGET_FPS] ?: gfx.targetFps,
            dynamicResolution = p[Keys.DYN_RES] ?: gfx.dynamicResolution,
            fovDegrees = p[Keys.FOV] ?: 68f,
            masterVolume = p[Keys.VOL_MASTER] ?: 0.85f,
            sfxVolume = p[Keys.VOL_SFX] ?: 0.90f,
            musicVolume = p[Keys.VOL_MUSIC] ?: 0.55f,
            voiceVolume = p[Keys.VOL_VOICE] ?: 0.85f,
            ambientVolume = p[Keys.VOL_AMBIENT] ?: 0.70f,
            lookSensitivity = p[Keys.LOOK_SENS] ?: 1.0f,
            adsSensitivity = p[Keys.ADS_SENS] ?: 0.72f,
            gyroEnabled = p[Keys.GYRO] ?: false,
            aimAssistEnabled = p[Keys.AIM_ASSIST] ?: true,
            autoFireEnabled = p[Keys.AUTO_FIRE] ?: false,
            floatingJoystick = p[Keys.FLOAT_JOY] ?: true,
            leftHandedMode = p[Keys.LEFT_HANDED] ?: false,
            fingerLayoutPreset = p[Keys.FINGER_PRESET] ?: 2,
            hudOpacity = p[Keys.HUD_OPACITY] ?: 0.78f,
            hudScale = p[Keys.HUD_SCALE] ?: 1.0f,
            hudButtonSpacing = p[Keys.HUD_SPACING] ?: 1.0f,
            hudOffsetsJson = p[Keys.HUD_OFFSETS] ?: "",
            subtitlesEnabled = p[Keys.SUBTITLES] ?: true,
            vibrationEnabled = p[Keys.VIBRATION] ?: true,
            colorblindMode = ColorblindMode.entries.firstOrNull { it.id == p[Keys.COLORBLIND] } ?: ColorblindMode.NONE,
            highContrastHud = p[Keys.HIGH_CONTRAST] ?: false,
            showPerformanceOverlay = p[Keys.PERF_OVERLAY] ?: false
        )
    }

    val profileFlow: Flow<PlayerProfileEntity?> = dao.observeProfile()
    val soldiersFlow: Flow<List<SoldierRecordEntity>> = dao.observeSoldiers()
    val weaponCustomizationsFlow: Flow<List<WeaponCustomizationEntity>> = dao.observeWeaponCustomizations()
    val vehicleCustomizationsFlow: Flow<List<VehicleCustomizationEntity>> = dao.observeVehicleCustomizations()
    val matchHistoryFlow: Flow<List<MatchHistoryEntity>> = dao.observeMatchHistory()

    suspend fun ensureInitialized() {
        val existing = dao.getProfile()
        if (existing == null) {
            dao.upsertProfile(PlayerProfileEntity())
            val hw = HardwareDetector.detect(context)
            applyGraphicsProfile(hw.recommendedProfile)
        }
        val soldiers = dao.getSoldiers()
        if (soldiers.isEmpty()) {
            val s1 = dao.upsertSoldier(
                SoldierRecordEntity(
                    name = "Vance (Asalto)",
                    factionId = Faction.UK.id,
                    combatClassId = CombatClass.ASSAULT.id,
                    combatRoleId = CombatRole.GRENADIER.id,
                    primaryWeaponId = "stg_44",
                    secondaryWeaponId = "m1911"
                )
            ).toInt()
            dao.upsertSoldier(
                SoldierRecordEntity(
                    name = "Hayes (Médico)",
                    factionId = Faction.UK.id,
                    combatClassId = CombatClass.MEDIC.id,
                    combatRoleId = CombatRole.FIELD_SURGEON.id,
                    primaryWeaponId = "sten_mk2",
                    secondaryWeaponId = "webley_mk6",
                    uniformStyle = 1
                )
            )
            dao.upsertSoldier(
                SoldierRecordEntity(
                    name = "Keller (Apoyo)",
                    factionId = Faction.GERMANY.id,
                    combatClassId = CombatClass.SUPPORT.id,
                    combatRoleId = CombatRole.ENGINEER.id,
                    primaryWeaponId = "bren_lmg",
                    secondaryWeaponId = "p08_luger",
                    uniformStyle = 2
                )
            )
            dao.upsertSoldier(
                SoldierRecordEntity(
                    name = "Takahashi (Recon)",
                    factionId = Faction.USA.id,
                    combatClassId = CombatClass.RECON.id,
                    combatRoleId = CombatRole.SNIPER.id,
                    primaryWeaponId = "lee_enfield",
                    secondaryWeaponId = "walther_ppk",
                    uniformStyle = 3
                )
            )
            dao.getProfile()?.let {
                dao.upsertProfile(it.copy(activeSoldierId = s1))
            }
        }
    }

    suspend fun applyGraphicsProfile(profile: GraphicsProfile) {
        context.settingsDataStore.edit { p ->
            p[Keys.PROFILE] = profile.id
            p[Keys.RES_SCALE] = profile.renderScale
            p[Keys.SHADOWS] = profile.shadowsEnabled
            p[Keys.DRAW_DIST] = profile.drawDistance
            p[Keys.VEG] = profile.vegetationDensity
            p[Keys.TARGET_FPS] = profile.targetFps
            p[Keys.DYN_RES] = profile.dynamicResolution
        }
    }

    suspend fun updateSettings(transform: (GameSettings) -> GameSettings, current: GameSettings) {
        val next = transform(current)
        context.settingsDataStore.edit { p ->
            p[Keys.LANG] = next.language.code
            p[Keys.PROFILE] = next.graphicsProfile.id
            p[Keys.RES_SCALE] = next.resolutionScale
            p[Keys.SHADOWS] = next.shadowsEnabled
            p[Keys.DRAW_DIST] = next.drawDistance
            p[Keys.VEG] = next.vegetationDensity
            p[Keys.TARGET_FPS] = next.targetFps
            p[Keys.DYN_RES] = next.dynamicResolution
            p[Keys.FOV] = next.fovDegrees
            p[Keys.VOL_MASTER] = next.masterVolume
            p[Keys.VOL_SFX] = next.sfxVolume
            p[Keys.VOL_MUSIC] = next.musicVolume
            p[Keys.VOL_VOICE] = next.voiceVolume
            p[Keys.VOL_AMBIENT] = next.ambientVolume
            p[Keys.LOOK_SENS] = next.lookSensitivity
            p[Keys.ADS_SENS] = next.adsSensitivity
            p[Keys.GYRO] = next.gyroEnabled
            p[Keys.AIM_ASSIST] = next.aimAssistEnabled
            p[Keys.AUTO_FIRE] = next.autoFireEnabled
            p[Keys.FLOAT_JOY] = next.floatingJoystick
            p[Keys.LEFT_HANDED] = next.leftHandedMode
            p[Keys.FINGER_PRESET] = next.fingerLayoutPreset
            p[Keys.HUD_OPACITY] = next.hudOpacity
            p[Keys.HUD_SCALE] = next.hudScale
            p[Keys.HUD_SPACING] = next.hudButtonSpacing
            p[Keys.HUD_OFFSETS] = next.hudOffsetsJson
            p[Keys.SUBTITLES] = next.subtitlesEnabled
            p[Keys.VIBRATION] = next.vibrationEnabled
            p[Keys.COLORBLIND] = next.colorblindMode.id
            p[Keys.HIGH_CONTRAST] = next.highContrastHud
            p[Keys.PERF_OVERLAY] = next.showPerformanceOverlay
        }
    }

    suspend fun completeFirstBoot(callsign: String) {
        val cur = dao.getProfile() ?: PlayerProfileEntity()
        dao.upsertProfile(cur.copy(callsign = callsign.ifBlank { "Soldado" }, firstBootCompleted = true))
    }

    suspend fun saveSoldier(soldier: SoldierRecordEntity): Int {
        return dao.upsertSoldier(soldier).toInt()
    }

    suspend fun deleteSoldier(id: Int) {
        if (dao.getSoldiers().size > 1) {
            dao.deleteSoldier(id)
        }
    }

    suspend fun setActiveSoldier(id: Int) {
        dao.getProfile()?.let { dao.upsertProfile(it.copy(activeSoldierId = id)) }
    }

    suspend fun saveWeaponCustomization(cust: WeaponCustomizationEntity) {
        dao.upsertWeaponCustomization(cust)
    }

    suspend fun saveVehicleCustomization(cust: VehicleCustomizationEntity) {
        dao.upsertVehicleCustomization(cust)
    }

    suspend fun unlockWeapon(weaponId: String, cost: Int): Boolean {
        val cur = dao.getProfile() ?: return false
        if (cur.warBonds < cost) return false
        val set = cur.unlockedWeapons().toMutableSet()
        if (!set.add(weaponId)) return true
        dao.upsertProfile(
            cur.copy(
                warBonds = cur.warBonds - cost,
                unlockedWeaponsCsv = set.joinToString(",")
            )
        )
        return true
    }

    suspend fun unlockVehicle(vehicleId: String, cost: Int): Boolean {
        val cur = dao.getProfile() ?: return false
        if (cur.warBonds < cost) return false
        val set = cur.unlockedVehicles().toMutableSet()
        if (!set.add(vehicleId)) return true
        dao.upsertProfile(
            cur.copy(
                warBonds = cur.warBonds - cost,
                unlockedVehiclesCsv = set.joinToString(",")
            )
        )
        return true
    }

    suspend fun recordMatchResult(
        mapId: String,
        modeId: String,
        combatClass: CombatClass,
        weaponId: String,
        vehicleId: String?,
        victory: Boolean,
        kills: Int,
        deaths: Int,
        assists: Int,
        revives: Int,
        captures: Int,
        vehiclesDestroyed: Int,
        score: Int,
        campaignMissionId: String? = null
    ) {
        val cur = dao.getProfile() ?: PlayerProfileEntity()
        val earnedXp = (score + if (victory) 250 else 90).toLong()
        val earnedBonds = (score / 12) + if (victory) 120 else 50
        val medals = cur.earnedMedals().toMutableSet()
        if (kills >= 10) medals.add("medal_marksman")
        if (revives >= 3) medals.add("medal_lifesaver")
        if (captures >= 2) medals.add("medal_vanguard")
        if (vehiclesDestroyed >= 1) medals.add("medal_tank_hunter")
        if (victory) medals.add("medal_iron_cross_service")

        val missions = cur.completedMissions().toMutableSet()
        if (victory && campaignMissionId != null) {
            missions.add(campaignMissionId)
            medals.add("medal_campaign_hero")
        }
        val nextWins = cur.matchesWon + if (victory) 1 else 0
        if (nextWins >= 10) medals.add("medal_veteran_campaign")

        dao.upsertProfile(
            cur.copy(
                totalXp = cur.totalXp + earnedXp,
                warBonds = cur.warBonds + earnedBonds,
                kills = cur.kills + kills,
                deaths = cur.deaths + deaths,
                assists = cur.assists + assists,
                revives = cur.revives + revives,
                objectivesCaptured = cur.objectivesCaptured + captures,
                vehiclesDestroyed = cur.vehiclesDestroyed + vehiclesDestroyed,
                matchesPlayed = cur.matchesPlayed + 1,
                matchesWon = nextWins,
                assaultXp = cur.assaultXp + if (combatClass == CombatClass.ASSAULT) earnedXp else 0L,
                medicXp = cur.medicXp + if (combatClass == CombatClass.MEDIC) earnedXp else 0L,
                supportXp = cur.supportXp + if (combatClass == CombatClass.SUPPORT) earnedXp else 0L,
                reconXp = cur.reconXp + if (combatClass == CombatClass.RECON) earnedXp else 0L,
                completedMissionsCsv = missions.joinToString(","),
                earnedMedalsCsv = medals.joinToString(",")
            )
        )

        val wCust = dao.getWeaponCustomization(weaponId) ?: WeaponCustomizationEntity(weaponId)
        dao.upsertWeaponCustomization(wCust.copy(weaponXp = wCust.weaponXp + earnedXp / 2))

        if (vehicleId != null) {
            val vCust = dao.getVehicleCustomization(vehicleId) ?: VehicleCustomizationEntity(vehicleId)
            dao.upsertVehicleCustomization(vCust.copy(vehicleXp = vCust.vehicleXp + earnedXp / 2))
        }

        dao.insertMatchHistory(
            MatchHistoryEntity(
                timestampMs = System.currentTimeMillis(),
                mapId = mapId,
                modeId = modeId,
                victory = victory,
                kills = kills,
                deaths = deaths,
                assists = assists,
                revives = revives,
                captures = captures,
                score = score
            )
        )
    }
}
