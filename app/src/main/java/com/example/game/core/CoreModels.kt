package com.example.game.core

import kotlin.math.sqrt

data class Vec3(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f
) {
    fun copyFrom(other: Vec3) {
        x = other.x; y = other.y; z = other.z
    }

    fun set(nx: Float, ny: Float, nz: Float) {
        x = nx; y = ny; z = nz
    }

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun lengthSq(): Float = x * x + y * y + z * z

    fun horizontalDistTo(other: Vec3): Float {
        val dx = x - other.x
        val dz = z - other.z
        return sqrt(dx * dx + dz * dz)
    }

    fun distTo(other: Vec3): Float {
        val dx = x - other.x
        val dy = y - other.y
        val dz = z - other.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 1f)
    }

    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

enum class AppLanguage(val code: String, val displayName: String) {
    ES("es", "Español"),
    EN("en", "English")
}

enum class Faction(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val uniformR: Float,
    val uniformG: Float,
    val uniformB: Float,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val helmetStyle: HelmetStyle,
    val side: TeamSide
) {
    UK(
        id = "uk",
        nameEs = "Reino Unido",
        nameEn = "United Kingdom",
        uniformR = 0.44f, uniformG = 0.40f, uniformB = 0.28f,
        accentR = 0.28f, accentG = 0.34f, accentB = 0.24f,
        helmetStyle = HelmetStyle.BRODIE,
        side = TeamSide.ALLIES
    ),
    GERMANY(
        id = "germany",
        nameEs = "Alemania",
        nameEn = "Germany",
        uniformR = 0.31f, uniformG = 0.34f, uniformB = 0.32f,
        accentR = 0.18f, accentG = 0.20f, accentB = 0.20f,
        helmetStyle = HelmetStyle.STAHLHELM,
        side = TeamSide.AXIS
    ),
    USA(
        id = "usa",
        nameEs = "Estados Unidos",
        nameEn = "United States",
        uniformR = 0.37f, uniformG = 0.42f, uniformB = 0.28f,
        accentR = 0.48f, accentG = 0.44f, accentB = 0.30f,
        helmetStyle = HelmetStyle.M1_POT,
        side = TeamSide.ALLIES
    ),
    JAPAN(
        id = "japan",
        nameEs = "Japón",
        nameEn = "Japan",
        uniformR = 0.46f, uniformG = 0.42f, uniformB = 0.26f,
        accentR = 0.34f, accentG = 0.30f, accentB = 0.19f,
        helmetStyle = HelmetStyle.TYPE90,
        side = TeamSide.AXIS
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.ES) nameEs else nameEn
}

enum class TeamSide { ALLIES, AXIS }

enum class HelmetStyle { BRODIE, STAHLHELM, M1_POT, TYPE90, FIELD_CAP, TANKER_HOOD }

