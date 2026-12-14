package com.example.game.save

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val callsign: String = "Soldado",
    val totalXp: Long = 0L,
    val warBonds: Int = 850,
    val kills: Int = 0,
    val deaths: Int = 0,
    val assists: Int = 0,
    val revives: Int = 0,
    val objectivesCaptured: Int = 0,
    val vehiclesDestroyed: Int = 0,
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val assaultXp: Long = 0L,
    val medicXp: Long = 0L,
    val supportXp: Long = 0L,
    val reconXp: Long = 0L,
    val unlockedWeaponsCsv: String = "stg_44,m1_garand,mp40,sten_mk2,bren_lmg,m1897_trench,lee_enfield,m1911,p08_luger,webley_mk6,combat_knife,panzerfaust",
    val unlockedVehiclesCsv: String = "valentine_mk8,panzer_iv,sherman_m4,type97_chiha,willys_jeep,kubelwagen,sdkfz_251,m3_halftrack,ketter_moto,lcvp_boat,spitfire_mk5,bf109_g6,f4u_corsair,a6m_zero,ju87_stuka,mosquito_fb,ju88_bomber,blenheim_mk1,mounted_mg,aa_flak38,at_pak40",
    val completedMissionsCsv: String = "",
    val earnedMedalsCsv: String = "",
    val activeSoldierId: Int = 1,
    val firstBootCompleted: Boolean = false
) {
    val rank: Int get() = (totalXp / 500L).toInt() + 1
    fun unlockedWeapons(): Set<String> = unlockedWeaponsCsv.split(',').filter { it.isNotBlank() }.toSet()
    fun unlockedVehicles(): Set<String> = unlockedVehiclesCsv.split(',').filter { it.isNotBlank() }.toSet()
    fun completedMissions(): Set<String> = completedMissionsCsv.split(',').filter { it.isNotBlank() }.toSet()
    fun earnedMedals(): Set<String> = earnedMedalsCsv.split(',').filter { it.isNotBlank() }.toSet()
}

@Entity(tableName = "company_soldiers")
data class SoldierRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val factionId: String,
    val combatClassId: String,
    val combatRoleId: String,
    val primaryWeaponId: String,
    val secondaryWeaponId: String,
    val uniformStyle: Int = 0, // 0=Standard, 1=Winter Coat, 2=Paratrooper, 3=Commando
    val helmetStyle: Int = 0,  // 0=Faction Default, 1=Netted Helmet, 2=Field Cap, 3=Goggles
    val faceIndex: Int = 0,
    val facePaintIndex: Int = 0, // 0=None, 1=Camo Stripes, 2=Soot, 3=Tribal War
    val backpackStyle: Int = 0,
    val glovesIndex: Int = 0,
    val bootsIndex: Int = 0
)

@Entity(tableName = "weapon_customizations")
data class WeaponCustomizationEntity(
    @PrimaryKey val weaponId: String,
    val weaponXp: Long = 0L,
    val opticId: String = "iron",
    val finishId: String = "blued",
    val barrelIndex: Int = 0,
    val stockIndex: Int = 0,
    val gripIndex: Int = 0,
    val magIndex: Int = 0,
    val wearLevel: Float = 0.25f,
    val engravingIndex: Int = 0,
    val activeSpecsCsv: String = ""
) {
    val weaponLevel: Int get() = (weaponXp / 220L).toInt() + 1
    fun activeSpecs(): Set<String> = activeSpecsCsv.split(',').filter { it.isNotBlank() }.toSet()
}

@Entity(tableName = "vehicle_customizations")
data class VehicleCustomizationEntity(
    @PrimaryKey val vehicleId: String,
    val vehicleXp: Long = 0L,
    val paintId: String = "olive",
    val wearLevel: Float = 0.30f,
    val exteriorKitIndex: Int = 0,
    val specTier: Int = 0
) {
    val vehicleLevel: Int get() = (vehicleXp / 300L).toInt() + 1
}

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestampMs: Long,
    val mapId: String,
    val modeId: String,
    val victory: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val revives: Int,
    val captures: Int,
    val score: Int
)

@Dao
interface FrontlineDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfile(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM company_soldiers ORDER BY id ASC")
    fun observeSoldiers(): Flow<List<SoldierRecordEntity>>

    @Query("SELECT * FROM company_soldiers ORDER BY id ASC")
    suspend fun getSoldiers(): List<SoldierRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSoldier(soldier: SoldierRecordEntity): Long

    @Query("DELETE FROM company_soldiers WHERE id = :id")
    suspend fun deleteSoldier(id: Int)

    @Query("SELECT * FROM weapon_customizations")
    fun observeWeaponCustomizations(): Flow<List<WeaponCustomizationEntity>>

    @Query("SELECT * FROM weapon_customizations WHERE weaponId = :weaponId")
    suspend fun getWeaponCustomization(weaponId: String): WeaponCustomizationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeaponCustomization(entity: WeaponCustomizationEntity)

    @Query("SELECT * FROM vehicle_customizations")
    fun observeVehicleCustomizations(): Flow<List<VehicleCustomizationEntity>>

    @Query("SELECT * FROM vehicle_customizations WHERE vehicleId = :vehicleId")
    suspend fun getVehicleCustomization(vehicleId: String): VehicleCustomizationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicleCustomization(entity: VehicleCustomizationEntity)

    @Query("SELECT * FROM match_history ORDER BY timestampMs DESC LIMIT 20")
    fun observeMatchHistory(): Flow<List<MatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchHistory(entry: MatchHistoryEntity)
}

@Database(
    entities = [
        PlayerProfileEntity::class,
        SoldierRecordEntity::class,
        WeaponCustomizationEntity::class,
        VehicleCustomizationEntity::class,
        MatchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FrontlineDatabase : RoomDatabase() {
    abstract fun dao(): FrontlineDao

    companion object {
        @Volatile
        private var INSTANCE: FrontlineDatabase? = null

        fun getInstance(context: Context): FrontlineDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FrontlineDatabase::class.java,
                    "frontline_iron_echoes.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
