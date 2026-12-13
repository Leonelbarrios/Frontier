package com.example.game.world

import com.example.game.core.AppLanguage
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.L10n
import com.example.game.core.Vec3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class WeatherType(val nameEs: String, val nameEn: String) {
    SNOW_STORM("Ventisca Nórdica", "Nordic Snowstorm"),
    SAND_STORM("Tormenta de Arena", "Desert Sandstorm"),
    OVERCAST_RAIN("Lluvia Europea", "European Rain"),
    CLEAR_DAWN("Amanecer Despejado", "Clear Dawn"),
    TROPICAL_SQUALL("Chubasco Tropical", "Tropical Squall"),
    FOGGY_FOREST("Niebla Espesa", "Thick Forest Fog"),
    MEDITERRANEAN_SUN("Sol Mediterráneo", "Mediterranean Sun"),
    SWAMP_MIST("Bruma de Pantano", "Marsh Mist"),
    INDUSTRIAL_SMOKE("Humo Industrial", "Industrial Smog"),
    CANYON_DUST("Polvo de Cantera", "Quarry Dust");

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

enum class BuildingArchStyle {
    NORDIC_WOOD_CABIN, DESERT_HANGAR, EUROPEAN_TOWNHOUSE, RURAL_BARN,
    PACIFIC_BUNKER, SAWMILL_LODGE, STONE_MONASTERY, STILT_SWAMP_HUT,
    HARBOR_WAREHOUSE, MINE_PROCESSING_PLANT, CONCRETE_PILLBOX, BRIDGE_SPAN, CRANE_TOWER
}

data class CaptureObjectiveBlueprint(
    val code: String, // A, B, C, D
    val nameEs: String,
    val nameEn: String,
    val position: Vec3,
    val radius: Float = 13f
) {
    fun title(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

data class StructureBlueprint(
    val id: String,
    val style: BuildingArchStyle,
    val position: Vec3,
    val size: Vec3,
    val rotationDeg: Float = 0f,
    val destructible: Boolean = true,
    val isCover: Boolean = true
)

data class FortificationSpotBlueprint(
    val id: String,
    val kind: FortificationKind,
    val position: Vec3,
    val rotationDeg: Float = 0f
)

enum class FortificationKind(val nameEs: String, val nameEn: String, val maxHp: Float) {
    SANDBAGS("Sacos de Arena", "Sandbag Wall", 180f),
    BARBED_WIRE("Alambre de Púas", "Barbed Wire", 120f),
    WOOD_BARRICADE("Barricada de Madera", "Timber Barricade", 160f),
    MG_NEST("Nido de Ametralladora", "Mounted MG Nest", 240f),
    AT_POSITION("Posición Antitanque", "AT Gun Emplacement", 260f),
    AMMO_STATION("Estación de Munición", "Ammo Supply Station", 200f),
    MED_STATION("Estación Médica", "Medical Supply Station", 200f);

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

data class VehicleSpawnBlueprint(
    val vehicleId: String,
    val position: Vec3,
    val rotationDeg: Float,
    val ownerIndex: Int // 0 = Allies, 1 = Axis
)

data class MapDefinition(
    val id: String,
    val index: Int,
    val nameEs: String,
    val nameEn: String,
    val subtitleEs: String,
    val subtitleEn: String,
    val historySummaryEs: String,
    val historySummaryEn: String,
    val combatTipEs: String,
    val combatTipEn: String,
    val attackerFaction: Faction,
    val defenderFaction: Faction,
    val weather: WeatherType,
    val skyR: Float,
    val skyG: Float,
    val skyB: Float,
    val fogR: Float,
    val fogG: Float,
    val fogB: Float,
    val groundR: Float,
    val groundG: Float,
    val groundB: Float,
    val waterLevel: Float, // negative if dry
    val mapHalfSize: Float,
    val supportedModes: List<GameMode>,
    val objectives: List<CaptureObjectiveBlueprint>,
    val structures: List<StructureBlueprint>,
    val fortificationSpots: List<FortificationSpotBlueprint>,
    val vehicleSpawns: List<VehicleSpawnBlueprint>,
    val treeDensity: Int,
    val alliesSpawn: Vec3,
    val axisSpawn: Vec3
) {
    fun title(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
    fun subtitle(lang: AppLanguage) = L10n.t(lang, subtitleEs, subtitleEn)
    fun historySummary(lang: AppLanguage) = L10n.t(lang, historySummaryEs, historySummaryEn)
    fun combatTip(lang: AppLanguage) = L10n.t(lang, combatTipEs, combatTipEn)

    /**
     * Unique heightfield per map index (0..9) — zero shared geometry!
     */
    fun terrainHeightAt(x: Float, z: Float): Float {
        return when (id) {
            "vardheim" -> {
                // Fjord harbor: deep water channel on west (x < -45), steep snowy mountains east & north
                val coastRise = ((x + 48f) * 0.14f).coerceIn(0f, 10f)
                val ridge = sin(x * 0.045f) * cos(z * 0.04f) * 3.8f + (if (z > 40f) (z - 40f) * 0.18f else 0f)
                val harborFlat = if (x in -38f..15f && z in -35f..35f) 0.25f else 1f
                (coastRise + ridge * harborFlat).coerceAtLeast(-2.5f)
            }
            "sahara" -> {
                // Flat central airfield runway (-35..35, -60..60), rolling sand dunes & rock canyon edges
                val inRunway = (x in -28f..28f && z in -75f..75f)
                if (inRunway) 0.2f else {
                    val distEdge = maxOf(0f, sqrt(x * x * 0.4f + z * z * 0.15f) - 24f)
                    sin(x * 0.06f + 0.7f) * 1.9f + cos(z * 0.05f) * 1.7f + (distEdge * 0.16f).coerceAtMost(9f)
                }
            }
            "meridian" -> {
                // European river city: smooth river channel along x in -15.5..15.5, terraced urban banks at ~1.4m
                val bankHeight = 1.4f + sin(z * 0.03f) * 0.4f
                val absX = kotlin.math.abs(x)
                if (absX < 15.5f) {
                    val channelFactor = cos((absX / 15.5f) * 1.5708f)
                    bankHeight - (bankHeight + 2.8f) * channelFactor
                } else {
                    bankHeight
                }
            }
            "iron_meadow" -> {
                // Rolling agricultural fields, sunken trench gullies, gentle hill at C
                val hill = 4.2f * kotlin.math.exp(-((x * x + z * z) / 1400f))
                val trenchDip = if (z in -24f..-19f || z in 19f..24f) -1.1f else 0f
                1.2f + hill + trenchDip + sin(x * 0.04f) * 0.8f
            }
            "coral_spear" -> {
                // Tropical archipelago: sea west (x < -42), beach landing, central jungle ridge, cliff bunker
                val beachSlope = ((x + 42f) * 0.12f).coerceIn(-2.6f, 6.5f)
                val jungleMound = sin(x * 0.07f) * cos(z * 0.06f) * 2.1f
                beachSlope + if (x > -20f) jungleMound else 0f
            }
            "blackwood" -> {
                // Steep forested ravines and logging hills
                val ravine = -3.4f * kotlin.math.exp(-((x - z * 0.35f) * (x - z * 0.35f) / 180f))
                val hills = sin(x * 0.055f) * 3.2f + cos(z * 0.05f) * 2.8f + 3.0f
                hills + ravine
            }
            "red_monastery" -> {
                // Dramatic Mediterranean mountain with terraced slopes rising to central monastery peak
                val r = sqrt(x * x + z * z)
                val peak = (13.5f - r * 0.125f).coerceAtLeast(0.5f)
                val terrace = kotlin.math.floor(peak / 2.2f) * 2.0f
                terrace + sin(x * 0.08f) * 0.4f
            }
            "drowned_causeway" -> {
                // Flooded marsh: shallow water everywhere except raised causeways & village mounds
                val onCauseway = (kotlin.math.abs(z) < 7f) || (kotlin.math.abs(x) < 7f) ||
                    (x in -55f..-30f && z in 25f..55f) || (x in 30f..55f && z in -55f..-25f)
                if (onCauseway) 0.9f else -0.85f + sin(x * 0.1f) * cos(z * 0.1f) * 0.45f
            }
            "furnace_harbor" -> {
                // Flat heavy industrial concrete quays with recessed drydock basin on south-east
                val inDryDock = (x in 22f..62f && z in 15f..55f)
                if (inDryDock) -2.2f else 1.2f + (if (z < -55f) (-z - 55f) * 0.12f else 0f)
            }
            else -> {
                // glass_canyon: Deep mining quarry & canyon corridor with high flanking cliffs
                val canyonFloor = 5.5f * (1f - kotlin.math.exp(-(x * x / 950f)))
                val quarryPit = if (x in -18f..18f && z in -25f..25f) -2.4f else 0f
                canyonFloor + quarryPit + sin(z * 0.05f) * 1.1f
            }
        }
    }
}

object MapCatalog {

    val allMaps: List<MapDefinition> = listOf(
        // 01: VARDHEIM – EL FIORDO HELADO
        MapDefinition(
            id = "vardheim",
            index = 1,
            nameEs = "Vardheim – El Fiordo Helado",
            nameEn = "Vardheim – Frozen Fjord",
            subtitleEs = "Costa nórdica, puerto y ferrocarril de montaña",
            subtitleEn = "Nordic coast, harbor docks, and mountain rail",
            historySummaryEs = "Invierno de 1940: fuerzas aliadas desembarcan en el fiordo ártico de Vardheim para asegurar el ferrocarril de mineral antes de que la tormenta cierre la bahía.",
            historySummaryEn = "Winter 1940: Allied forces strike the arctic harbor of Vardheim to seize its ore railway before blizzards seal the bay.",
            combatTipEs = "Usa las casas de madera del muelle para cubrirte de los francotiradores apostados en el puesto elevado.",
            combatTipEn = "Use the wooden harbor warehouses as cover against snipers perched on the high ridge.",
            attackerFaction = Faction.UK,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.SNOW_STORM,
            skyR = 0.56f, skyG = 0.63f, skyB = 0.72f,
            fogR = 0.68f, fogG = 0.74f, fogB = 0.80f,
            groundR = 0.82f, groundG = 0.86f, groundB = 0.90f,
            waterLevel = -0.3f,
            mapHalfSize = 110f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Muelle del Puerto", "Harbor Docks", Vec3(-34f, 0f, -15f)),
                CaptureObjectiveBlueprint("B", "Almacén Naval", "Naval Warehouse", Vec3(-4f, 0f, 12f)),
                CaptureObjectiveBlueprint("C", "Estación Ferroviaria", "Rail Station", Vec3(26f, 0f, -10f)),
                CaptureObjectiveBlueprint("D", "Puesto de Observación", "Observation Post", Vec3(45f, 0f, 38f))
            ),
            structures = listOf(
                StructureBlueprint("v_dock_1", BuildingArchStyle.NORDIC_WOOD_CABIN, Vec3(-32f, 0f, -26f), Vec3(10f, 5.5f, 7f), 10f),
                StructureBlueprint("v_wh_1", BuildingArchStyle.HARBOR_WAREHOUSE, Vec3(-6f, 0f, 16f), Vec3(14f, 7f, 9f), 0f),
                StructureBlueprint("v_rail_1", BuildingArchStyle.NORDIC_WOOD_CABIN, Vec3(28f, 0f, -16f), Vec3(12f, 6f, 7f), -12f),
                StructureBlueprint("v_bunk_1", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(44f, 0f, 32f), Vec3(8f, 4f, 8f), 35f, destructible = false),
                StructureBlueprint("v_bridge_1", BuildingArchStyle.BRIDGE_SPAN, Vec3(-42f, 0f, 4f), Vec3(16f, 2f, 5f), 0f),
                StructureBlueprint("v_cabin_2", BuildingArchStyle.NORDIC_WOOD_CABIN, Vec3(12f, 0f, -38f), Vec3(8f, 5f, 6f), 20f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("vf1", FortificationKind.SANDBAGS, Vec3(-22f, 0f, -8f), 15f),
                FortificationSpotBlueprint("vf2", FortificationKind.MG_NEST, Vec3(8f, 0f, 4f), -90f),
                FortificationSpotBlueprint("vf3", FortificationKind.AMMO_STATION, Vec3(20f, 0f, -4f), 0f),
                FortificationSpotBlueprint("vf4", FortificationKind.MED_STATION, Vec3(-12f, 0f, 20f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("valentine_mk8", Vec3(-40f, 0f, -55f), 0f, 0),
                VehicleSpawnBlueprint("lcvp_boat", Vec3(-56f, 0f, 15f), 90f, 0),
                VehicleSpawnBlueprint("panzer_iv", Vec3(42f, 0f, 56f), 180f, 1),
                VehicleSpawnBlueprint("spitfire_mk5", Vec3(-70f, 38f, -70f), 45f, 0),
                VehicleSpawnBlueprint("bf109_g6", Vec3(70f, 38f, 70f), 225f, 1)
            ),
            treeDensity = 34,
            alliesSpawn = Vec3(-38f, 0f, -68f),
            axisSpawn = Vec3(48f, 0f, 66f)
        ),

        // 02: SAHARA – EL AERÓDROMO DE CENIZA
        MapDefinition(
            id = "sahara",
            index = 2,
            nameEs = "Sahara – El Aeródromo de Ceniza",
            nameEn = "Sahara – Ash Airfield",
            subtitleEs = "Desierto abierto, hangares y cañones de roca",
            subtitleEn = "Open desert, hangars, and rock canyons",
            historySummaryEs = "Verano de 1942: columnas blindadas chocan por el control de una pista estratégica oculta entre dunas y cañones áridos.",
            historySummaryEn = "Summer 1942: armored columns clash for a vital desert landing strip flanked by dunes and sandstone ridges.",
            combatTipEs = "Mantén los tanques en movimiento durante las tormentas de arena y usa los hangares contra ataques aéreos.",
            combatTipEn = "Keep armor mobile during sandstorms and shelter inside steel hangars from dive bombers.",
            attackerFaction = Faction.UK,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.SAND_STORM,
            skyR = 0.85f, skyG = 0.72f, skyB = 0.50f,
            fogR = 0.82f, fogG = 0.68f, fogB = 0.47f,
            groundR = 0.78f, groundG = 0.65f, groundB = 0.44f,
            waterLevel = -10f,
            mapHalfSize = 125f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Pista Principal", "Main Runway", Vec3(0f, 0f, -35f)),
                CaptureObjectiveBlueprint("B", "Hangares Sur", "South Hangars", Vec3(-28f, 0f, 8f)),
                CaptureObjectiveBlueprint("C", "Torre de Control", "Control Tower", Vec3(24f, 0f, 10f)),
                CaptureObjectiveBlueprint("D", "Depósito Subterráneo", "Fuel Bunker", Vec3(0f, 0f, 52f))
            ),
            structures = listOf(
                StructureBlueprint("s_hangar_1", BuildingArchStyle.DESERT_HANGAR, Vec3(-30f, 0f, 6f), Vec3(18f, 8f, 14f), 0f),
                StructureBlueprint("s_hangar_2", BuildingArchStyle.DESERT_HANGAR, Vec3(-30f, 0f, -22f), Vec3(18f, 8f, 14f), 0f),
                StructureBlueprint("s_tower", BuildingArchStyle.CRANE_TOWER, Vec3(25f, 0f, 12f), Vec3(7f, 12f, 7f), 0f, destructible = false),
                StructureBlueprint("s_bunk_1", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(4f, 0f, 54f), Vec3(11f, 4.5f, 9f), 180f),
                StructureBlueprint("s_camp", BuildingArchStyle.RURAL_BARN, Vec3(42f, 0f, -28f), Vec3(10f, 4.5f, 8f), 25f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("sf1", FortificationKind.AT_POSITION, Vec3(-12f, 0f, -15f), 0f),
                FortificationSpotBlueprint("sf2", FortificationKind.SANDBAGS, Vec3(12f, 0f, 16f), 180f),
                FortificationSpotBlueprint("sf3", FortificationKind.AMMO_STATION, Vec3(-20f, 0f, 12f), 90f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("churchill_mk7", Vec3(-18f, 0f, -72f), 0f, 0),
                VehicleSpawnBlueprint("willys_jeep", Vec3(18f, 0f, -70f), 0f, 0),
                VehicleSpawnBlueprint("tiger_1", Vec3(16f, 0f, 74f), 180f, 1),
                VehicleSpawnBlueprint("kubelwagen", Vec3(-18f, 0f, 74f), 180f, 1),
                VehicleSpawnBlueprint("spitfire_mk5", Vec3(-80f, 42f, -80f), 35f, 0),
                VehicleSpawnBlueprint("ju87_stuka", Vec3(80f, 42f, 80f), 215f, 1)
            ),
            treeDensity = 8,
            alliesSpawn = Vec3(0f, 0f, -86f),
            axisSpawn = Vec3(0f, 0f, 86f)
        ),

        // 03: MERIDIAN – LA CIUDAD DEL RÍO
        MapDefinition(
            id = "meridian",
            index = 3,
            nameEs = "Meridian – La Ciudad del Río",
            nameEn = "Meridian – River City",
            subtitleEs = "Ciudad europea dividida por un río y puentes clave",
            subtitleEn = "European city split by a central river and bridges",
            historySummaryEs = "Otoño de 1944: combates casa por casa en las avenidas de Meridian mientras ambos bandos disputan los últimos puentes en pie.",
            historySummaryEn = "Autumn 1944: brutal house-to-house combat erupts across Meridian's boulevards for control of the remaining river spans.",
            combatTipEs = "Las fachadas urbanas pueden derrumbarse con explosivos; flanquea por los puentes norte y sur.",
            combatTipEn = "Building facades crumble under tank fire—flank via the northern or southern bridges.",
            attackerFaction = Faction.USA,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.OVERCAST_RAIN,
            skyR = 0.42f, skyG = 0.46f, skyB = 0.50f,
            fogR = 0.46f, fogG = 0.50f, fogB = 0.54f,
            groundR = 0.38f, groundG = 0.39f, groundB = 0.36f,
            waterLevel = -0.9f,
            mapHalfSize = 105f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Estación de Tranvías", "Tram Station", Vec3(-42f, 0f, -10f)),
                CaptureObjectiveBlueprint("B", "Puente Central", "Central Bridge", Vec3(0f, 0f, 0f)),
                CaptureObjectiveBlueprint("C", "Plaza del Mercado", "Market Square", Vec3(40f, 0f, 18f)),
                CaptureObjectiveBlueprint("D", "Distrito Industrial", "Industrial District", Vec3(44f, 0f, -34f))
            ),
            structures = listOf(
                StructureBlueprint("m_bridge_c", BuildingArchStyle.BRIDGE_SPAN, Vec3(0f, 0f, 0f), Vec3(32f, 2.2f, 8f), 0f),
                StructureBlueprint("m_bridge_n", BuildingArchStyle.BRIDGE_SPAN, Vec3(0f, 0f, -45f), Vec3(32f, 2.2f, 7f), 0f),
                StructureBlueprint("m_town_1", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(-26f, 0f, 12f), Vec3(12f, 9f, 10f), 0f),
                StructureBlueprint("m_town_2", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(-44f, 0f, -24f), Vec3(14f, 10f, 10f), 90f),
                StructureBlueprint("m_town_3", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(26f, 0f, 14f), Vec3(13f, 9f, 10f), 0f),
                StructureBlueprint("m_town_4", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(34f, 0f, -18f), Vec3(12f, 9f, 10f), 180f),
                StructureBlueprint("m_fact_1", BuildingArchStyle.HARBOR_WAREHOUSE, Vec3(46f, 0f, -40f), Vec3(16f, 8f, 12f), 0f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("mf1", FortificationKind.SANDBAGS, Vec3(-18f, 0f, 5f), 90f),
                FortificationSpotBlueprint("mf2", FortificationKind.WOOD_BARRICADE, Vec3(18f, 0f, -5f), 90f),
                FortificationSpotBlueprint("mf3", FortificationKind.MED_STATION, Vec3(-30f, 0f, -12f), 0f),
                FortificationSpotBlueprint("mf4", FortificationKind.MG_NEST, Vec3(22f, 0f, 9f), -90f),
                FortificationSpotBlueprint("mf5", FortificationKind.AMMO_STATION, Vec3(-20f, 0f, -6f), 90f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("sherman_m4", Vec3(-65f, 0f, 0f), 90f, 0),
                VehicleSpawnBlueprint("panzer_iv", Vec3(66f, 0f, 5f), -90f, 1),
                VehicleSpawnBlueprint("spitfire_mk5", Vec3(-58f, 42f, -45f), 45f, 0),
                VehicleSpawnBlueprint("m3_halftrack", Vec3(-62f, 0f, -26f), 90f, 0),
                VehicleSpawnBlueprint("sdkfz_251", Vec3(62f, 0f, 32f), -90f, 1)
            ),
            treeDensity = 20,
            alliesSpawn = Vec3(-74f, 0f, 6f),
            axisSpawn = Vec3(74f, 0f, -6f)
        ),

        // 04: IRON MEADOW – LAS PRADERAS DE ACERO
        MapDefinition(
            id = "iron_meadow",
            index = 4,
            nameEs = "Iron Meadow – Las Praderas de Acero",
            nameEn = "Iron Meadow",
            subtitleEs = "Campos rurales, trincheras y gran batalla blindada",
            subtitleEn = "Rural farmlands, trenches, and armored warfare",
            historySummaryEs = "Primavera de 1945: llanuras agrícolas convertidas en líneas fortificadas donde tanques e infantería luchan por un cruce ferroviario vital.",
            historySummaryEn = "Spring 1945: rolling farmlands turned into fortified trench lines as armor and infantry battle for a steel rail bridge.",
            combatTipEs = "Aprovecha las trincheras para avanzar sin exponerte a los cañones de los tanques enemigos.",
            combatTipEn = "Sprint between trench lines to avoid heavy tank fire across open fields.",
            attackerFaction = Faction.UK,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.CLEAR_DAWN,
            skyR = 0.72f, skyG = 0.64f, skyB = 0.58f,
            fogR = 0.68f, fogG = 0.62f, fogB = 0.56f,
            groundR = 0.36f, groundG = 0.44f, groundB = 0.24f,
            waterLevel = -10f,
            mapHalfSize = 120f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Granja Fortificada", "Fortified Farm", Vec3(-38f, 0f, -28f)),
                CaptureObjectiveBlueprint("B", "Puente Metálico", "Steel Bridge", Vec3(0f, 0f, 0f)),
                CaptureObjectiveBlueprint("C", "Cruce de Caminos", "Crossroads", Vec3(38f, 0f, -15f)),
                CaptureObjectiveBlueprint("D", "Estación Rural", "Rural Depot", Vec3(18f, 0f, 44f))
            ),
            structures = listOf(
                StructureBlueprint("im_barn_1", BuildingArchStyle.RURAL_BARN, Vec3(-40f, 0f, -32f), Vec3(14f, 7f, 10f), 15f),
                StructureBlueprint("im_bridge", BuildingArchStyle.BRIDGE_SPAN, Vec3(0f, 0f, 0f), Vec3(18f, 2.5f, 7f), 90f),
                StructureBlueprint("im_house", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(40f, 0f, -18f), Vec3(10f, 7f, 9f), -20f),
                StructureBlueprint("im_depot", BuildingArchStyle.HARBOR_WAREHOUSE, Vec3(20f, 0f, 48f), Vec3(14f, 6f, 9f), 0f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("imf1", FortificationKind.AT_POSITION, Vec3(-12f, 0f, -20f), 0f),
                FortificationSpotBlueprint("imf2", FortificationKind.BARBED_WIRE, Vec3(10f, 0f, 20f), 0f),
                FortificationSpotBlueprint("imf3", FortificationKind.SANDBAGS, Vec3(0f, 0f, -14f), 0f),
                FortificationSpotBlueprint("imf4", FortificationKind.AMMO_STATION, Vec3(-26f, 0f, -18f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("churchill_mk7", Vec3(-52f, 0f, -66f), 25f, 0),
                VehicleSpawnBlueprint("valentine_mk8", Vec3(18f, 0f, -72f), 0f, 0),
                VehicleSpawnBlueprint("tiger_1", Vec3(48f, 0f, 68f), 200f, 1),
                VehicleSpawnBlueprint("panzer_iv", Vec3(-22f, 0f, 72f), 180f, 1),
                VehicleSpawnBlueprint("mosquito_fb", Vec3(-80f, 44f, -80f), 45f, 0),
                VehicleSpawnBlueprint("ju88_bomber", Vec3(80f, 44f, 80f), 225f, 1)
            ),
            treeDensity = 28,
            alliesSpawn = Vec3(-30f, 0f, -84f),
            axisSpawn = Vec3(32f, 0f, 84f)
        ),

        // 05: CORAL SPEAR – EL ARCHIPIÉLAGO
        MapDefinition(
            id = "coral_spear",
            index = 5,
            nameEs = "Coral Spear – El Archipiélago",
            nameEn = "Coral Spear – Pacific Atoll",
            subtitleEs = "Desembarco anfibio, selva densa y búnkeres costeros",
            subtitleEn = "Amphibious landings, dense jungle, and coastal bunkers",
            historySummaryEs = "1944 en el Pacífico: lanchas anfibias asaltan playas fortificadas bajo fuego cruzado de búnkeres ocultos entre palmeras.",
            historySummaryEn = "Pacific Theater 1944: amphibious landing craft storm volcanic beaches guarded by concrete pillboxes hidden in tropical jungle.",
            combatTipEs = "Usa granadas de humo al cruzar la playa y revisa las troneras de los búnkeres al entrar en la selva.",
            combatTipEn = "Throw smoke screens across the beachhead and flank concrete bunkers through the jungle.",
            attackerFaction = Faction.USA,
            defenderFaction = Faction.JAPAN,
            weather = WeatherType.TROPICAL_SQUALL,
            skyR = 0.38f, skyG = 0.62f, skyB = 0.78f,
            fogR = 0.56f, fogG = 0.72f, fogB = 0.78f,
            groundR = 0.74f, groundG = 0.69f, groundB = 0.50f,
            waterLevel = -0.35f,
            mapHalfSize = 115f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Playa de Desembarco", "Landing Beach", Vec3(-30f, 0f, 0f)),
                CaptureObjectiveBlueprint("B", "Puesto de Radio", "Comms Bunker", Vec3(4f, 0f, -26f)),
                CaptureObjectiveBlueprint("C", "Aeródromo Costero", "Island Airstrip", Vec3(24f, 0f, 20f)),
                CaptureObjectiveBlueprint("D", "Batería Costera", "Coastal Battery", Vec3(52f, 0f, -4f))
            ),
            structures = listOf(
                StructureBlueprint("cs_bunk_1", BuildingArchStyle.PACIFIC_BUNKER, Vec3(-16f, 0f, 10f), Vec3(9f, 4.2f, 8f), -90f, destructible = false),
                StructureBlueprint("cs_bunk_2", BuildingArchStyle.PACIFIC_BUNKER, Vec3(6f, 0f, -28f), Vec3(10f, 4.5f, 8f), -60f),
                StructureBlueprint("cs_hangar", BuildingArchStyle.DESERT_HANGAR, Vec3(26f, 0f, 24f), Vec3(16f, 7f, 11f), 0f),
                StructureBlueprint("cs_battery", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(54f, 0f, -6f), Vec3(12f, 5f, 10f), -90f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("csf1", FortificationKind.SANDBAGS, Vec3(-24f, 0f, -12f), 90f),
                FortificationSpotBlueprint("csf2", FortificationKind.MG_NEST, Vec3(-8f, 0f, 4f), -90f),
                FortificationSpotBlueprint("csf3", FortificationKind.MED_STATION, Vec3(14f, 0f, -14f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("lcvp_boat", Vec3(-56f, 0f, -18f), 90f, 0),
                VehicleSpawnBlueprint("sherman_m4", Vec3(-36f, 0f, 28f), 90f, 0),
                VehicleSpawnBlueprint("type97_chiha", Vec3(48f, 0f, 18f), -90f, 1),
                VehicleSpawnBlueprint("f4u_corsair", Vec3(-75f, 44f, 0f), 90f, 0),
                VehicleSpawnBlueprint("a6m_zero", Vec3(75f, 44f, 0f), -90f, 1)
            ),
            treeDensity = 42,
            alliesSpawn = Vec3(-54f, 0f, 0f),
            axisSpawn = Vec3(66f, 0f, 4f)
        ),

        // 06: BLACKWOOD – EL BOSQUE DE SOMBRAS
        MapDefinition(
            id = "blackwood",
            index = 6,
            nameEs = "Blackwood – El Bosque de Sombras",
            nameEn = "Blackwood – Shadow Woods",
            subtitleEs = "Bosque denso, aserradero y emboscadas en barrancos",
            subtitleEn = "Dense pine forest, sawmill, and ravine ambushes",
            historySummaryEs = "Diciembre de 1944: patrullas enfrentadas entre pinos centenarios, nieve ligera y barrancos madereros donde la visibilidad cae a pocos metros.",
            historySummaryEn = "December 1944: infantry patrols clash through misty timber ravines and an abandoned sawmill with deadly close-quarters sightlines.",
            combatTipEs = "Las explosiones pueden derribar árboles para crear cobertura improvisada o despejar líneas de tiro.",
            combatTipEn = "Explosions topple pine trees—use fallen trunks as instant cover in deep ravines.",
            attackerFaction = Faction.USA,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.FOGGY_FOREST,
            skyR = 0.34f, skyG = 0.39f, skyB = 0.41f,
            fogR = 0.39f, fogG = 0.44f, fogB = 0.46f,
            groundR = 0.25f, groundG = 0.30f, groundB = 0.20f,
            waterLevel = -10f,
            mapHalfSize = 105f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Aserradero", "Timber Sawmill", Vec3(-30f, 0f, -20f)),
                CaptureObjectiveBlueprint("B", "Puente de Madera", "Logging Bridge", Vec3(0f, 0f, 2f)),
                CaptureObjectiveBlueprint("C", "Campamento Militar", "Forest Camp", Vec3(32f, 0f, -18f)),
                CaptureObjectiveBlueprint("D", "Colina de Radio", "Signal Ridge", Vec3(18f, 0f, 40f))
            ),
            structures = listOf(
                StructureBlueprint("bw_mill", BuildingArchStyle.SAWMILL_LODGE, Vec3(-32f, 0f, -22f), Vec3(15f, 7f, 11f), 25f),
                StructureBlueprint("bw_bridge", BuildingArchStyle.BRIDGE_SPAN, Vec3(0f, 0f, 2f), Vec3(14f, 2f, 5f), 45f),
                StructureBlueprint("bw_camp", BuildingArchStyle.NORDIC_WOOD_CABIN, Vec3(34f, 0f, -20f), Vec3(11f, 5f, 8f), -15f),
                StructureBlueprint("bw_bunk", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(20f, 0f, 44f), Vec3(9f, 4f, 8f), 180f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("bwf1", FortificationKind.WOOD_BARRICADE, Vec3(-14f, 0f, -10f), 45f),
                FortificationSpotBlueprint("bwf2", FortificationKind.BARBED_WIRE, Vec3(14f, 0f, 12f), 45f),
                FortificationSpotBlueprint("bwf3", FortificationKind.AMMO_STATION, Vec3(-22f, 0f, -16f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("willys_jeep", Vec3(-56f, 0f, -52f), 40f, 0),
                VehicleSpawnBlueprint("m3_halftrack", Vec3(-48f, 0f, -62f), 40f, 0),
                VehicleSpawnBlueprint("sdkfz_251", Vec3(52f, 0f, 56f), 220f, 1),
                VehicleSpawnBlueprint("ketter_moto", Vec3(60f, 0f, 46f), 220f, 1)
            ),
            treeDensity = 54,
            alliesSpawn = Vec3(-62f, 0f, -62f),
            axisSpawn = Vec3(62f, 0f, 62f)
        ),

        // 07: RED MONASTERY – EL MONASTERIO DE MONTAÑA
        MapDefinition(
            id = "red_monastery",
            index = 7,
            nameEs = "Red Monastery – El Monasterio de Montaña",
            nameEn = "Red Monastery",
            subtitleEs = "Abadía en la cima, terrazas mediterráneas y túneles",
            subtitleEn = "Hilltop abbey, stone terraces, and mountain paths",
            historySummaryEs = "Invierno de 1943 en el Mediterráneo: una antigua abadía de piedra domina el valle entero y debe ser tomada cuesta arriba.",
            historySummaryEn = "Mediterranean Front 1943: an ancient stone abbey crowns the mountain crest, forcing steep vertical assaults up terraced ridges.",
            combatTipEs = "Vigila los ángulos elevados desde las terrazas; la clase Médico brilla usando humo en las cuestas.",
            combatTipEn = "Watch vertical sightlines from the abbey walls; Medics excel at smoking steep uphill pushes.",
            attackerFaction = Faction.UK,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.MEDITERRANEAN_SUN,
            skyR = 0.50f, skyG = 0.68f, skyB = 0.88f,
            fogR = 0.72f, fogG = 0.76f, fogB = 0.82f,
            groundR = 0.56f, groundG = 0.50f, groundB = 0.38f,
            waterLevel = -10f,
            mapHalfSize = 105f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Pueblo de Piedra", "Stone Village", Vec3(-42f, 0f, -32f)),
                CaptureObjectiveBlueprint("B", "Terrazas Sur", "Lower Terraces", Vec3(-12f, 0f, 28f)),
                CaptureObjectiveBlueprint("C", "Monasterio Antiguo", "Hilltop Abbey", Vec3(0f, 0f, 0f)),
                CaptureObjectiveBlueprint("D", "Puesto de Artillería", "Battery Overlook", Vec3(44f, 0f, -18f))
            ),
            structures = listOf(
                StructureBlueprint("rm_abbey", BuildingArchStyle.STONE_MONASTERY, Vec3(0f, 0f, 0f), Vec3(22f, 11f, 18f), 0f),
                StructureBlueprint("rm_vil1", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(-44f, 0f, -34f), Vec3(10f, 7f, 9f), 30f),
                StructureBlueprint("rm_vil2", BuildingArchStyle.EUROPEAN_TOWNHOUSE, Vec3(-28f, 0f, -42f), Vec3(9f, 6.5f, 8f), -10f),
                StructureBlueprint("rm_bunk", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(46f, 0f, -20f), Vec3(10f, 4.5f, 9f), 200f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("rmf1", FortificationKind.SANDBAGS, Vec3(-18f, 0f, -12f), 45f),
                FortificationSpotBlueprint("rmf2", FortificationKind.MG_NEST, Vec3(12f, 0f, 12f), 225f),
                FortificationSpotBlueprint("rmf3", FortificationKind.MED_STATION, Vec3(-22f, 0f, 16f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("valentine_mk8", Vec3(-62f, 0f, -54f), 35f, 0),
                VehicleSpawnBlueprint("panzer_iv", Vec3(58f, 0f, 52f), 215f, 1)
            ),
            treeDensity = 26,
            alliesSpawn = Vec3(-68f, 0f, -64f),
            axisSpawn = Vec3(64f, 0f, 58f)
        ),

        // 08: DROWNED CAUSEWAY – LOS PANTANOS
        MapDefinition(
            id = "drowned_causeway",
            index = 8,
            nameEs = "Drowned Causeway – Los Pantanos",
            nameEn = "Drowned Causeway",
            subtitleEs = "Canales inundados, calzadas elevadas y casas sobre pilotes",
            subtitleEn = "Flooded marshes, elevated causeways, and stilt huts",
            historySummaryEs = "Las compuertas rotas inundaron la llanura, obligando a los ejércitos a combatir sobre estrechas calzadas de piedra y canales fangosos.",
            historySummaryEn = "Shattered floodgates submerged the lowlands, forcing squads to fight across narrow raised causeways and murky canals.",
            combatTipEs = "Puedes nadar o usar lanchas para rodear los bloqueos de la calzada principal.",
            combatTipEn = "Swim or steer patrol craft through flooded reeds to flank entrenched causeway guns.",
            attackerFaction = Faction.UK,
            defenderFaction = Faction.JAPAN,
            weather = WeatherType.SWAMP_MIST,
            skyR = 0.44f, skyG = 0.52f, skyB = 0.48f,
            fogR = 0.50f, fogG = 0.58f, fogB = 0.54f,
            groundR = 0.31f, groundG = 0.36f, groundB = 0.24f,
            waterLevel = -0.15f,
            mapHalfSize = 105f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Estación de Bombeo", "Pump Station", Vec3(-42f, 0f, 0f)),
                CaptureObjectiveBlueprint("B", "Cruce de Calzada", "Causeway Hub", Vec3(0f, 0f, 0f)),
                CaptureObjectiveBlueprint("C", "Poblado sobre Pilotes", "Stilt Village", Vec3(40f, 0f, -34f)),
                CaptureObjectiveBlueprint("D", "Compuerta Principal", "Main Sluice Dam", Vec3(44f, 0f, 8f))
            ),
            structures = listOf(
                StructureBlueprint("dc_pump", BuildingArchStyle.HARBOR_WAREHOUSE, Vec3(-44f, 0f, 0f), Vec3(12f, 6f, 10f), 0f),
                StructureBlueprint("dc_hut_1", BuildingArchStyle.STILT_SWAMP_HUT, Vec3(36f, 0f, -38f), Vec3(9f, 5.5f, 8f), 15f),
                StructureBlueprint("dc_hut_2", BuildingArchStyle.STILT_SWAMP_HUT, Vec3(-38f, 0f, 36f), Vec3(9f, 5.5f, 8f), -20f),
                StructureBlueprint("dc_sluice", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(46f, 0f, 10f), Vec3(11f, 5f, 12f), -90f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("dcf1", FortificationKind.SANDBAGS, Vec3(-12f, 0f, 0f), 90f),
                FortificationSpotBlueprint("dcf2", FortificationKind.WOOD_BARRICADE, Vec3(12f, 0f, 0f), 90f),
                FortificationSpotBlueprint("dcf3", FortificationKind.MED_STATION, Vec3(0f, 0f, 10f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("lcvp_boat", Vec3(-52f, 0f, -24f), 90f, 0),
                VehicleSpawnBlueprint("willys_jeep", Vec3(-62f, 0f, 0f), 90f, 0),
                VehicleSpawnBlueprint("type97_chiha", Vec3(60f, 0f, 0f), -90f, 1),
                VehicleSpawnBlueprint("lcvp_boat", Vec3(48f, 0f, 28f), -90f, 1)
            ),
            treeDensity = 36,
            alliesSpawn = Vec3(-72f, 0f, 0f),
            axisSpawn = Vec3(72f, 0f, 0f)
        ),

        // 09: FURNACE HARBOR – EL PUERTO INDUSTRIAL
        MapDefinition(
            id = "furnace_harbor",
            index = 9,
            nameEs = "Furnace Harbor – El Puerto Industrial",
            nameEn = "Furnace Harbor",
            subtitleEs = "Astilleros, grúas portuarias, contenedores y dique seco",
            subtitleEn = "Shipyards, harbor cranes, cargo yards, and drydock",
            historySummaryEs = "Incursión nocturna contra un complejo portuario industrial vital para la producción naval y el embarque de suministros.",
            historySummaryEn = "Dawn raid on a sprawling industrial port packed with steel cranes, freight cars, and heavily defended drydocks.",
            combatTipEs = "Las armas fijas en los almacenes cubren los muelles centrales; flanquea por el dique seco.",
            combatTipEn = "Fixed heavy MGs guard the central quays; infiltrate through the drydock basin.",
            attackerFaction = Faction.UK,
            defenderFaction = Faction.GERMANY,
            weather = WeatherType.INDUSTRIAL_SMOKE,
            skyR = 0.25f, skyG = 0.27f, skyB = 0.30f,
            fogR = 0.32f, fogG = 0.33f, fogB = 0.35f,
            groundR = 0.29f, groundG = 0.30f, groundB = 0.31f,
            waterLevel = -0.7f,
            mapHalfSize = 110f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Grúa Principal", "Main Gantry Crane", Vec3(-34f, 0f, -12f)),
                CaptureObjectiveBlueprint("B", "Astillero", "Drydock Shipyard", Vec3(36f, 0f, 26f)),
                CaptureObjectiveBlueprint("C", "Depósito de Carga", "Cargo Depot", Vec3(0f, 0f, -4f)),
                CaptureObjectiveBlueprint("D", "Terminal Ferroviaria", "Rail Terminal", Vec3(14f, 0f, -44f))
            ),
            structures = listOf(
                StructureBlueprint("fh_crane", BuildingArchStyle.CRANE_TOWER, Vec3(-36f, 0f, -14f), Vec3(8f, 15f, 8f), 0f, destructible = false),
                StructureBlueprint("fh_wh1", BuildingArchStyle.HARBOR_WAREHOUSE, Vec3(-2f, 0f, -8f), Vec3(16f, 8f, 11f), 0f),
                StructureBlueprint("fh_wh2", BuildingArchStyle.HARBOR_WAREHOUSE, Vec3(16f, 0f, -46f), Vec3(18f, 7.5f, 10f), 90f),
                StructureBlueprint("fh_plant", BuildingArchStyle.MINE_PROCESSING_PLANT, Vec3(38f, 0f, 28f), Vec3(14f, 9f, 12f), 0f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("fhf1", FortificationKind.AT_POSITION, Vec3(-18f, 0f, 10f), 45f),
                FortificationSpotBlueprint("fhf2", FortificationKind.MG_NEST, Vec3(18f, 0f, 8f), -90f),
                FortificationSpotBlueprint("fhf3", FortificationKind.AMMO_STATION, Vec3(0f, 0f, -22f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("churchill_mk7", Vec3(-64f, 0f, -48f), 35f, 0),
                VehicleSpawnBlueprint("panzer_iv", Vec3(64f, 0f, 48f), 215f, 1),
                VehicleSpawnBlueprint("mounted_mg", Vec3(-6f, 0f, 6f), 0f, 0)
            ),
            treeDensity = 6,
            alliesSpawn = Vec3(-70f, 0f, -56f),
            axisSpawn = Vec3(70f, 0f, 56f)
        ),

        // 10: GLASS CANYON – EL CAÑÓN MINERO
        MapDefinition(
            id = "glass_canyon",
            index = 10,
            nameEs = "Glass Canyon – El Cañón Minero",
            nameEn = "Glass Canyon – Mining Gorge",
            subtitleEs = "Cantera rocosa, mina, puentes estrechos y combate vertical",
            subtitleEn = "Rocky quarry, mine shaft, narrow span, and sniper cliffs",
            historySummaryEs = "Un desfiladero minero de vital importancia estratégica donde la artillería y los tiradores dominan cada paso entre acantilados.",
            historySummaryEn = "A rugged mining gorge where sniper perches and quarry explosives control every convoy crossing the canyon span.",
            combatTipEs = "Los acantilados ofrecen tiro largo; cruza la cantera usando el puente o los túneles laterales.",
            combatTipEn = "Cliff ridges dominate long-range fire—cross the gorge beneath smoke or along quarry ramps.",
            attackerFaction = Faction.USA,
            defenderFaction = Faction.JAPAN,
            weather = WeatherType.CANYON_DUST,
            skyR = 0.68f, skyG = 0.56f, skyB = 0.46f,
            fogR = 0.66f, fogG = 0.56f, fogB = 0.46f,
            groundR = 0.54f, groundG = 0.43f, groundB = 0.34f,
            waterLevel = -10f,
            mapHalfSize = 110f,
            supportedModes = GameMode.entries,
            objectives = listOf(
                CaptureObjectiveBlueprint("A", "Entrada de Mina", "Mine Entrance", Vec3(-26f, 0f, -34f)),
                CaptureObjectiveBlueprint("B", "Puente del Cañón", "Gorge Bridge", Vec3(0f, 0f, 0f)),
                CaptureObjectiveBlueprint("C", "La Cantera", "Deep Quarry", Vec3(-10f, 0f, 28f)),
                CaptureObjectiveBlueprint("D", "Planta Procesadora", "Ore Plant", Vec3(34f, 0f, 32f))
            ),
            structures = listOf(
                StructureBlueprint("gc_plant", BuildingArchStyle.MINE_PROCESSING_PLANT, Vec3(36f, 0f, 34f), Vec3(16f, 10f, 12f), -15f),
                StructureBlueprint("gc_bridge", BuildingArchStyle.BRIDGE_SPAN, Vec3(0f, 0f, 0f), Vec3(22f, 2f, 6f), 0f),
                StructureBlueprint("gc_mine", BuildingArchStyle.CONCRETE_PILLBOX, Vec3(-28f, 0f, -36f), Vec3(12f, 5.5f, 10f), 15f),
                StructureBlueprint("gc_shed", BuildingArchStyle.SAWMILL_LODGE, Vec3(28f, 0f, -24f), Vec3(10f, 6f, 8f), -30f)
            ),
            fortificationSpots = listOf(
                FortificationSpotBlueprint("gcf1", FortificationKind.SANDBAGS, Vec3(-12f, 0f, -6f), 0f),
                FortificationSpotBlueprint("gcf2", FortificationKind.AT_POSITION, Vec3(14f, 0f, 12f), 180f),
                FortificationSpotBlueprint("gcf3", FortificationKind.AMMO_STATION, Vec3(-18f, 0f, 24f), 0f)
            ),
            vehicleSpawns = listOf(
                VehicleSpawnBlueprint("willys_jeep", Vec3(-18f, 0f, -72f), 0f, 0),
                VehicleSpawnBlueprint("type97_chiha", Vec3(22f, 0f, 72f), 180f, 1),
                VehicleSpawnBlueprint("f4u_corsair", Vec3(-75f, 48f, -75f), 45f, 0),
                VehicleSpawnBlueprint("a6m_zero", Vec3(75f, 48f, 75f), 225f, 1)
            ),
            treeDensity = 16,
            alliesSpawn = Vec3(-12f, 0f, -78f),
            axisSpawn = Vec3(14f, 0f, 78f)
        )
    )

    fun byId(id: String): MapDefinition = allMaps.firstOrNull { it.id == id } ?: allMaps.first()
}
