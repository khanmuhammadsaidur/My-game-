package com.example.data

import com.example.model.CameraMode
import com.example.model.CarPaintColor
import com.example.model.CarProgress
import com.example.model.CurrencyType
import com.example.model.DailyRewardDay
import com.example.model.GameCatalog
import com.example.model.GraphicsQuality
import com.example.model.MilestoneMetric
import com.example.model.MilestoneSpec
import com.example.model.PurchaseRecord
import com.example.model.RimStyle
import com.example.model.SpinSegment
import com.example.model.SpoilerStyle
import com.example.model.SteeringMode
import com.example.model.TrackId
import com.example.model.UpgradeType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class CarCustomization(
    val paint: CarPaintColor = CarPaintColor.WHITE,
    val rim: RimStyle = RimStyle.SILVER_5,
    val spoiler: SpoilerStyle = SpoilerStyle.STOCK
)

data class GameUiState(
    val isLoaded: Boolean = false,
    val coins: Int = 500,
    val gems: Int = 30,
    val selectedCarId: String = "pulse",
    val selectedTrackId: TrackId = TrackId.COASTAL_HIGHWAY,
    val bestScore: Int = 0,
    val totalDistanceMeters: Int = 0,
    val totalNearMisses: Int = 0,
    val totalCoinsCollected: Int = 0,
    val racesCompleted: Int = 0,
    val dailyStreakDay: Int = 0,
    val canClaimDailyReward: Boolean = true,
    val canSpinFreeToday: Boolean = true,
    val soundEnabled: Boolean = true,
    val engineAudioEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val rainEnabled: Boolean = true,
    val steeringMode: SteeringMode = SteeringMode.WHEEL,
    val steeringSensitivity: Float = 1.0f,
    val autoGasEnabled: Boolean = false,
    val landscapeRaceDefault: Boolean = true,
    val tiltPermissionGranted: Boolean = false,
    val tiltCalibrationOffset: Float = 0f,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val carProgressMap: Map<String, CarProgress> = emptyMap(),
    val carCustomizationMap: Map<String, CarCustomization> = emptyMap(),
    val unlockedTracks: Set<TrackId> = setOf(TrackId.COASTAL_HIGHWAY),
    val claimedMilestones: Set<String> = emptySet(),
    val purchaseHistory: List<PurchaseRecord> = emptyList()
) {
    fun carProgress(carId: String): CarProgress =
        carProgressMap[carId] ?: CarProgress(carId = carId, isUnlocked = carId == "pulse")

    fun carCustomization(carId: String): CarCustomization =
        carCustomizationMap[carId] ?: CarCustomization(
            paint = GameCatalog.carById(carId).defaultPaint,
            rim = RimStyle.SILVER_5,
            spoiler = SpoilerStyle.STOCK
        )

    fun milestoneProgress(spec: MilestoneSpec): Int = when (spec.metric) {
        MilestoneMetric.TOTAL_DISTANCE_METERS -> totalDistanceMeters
        MilestoneMetric.BEST_SCORE -> bestScore
        MilestoneMetric.TOTAL_NEAR_MISSES -> totalNearMisses
        MilestoneMetric.TOTAL_COINS_COLLECTED -> totalCoinsCollected
        MilestoneMetric.CARS_UNLOCKED -> carProgressMap.values.count { it.isUnlocked }
        MilestoneMetric.RACES_COMPLETED -> racesCompleted
    }

    fun isMilestoneClaimable(spec: MilestoneSpec): Boolean =
        spec.id !in claimedMilestones && milestoneProgress(spec) >= spec.targetValue

    val claimableMilestonesCount: Int
        get() = GameCatalog.milestones.count { isMilestoneClaimable(it) }
}

class GameRepository(private val dao: GameDao) {

