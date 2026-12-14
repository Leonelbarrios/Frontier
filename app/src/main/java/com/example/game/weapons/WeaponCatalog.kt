package com.example.game.weapons

import com.example.game.core.AppLanguage
import com.example.game.core.CombatClass
import com.example.game.core.Faction
import com.example.game.core.L10n

enum class WeaponCategory(val nameEs: String, val nameEn: String) {
    ASSAULT_RIFLE("Fusil Automático", "Assault Rifle"),
    SEMI_AUTO("Fusil Semiautomático", "Semi-Auto Rifle"),
    SMG("Subfusil", "Submachine Gun"),
    LMG_MMG("Ametralladora Ligera/Media", "LMG / MMG"),
    SHOTGUN("Escopeta", "Shotgun"),
    SNIPER("Fusil de Precisión", "Bolt-Action Rifle"),
    PISTOL("Pistola / Revólver", "Pistol / Revolver"),
    MELEE("Cuerpo a Cuerpo", "Melee"),
    EXPLOSIVE("Explosivos y Gadgets", "Explosives & Gadgets");

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

enum class WeaponMeshStyle {
    STG_STYLE, M1_CARBINE, GARAND, THOMPSON, MP40, STEN, TYPE100,
    BREN_TOP_MAG, MG42_BELT, BAR_BOX, SHOTGUN_PUMP,
    BOLT_SNIPER, PISTOL_AUTO, REVOLVER, KNIFE, LAUNCHER_AT
}

data class SpecializationNode(
    val id: String,
    val tier: Int,
    val branch: Int, // 0 = left, 1 = right
    val nameEs: String,
    val nameEn: String,
    val prosEs: String,
    val prosEn: String,
    val consEs: String,
    val consEn: String,
    val recoilMult: Float = 1f,
    val spreadHipMult: Float = 1f,
    val spreadAdsMult: Float = 1f,
    val reloadTimeMult: Float = 1f,
    val magBonus: Int = 0,
    val adsTimeMult: Float = 1f,
    val moveSpeedMult: Float = 1f,
    val rpmMult: Float = 1f
)

enum class WeaponFinish(val id: String, val nameEs: String, val nameEn: String, val r: Float, val g: Float, val b: Float, val cost: Int) {
    FACTORY_BLUED("blued", "Acero Pavonado", "Blued Steel", 0.22f, 0.24f, 0.26f, 0),
    FIELD_OLIVE("olive", "Pintura Oliva", "Field Olive", 0.32f, 0.37f, 0.26f, 150),
    WINTER_WASH("winter", "Cal Invernal", "Winter Whitewash", 0.78f, 0.80f, 0.82f, 250),
    DESERT_OCHRE("desert", "Ocre Desértico", "Desert Ochre", 0.66f, 0.56f, 0.38f, 250),
    CHROME_PARADE("chrome", "Cromo Grabado", "Engraved Chrome", 0.72f, 0.74f, 0.77f, 500),
    NIGHT_CAMO("night", "Camuflaje Urbano", "Urban Night", 0.14f, 0.16f, 0.18f, 400);

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

enum class OpticType(val id: String, val nameEs: String, val nameEn: String, val zoomFov: Float, val cost: Int) {
    IRON_SIGHTS("iron", "Mira de Hierro", "Iron Sights", 55f, 0),
    LATTEY_1_5X("lattey", "Óptica Lattey 1.5x", "Lattey 1.5x Sight", 46f, 120),
    NYDAR_REFLEX("nydar", "Mira Nydar 1.25x", "Nydar Reflex 1.25x", 50f, 180),
    ZF4_3X("zf4", "Telescópica 3x", "ZF-4 3x Scope", 28f, 260),
    LONG_6X("long6x", "Mira Larga 6x", "Long-Range 6x Scope", 16f, 360);