enum class CombatClass(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val descEs: String,
    val descEn: String,
    val speedMult: Float,
    val adsSpeedMult: Float,
    val buildSpeedMult: Float,
    val reviveSpeedMult: Float,
    val defaultPrimaryId: String,
    val defaultSecondaryId: String,
    val primaryGadgetEs: String,
    val primaryGadgetEn: String,
    val secondaryGadgetEs: String,
    val secondaryGadgetEn: String
) {
    ASSAULT(
        id = "assault",
        nameEs = "Asalto",
        nameEn = "Assault",
        descEs = "Combate frontal y destrucción de blindados",
        descEn = "Frontline combat and vehicle destruction",
        speedMult = 1.04f,
        adsSpeedMult = 1.05f,
        buildSpeedMult = 1.0f,
        reviveSpeedMult = 0.7f,
        defaultPrimaryId = "stg_44",
        defaultSecondaryId = "m1911",
        primaryGadgetEs = "Lanzador Antitanque",
        primaryGadgetEn = "AT Launcher",
        secondaryGadgetEs = "Explosivo Adhesivo",
        secondaryGadgetEn = "Sticky Dynamite"
    ),
    MEDIC(
        id = "medic",
        nameEs = "Médico",
        nameEn = "Medic",
        descEs = "Curación rápida, humo táctico y reanimación",
        descEn = "Field healing, tactical smoke, and fast revive",
        speedMult = 1.06f,
        adsSpeedMult = 1.08f,
        buildSpeedMult = 1.0f,
        reviveSpeedMult = 1.85f,
        defaultPrimaryId = "mp40",
        defaultSecondaryId = "webley_mk6",
        primaryGadgetEs = "Botiquín de Campaña",
        primaryGadgetEn = "Medical Crate",
        secondaryGadgetEs = "Jeringa y Humo",
        secondaryGadgetEn = "Revive Syringe & Smoke"
    ),
    SUPPORT(
        id = "support",
        nameEs = "Apoyo",
        nameEn = "Support",
        descEs = "Munición, fuego de supresión y fortificación veloz",
        descEn = "Ammunition, suppression fire, and rapid fortifications",
        speedMult = 0.96f,
        adsSpeedMult = 0.94f,
        buildSpeedMult = 2.1f,
        reviveSpeedMult = 0.7f,
        defaultPrimaryId = "bren_lmg",
        defaultSecondaryId = "p08_luger",
        primaryGadgetEs = "Caja de Munición",
        primaryGadgetEn = "Ammo Crate",
        secondaryGadgetEs = "Soplete y Minas AT",
        secondaryGadgetEn = "Repair Tool & AT Mine"
    ),
    RECON(
        id = "recon",
        nameEs = "Reconocimiento",
        nameEn = "Recon",
        descEs = "Precisión a larga distancia, marcado y balizas",
        descEn = "Long-range precision, spotting, and spawn beacons",
        speedMult = 1.02f,
        adsSpeedMult = 1.12f,
        buildSpeedMult = 1.0f,
        reviveSpeedMult = 0.7f,
        defaultPrimaryId = "lee_enfield",
        defaultSecondaryId = "walther_ppk",
        primaryGadgetEs = "Bengala de Marcado",
        primaryGadgetEn = "Spotting Flare",
        secondaryGadgetEs = "Radiofaro Táctico",
        secondaryGadgetEn = "Spawn Beacon"
    );

    fun title(lang: AppLanguage) = if (lang == AppLanguage.ES) nameEs else nameEn
    fun desc(lang: AppLanguage) = if (lang == AppLanguage.ES) descEs else descEn
    fun gadget1(lang: AppLanguage) = if (lang == AppLanguage.ES) primaryGadgetEs else primaryGadgetEn
    fun gadget2(lang: AppLanguage) = if (lang == AppLanguage.ES) secondaryGadgetEs else secondaryGadgetEn
}

enum class CombatRole(
    val id: String,
    val parentClass: CombatClass,
    val nameEs: String,
    val nameEn: String,
    val perkEs: String,
    val perkEn: String
) {
    GRENADIER("grenadier", CombatClass.ASSAULT, "Granadero", "Light Infantry", "+1 granada de mano y regeneración de salud mejorada", "+1 frag grenade and improved health regen"),
    TANK_BUSTER("tank_buster", CombatClass.ASSAULT, "Destructor Blindado", "Vehicle Buster", "+25% daño a vehículos y marcado automático al impactar", "+25% vehicle damage and auto-spot on hit"),
    FIELD_SURGEON("field_surgeon", CombatClass.MEDIC, "Cirujano de Campaña", "Field Medic", "Sprint automático hacia aliados caídos", "Sprint boost toward downed teammates"),
    COMBAT_MEDIC("combat_medic", CombatClass.MEDIC, "Médico de Combate", "Combat Medic", "Mayor velocidad cuerpo a cuerpo y humo al caer", "Faster melee and auto-smoke when low HP"),
    MACHINE_GUNNER("machine_gunner", CombatClass.SUPPORT, "Ametrallador", "Machine Gunner", "Supresión intensa y menor retroceso con bípode", "Stronger suppression and reduced bipod recoil"),
    ENGINEER("engineer", CombatClass.SUPPORT, "Ingeniero", "Engineer", "Reparación y construcción 50% más rápida", "50% faster vehicle repair and fortification build"),
    SNIPER("sniper", CombatClass.RECON, "Francotirador", "Sniper", "Estabilización de mira prolongada y marcado de impactos", "Longer breath hold and spot enemy on hit"),
    PATHFINDER("pathfinder", CombatClass.RECON, "Explorador", "Pathfinder", "Reaparición en radiofaros aliados de toda la facción", "Spawn on any allied squad beacon");

    fun title(lang: AppLanguage) = if (lang == AppLanguage.ES) nameEs else nameEn
    fun perk(lang: AppLanguage) = if (lang == AppLanguage.ES) perkEs else perkEn
}