    fun currentEpochDay(): Long =
        TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())

    val gameStateFlow: Flow<GameUiState> = combine(
        dao.observeProfile(),
        dao.observeCarStates(),
        dao.observeTrackStates(),
        dao.observeMilestoneClaims(),
        dao.observePurchaseHistory()
    ) { profile, cars, tracks, claims, purchases ->
        if (profile == null) {
            GameUiState(isLoaded = false)
        } else {
            val today = currentEpochDay()
            val carMap = cars.associate { entity ->
                entity.carId to CarProgress(
                    carId = entity.carId,
                    isUnlocked = entity.isUnlocked,
                    engineLevel = entity.engineLevel,
                    nitroLevel = entity.nitroLevel,
                    handlingLevel = entity.handlingLevel,
                    tiresLevel = entity.tiresLevel
                )
            }
            val customMap = cars.associate { entity ->
                entity.carId to CarCustomization(
                    paint = GameCatalog.paintById(entity.paintId),
                    rim = GameCatalog.rimById(entity.rimId),
                    spoiler = GameCatalog.spoilerById(entity.spoilerId)
                )
            }
            val trackSet = tracks.filter { it.isUnlocked }
                .mapNotNull { runCatching { TrackId.valueOf(it.trackId) }.getOrNull() }
                .toSet()
                .ifEmpty { setOf(TrackId.COASTAL_HIGHWAY) }

            val selectedTrack = runCatching { TrackId.valueOf(profile.selectedTrackId) }
                .getOrDefault(TrackId.COASTAL_HIGHWAY)

            val steering = runCatching { SteeringMode.valueOf(profile.steeringMode) }
                .getOrDefault(SteeringMode.WHEEL)
            val camMode = runCatching { CameraMode.valueOf(profile.cameraMode) }
                .getOrDefault(CameraMode.CHASE)
            val gfxQuality = runCatching { GraphicsQuality.valueOf(profile.graphicsQuality) }
                .getOrDefault(GraphicsQuality.HIGH)

            GameUiState(
                isLoaded = true,
                coins = profile.coins,
                gems = profile.gems,
                selectedCarId = profile.selectedCarId,
                selectedTrackId = selectedTrack,
                bestScore = profile.bestScore,
                totalDistanceMeters = profile.totalDistanceMeters,
                totalNearMisses = profile.totalNearMisses,
                totalCoinsCollected = profile.totalCoinsCollected,
                racesCompleted = profile.racesCompleted,
                dailyStreakDay = profile.dailyStreakDay,
                canClaimDailyReward = profile.lastDailyClaimEpochDay < today,
                canSpinFreeToday = profile.lastFreeSpinEpochDay < today,
                soundEnabled = profile.soundEnabled,
                engineAudioEnabled = profile.engineAudioEnabled,
                hapticsEnabled = profile.hapticsEnabled,
                rainEnabled = profile.rainEnabled,
                steeringMode = steering,
                steeringSensitivity = profile.steeringSensitivity.coerceIn(0.5f, 2.0f),
                autoGasEnabled = profile.autoGasEnabled,
                landscapeRaceDefault = profile.landscapeRaceDefault,
                tiltPermissionGranted = profile.tiltPermissionGranted,
                tiltCalibrationOffset = profile.tiltCalibrationOffset,
                cameraMode = camMode,
                graphicsQuality = gfxQuality,
                carProgressMap = carMap,
                carCustomizationMap = customMap,
                unlockedTracks = trackSet,
                claimedMilestones = claims.filter { it.claimed }.map { it.milestoneId }.toSet(),
                purchaseHistory = purchases.map { entry ->
                    PurchaseRecord(
                        id = entry.id,
                        productId = entry.productId,
                        gemsAdded = entry.gemsAdded,
                        priceDisplay = entry.priceDisplay,
                        purchasedAtMillis = entry.purchasedAtMillis
                    )
                }
            )
        }
    }

    suspend fun ensureInitialized() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
        val defaultCars = GameCatalog.cars.map { spec ->
            CarStateEntity(
                carId = spec.id,
                isUnlocked = spec.gemPrice == 0,
                paintId = spec.defaultPaint.id,
                rimId = RimStyle.SILVER_5.id,
                spoilerId = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            )
        }
        dao.insertCarsIfAbsent(defaultCars)

        val defaultTracks = GameCatalog.tracks.map { track ->
            TrackStateEntity(trackId = track.id.name, isUnlocked = track.gemPrice == 0)
        }
        dao.insertTracksIfAbsent(defaultTracks)
    }

    suspend fun selectCar(carId: String): Boolean {
        val car = dao.getCarStateOnce(carId) ?: return false
        if (!car.isUnlocked) return false
        val profile = dao.getProfileOnce() ?: return false
        dao.upsertProfile(profile.copy(selectedCarId = carId))
        return true
    }

    suspend fun buyCar(carId: String): Boolean {
        val spec = GameCatalog.cars.firstOrNull { it.id == carId } ?: return false
        val profile = dao.getProfileOnce() ?: return false
        val carState = dao.getCarStateOnce(carId) ?: CarStateEntity(
            carId = carId,
            isUnlocked = false,
            paintId = spec.defaultPaint.id
        )
        if (carState.isUnlocked) {
            dao.upsertProfile(profile.copy(selectedCarId = carId))
            return true
        }
        if (profile.gems < spec.gemPrice) return false
        dao.upsertProfile(
            profile.copy(
                gems = profile.gems - spec.gemPrice,
                selectedCarId = carId
            )
        )
        dao.upsertCarState(carState.copy(isUnlocked = true))
        return true
    }

    suspend fun updateCarCustomization(
        carId: String,
        paint: CarPaintColor? = null,
        rim: RimStyle? = null,
        spoiler: SpoilerStyle? = null
    ) {
        val existing = dao.getCarStateOnce(carId) ?: return
        dao.upsertCarState(
            existing.copy(
                paintId = paint?.id ?: existing.paintId,
                rimId = rim?.id ?: existing.rimId,
                spoilerId = spoiler?.id ?: existing.spoilerId
            )
        )
    }

    suspend fun buyUpgrade(carId: String, type: UpgradeType): Boolean {
        val spec = GameCatalog.cars.firstOrNull { it.id == carId } ?: return false
        val profile = dao.getProfileOnce() ?: return false
        val carState = dao.getCarStateOnce(carId) ?: return false
        if (!carState.isUnlocked) return false

        val progress = CarProgress(
            carId = carState.carId,
            isUnlocked = carState.isUnlocked,
            engineLevel = carState.engineLevel,
            nitroLevel = carState.nitroLevel,
            handlingLevel = carState.handlingLevel,
            tiresLevel = carState.tiresLevel
        )
        val currentLevel = progress.levelOf(type)
        val cost = spec.upgradeCost(type, currentLevel) ?: return false

        val updatedProfile = when (cost.currency) {
            CurrencyType.COINS -> {
                if (profile.coins < cost.amount) return false
                profile.copy(coins = profile.coins - cost.amount)
            }
            CurrencyType.GEMS -> {
                if (profile.gems < cost.amount) return false
                profile.copy(gems = profile.gems - cost.amount)
            }
        }
        val nextProgress = progress.withIncremented(type)
        dao.upsertProfile(updatedProfile)
        dao.upsertCarState(
            carState.copy(
                engineLevel = nextProgress.engineLevel,
                nitroLevel = nextProgress.nitroLevel,
                handlingLevel = nextProgress.handlingLevel,
                tiresLevel = nextProgress.tiresLevel
            )
        )
        return true
    }

    suspend fun selectOrUnlockTrack(trackId: TrackId): Boolean {
        val trackSpec = GameCatalog.trackById(trackId)
        val profile = dao.getProfileOnce() ?: return false
        val tracks = dao.getTrackStatesOnce()
        val existing = tracks.firstOrNull { it.trackId == trackId.name }
        if (existing?.isUnlocked == true) {
            dao.upsertProfile(profile.copy(selectedTrackId = trackId.name))
            return true
        }
        if (profile.gems < trackSpec.gemPrice) return false
        dao.upsertProfile(
            profile.copy(
                gems = profile.gems - trackSpec.gemPrice,
                selectedTrackId = trackId.name
            )
        )
        dao.upsertTrackState(TrackStateEntity(trackId = trackId.name, isUnlocked = true))
        return true
    }

    suspend fun purchaseMockGemPack(
        productId: String,
        gemsAmount: Int,
        priceDisplay: String
    ): Int? {
        val profile = dao.getProfileOnce() ?: return null
        val newBalance = profile.gems + gemsAmount
        dao.upsertProfile(profile.copy(gems = newBalance))
        dao.insertPurchaseHistory(
            PurchaseHistoryEntity(
                productId = productId,
                gemsAdded = gemsAmount,
                priceDisplay = priceDisplay,
                purchasedAtMillis = System.currentTimeMillis()
            )
        )
        return newBalance
    }

    suspend fun spendGemsForRevive(gemCost: Int): Boolean {
        val profile = dao.getProfileOnce() ?: return false
        if (profile.gems < gemCost) return false
        dao.upsertProfile(profile.copy(gems = profile.gems - gemCost))
        return true
    }

    suspend fun exchangeGemsForCoins(gemCost: Int, coinGrant: Int): Boolean {
        val profile = dao.getProfileOnce() ?: return false
        if (profile.gems < gemCost) return false
        dao.upsertProfile(
            profile.copy(
                gems = profile.gems - gemCost,
                coins = profile.coins + coinGrant
            )
        )
        return true
    }

    suspend fun claimDailyReward(): DailyRewardDay? {
        val profile = dao.getProfileOnce() ?: return null
        val today = currentEpochDay()
        if (profile.lastDailyClaimEpochDay >= today) return null

        val dayIndex = profile.dailyStreakDay % GameCatalog.dailyRewards.size
        val reward = GameCatalog.dailyRewards[dayIndex]
        val nextStreak = (dayIndex + 1) % GameCatalog.dailyRewards.size

        dao.upsertProfile(
            profile.copy(
                coins = profile.coins + reward.coins,
                gems = profile.gems + reward.gems,
                dailyStreakDay = nextStreak,
                lastDailyClaimEpochDay = today
            )
        )
        return reward
    }

    suspend fun performSpinWheel(useCoinsIfNotFree: Boolean): Pair<Int, SpinSegment>? {
        val profile = dao.getProfileOnce() ?: return null
        val today = currentEpochDay()
        val isFree = profile.lastFreeSpinEpochDay < today
        val spinCost = 150
        if (!isFree && (!useCoinsIfNotFree || profile.coins < spinCost)) {
            return null
        }

        val index = Random.nextInt(GameCatalog.spinSegments.size)
        val segment = GameCatalog.spinSegments[index]

        val baseCoins = if (isFree) profile.coins else (profile.coins - spinCost)
        dao.upsertProfile(
            profile.copy(
                coins = baseCoins + segment.coins,
                gems = profile.gems + segment.gems,
                lastFreeSpinEpochDay = if (isFree) today else profile.lastFreeSpinEpochDay
            )
        )
        return index to segment
    }

    suspend fun claimMilestone(milestoneId: String): MilestoneSpec? {
        val spec = GameCatalog.milestones.firstOrNull { it.id == milestoneId } ?: return null
        val profile = dao.getProfileOnce() ?: return null
        val claims = dao.getMilestoneClaimsOnce()
        if (claims.any { it.milestoneId == milestoneId && it.claimed }) return null

        val unlockedCars = dao.getCarStatesOnce().count { it.isUnlocked }
        val progress = when (spec.metric) {
            MilestoneMetric.TOTAL_DISTANCE_METERS -> profile.totalDistanceMeters
            MilestoneMetric.BEST_SCORE -> profile.bestScore
            MilestoneMetric.TOTAL_NEAR_MISSES -> profile.totalNearMisses
            MilestoneMetric.TOTAL_COINS_COLLECTED -> profile.totalCoinsCollected
            MilestoneMetric.CARS_UNLOCKED -> unlockedCars
            MilestoneMetric.RACES_COMPLETED -> profile.racesCompleted
        }
        if (progress < spec.targetValue) return null

        dao.upsertMilestoneClaim(MilestoneClaimEntity(milestoneId = milestoneId, claimed = true))
        dao.upsertProfile(profile.copy(gems = profile.gems + spec.gemReward))
        return spec
    }

    suspend fun recordRaceResult(
        score: Int,
        distanceMeters: Int,
        coinsEarned: Int,
        gemsEarned: Int,
        nearMisses: Int,
        incrementRaceCount: Boolean = true
    ) {
        val profile = dao.getProfileOnce() ?: return
        dao.upsertProfile(
            profile.copy(
                coins = profile.coins + coinsEarned,
                gems = profile.gems + gemsEarned,
                bestScore = maxOf(profile.bestScore, score),
                totalDistanceMeters = profile.totalDistanceMeters + distanceMeters,
                totalNearMisses = profile.totalNearMisses + nearMisses,
                totalCoinsCollected = profile.totalCoinsCollected + coinsEarned,
                racesCompleted = profile.racesCompleted + if (incrementRaceCount) 1 else 0
            )
        )
    }

    suspend fun updateSettings(
        soundEnabled: Boolean? = null,
        engineAudioEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        rainEnabled: Boolean? = null,
        steeringMode: SteeringMode? = null,
        steeringSensitivity: Float? = null,
        autoGasEnabled: Boolean? = null,
        landscapeRaceDefault: Boolean? = null,
        tiltPermissionGranted: Boolean? = null,
        tiltCalibrationOffset: Float? = null,
        cameraMode: CameraMode? = null,
        graphicsQuality: GraphicsQuality? = null
    ) {
        val profile = dao.getProfileOnce() ?: return
        dao.upsertProfile(
            profile.copy(
                soundEnabled = soundEnabled ?: profile.soundEnabled,
                engineAudioEnabled = engineAudioEnabled ?: profile.engineAudioEnabled,
                hapticsEnabled = hapticsEnabled ?: profile.hapticsEnabled,
                rainEnabled = rainEnabled ?: profile.rainEnabled,
                steeringMode = steeringMode?.name ?: profile.steeringMode,
                steeringSensitivity = (steeringSensitivity ?: profile.steeringSensitivity).coerceIn(0.5f, 2.0f),
                autoGasEnabled = autoGasEnabled ?: profile.autoGasEnabled,
                landscapeRaceDefault = landscapeRaceDefault ?: profile.landscapeRaceDefault,
                tiltPermissionGranted = tiltPermissionGranted ?: profile.tiltPermissionGranted,
                tiltCalibrationOffset = tiltCalibrationOffset ?: profile.tiltCalibrationOffset,
                cameraMode = cameraMode?.name ?: profile.cameraMode,
                graphicsQuality = graphicsQuality?.name ?: profile.graphicsQuality
            )
        )
    }

    suspend fun exportLocalSnapshot(
        uid: String = "",
        displayName: String? = null,
        photoUrl: String? = null
    ): CloudUserSave {
        ensureInitialized()
        val profile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val cars = dao.getCarStatesOnce()
        val tracks = dao.getTrackStatesOnce()
        val claims = dao.getMilestoneClaimsOnce()
        val purchases = dao.getPurchaseHistoryOnce()

        val carMap = GameCatalog.cars.associate { spec ->
            val entity = cars.firstOrNull { it.carId == spec.id }
            val defaultSpoiler = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            spec.id to CloudCarState(
                carId = spec.id,
                unlocked = (entity?.isUnlocked ?: (spec.gemPrice == 0)) || spec.gemPrice == 0,
                engineLevel = entity?.engineLevel ?: 0,
                nitroLevel = entity?.nitroLevel ?: 0,
                handlingLevel = entity?.handlingLevel ?: 0,
                tiresLevel = entity?.tiresLevel ?: 0,
                paintId = entity?.paintId ?: spec.defaultPaint.id,
                rimId = entity?.rimId ?: RimStyle.SILVER_5.id,
                spoilerId = entity?.spoilerId ?: defaultSpoiler
            )
        }

        val unlockedTracks = tracks.filter { it.isUnlocked }
            .map { it.trackId }
            .ifEmpty { listOf(TrackId.COASTAL_HIGHWAY.name) }

        val claimedMilestones = claims.filter { it.claimed }.map { it.milestoneId }

        val purchaseRecords = purchases.map { p ->
            PurchaseRecord(
                id = p.id,
                productId = p.productId,
                gemsAdded = p.gemsAdded,
                priceDisplay = p.priceDisplay,
                purchasedAtMillis = p.purchasedAtMillis
            )
        }

        return CloudUserSave(
            userId = uid,
            displayName = displayName,
            photoUrl = photoUrl,
            coins = profile.coins,
            gems = profile.gems,
            selectedCarId = profile.selectedCarId,
            selectedTrackId = profile.selectedTrackId,
            bestScore = profile.bestScore,
            totalDistanceMeters = profile.totalDistanceMeters,
            totalNearMisses = profile.totalNearMisses,
            totalCoinsCollected = profile.totalCoinsCollected,
            racesCompleted = profile.racesCompleted,
            dailyStreakDay = profile.dailyStreakDay,
            lastDailyClaimEpochDay = profile.lastDailyClaimEpochDay,
            lastFreeSpinEpochDay = profile.lastFreeSpinEpochDay,
            cars = carMap,
            unlockedTracks = unlockedTracks,
            claimedMilestones = claimedMilestones,
            purchaseHistory = purchaseRecords
        )
    }

    suspend fun hasMeaningfulLocalProgress(): Boolean {
        val profile = dao.getProfileOnce() ?: return false
        val cars = dao.getCarStatesOnce()
        val tracks = dao.getTrackStatesOnce()
        val claims = dao.getMilestoneClaimsOnce()
        val purchases = dao.getPurchaseHistoryOnce()

        val hasCarProgress = cars.any { car ->
            val spec = GameCatalog.carById(car.carId)
            val unlockedBeyondDefault = spec.gemPrice > 0 && car.isUnlocked
            val upgraded = car.engineLevel > 0 || car.nitroLevel > 0 ||
                car.handlingLevel > 0 || car.tiresLevel > 0
            val customized = car.paintId != spec.defaultPaint.id ||
                car.rimId != RimStyle.SILVER_5.id
            unlockedBeyondDefault || upgraded || customized
        }
        val hasTrackProgress = tracks.any { track ->
            track.isUnlocked && track.trackId != TrackId.COASTAL_HIGHWAY.name
        }
        return profile.coins != 500 ||
            profile.gems != 30 ||
            profile.bestScore > 0 ||
            profile.totalDistanceMeters > 0 ||
            profile.totalNearMisses > 0 ||
            profile.totalCoinsCollected > 0 ||
            profile.racesCompleted > 0 ||
            profile.dailyStreakDay > 0 ||
            profile.lastDailyClaimEpochDay >= 0L ||
            profile.lastFreeSpinEpochDay >= 0L ||
            hasCarProgress ||
            hasTrackProgress ||
            claims.any { it.claimed } ||
            purchases.isNotEmpty()
    }

    suspend fun applyCloudSnapshot(cloud: CloudUserSave) {
        val existingProfile = dao.getProfileOnce() ?: PlayerProfileEntity()
        val updatedProfile = existingProfile.copy(
            coins = cloud.coins.coerceAtLeast(0),
            gems = cloud.gems.coerceAtLeast(0),
            selectedCarId = cloud.selectedCarId.ifBlank { "pulse" },
            selectedTrackId = cloud.selectedTrackId.ifBlank { TrackId.COASTAL_HIGHWAY.name },
            bestScore = cloud.bestScore.coerceAtLeast(0),
            totalDistanceMeters = cloud.totalDistanceMeters.coerceAtLeast(0),
            totalNearMisses = cloud.totalNearMisses.coerceAtLeast(0),
            totalCoinsCollected = cloud.totalCoinsCollected.coerceAtLeast(0),
            racesCompleted = cloud.racesCompleted.coerceAtLeast(0),
            dailyStreakDay = cloud.dailyStreakDay.coerceIn(0, 30),
            lastDailyClaimEpochDay = cloud.lastDailyClaimEpochDay,
            lastFreeSpinEpochDay = cloud.lastFreeSpinEpochDay
        )

        val carEntities = GameCatalog.cars.map { spec ->
            val c = cloud.cars[spec.id]
            val defaultSpoiler = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            CarStateEntity(
                carId = spec.id,
                isUnlocked = (c?.unlocked ?: false) || (spec.gemPrice == 0),
                engineLevel = c?.engineLevel ?: 0,
                nitroLevel = c?.nitroLevel ?: 0,
                handlingLevel = c?.handlingLevel ?: 0,
                tiresLevel = c?.tiresLevel ?: 0,
                paintId = c?.paintId ?: spec.defaultPaint.id,
                rimId = c?.rimId ?: RimStyle.SILVER_5.id,
                spoilerId = c?.spoilerId ?: defaultSpoiler
            )
        }

        val unlockedSet = cloud.unlockedTracks.toSet() + TrackId.COASTAL_HIGHWAY.name
        val trackEntities = GameCatalog.tracks.map { track ->
            TrackStateEntity(
                trackId = track.id.name,
                isUnlocked = track.gemPrice == 0 || track.id.name in unlockedSet
            )
        }

        val milestoneEntities = cloud.claimedMilestones.distinct().map { id ->
            MilestoneClaimEntity(milestoneId = id, claimed = true)
        }

        val purchaseEntities = cloud.purchaseHistory
            .sortedByDescending { it.purchasedAtMillis }
            .take(100)
            .map { rec ->
                PurchaseHistoryEntity(
                    productId = rec.productId,
                    gemsAdded = rec.gemsAdded,
                    priceDisplay = rec.priceDisplay,
                    purchasedAtMillis = rec.purchasedAtMillis
                )
            }

        dao.replaceAllSyncedData(
            profile = updatedProfile,
            cars = carEntities,
            tracks = trackEntities,
            milestones = milestoneEntities,
            purchases = purchaseEntities
        )
    }

    fun mergeLocalAndCloud(
        local: CloudUserSave,
        cloud: CloudUserSave,
        uid: String,
        displayName: String?,
        photoUrl: String?
    ): CloudUserSave {
        val mergedCars = GameCatalog.cars.associate { spec ->
            val l = local.cars[spec.id]
            val c = cloud.cars[spec.id]
            val defaultSpoiler = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            val lUnlocked = l?.unlocked ?: (spec.gemPrice == 0)
            val cUnlocked = c?.unlocked ?: (spec.gemPrice == 0)
            spec.id to CloudCarState(
                carId = spec.id,
                unlocked = lUnlocked || cUnlocked || (spec.gemPrice == 0),
                engineLevel = maxOf(l?.engineLevel ?: 0, c?.engineLevel ?: 0),
                nitroLevel = maxOf(l?.nitroLevel ?: 0, c?.nitroLevel ?: 0),
                handlingLevel = maxOf(l?.handlingLevel ?: 0, c?.handlingLevel ?: 0),
                tiresLevel = maxOf(l?.tiresLevel ?: 0, c?.tiresLevel ?: 0),
                paintId = if (l != null && l.paintId != spec.defaultPaint.id) l.paintId else (c?.paintId ?: spec.defaultPaint.id),
                rimId = if (l != null && l.rimId != RimStyle.SILVER_5.id) l.rimId else (c?.rimId ?: RimStyle.SILVER_5.id),
                spoilerId = if (l != null && l.spoilerId != defaultSpoiler) l.spoilerId else (c?.spoilerId ?: defaultSpoiler)
            )
        }

        val mergedTracks = (cloud.unlockedTracks + local.unlockedTracks + TrackId.COASTAL_HIGHWAY.name)
            .distinct()
            .take(10)
        val mergedMilestones = (cloud.claimedMilestones + local.claimedMilestones)
            .distinct()
            .take(30)

        val seenKeys = HashSet<String>()
        val mergedPurchases = (local.purchaseHistory + cloud.purchaseHistory)
            .sortedByDescending { it.purchasedAtMillis }
            .filter { rec ->
                seenKeys.add("${rec.productId}_${rec.gemsAdded}_${rec.purchasedAtMillis}")
            }
            .take(100)

        val preferredCar = if (mergedCars[local.selectedCarId]?.unlocked == true && local.selectedCarId != "pulse") {
            local.selectedCarId
        } else if (mergedCars[cloud.selectedCarId]?.unlocked == true) {
            cloud.selectedCarId
        } else {
            "pulse"
        }

        val preferredTrack = if (local.selectedTrackId in mergedTracks && local.selectedTrackId != TrackId.COASTAL_HIGHWAY.name) {
            local.selectedTrackId
        } else if (cloud.selectedTrackId in mergedTracks) {
            cloud.selectedTrackId
        } else {
            TrackId.COASTAL_HIGHWAY.name
        }

        return CloudUserSave(
            userId = uid,
            displayName = displayName ?: cloud.displayName,
            photoUrl = photoUrl ?: cloud.photoUrl,
            coins = maxOf(local.coins, cloud.coins),
            gems = maxOf(local.gems, cloud.gems),
            selectedCarId = preferredCar,
            selectedTrackId = preferredTrack,
            bestScore = maxOf(local.bestScore, cloud.bestScore),
            totalDistanceMeters = maxOf(local.totalDistanceMeters, cloud.totalDistanceMeters),
            totalNearMisses = maxOf(local.totalNearMisses, cloud.totalNearMisses),
            totalCoinsCollected = maxOf(local.totalCoinsCollected, cloud.totalCoinsCollected),
            racesCompleted = maxOf(local.racesCompleted, cloud.racesCompleted),
            dailyStreakDay = maxOf(local.dailyStreakDay, cloud.dailyStreakDay),
            lastDailyClaimEpochDay = maxOf(local.lastDailyClaimEpochDay, cloud.lastDailyClaimEpochDay),
            lastFreeSpinEpochDay = maxOf(local.lastFreeSpinEpochDay, cloud.lastFreeSpinEpochDay),
            cars = mergedCars,
            unlockedTracks = mergedTracks,
            claimedMilestones = mergedMilestones,
            purchaseHistory = mergedPurchases
        )
    }

    suspend fun resetGameplayDataKeepSettings() {
        val current = dao.getProfileOnce()
        val resetProfile = if (current != null) {
            PlayerProfileEntity(
                soundEnabled = current.soundEnabled,
                engineAudioEnabled = current.engineAudioEnabled,
                hapticsEnabled = current.hapticsEnabled,
                rainEnabled = current.rainEnabled,
                steeringMode = current.steeringMode,
                steeringSensitivity = current.steeringSensitivity,
                autoGasEnabled = current.autoGasEnabled,
                landscapeRaceDefault = current.landscapeRaceDefault,
                tiltPermissionGranted = current.tiltPermissionGranted,
                tiltCalibrationOffset = current.tiltCalibrationOffset,
                cameraMode = current.cameraMode,
                graphicsQuality = current.graphicsQuality
            )
        } else {
            PlayerProfileEntity()
        }
        val defaultCars = GameCatalog.cars.map { spec ->
            CarStateEntity(
                carId = spec.id,
                isUnlocked = spec.gemPrice == 0,
                paintId = spec.defaultPaint.id,
                rimId = RimStyle.SILVER_5.id,
                spoilerId = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            )
        }
        val defaultTracks = GameCatalog.tracks.map { track ->
            TrackStateEntity(trackId = track.id.name, isUnlocked = track.gemPrice == 0)
        }
        dao.resetAllData(
            defaultProfile = resetProfile,
            defaultCars = defaultCars,
            defaultTracks = defaultTracks
        )
    }

    suspend fun resetAllProgress() {
        val defaultCars = GameCatalog.cars.map { spec ->
            CarStateEntity(
                carId = spec.id,
                isUnlocked = spec.gemPrice == 0,
                paintId = spec.defaultPaint.id,
                rimId = RimStyle.SILVER_5.id,
                spoilerId = if (spec.tier >= 4) SpoilerStyle.CARBON_GT.id else SpoilerStyle.STOCK.id
            )
        }
        val defaultTracks = GameCatalog.tracks.map { track ->
            TrackStateEntity(trackId = track.id.name, isUnlocked = track.gemPrice == 0)
        }
        dao.resetAllData(
            defaultProfile = PlayerProfileEntity(),
            defaultCars = defaultCars,
            defaultTracks = defaultTracks
        )
    }
}