    fun label(lang: AppLanguage) = L10n.t(lang, nameEs, nameEn)
}

data class WeaponSpec(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    val combatClass: CombatClass?, // null = all classes (pistols/melee)
    val preferredFaction: Faction?,
    val meshStyle: WeaponMeshStyle,
    val damage: Float,
    val headshotMult: Float,
    val rpm: Int,
    val magSize: Int,
    val reserveMags: Int,
    val reloadSec: Float,
    val tacticalReloadSec: Float,
    val muzzleVelocity: Float, // m/s
    val bulletDrop: Float, // gravity scale
    val verticalRecoil: Float,
    val horizontalRecoil: Float,
    val hipSpreadDeg: Float,
    val adsSpreadDeg: Float,
    val adsTimeSec: Float,
    val effectiveRangeM: Float,
    val penetrationPower: Float,
    val pellets: Int = 1,
    val isAutomatic: Boolean = true,
    val unlockLevel: Int = 1,
    val unlockCost: Int = 0,
    val woodColorR: Float = 0.42f,
    val woodColorG: Float = 0.26f,
    val woodColorB: Float = 0.15f
)

object WeaponCatalog {

    val specializations: List<SpecializationNode> = listOf(
        SpecializationNode(
            "spec_quick_aim", 1, 0,
            "Encare Rápido", "Quick Aim",
            "-20% tiempo de apuntado", "-20% ADS time",
            "+8% retroceso vertical", "+8% vertical recoil",
            recoilMult = 1.08f, adsTimeMult = 0.80f
        ),
        SpecializationNode(
            "spec_polished_action", 1, 1,
            "Cerrojo Pulido", "Polished Action",
            "-18% tiempo de recarga", "-18% reload time",
            "-15% capacidad de cargador", "-15% mag capacity",
            reloadTimeMult = 0.82f, magBonus = -3
        ),
        SpecializationNode(
            "spec_heavy_barrel", 2, 0,
            "Cañón Pesado", "Heavy Barrel",
            "-24% retroceso y mejor precisión ADS", "-24% recoil & tighter ADS",
            "-7% velocidad de movimiento", "-7% move speed",
            recoilMult = 0.76f, spreadAdsMult = 0.75f, moveSpeedMult = 0.93f
        ),
        SpecializationNode(
            "spec_light_bolt", 2, 1,
            "Cerrojo Ligero", "Light Bolt",
            "+12% cadencia y disparo de cadera", "+12% ROF & tighter hipfire",
            "+18% dispersión ADS", "+18% ADS spread",
            spreadHipMult = 0.80f, spreadAdsMult = 1.18f, rpmMult = 1.12f
        ),
        SpecializationNode(
            "spec_extended_mag", 3, 0,
            "Cargador Ampliado", "Extended Magazine",
            "+30% munición por cargador", "+30% magazine capacity",
            "+15% tiempo de encare", "+15% ADS time",
            magBonus = 8, adsTimeMult = 1.15f
        ),
        SpecializationNode(
            "spec_recoil_buffer", 3, 1,
            "Amortiguador de Retroceso", "Recoil Buffer",
            "-22% retroceso horizontal", "-22% horizontal recoil",
            "+12% dispersión de cadera", "+12% hipfire spread",
            recoilMult = 0.78f, spreadHipMult = 1.12f
        )
    )

