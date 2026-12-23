package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfile(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM car_configs")
    fun observeCarConfigs(): Flow<List<CarConfigEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCarConfig(config: CarConfigEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCarConfigsIgnore(configs: List<CarConfigEntity>)

    @Query("SELECT * FROM level_records ORDER BY levelId ASC")
    fun observeLevelRecords(): Flow<List<LevelRecordEntity>>

    @Query("SELECT * FROM level_records WHERE levelId = :levelId")
    suspend fun getLevelRecord(levelId: Int): LevelRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLevelRecord(record: LevelRecordEntity)
}