enum class GameMode(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val descEs: String,
    val descEn: String,
    val hasVehicles: Boolean,
    val defaultDurationSec: Int
) {
    CONQUEST("conquest", "Conquista", "Conquest", "Captura sectores y agota los tickets del enemigo", "Capture sectors and drain enemy tickets", true, 480),
    BREAKTHROUGH("breakthrough", "Avance", "Breakthrough", "Atacantes capturan sectores progresivos; defensores resisten", "Attackers push sector by sector against defenders", true, 540),
    FRONTLINES("frontlines", "Primeras Líneas", "Frontlines", "Combate dinámico de avance y retroceso por sectores", "Tug-of-war sector combat", true, 540),
    TDM("tdm", "Combate por Equipos", "Team Deathmatch", "Combate rápido de infantería por eliminaciones", "Fast-paced infantry elimination", false, 300),
    DOMINATION("domination", "Dominación", "Domination", "Objetivos cercanos de infantería a ritmo intenso", "Close-quarters rapid flag capture", false, 300),
    OPERATIONS("operations", "Grandes Operaciones", "Grandes Operaciones", "Campaña de múltiples jornadas con consecuencias tácticas", "Multi-day tactical campaign across fronts", true, 420),
    AIRBORNE("airborne", "Aerotransportado", "Airborne", "Inserción en paracaídas para asegurar posiciones clave", "Parachute drop to secure strategic objectives", true, 360),
    FINAL_STAND("final_stand", "Última Resistencia", "Final Stand", "Zona decreciente sin reapariciones hasta el último pelotón", "Shrinking zone, single life per soldier", false, 240),
    SURVIVAL("survival", "Supervivencia", "Firestorm Survival", "Escuadras contra el anillo de fuego con saqueo táctico", "Squad looting inside shrinking fire ring", true, 420),
    COOP("coop", "Cooperativo", "Combined Arms Co-op", "4 soldados de escuadra contra oleadas tácticas de IA", "4-man squad vs coordinated AI waves", true, 360);

    fun title(lang: AppLanguage) = if (lang == AppLanguage.ES) nameEs else nameEn
    fun desc(lang: AppLanguage) = if (lang == AppLanguage.ES) descEs else descEn
}

enum class BotDifficulty(val id: String, val nameEs: String, val nameEn: String, val reactionSec: Float, val aimSpreadMult: Float, val flankProb: Float) {
    EASY("easy", "Fácil", "Easy", 0.95f, 1.9f, 0.15f),
    NORMAL("normal", "Normal", "Normal", 0.55f, 1.3f, 0.35f),
    HARD("hard", "Difícil", "Hard", 0.34f, 0.95f, 0.65f),
    VETERAN("veteran", "Veterano", "Veteran", 0.22f, 0.72f, 0.85f);

    fun title(lang: AppLanguage) = if (lang == AppLanguage.ES) nameEs else nameEn
}

