package com.example.game.core

object L10n {
    fun t(lang: AppLanguage, es: String, en: String): String =
        if (lang == AppLanguage.ES) es else en
}

enum class SquadOrder(val id: String, val nameEs: String, val nameEn: String) {
    ATTACK("attack", "ATACAR OBJETIVO", "ATTACK OBJECTIVE"),
    DEFEND("defend", "DEFENDER POSICIÓN", "DEFEND POSITION"),
    REGROUP("regroup", "REAGRUPARSE", "REGROUP ON ME"),
    HOLD("hold", "MANTENER POSICIÓN", "HOLD POSITION"),
    ADVANCE("advance", "AVANZAR", "ADVANCE"),
    SPOT("spot", "MARCAR ENEMIGO", "SPOT ENEMY"),
    FOLLOW("follow", "SEGUIR AL LÍDER", "FOLLOW LEADER");

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

enum class SquadReinforcement(
    val id: String,
    val nameEs: String,
    val nameEn: String,
    val cost: Int
) {
    SUPPLY_DROP("supply", "Suministros Aéreos", "Air Supply Drop", 350),
    TRANSPORT_JEEP("jeep", "Vehículo de Transporte", "Transport Vehicle", 650),
    ARMOR_SUPPORT("tank", "Apoyo Blindado", "Heavy Armor Drop", 1200),
    ARTILLERY_BARRAGE("artillery", "Bombardeo de Artillería", "Artillery Barrage", 1500);

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

enum class ColorblindMode(val id: String, val nameEs: String, val nameEn: String) {
    NONE("none", "Estándar", "Standard"),
    DEUTERANOPIA("deuteranopia", "Deuteranopía", "Deuteranopia"),
    PROTANOPIA("protanopia", "Protanopía", "Protanopia"),
    TRITANOPIA("tritanopia", "Tritanopía", "Tritanopia");

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}
