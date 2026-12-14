package com.example.game.vehicles

import com.example.game.core.AppLanguage
import com.example.game.core.Faction
import com.example.game.core.L10n

enum class VehicleCategory(val nameEs: String, val nameEn: String) {
    LIGHT_TANK("Tanque Ligero", "Light Tank"),
    MEDIUM_TANK("Tanque Medio", "Medium Tank"),
    HEAVY_TANK("Tanque Pesado", "Heavy Tank"),
    TRANSPORT("Transporte y Reconocimiento", "Transport & Recon"),
    AMPHIBIOUS_BOAT("Anfibio / Embarcación", "Amphibious / Boat"),
    FIGHTER_PLANE("Caza", "Fighter Aircraft"),
    BOMBER_PLANE("Bombardero", "Bomber Aircraft"),
    ATTACK_PLANE("Avión de Ataque", "Attack Aircraft"),
    STATIONARY("Artillería y Armas Fijas", "Stationary Emplacement");

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
    fun isPlane() = this == FIGHTER_PLANE || this == BOMBER_PLANE || this == ATTACK_PLANE
    fun isTank() = this == LIGHT_TANK || this == MEDIUM_TANK || this == HEAVY_TANK
    fun isNaval() = this == AMPHIBIOUS_BOAT
}

enum class VehiclePaint(val id: String, val nameEs: String, val nameEn: String, val r: Float, val g: Float, val b: Float, val cost: Int) {
    FACTORY_OLIVE("olive", "Oliva Estándar", "Factory Olive", 0.34f, 0.39f, 0.27f, 0),
    FELDGRAU("feldgrau", "Gris Acero", "Field Grey", 0.30f, 0.33f, 0.34f, 150),
    AFRIKA_TAN("tan", "Arena del Desierto", "Desert Ochre", 0.67f, 0.57f, 0.38f, 220),
    WINTER_CAMO("winter", "Camuflaje Invernal", "Winter Whitewash", 0.78f, 0.80f, 0.82f, 260),
    PACIFIC_JUNGLE("jungle", "Verde Selva", "Jungle Ambush", 0.22f, 0.34f, 0.21f, 300),
    AMBUSH_RUST("ambush", "Óxido y Foliaje", "Rust Ambush", 0.44f, 0.31f, 0.22f, 400);

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

enum class VehicleSubsystem {
    TRACKS_WHEELS, ENGINE, TURRET, MAIN_GUN, WINGS, TAIL
}

data class VehicleSpec(
    val id: String,
    val name: String,
    val category: VehicleCategory,
    val faction: Faction,
    val maxHp: Float,
    val armorFront: Float,
    val armorSide: Float,
    val maxSpeed: Float,       // m/s
    val turnRateDeg: Float,    // deg/s
    val seats: Int,
    val mainDamage: Float,
    val splashRadius: Float,
    val reloadSec: Float,
    val ammoCapacity: Int,
    val secondaryRpm: Int,
    val length: Float,
    val width: Float,
    val height: Float,
    val hasTurret: Boolean,
    val unlockCost: Int = 0,
    val armorRear: Float = (armorSide * 0.50f).coerceIn(0.05f, 0.90f),
    val armorTop: Float = (armorSide * 0.42f).coerceIn(0.05f, 0.90f),
    val armorTurret: Float = if (hasTurret) (armorFront * 0.94f).coerceIn(0.05f, 0.95f) else armorSide
)

/**
 * Note on historical coherence: WW2 main theaters exclude modern attack helicopters.
 * Experimental rotary-wing slots can be registered through VehicleExtensionRegistry
 * in future alternative-history expansions without altering historical campaigns.
 */
object VehicleExtensionRegistry {
    val experimentalVehiclesEnabled: Boolean = false
}

object VehicleCatalog {
    val allVehicles: List<VehicleSpec> = listOf(
        // === TANKS ===
        VehicleSpec("valentine_mk8", "Valentine Mk VIII", VehicleCategory.LIGHT_TANK, Faction.UK, 340f, 0.72f, 0.55f, 12.5f, 52f, 2, 115f, 4.5f, 2.6f, 24, 520, 4.8f, 2.5f, 2.1f, true),
        VehicleSpec("panzer_iv", "Panzer IV Ausf. G", VehicleCategory.MEDIUM_TANK, Faction.GERMANY, 450f, 0.80f, 0.60f, 11.2f, 44f, 3, 145f, 5.5f, 3.1f, 22, 600, 5.4f, 2.8f, 2.4f, true),
        VehicleSpec("sherman_m4", "M4 Sherman", VehicleCategory.MEDIUM_TANK, Faction.USA, 440f, 0.78f, 0.58f, 11.8f, 46f, 3, 140f, 5.5f, 3.0f, 24, 550, 5.3f, 2.7f, 2.5f, true),
        VehicleSpec("type97_chiha", "Type 97 Chi-Ha", VehicleCategory.LIGHT_TANK, Faction.JAPAN, 310f, 0.65f, 0.50f, 12.8f, 54f, 2, 110f, 4.5f, 2.5f, 26, 480, 4.7f, 2.4f, 2.1f, true),
        VehicleSpec("churchill_mk7", "Churchill Mk VII", VehicleCategory.HEAVY_TANK, Faction.UK, 620f, 0.92f, 0.75f, 8.2f, 32f, 3, 165f, 6.5f, 3.5f, 20, 520, 6.2f, 3.1f, 2.6f, true, unlockCost = 450),
        VehicleSpec("tiger_1", "Tiger I Ausf. E", VehicleCategory.HEAVY_TANK, Faction.GERMANY, 660f, 0.95f, 0.78f, 8.6f, 30f, 3, 195f, 7.2f, 3.9f, 18, 650, 6.4f, 3.4f, 2.7f, true, unlockCost = 600),

        // === TRANSPORTS & NAVAL ===
        VehicleSpec("willys_jeep", "Vehículo Táctico M38", VehicleCategory.TRANSPORT, Faction.USA, 160f, 0.25f, 0.20f, 19.5f, 78f, 3, 18f, 0f, 0.1f, 200, 520, 3.6f, 1.8f, 1.6f, false),
        VehicleSpec("kubelwagen", "Kübelwagen Typ 82", VehicleCategory.TRANSPORT, Faction.GERMANY, 150f, 0.25f, 0.20f, 19.0f, 80f, 3, 18f, 0f, 0.1f, 200, 520, 3.6f, 1.7f, 1.5f, false),
        VehicleSpec("sdkfz_251", "Semioruga Sd.Kfz. 251", VehicleCategory.TRANSPORT, Faction.GERMANY, 280f, 0.55f, 0.40f, 14.5f, 56f, 4, 24f, 0f, 0.1f, 250, 620, 5.1f, 2.1f, 1.9f, false),
        VehicleSpec("m3_halftrack", "Semioruga M3", VehicleCategory.TRANSPORT, Faction.USA, 285f, 0.55f, 0.40f, 14.8f, 56f, 4, 25f, 0f, 0.1f, 250, 560, 5.2f, 2.1f, 1.9f, false),
        VehicleSpec("ketter_moto", "Motocicleta Militar", VehicleCategory.TRANSPORT, Faction.GERMANY, 105f, 0.15f, 0.10f, 22.0f, 95f, 2, 16f, 0f, 0.1f, 120, 450, 2.4f, 1.1f, 1.2f, false),
        VehicleSpec("lcvp_boat", "Lancha Anfibia LCVP", VehicleCategory.AMPHIBIOUS_BOAT, Faction.USA, 320f, 0.45f, 0.35f, 13.0f, 42f, 4, 22f, 0f, 0.1f, 300, 540, 6.8f, 2.7f, 1.8f, false),

        // === AIRCRAFT ===
        VehicleSpec("spitfire_mk5", "Spitfire Mk V", VehicleCategory.FIGHTER_PLANE, Faction.UK, 210f, 0.35f, 0.30f, 46f, 65f, 1, 24f, 1.5f, 0.08f, 320, 750, 6.2f, 7.6f, 2.0f, false),
        VehicleSpec("bf109_g6", "Bf 109 G-6", VehicleCategory.FIGHTER_PLANE, Faction.GERMANY, 210f, 0.35f, 0.30f, 47f, 66f, 1, 26f, 1.5f, 0.08f, 300, 780, 6.1f, 7.2f, 2.0f, false),
        VehicleSpec("f4u_corsair", "F4U Corsair", VehicleCategory.FIGHTER_PLANE, Faction.USA, 230f, 0.40f, 0.35f, 45f, 60f, 1, 28f, 2.0f, 0.09f, 340, 720, 6.5f, 8.0f, 2.1f, false),
        VehicleSpec("a6m_zero", "Mitsubishi A6M Zero", VehicleCategory.FIGHTER_PLANE, Faction.JAPAN, 185f, 0.25f, 0.22f, 44f, 78f, 1, 24f, 1.5f, 0.08f, 300, 760, 5.9f, 7.5f, 1.9f, false),
        VehicleSpec("ju87_stuka", "Ju 87 Stuka", VehicleCategory.ATTACK_PLANE, Faction.GERMANY, 265f, 0.45f, 0.35f, 36f, 50f, 2, 160f, 10.5f, 3.2f, 8, 650, 7.0f, 8.8f, 2.3f, false),
        VehicleSpec("mosquito_fb", "De Havilland Mosquito", VehicleCategory.ATTACK_PLANE, Faction.UK, 280f, 0.45f, 0.38f, 41f, 52f, 2, 150f, 9.5f, 3.0f, 10, 700, 7.2f, 9.4f, 2.3f, false),
        VehicleSpec("ju88_bomber", "Ju 88 A-4", VehicleCategory.BOMBER_PLANE, Faction.GERMANY, 380f, 0.55f, 0.45f, 31f, 34f, 3, 210f, 13.0f, 3.8f, 12, 580, 8.6f, 11.4f, 2.8f, false),
        VehicleSpec("blenheim_mk1", "Bristol Blenheim", VehicleCategory.BOMBER_PLANE, Faction.UK, 360f, 0.50f, 0.42f, 32f, 36f, 3, 195f, 12.0f, 3.6f, 12, 560, 8.4f, 10.8f, 2.7f, false),

        // === STATIONARY EMPLACEMENTS ===
        VehicleSpec("mounted_mg", "Ametralladora Pesada Fija", VehicleCategory.STATIONARY, Faction.GERMANY, 140f, 0.40f, 0.30f, 0f, 90f, 1, 24f, 0f, 0.08f, 999, 680, 1.4f, 1.0f, 1.3f, true),
        VehicleSpec("aa_flak38", "Cañón Antiaéreo Flak 40mm", VehicleCategory.STATIONARY, Faction.UK, 180f, 0.50f, 0.40f, 0f, 75f, 1, 58f, 4.2f, 0.45f, 999, 150, 2.2f, 1.8f, 1.7f, true),
        VehicleSpec("at_pak40", "Cañón Antitanque 75mm", VehicleCategory.STATIONARY, Faction.GERMANY, 210f, 0.60f, 0.40f, 0f, 55f, 1, 185f, 4.0f, 3.2f, 999, 20, 3.2f, 1.9f, 1.5f, true)
    )

    fun byId(id: String): VehicleSpec = allVehicles.firstOrNull { it.id == id } ?: allVehicles.first()

    fun tanks(): List<VehicleSpec> = allVehicles.filter { it.category.isTank() }
    fun planes(): List<VehicleSpec> = allVehicles.filter { it.category.isPlane() }
    fun transports(): List<VehicleSpec> = allVehicles.filter { it.category == VehicleCategory.TRANSPORT || it.category == VehicleCategory.AMPHIBIOUS_BOAT }
}