enum class GraphicsProfile(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val descEs: String,
    val descEn: String,
    val renderScale: Float,
    val targetFps: Int,
    val drawDistance: Float,
    val maxActiveBots: Int,
    val maxActiveVehicles: Int,
    val maxParticles: Int,
    val vegetationDensity: Float,
    val shadowsEnabled: Boolean,
    val dynamicResolution: Boolean
) {
    ULTRA_LOW(
        id = "ultra_low",
        nameEs = "Ultra Bajo (2 GB / 32-bit)",
        nameEn = "Ultra Low (2 GB / 32-bit)",
        descEs = "360p-540p, 25-30 FPS, LOD agresivo, sin sombras dinámicas",
        descEn = "360p-540p, 25-30 FPS, aggressive LOD, shadows off",
        renderScale = 0.55f,
        targetFps = 30,
        drawDistance = 115f,
        maxActiveBots = 10,
        maxActiveVehicles = 2,
        maxParticles = 32,
        vegetationDensity = 0.35f,
        shadowsEnabled = false,
        dynamicResolution = true
    ),
    LOW(
        id = "low",
        nameEs = "Bajo (3 GB RAM)",
        nameEn = "Low (3 GB RAM)",
        descEs = "Texturas ligeras, iluminación precalculada, 30 FPS estables",
        descEn = "Light textures, baked lighting, steady 30 FPS",
        renderScale = 0.70f,
        targetFps = 30,
        drawDistance = 155f,
        maxActiveBots = 14,
        maxActiveVehicles = 4,
        maxParticles = 64,
        vegetationDensity = 0.55f,
        shadowsEnabled = false,
        dynamicResolution = true
    ),
    MEDIUM(
        id = "medium",
        nameEs = "Medio (4-6 GB RAM)",
        nameEn = "Medium (4-6 GB RAM)",
        descEs = "Mayor vegetación, mejor iluminación, 30-45 FPS",
        descEn = "Richer foliage, enhanced lighting, 30-45 FPS",
        renderScale = 0.85f,
        targetFps = 45,
        drawDistance = 210f,
        maxActiveBots = 18,
        maxActiveVehicles = 6,
        maxParticles = 110,
        vegetationDensity = 0.8f,
        shadowsEnabled = true,
        dynamicResolution = true
    ),
    HIGH(
        id = "high",
        nameEs = "Alto (8 GB+ RAM)",
        nameEn = "High (8 GB+ RAM)",
        descEs = "Resolución nativa, sombras completas, distancia máxima, 60 FPS",
        descEn = "Native resolution, full shadows, max draw distance, 60 FPS",
        renderScale = 1.0f,
        targetFps = 60,
        drawDistance = 280f,
        maxActiveBots = 24,
        maxActiveVehicles = 8,
        maxParticles = 180,
        vegetationDensity = 1.0f,
        shadowsEnabled = true,
        dynamicResolution = false
    );

    fun title(lang: AppLanguage) = if (lang == AppLanguage.ES) nameEs else nameEn
    fun desc(lang: AppLanguage) = if (lang == AppLanguage.ES) descEs else descEn
}

data class ServiceMedalDef(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val descEs: String,
    val descEn: String
) {
    fun title(lang: AppLanguage) = if (lang == AppLanguage.ES) nameEs else nameEn
    fun desc(lang: AppLanguage) = if (lang == AppLanguage.ES) descEs else descEn
}

object ProgressionCatalog {
    private val ranksEs = listOf(
        "Recluta", "Soldado", "Soldado de 1.ª", "Cabo", "Cabo Mayor",
        "Sargento", "Sargento Primero", "Brigada", "Subteniente", "Teniente",
        "Capitán", "Comandante", "Teniente Coronel", "Coronel", "General de Brigada"
    )
    private val ranksEn = listOf(
        "Recruit", "Private", "Private First Class", "Corporal", "Master Corporal",
        "Sergeant", "Staff Sergeant", "Warrant Officer", "Second Lieutenant", "Lieutenant",
        "Captain", "Major", "Lieutenant Colonel", "Colonel", "Brigadier General"
    )

    fun rankTitle(rank: Int, lang: AppLanguage): String {
        val idx = (rank - 1).coerceIn(0, ranksEs.lastIndex)
        return if (lang == AppLanguage.ES) ranksEs[idx] else ranksEn[idx]
    }

    val medals = listOf(
        ServiceMedalDef("medal_marksman", "Cruz de Tirador", "Marksman Cross", "Alcanza 10+ bajas en una batalla", "Score 10+ kills in a single match"),
        ServiceMedalDef("medal_lifesaver", "Medalla Ángel de Campaña", "Field Lifesaver Medal", "Reanima 3+ aliados en una partida", "Revive 3+ downed teammates in one match"),
        ServiceMedalDef("medal_vanguard", "Estrella de Vanguardia", "Vanguard Star", "Captura 2+ sectores enemigos", "Capture 2+ enemy objectives in one match"),
        ServiceMedalDef("medal_tank_hunter", "Insignia Cazacarros", "Tank Buster Badge", "Destruye blindados enemigos en combate", "Destroy enemy armored vehicles in battle"),
        ServiceMedalDef("medal_iron_cross_service", "Orden del Frente de Hierro", "Iron Front Order", "Obtén la victoria táctica en batalla", "Achieve tactical victory in battle"),
        ServiceMedalDef("medal_campaign_hero", "Distinción Historias de Hierro", "War Stories Ribbon", "Completa una misión de campaña", "Complete a War Stories campaign mission"),
        ServiceMedalDef("medal_veteran_campaign", "Veterano de Campaña", "Campaign Veteran", "Gana 10 batallas completas", "Win 10 full battles across theaters")
    )

    fun medalById(id: String): ServiceMedalDef? = medals.firstOrNull { it.id == id }
}