    val allWeapons: List<WeaponSpec> = listOf(
        // === 6 ASSAULT / AUTOMATIC RIFLES ===
        WeaponSpec("stg_44", "StG-44", WeaponCategory.ASSAULT_RIFLE, CombatClass.ASSAULT, Faction.GERMANY, WeaponMeshStyle.STG_STYLE, 27f, 1.9f, 540, 30, 5, 2.35f, 1.85f, 145f, 0.55f, 1.55f, 0.75f, 3.6f, 0.65f, 0.24f, 65f, 0.6f, isAutomatic = true, unlockLevel = 1),
        WeaponSpec("m1907_sf", "M1907 SF", WeaponCategory.ASSAULT_RIFLE, CombatClass.ASSAULT, Faction.USA, WeaponMeshStyle.GARAND, 25f, 1.85f, 700, 20, 6, 2.25f, 1.75f, 138f, 0.58f, 1.75f, 0.9f, 3.2f, 0.78f, 0.21f, 52f, 0.55f, isAutomatic = true, unlockLevel = 2, unlockCost = 200),
        WeaponSpec("volkssturm", "Sturmgewehr 1-5", WeaponCategory.ASSAULT_RIFLE, CombatClass.ASSAULT, Faction.GERMANY, WeaponMeshStyle.STG_STYLE, 24f, 1.85f, 610, 30, 5, 2.2f, 1.7f, 140f, 0.55f, 1.4f, 0.7f, 3.4f, 0.70f, 0.22f, 58f, 0.55f, isAutomatic = true, unlockLevel = 4, unlockCost = 350),
        WeaponSpec("ribeyrolles", "Ribeyrolles 1918", WeaponCategory.ASSAULT_RIFLE, CombatClass.ASSAULT, Faction.UK, WeaponMeshStyle.BREN_TOP_MAG, 28f, 1.95f, 510, 25, 5, 2.45f, 1.95f, 152f, 0.48f, 1.3f, 0.6f, 3.8f, 0.50f, 0.25f, 75f, 0.65f, isAutomatic = true, unlockLevel = 6, unlockCost = 500),
        WeaponSpec("m2_carbine", "M2 Carbine", WeaponCategory.ASSAULT_RIFLE, CombatClass.ASSAULT, Faction.USA, WeaponMeshStyle.M1_CARBINE, 22f, 1.8f, 750, 30, 5, 2.0f, 1.55f, 128f, 0.65f, 1.35f, 0.85f, 2.8f, 0.85f, 0.18f, 45f, 0.45f, isAutomatic = true, unlockLevel = 8, unlockCost = 650),
        WeaponSpec("type_hei_auto", "Type Hei Automatic", WeaponCategory.ASSAULT_RIFLE, CombatClass.ASSAULT, Faction.JAPAN, WeaponMeshStyle.GARAND, 26f, 1.9f, 580, 25, 5, 2.3f, 1.8f, 146f, 0.52f, 1.5f, 0.7f, 3.5f, 0.62f, 0.23f, 68f, 0.60f, isAutomatic = true, unlockLevel = 10, unlockCost = 800),

        // === 5 SEMI-AUTO RIFLES ===
        WeaponSpec("m1_garand", "M1 Garand", WeaponCategory.SEMI_AUTO, CombatClass.ASSAULT, Faction.USA, WeaponMeshStyle.GARAND, 42f, 2.1f, 340, 8, 9, 2.05f, 2.05f, 178f, 0.38f, 2.1f, 0.65f, 4.2f, 0.35f, 0.22f, 95f, 0.75f, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("gewehr_43", "Gewehr 43", WeaponCategory.SEMI_AUTO, CombatClass.ASSAULT, Faction.GERMANY, WeaponMeshStyle.GARAND, 40f, 2.05f, 325, 10, 8, 2.15f, 1.75f, 182f, 0.36f, 1.95f, 0.55f, 4.4f, 0.30f, 0.23f, 105f, 0.75f, isAutomatic = false, unlockLevel = 3, unlockCost = 280),
        WeaponSpec("turner_smle", "Turner SMLE", WeaponCategory.SEMI_AUTO, CombatClass.ASSAULT, Faction.UK, WeaponMeshStyle.BOLT_SNIPER, 36f, 2.0f, 360, 14, 7, 2.4f, 1.9f, 168f, 0.42f, 1.7f, 0.60f, 3.9f, 0.42f, 0.21f, 88f, 0.70f, isAutomatic = false, unlockLevel = 5, unlockCost = 420),
        WeaponSpec("m1a1_carbine", "M1A1 Carbine", WeaponCategory.SEMI_AUTO, CombatClass.ASSAULT, Faction.USA, WeaponMeshStyle.M1_CARBINE, 32f, 1.9f, 440, 15, 7, 1.95f, 1.50f, 148f, 0.50f, 1.25f, 0.45f, 3.1f, 0.45f, 0.17f, 70f, 0.55f, isAutomatic = false, unlockLevel = 7, unlockCost = 550),
        WeaponSpec("type_4_rifle", "Type 4 Garand", WeaponCategory.SEMI_AUTO, CombatClass.ASSAULT, Faction.JAPAN, WeaponMeshStyle.GARAND, 43f, 2.1f, 310, 10, 8, 2.25f, 1.85f, 175f, 0.39f, 2.0f, 0.60f, 4.3f, 0.33f, 0.23f, 100f, 0.75f, isAutomatic = false, unlockLevel = 9, unlockCost = 700),

        // === 7 SUBMACHINE GUNS ===
        WeaponSpec("mp40", "MP-40", WeaponCategory.SMG, CombatClass.MEDIC, Faction.GERMANY, WeaponMeshStyle.MP40, 23f, 1.8f, 540, 32, 5, 2.05f, 1.60f, 110f, 0.75f, 1.05f, 0.60f, 2.1f, 0.82f, 0.16f, 35f, 0.30f, isAutomatic = true, unlockLevel = 1),
        WeaponSpec("sten_mk2", "Sten Mk II", WeaponCategory.SMG, CombatClass.MEDIC, Faction.UK, WeaponMeshStyle.STEN, 22f, 1.8f, 560, 32, 5, 2.0f, 1.55f, 108f, 0.75f, 1.0f, 0.55f, 2.0f, 0.85f, 0.15f, 34f, 0.30f, isAutomatic = true, unlockLevel = 1),
        WeaponSpec("thompson_m1a1", "M1A1 Thompson", WeaponCategory.SMG, CombatClass.MEDIC, Faction.USA, WeaponMeshStyle.THOMPSON, 25f, 1.8f, 720, 30, 5, 2.2f, 1.75f, 104f, 0.80f, 1.55f, 0.95f, 1.9f, 0.98f, 0.16f, 28f, 0.28f, isAutomatic = true, unlockLevel = 3, unlockCost = 260),
        WeaponSpec("type_100", "Type 100", WeaponCategory.SMG, CombatClass.MEDIC, Faction.JAPAN, WeaponMeshStyle.TYPE100, 21f, 1.75f, 690, 30, 5, 1.95f, 1.50f, 112f, 0.72f, 0.95f, 0.55f, 1.8f, 0.78f, 0.15f, 36f, 0.30f, isAutomatic = true, unlockLevel = 4, unlockCost = 340),
        WeaponSpec("suomi_kp31", "Suomi KP/-31", WeaponCategory.SMG, CombatClass.MEDIC, null, WeaponMeshStyle.THOMPSON, 23f, 1.8f, 780, 50, 4, 2.65f, 2.15f, 106f, 0.78f, 1.65f, 1.05f, 2.2f, 1.05f, 0.18f, 26f, 0.28f, isAutomatic = true, unlockLevel = 6, unlockCost = 520),
        WeaponSpec("emp_35", "EMP", WeaponCategory.SMG, CombatClass.MEDIC, Faction.GERMANY, WeaponMeshStyle.MP40, 24f, 1.85f, 590, 32, 5, 2.15f, 1.70f, 114f, 0.72f, 1.18f, 0.68f, 1.95f, 0.80f, 0.16f, 38f, 0.32f, isAutomatic = true, unlockLevel = 8, unlockCost = 620),
        WeaponSpec("m3_grease", "M3 Grease Gun", WeaponCategory.SMG, CombatClass.MEDIC, Faction.USA, WeaponMeshStyle.STEN, 27f, 1.85f, 450, 30, 5, 2.1f, 1.65f, 102f, 0.82f, 1.10f, 0.50f, 1.75f, 0.72f, 0.16f, 35f, 0.30f, isAutomatic = true, unlockLevel = 10, unlockCost = 750),

        // === 5 LMG / MMG ===
        WeaponSpec("bren_lmg", "Bren Mk II", WeaponCategory.LMG_MMG, CombatClass.SUPPORT, Faction.UK, WeaponMeshStyle.BREN_TOP_MAG, 28f, 1.9f, 515, 30, 6, 2.55f, 2.05f, 165f, 0.44f, 1.25f, 0.55f, 4.5f, 0.45f, 0.28f, 82f, 0.72f, isAutomatic = true, unlockLevel = 1),
        WeaponSpec("ke7", "KE7", WeaponCategory.LMG_MMG, CombatClass.SUPPORT, null, WeaponMeshStyle.BREN_TOP_MAG, 27f, 1.9f, 560, 25, 6, 2.40f, 1.90f, 160f, 0.46f, 1.35f, 0.65f, 4.2f, 0.50f, 0.25f, 75f, 0.68f, isAutomatic = true, unlockLevel = 2, unlockCost = 220),
        WeaponSpec("bar_m1918", "BAR M1918A2", WeaponCategory.LMG_MMG, CombatClass.SUPPORT, Faction.USA, WeaponMeshStyle.BAR_BOX, 30f, 1.95f, 640, 20, 7, 2.30f, 1.80f, 170f, 0.42f, 1.55f, 0.70f, 3.9f, 0.48f, 0.24f, 78f, 0.75f, isAutomatic = true, unlockLevel = 5, unlockCost = 440),
        WeaponSpec("mg42", "MG-42", WeaponCategory.LMG_MMG, CombatClass.SUPPORT, Faction.GERMANY, WeaponMeshStyle.MG42_BELT, 24f, 1.85f, 980, 100, 3, 3.60f, 3.10f, 175f, 0.40f, 2.15f, 1.20f, 6.2f, 0.55f, 0.36f, 85f, 0.75f, isAutomatic = true, unlockLevel = 7, unlockCost = 620),
        WeaponSpec("type_99_lmg", "Type 99 LMG", WeaponCategory.LMG_MMG, CombatClass.SUPPORT, Faction.JAPAN, WeaponMeshStyle.BREN_TOP_MAG, 27f, 1.9f, 580, 30, 6, 2.45f, 1.95f, 166f, 0.44f, 1.20f, 0.52f, 4.3f, 0.42f, 0.26f, 80f, 0.70f, isAutomatic = true, unlockLevel = 9, unlockCost = 720),

        // === 3 SHOTGUNS ===
        WeaponSpec("m1897_trench", "M1897 Trench Gun", WeaponCategory.SHOTGUN, CombatClass.SUPPORT, Faction.USA, WeaponMeshStyle.SHOTGUN_PUMP, 16f, 1.5f, 110, 6, 6, 2.6f, 1.4f, 95f, 0.85f, 3.8f, 1.2f, 4.6f, 3.8f, 0.18f, 16f, 0.20f, pellets = 8, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("m30_drilling", "M30 Drilling", WeaponCategory.SHOTGUN, CombatClass.SUPPORT, Faction.GERMANY, WeaponMeshStyle.SHOTGUN_PUMP, 19f, 1.6f, 150, 2, 12, 2.1f, 2.1f, 105f, 0.78f, 4.2f, 1.3f, 4.1f, 3.4f, 0.18f, 20f, 0.25f, pellets = 9, isAutomatic = false, unlockLevel = 4, unlockCost = 360),
        WeaponSpec("sjogren", "Sjögren Inertial", WeaponCategory.SHOTGUN, CombatClass.SUPPORT, null, WeaponMeshStyle.SHOTGUN_PUMP, 14f, 1.5f, 185, 5, 7, 2.5f, 1.35f, 92f, 0.86f, 3.4f, 1.1f, 4.8f, 4.0f, 0.17f, 15f, 0.20f, pellets = 8, isAutomatic = false, unlockLevel = 8, unlockCost = 580),

        // === 5 SNIPER / BOLT-ACTION RIFLES ===
        WeaponSpec("lee_enfield", "Lee-Enfield No.4", WeaponCategory.SNIPER, CombatClass.RECON, Faction.UK, WeaponMeshStyle.BOLT_SNIPER, 72f, 2.5f, 68, 10, 5, 2.8f, 1.9f, 220f, 0.28f, 3.2f, 0.5f, 5.8f, 0.08f, 0.26f, 180f, 0.90f, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("kar98k", "Karabiner 98k", WeaponCategory.SNIPER, CombatClass.RECON, Faction.GERMANY, WeaponMeshStyle.BOLT_SNIPER, 80f, 2.6f, 54, 5, 8, 2.75f, 1.85f, 245f, 0.22f, 3.6f, 0.4f, 6.2f, 0.05f, 0.28f, 220f, 0.95f, isAutomatic = false, unlockLevel = 2, unlockCost = 240),
        WeaponSpec("arisaka_99", "Type 99 Arisaka", WeaponCategory.SNIPER, CombatClass.RECON, Faction.JAPAN, WeaponMeshStyle.BOLT_SNIPER, 76f, 2.55f, 60, 5, 8, 2.65f, 1.80f, 235f, 0.24f, 3.4f, 0.45f, 5.9f, 0.06f, 0.26f, 205f, 0.92f, isAutomatic = false, unlockLevel = 5, unlockCost = 420),
        WeaponSpec("springfield_m1903", "M1903 Springfield", WeaponCategory.SNIPER, CombatClass.RECON, Faction.USA, WeaponMeshStyle.BOLT_SNIPER, 82f, 2.6f, 52, 5, 8, 2.85f, 1.95f, 250f, 0.21f, 3.7f, 0.42f, 6.3f, 0.05f, 0.28f, 230f, 0.95f, isAutomatic = false, unlockLevel = 7, unlockCost = 600),
        WeaponSpec("zh29", "ZH-29 Recon", WeaponCategory.SNIPER, CombatClass.RECON, null, WeaponMeshStyle.GARAND, 50f, 2.2f, 220, 10, 6, 2.4f, 1.9f, 195f, 0.34f, 2.3f, 0.6f, 4.9f, 0.16f, 0.23f, 130f, 0.80f, isAutomatic = false, unlockLevel = 9, unlockCost = 750),

        // === 8 PISTOLS & REVOLVERS ===
        WeaponSpec("m1911", "M1911A1", WeaponCategory.PISTOL, null, Faction.USA, WeaponMeshStyle.PISTOL_AUTO, 28f, 1.8f, 320, 7, 5, 1.45f, 1.15f, 95f, 0.75f, 1.6f, 0.45f, 2.2f, 0.70f, 0.12f, 24f, 0.22f, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("p08_luger", "P08 Luger", WeaponCategory.PISTOL, null, Faction.GERMANY, WeaponMeshStyle.PISTOL_AUTO, 24f, 1.8f, 380, 8, 5, 1.40f, 1.10f, 102f, 0.70f, 1.25f, 0.35f, 2.0f, 0.60f, 0.11f, 28f, 0.22f, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("webley_mk6", "Webley Mk VI", WeaponCategory.PISTOL, null, Faction.UK, WeaponMeshStyle.REVOLVER, 40f, 2.0f, 200, 6, 6, 2.05f, 2.05f, 98f, 0.72f, 2.4f, 0.55f, 2.6f, 0.65f, 0.14f, 30f, 0.30f, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("walther_ppk", "Walther PPK", WeaponCategory.PISTOL, null, Faction.GERMANY, WeaponMeshStyle.PISTOL_AUTO, 22f, 1.75f, 410, 7, 5, 1.30f, 1.05f, 96f, 0.74f, 1.05f, 0.30f, 1.8f, 0.62f, 0.10f, 24f, 0.20f, isAutomatic = false, unlockLevel = 2, unlockCost = 120),
        WeaponSpec("nambu_14", "Type 14 Nambu", WeaponCategory.PISTOL, null, Faction.JAPAN, WeaponMeshStyle.PISTOL_AUTO, 23f, 1.75f, 390, 8, 5, 1.38f, 1.10f, 100f, 0.72f, 1.15f, 0.35f, 1.9f, 0.60f, 0.11f, 26f, 0.20f, isAutomatic = false, unlockLevel = 3, unlockCost = 140),
        WeaponSpec("ruby_pistol", "Ruby M1915", WeaponCategory.PISTOL, null, null, WeaponMeshStyle.PISTOL_AUTO, 21f, 1.75f, 430, 9, 5, 1.40f, 1.10f, 94f, 0.76f, 1.0f, 0.32f, 1.9f, 0.64f, 0.11f, 23f, 0.18f, isAutomatic = false, unlockLevel = 4, unlockCost = 160),
        WeaponSpec("model_27", "Model 27 Magnum", WeaponCategory.PISTOL, null, Faction.USA, WeaponMeshStyle.REVOLVER, 45f, 2.1f, 180, 6, 6, 2.15f, 2.15f, 112f, 0.65f, 2.8f, 0.60f, 2.7f, 0.55f, 0.14f, 36f, 0.35f, isAutomatic = false, unlockLevel = 6, unlockCost = 280),
        WeaponSpec("welrod", "Welrod Silenced", WeaponCategory.PISTOL, null, Faction.UK, WeaponMeshStyle.PISTOL_AUTO, 36f, 2.2f, 95, 6, 6, 1.55f, 1.25f, 88f, 0.80f, 1.1f, 0.20f, 1.6f, 0.45f, 0.12f, 32f, 0.20f, isAutomatic = false, unlockLevel = 8, unlockCost = 340),

        // === MELEE & EXPLOSIVES ===
        WeaponSpec("combat_knife", "Cuchillo de Trinchera", WeaponCategory.MELEE, null, null, WeaponMeshStyle.KNIFE, 55f, 1.5f, 120, 1, 99, 0.5f, 0.5f, 25f, 0f, 0.5f, 0.2f, 1.0f, 1.0f, 0.08f, 2.6f, 0.1f, isAutomatic = false, unlockLevel = 1),
        WeaponSpec("panzerfaust", "Lanzador AT-60", WeaponCategory.EXPLOSIVE, CombatClass.ASSAULT, Faction.GERMANY, WeaponMeshStyle.LAUNCHER_AT, 190f, 1.0f, 30, 1, 3, 2.9f, 2.9f, 52f, 1.15f, 3.2f, 0.5f, 2.5f, 0.6f, 0.30f, 85f, 1.0f, isAutomatic = false, unlockLevel = 1)
    )

    fun byId(id: String): WeaponSpec = allWeapons.firstOrNull { it.id == id } ?: allWeapons.first()

    fun primaryOptionsFor(combatClass: CombatClass): List<WeaponSpec> =
        allWeapons.filter { it.combatClass == combatClass && it.category != WeaponCategory.EXPLOSIVE }

    fun secondaryOptions(): List<WeaponSpec> =
        allWeapons.filter { it.category == WeaponCategory.PISTOL }

    fun validateSpecializations(specIds: Set<String>): Set<String> {
        if (specIds.isEmpty()) return emptySet()
        val chosenByTier = mutableMapOf<Int, String>()
        for (node in specializations) {
            if (node.id in specIds && !chosenByTier.containsKey(node.tier)) {
                chosenByTier[node.tier] = node.id
            }
        }
        return chosenByTier.values.toSet()
    }

    fun toggleSpecialization(currentIds: Set<String>, nodeId: String): Set<String> {
        val target = specializations.firstOrNull { it.id == nodeId } ?: return validateSpecializations(currentIds)
        val validated = validateSpecializations(currentIds).toMutableSet()
        if (nodeId in validated) {
            validated.remove(nodeId)
            return validated
        }
        // Replace any existing node in the same tier (1 branch per tier)
        specializations.filter { it.tier == target.tier }.forEach { validated.remove(it.id) }
        validated.add(nodeId)
        return validated
    }

    fun computeEffectiveStats(base: WeaponSpec, specIds: Set<String>): EffectiveWeaponStats {
        val valid = validateSpecializations(specIds)
        if (valid.isEmpty()) {
            return EffectiveWeaponStats(
                base = base,
                damage = base.damage,
                rpm = base.rpm,
                magSize = base.magSize,
                reloadSec = base.reloadSec,
                tacticalReloadSec = base.tacticalReloadSec,
                verticalRecoil = base.verticalRecoil,
                horizontalRecoil = base.horizontalRecoil,
                hipSpreadDeg = base.hipSpreadDeg,
                adsSpreadDeg = base.adsSpreadDeg,
                adsTimeSec = base.adsTimeSec,
                moveSpeedMult = 1f
            )
        }
        var recoilMult = 1f
        var spreadHipMult = 1f
        var spreadAdsMult = 1f
        var reloadTimeMult = 1f
        var magBonus = 0
        var adsTimeMult = 1f
        var moveSpeedMult = 1f
        var rpmMult = 1f

        for (node in specializations) {
            if (node.id !in valid) continue
            recoilMult *= node.recoilMult
            spreadHipMult *= node.spreadHipMult
            spreadAdsMult *= node.spreadAdsMult
            reloadTimeMult *= node.reloadTimeMult
            magBonus += node.magBonus
            adsTimeMult *= node.adsTimeMult
            moveSpeedMult *= node.moveSpeedMult
            rpmMult *= node.rpmMult
        }

        val adjustedMag = if (base.category == WeaponCategory.MELEE || base.category == WeaponCategory.EXPLOSIVE) {
            base.magSize
        } else {
            val scaledDelta = if (base.magSize >= 10) {
                magBonus
            } else {
                val raw = kotlin.math.round(magBonus * (base.magSize / 15f)).toInt()
                when {
                    magBonus > 0 -> raw.coerceAtLeast(1)
                    magBonus < 0 -> raw.coerceAtMost(-1)
                    else -> 0
                }
            }
            (base.magSize + scaledDelta).coerceAtLeast(if (base.magSize <= 2) base.magSize else 2)
        }

        return EffectiveWeaponStats(
            base = base,
            damage = base.damage,
            rpm = kotlin.math.round(base.rpm * rpmMult).toInt().coerceIn(25, 1400),
            magSize = adjustedMag,
            reloadSec = (base.reloadSec * reloadTimeMult).coerceIn(0.4f, 6.0f),
            tacticalReloadSec = (base.tacticalReloadSec * reloadTimeMult).coerceIn(0.35f, 5.5f),
            verticalRecoil = (base.verticalRecoil * recoilMult).coerceAtLeast(0.1f),
            horizontalRecoil = (base.horizontalRecoil * recoilMult).coerceAtLeast(0.05f),
            hipSpreadDeg = (base.hipSpreadDeg * spreadHipMult).coerceAtLeast(0.2f),
            adsSpreadDeg = (base.adsSpreadDeg * spreadAdsMult).coerceAtLeast(0.02f),
            adsTimeSec = (base.adsTimeSec * adsTimeMult).coerceIn(0.06f, 0.8f),
            moveSpeedMult = moveSpeedMult.coerceIn(0.70f, 1.25f)
        )
    }
}

data class EffectiveWeaponStats(
    val base: WeaponSpec,
    val damage: Float,
    val rpm: Int,
    val magSize: Int,
    val reloadSec: Float,
    val tacticalReloadSec: Float,
    val verticalRecoil: Float,
    val horizontalRecoil: Float,
    val hipSpreadDeg: Float,
    val adsSpreadDeg: Float,
    val adsTimeSec: Float,
    val moveSpeedMult: Float
)
