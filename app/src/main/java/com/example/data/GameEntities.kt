package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.CameraMode
import com.example.model.CarPaintColor
import com.example.model.GraphicsQuality
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.SteeringMode
import com.example.model.TrackId

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val coins: Int = 500,
    val gems: Int = 30,
    val selectedCarId: String = "pulse",
    val selectedTrackId: String = TrackId.COASTAL_HIGHWAY.name,
    val bestScore: Int = 0,
    val totalDistanceMeters: Int = 0,
    val totalNearMisses: Int = 0,
    val totalCoinsCollected: Int = 0,
    val racesCompleted: Int = 0,
    val dailyStreakDay: Int = 0,
    val lastDailyClaimEpochDay: Long = -1L,
    val lastFreeSpinEpochDay: Long = -1L,
    val soundEnabled: Boolean = true,
    val engineAudioEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val rainEnabled: Boolean = true,
    val steeringMode: String = SteeringMode.WHEEL.name,
    val steeringSensitivity: Float = 1.0f,
    val autoGasEnabled: Boolean = false,
    val landscapeRaceDefault: Boolean = true,
    val tiltPermissionGranted: Boolean = false,
    val tiltCalibrationOffset: Float = 0f,
    val cameraMode: String = CameraMode.CHASE.name,
    val graphicsQuality: String = GraphicsQuality.HIGH.name
)

@Entity(tableName = "car_states")
data class CarStateEntity(
    @PrimaryKey val carId: String,
    val isUnlocked: Boolean,
    val engineLevel: Int = 0,
    val nitroLevel: Int = 0,
    val handlingLevel: Int = 0,
    val tiresLevel: Int = 0,
    val paintId: String = CarPaintColor.RED.id,
    val rimId: String = RimStyle.SILVER_5.id,
    val spoilerId: String = SpoilerStyle.STOCK.id
)

@Entity(tableName = "track_states")
data class TrackStateEntity(
    @PrimaryKey val trackId: String,
    val isUnlocked: Boolean
)

@Entity(tableName = "milestone_claims")
data class MilestoneClaimEntity(
    @PrimaryKey val milestoneId: String,
    val claimed: Boolean = true
)

@Entity(tableName = "purchase_history")
data class PurchaseHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: String,
    val gemsAdded: Int,
    val priceDisplay: String,
    val purchasedAtMillis: Long
)
