package com.example.game.world

import com.example.game.core.AppLanguage
import com.example.game.core.CombatClass
import com.example.game.core.Faction
import com.example.game.core.GameMode
import com.example.game.core.L10n

data class CampaignMission(
    val id: String,
    val titleEs: String,
    val titleEn: String,
    val mapId: String,
    val mode: GameMode,
    val playerClass: CombatClass,
    val primaryObjEs: String,
    val primaryObjEn: String,
    val secondaryObjEs: String,
    val secondaryObjEn: String,
    val briefingQuoteEs: String,
    val briefingQuoteEn: String,
    val rewardXp: Int,
    val rewardBonds: Int
)

data class WarStory(
    val id: String,
    val titleEs: String,
    val titleEn: String,
    val protagonistName: String,
    val protagonistRank: String,
    val faction: Faction,
    val synopsisEs: String,
    val synopsisEn: String,
    val closingEs: String,
    val closingEn: String,
    val missions: List<CampaignMission>
) {
    fun title(lang: AppLanguage) = L10n.t(lang, titleEs, titleEn)
    fun synopsis(lang: AppLanguage) = L10n.t(lang, synopsisEs, synopsisEn)
    fun closing(lang: AppLanguage) = L10n.t(lang, closingEs, closingEn)
}

data class GrandOperationArc(
    val id: String,
    val titleEs: String,
    val titleEn: String,
    val descEs: String,
    val descEn: String,
    val days: List<OperationDay>
) {
    fun title(lang: AppLanguage) = L10n.t(lang, titleEs, titleEn)
    fun desc(lang: AppLanguage) = L10n.t(lang, descEs, descEn)
}

data class OperationDay(
    val dayNumber: Int,
    val titleEs: String,
    val titleEn: String,
    val mapId: String,
    val mode: GameMode,
    val introEs: String,
    val introEn: String
)

