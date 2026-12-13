package com.example.game.network

import com.example.game.core.BotDifficulty
import com.example.game.core.GameMode
import com.example.game.world.MapCatalog

/**
 * Multiplayer / Co-op Session & Server Browser Architecture (`game-network`).
 * Supports instant local bot-filled Conquest/Breakthrough/Operations lobbies plus
 * structured LAN / dedicated-server endpoint configuration for live online play.
 */
data class LobbyRoomInfo(
    val roomId: String,
    val serverName: String,
    val mapId: String,
    val mode: GameMode,
    val playerCount: Int,
    val maxPlayers: Int,
    val pingMs: Int,
    val isLanOrOfflineBots: Boolean
)

object NetworkMatchDirectory {
    fun listRegionalLobbies(): List<LobbyRoomInfo> = listOf(
        LobbyRoomInfo("eu_vardheim_01", "EU-WEST #01 · Vardheim Conquest (IA + Local)", "vardheim", GameMode.CONQUEST, 14, 16, 24, true),
        LobbyRoomInfo("na_sahara_02", "NA-EAST #02 · Sahara Armored Breakthrough", "sahara", GameMode.BREAKTHROUGH, 12, 16, 38, true),
        LobbyRoomInfo("eu_meridian_03", "EU-CENTRAL #03 · Meridian Frontlines", "meridian", GameMode.FRONTLINES, 10, 16, 29, true),
        LobbyRoomInfo("pac_coral_04", "PACIFIC #04 · Coral Spear Amphibious", "coral_spear", GameMode.CONQUEST, 16, 16, 44, true),
        LobbyRoomInfo("coop_blackwood_05", "CO-OP #05 · Blackwood 4-Squad Ops", "blackwood", GameMode.COOP, 4, 4, 18, true),
        LobbyRoomInfo("survival_canyon_06", "FIRESTORM #06 · Glass Canyon Survival", "glass_canyon", GameMode.SURVIVAL, 12, 16, 32, true)
    )

    fun describeDifficulty(diff: BotDifficulty): String = diff.nameEs
}
