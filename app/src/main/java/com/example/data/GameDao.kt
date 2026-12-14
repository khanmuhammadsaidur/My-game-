package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM car_states")
    fun observeCarStates(): Flow<List<CarStateEntity>>

    @Query("SELECT * FROM car_states")
    suspend fun getCarStatesOnce(): List<CarStateEntity>

    @Query("SELECT * FROM car_states WHERE carId = :carId")
    suspend fun getCarStateOnce(carId: String): CarStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCarState(carState: CarStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCarsIfAbsent(cars: List<CarStateEntity>)

    @Query("SELECT * FROM track_states")
    fun observeTrackStates(): Flow<List<TrackStateEntity>>

    @Query("SELECT * FROM track_states")
    suspend fun getTrackStatesOnce(): List<TrackStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackState(trackState: TrackStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTracksIfAbsent(tracks: List<TrackStateEntity>)

    @Query("SELECT * FROM milestone_claims")
    fun observeMilestoneClaims(): Flow<List<MilestoneClaimEntity>>

    @Query("SELECT * FROM milestone_claims")
    suspend fun getMilestoneClaimsOnce(): List<MilestoneClaimEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMilestoneClaim(claim: MilestoneClaimEntity)

    @Query("SELECT * FROM purchase_history ORDER BY purchasedAtMillis DESC")
    fun observePurchaseHistory(): Flow<List<PurchaseHistoryEntity>>

    @Query("SELECT * FROM purchase_history ORDER BY purchasedAtMillis DESC")
    suspend fun getPurchaseHistoryOnce(): List<PurchaseHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseHistory(entry: PurchaseHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseHistories(entries: List<PurchaseHistoryEntity>)

    @Query("DELETE FROM player_profile")
    suspend fun clearProfile()

    @Query("DELETE FROM car_states")
    suspend fun clearCars()

    @Query("DELETE FROM track_states")
    suspend fun clearTracks()

    @Query("DELETE FROM milestone_claims")
    suspend fun clearMilestones()

    @Query("DELETE FROM purchase_history")
    suspend fun clearPurchaseHistory()

    @Transaction
    suspend fun resetAllData(
        defaultProfile: PlayerProfileEntity,
        defaultCars: List<CarStateEntity>,
        defaultTracks: List<TrackStateEntity>
    ) {
        clearProfile()
        clearCars()
        clearTracks()
        clearMilestones()
        clearPurchaseHistory()
        upsertProfile(defaultProfile)
        insertCarsIfAbsent(defaultCars)
        insertTracksIfAbsent(defaultTracks)
    }

    @Transaction
    suspend fun replaceAllSyncedData(
        profile: PlayerProfileEntity,
        cars: List<CarStateEntity>,
        tracks: List<TrackStateEntity>,
        milestones: List<MilestoneClaimEntity>,
        purchases: List<PurchaseHistoryEntity>
    ) {
        clearProfile()
        clearCars()
        clearTracks()
        clearMilestones()
        clearPurchaseHistory()
        upsertProfile(profile)
        insertCarsIfAbsent(cars)
        insertTracksIfAbsent(tracks)
        milestones.forEach { upsertMilestoneClaim(it) }
        if (purchases.isNotEmpty()) {
            insertPurchaseHistories(purchases)
        }
    }
}