object CampaignCatalog {
    val warStories: List<WarStory> = listOf(
        WarStory(
            id = "story_aurora_iron",
            titleEs = "CENIZAS DEL NORTE",
            titleEn = "ASHES OF THE NORTH",
            protagonistName = "Sgt. Arthur Vance",
            protagonistRank = "Royal Commandos",
            faction = Faction.UK,
            synopsisEs = "Entre tormentas árticas y fiordos helados, Arthur Vance dirige una sección de vanguardia para cortar la ruta ferroviaria del hierro.",
            synopsisEn = "Amid arctic blizzards, Sgt. Arthur Vance leads a commando section to sever the iron ore rail corridor.",
            closingEs = "Con el último tren detenido en Vardheim, la ruta ártica quedó sellada bajo la nieve.",
            closingEn = "With the last convoy halted in Vardheim, the northern iron corridor fell silent beneath the snow.",
            missions = listOf(
                CampaignMission(
                    "m_aurora_1", "Desembarco en el Fiordo", "Fjord Landfall", "vardheim",
                    GameMode.BREAKTHROUGH, CombatClass.ASSAULT,
                    "Asegura el Muelle y el Almacén Naval", "Capture Harbor Docks & Naval Warehouse",
                    "Destruye al menos 1 blindado enemigo", "Destroy at least 1 enemy armored vehicle",
                    "\"El hielo no perdona errores. Mantened la cabeza baja hasta llegar al muelle.\"",
                    "\"Ice forgives no mistakes. Keep low until we reach the timber docks.\"",
                    450, 180
                ),
                CampaignMission(
                    "m_aurora_2", "Acero en la Niebla", "Steel in the Mist", "furnace_harbor",
                    GameMode.CONQUEST, CombatClass.SUPPORT,
                    "Controla la Grúa Principal y el Astillero", "Capture Main Gantry Crane & Shipyard",
                    "Construye 2 fortificaciones de apoyo", "Build 2 support fortifications",
                    "\"Sin esos muelles industriales, sus convoyes no volverán a zarpar.\"",
                    "\"Take those gantry cranes and their supply convoys stay locked in drydock.\"",
                    550, 220
                )
            )
        ),
        WarStory(
            id = "story_red_dunes",
            titleEs = "ESPEJISMO DE HIERRO",
            titleEn = "IRON MIRAGE",
            protagonistName = "Cpl. Elena Rostova-Hayes",
            protagonistRank = "7th Armoured Medical Corps",
            faction = Faction.UK,
            synopsisEs = "Cuando un regimiento blindado queda aislado bajo una tormenta de arena, la médico de campaña Elena debe mantener viva a su escuadra hasta el alba.",
            synopsisEn = "When an armored column is stranded in a blinding sandstorm, field medic Elena keeps her squad alive until dawn.",
            closingEs = "Los supervivientes alcanzaron la pista libre al amanecer, llevando consigo los registros del frente.",
            closingEn = "The battered crew cleared the desert runway at first light, saving their regiment.",
            missions = listOf(
                CampaignMission(
                    "m_dune_1", "Pista de Ceniza", "Runway of Ash", "sahara",
                    GameMode.CONQUEST, CombatClass.MEDIC,
                    "Toma el control de la Pista Principal y Hangares", "Secure Main Runway & Hangars",
                    "Reanima o cura a 3 compañeros", "Revive or heal 3 squadmates",
                    "\"Mientras respire un solo tanquista, no abandonamos la arena.\"",
                    "\"As long as one crewman breathes, we do not leave this runway.\"",
                    500, 200
                ),
                CampaignMission(
                    "m_dune_2", "Cuesta de la Abadía", "Abbey Ascent", "red_monastery",
                    GameMode.FRONTLINES, CombatClass.MEDIC,
                    "Conquista el Monasterio Antiguo", "Capture the Hilltop Abbey",
                    "Usa granadas de humo para cubrir el ascenso", "Deploy smoke to screen the ridge climb",
                    "\"La montaña nos mira desde arriba. Cubrid las terrazas con humo.\"",
                    "\"The abbey watches every terrace. Smoke the ridge and move together.\"",
                    600, 240
                )
            )
        ),
        WarStory(
            id = "story_river_echo",
            titleEs = "ECOS DEL RÍO",
            titleEn = "ECHOES ACROSS THE RIVER",
            protagonistName = "Lt. Marcus Miller",
            protagonistRank = "82nd Airborne",
            faction = Faction.USA,
            synopsisEs = "Tras saltar tras las líneas enemigas, Marcus Miller y tres paracaidistas deben abrir los puentes para el avance blindado.",
            synopsisEn = "Dropping behind enemy lines, Lt. Marcus Miller and three paratroopers must hold the bridges for the armored spearhead.",
            closingEs = "Los tanques Sherman cruzaron el puente central al caer la lluvia, sellando el cerco.",
            closingEn = "Sherman columns rolled across Meridian's central span under heavy rain, sealing the sector.",
            missions = listOf(
                CampaignMission(
                    "m_river_1", "Salto Nocturno", "Night Drop", "meridian",
                    GameMode.AIRBORNE, CombatClass.ASSAULT,
                    "Asegura el Puente Central", "Hold the Central Bridge",
                    "Rechaza el contraataque enemigo", "Repel the armored counterattack",
                    "\"Cables cortados, puentes intactos. A las cuatro en punto cruzamos.\"",
                    "\"Cut the demolition wires, hold the stone span until armor arrives.\"",
                    550, 220
                ),
                CampaignMission(
                    "m_river_2", "Praderas de Fuego", "Meadows of Fire", "iron_meadow",
                    GameMode.CONQUEST, CombatClass.SUPPORT,
                    "Captura la Granja y el Puente Metálico", "Secure Fortified Farm & Steel Bridge",
                    "Repara o pilota un tanque aliado", "Repair or crew an allied tank",
                    "\"Las trincheras están abiertas. Avanzad junto al blindaje.\"",
                    "\"Trenches ahead—stay behind the Sherman hull and keep pushing.\"",
                    650, 260
                )
            )
        ),
        WarStory(
            id = "story_pacific_coral",
            titleEs = "MAREA DE CORAL",
            titleEn = "CORAL TIDE",
            protagonistName = "Sgt. Kenji Takahashi",
            protagonistRank = "Special Recon Unit",
            faction = Faction.USA,
            synopsisEs = "En los pantanos y atolones del Pacífico, un explorador solitario guía a su pelotón entre manglares, búnkeres costeros y cañones rocosos.",
            synopsisEn = "Across Pacific atolls and flooded marshes, a lone scout guides his squad through bunkers and canyon ambushes.",
            closingEs = "Las baterías costeras guardaron silencio sobre el océano mientras el horizonte despejaba.",
            closingEn = "The coastal batteries fell silent over the surf as dawn broke across the atoll.",
            missions = listOf(
                CampaignMission(
                    "m_pac_1", "Playa Roja", "Red Surf", "coral_spear",
                    GameMode.BREAKTHROUGH, CombatClass.RECON,
                    "Desembarca y neutraliza la Batería Costera", "Storm the Beach & Silence the Coastal Battery",
                    "Marca objetivos con bengalas de reconocimiento", "Spot defenders using Recon flares",
                    "\"Las lanchas bajan la rampa en diez segundos. No os detengáis en la arena.\"",
                    "\"Ramps drop in ten seconds—keep moving off the shoreline.\"",
                    580, 240
                ),
                CampaignMission(
                    "m_pac_2", "Cañón de Cristal", "Glass Gorge", "glass_canyon",
                    GameMode.DOMINATION, CombatClass.RECON,
                    "Domina la Mina y la Planta Procesadora", "Hold Mine Entrance & Ore Plant",
                    "Consigue 5 bajas de precisión a distancia", "Score 5 long-range precision eliminations",
                    "\"En este cañón, quien domina las crestas domina la batalla.\"",
                    "\"Control the canyon rim and you control every road below.\"",
                    700, 300
                )
            )
        )
    )

    val grandOperations: List<GrandOperationArc> = listOf(
        GrandOperationArc(
            id = "op_northern_hammer",
            titleEs = "OPERACIÓN MARTILLO ÁRTICO",
            titleEn = "OPERATION ARCTIC HAMMER",
            descEs = "3 jornadas encadenadas desde el desembarco en Vardheim hasta la defensa final en el Bosque de Sombras.",
            descEn = "3 linked days from the Vardheim fjord landing to the final stand in Blackwood Forest.",
            days = listOf(
                OperationDay(1, "Día 1: Salto sobre el Fiordo", "Day 1: Fjord Airborne", "vardheim", GameMode.AIRBORNE, "Inserción aérea sobre los muelles helados.", "Parachute insertion above the frozen docks."),
                OperationDay(2, "Día 2: Ruptura Industrial", "Day 2: Dockyard Breakthrough", "furnace_harbor", GameMode.BREAKTHROUGH, "Asalto a los astilleros y terminal ferroviaria.", "Assault through the shipyard and gantry cranes."),
                OperationDay(3, "Día 3: Última Resistencia", "Day 3: Final Stand", "blackwood", GameMode.FINAL_STAND, "Sin reapariciones entre los barrancos nevados.", "No respawns inside the forested ravines.")
            )
        ),
        GrandOperationArc(
            id = "op_iron_crossing",
            titleEs = "OPERACIÓN CRUCE DE HIERRO",
            titleEn = "OPERATION IRON CROSSING",
            descEs = "Ofensiva continental por el río Meridian, las praderas fortificadas y el monasterio.",
            descEn = "Continental offensive across Meridian River, Iron Meadow, and Red Monastery.",
            days = listOf(
                OperationDay(1, "Día 1: Los Puentes", "Day 1: The Bridges", "meridian", GameMode.FRONTLINES, "Disputa los puentes urbanos bajo la lluvia.", "Contest the central river bridges under rain."),
                OperationDay(2, "Día 2: Llanuras Blindadas", "Day 2: Armored Plains", "iron_meadow", GameMode.CONQUEST, "Batalla de tanques e infantería en trincheras.", "Combined-arms tank battle through trenches."),
                OperationDay(3, "Día 3: La Abadía", "Day 3: The Abbey", "red_monastery", GameMode.BREAKTHROUGH, "Ascenso definitivo a la cima fortificada.", "Final uphill push for the mountain monastery.")
            )
        )
    )
}
