package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CoinAmber
import com.example.ui.theme.GemSky
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.RacingAccent

enum class UpgradeType(
    val displayName: String,
    val description: String
) {
    ENGINE("Engine Power", "Increases top speed & acceleration"),
    NITRO("Nitro Boost", "Boosts nitro speed & recharge rate"),
    HANDLING("Handling", "Sharper lane transitions & control"),
    TIRES("Performance Tires", "Higher grip & near-miss bonus")
}

enum class CurrencyType {
    COINS, GEMS
}

data class UpgradeCost(
    val currency: CurrencyType,
    val amount: Int
)

enum class CarBodyStyle {
    HATCH, MUSCLE, GT, TRACK_COUPE, SUPERCAR, HYPERCAR
}

enum class CarPaintColor(
    val id: String,
    val label: String,
    val baseColor: Color,
    val shadowColor: Color,
    val highlightColor: Color,
    val isMatte: Boolean = false
) {
    RED("red", "Racing Red", Color(0xFFD62828), Color(0xFF7D1115), Color(0xFFFCA5A5)),
    WHITE("white", "Pearl White", Color(0xFFF1F5F9), Color(0xFFBDC6D1), Color(0xFFFFFFFF)),
    BLACK("black", "Obsidian Black", Color(0xFF1A1D24), Color(0xFF0A0C0F), Color(0xFF6B7280)),
    SILVER("silver", "Liquid Silver", Color(0xFFB8C1CC), Color(0xFF788291), Color(0xFFF8FAFC)),
    BLUE("blue", "Cobalt Blue", Color(0xFF1D4ED8), Color(0xFF102A7A), Color(0xFF93C5FD)),
    MATTE_GRAY("matte_gray", "Matte Gray", Color(0xFF4B525E), Color(0xFF323740), Color(0xFF7B8494), isMatte = true)
}

enum class RimStyle(
    val id: String,
    val label: String,
    val rimColor: Color,
    val spokeCount: Int
) {
    SILVER_5("silver_5", "5-Spoke Alloy", Color(0xFFD1D5DB), 5),
    MATTE_BLACK("matte_black", "Forged Black", Color(0xFF232730), 6),
    BRONZE_RACE("bronze", "Track Bronze", Color(0xFFB88B4A), 5),
    CHROME_MULTI("chrome", "Chrome Split", Color(0xFFE5E7EB), 8)
}

enum class SpoilerStyle(
    val id: String,
    val label: String
) {
    STOCK("stock", "Factory Lip"),
    DUCKTAIL("ducktail", "Sport Ducktail"),
    CARBON_GT("carbon_gt", "Carbon GT Wing"),
    DUAL_AERO("dual_aero", "Dual Track Wing")
}

data class CarSpec(
    val id: String,
    val name: String,
    val category: String,
    val tier: Int,
    val gemPrice: Int,
    val bodyStyle: CarBodyStyle,
    val defaultPaint: CarPaintColor,
    val baseSpeedKmh: Int,
    val baseSpeedNorm: Float,
    val baseHandlingNorm: Float,
    val baseNitroNorm: Float,
    val baseTiresNorm: Float,
    val massKg: Int,
    val gripRating: Float,
    val turnAgility: Float
) {
    fun effectiveSpeedKmh(engineLevel: Int): Int =
        baseSpeedKmh + engineLevel * (10 + tier * 2)

    fun effectiveSpeedNorm(engineLevel: Int): Float =
        (baseSpeedNorm + engineLevel * 0.032f).coerceIn(0f, 1f)

    fun effectiveHandlingNorm(handlingLevel: Int): Float =
        (baseHandlingNorm + handlingLevel * 0.035f).coerceIn(0f, 1f)

    fun effectiveNitroNorm(nitroLevel: Int): Float =
        (baseNitroNorm + nitroLevel * 0.035f).coerceIn(0f, 1f)

    fun effectiveTiresNorm(tiresLevel: Int): Float =
        (baseTiresNorm + tiresLevel * 0.035f).coerceIn(0f, 1f)

    fun upgradeCost(type: UpgradeType, currentLevel: Int): UpgradeCost? {
        if (currentLevel >= MAX_UPGRADE_LEVEL) return null
        val nextLevel = currentLevel + 1
        return when (nextLevel) {
            1 -> UpgradeCost(CurrencyType.COINS, 150 + (tier - 1) * 80)
            2 -> UpgradeCost(CurrencyType.COINS, 350 + (tier - 1) * 140)
            3 -> UpgradeCost(CurrencyType.GEMS, 15 + (tier - 1) * 10)
            4 -> UpgradeCost(CurrencyType.GEMS, 40 + (tier - 1) * 20)
            5 -> UpgradeCost(CurrencyType.GEMS, 85 + (tier - 1) * 35)
            else -> null
        }
    }

    companion object {
        const val MAX_UPGRADE_LEVEL = 5
    }
}

data class CarProgress(
    val carId: String,
    val isUnlocked: Boolean,
    val engineLevel: Int = 0,
    val nitroLevel: Int = 0,
    val handlingLevel: Int = 0,
    val tiresLevel: Int = 0
) {
    fun levelOf(type: UpgradeType): Int = when (type) {
        UpgradeType.ENGINE -> engineLevel
        UpgradeType.NITRO -> nitroLevel
        UpgradeType.HANDLING -> handlingLevel
        UpgradeType.TIRES -> tiresLevel
    }

    fun withIncremented(type: UpgradeType): CarProgress = when (type) {
        UpgradeType.ENGINE -> copy(engineLevel = (engineLevel + 1).coerceAtMost(CarSpec.MAX_UPGRADE_LEVEL))
        UpgradeType.NITRO -> copy(nitroLevel = (nitroLevel + 1).coerceAtMost(CarSpec.MAX_UPGRADE_LEVEL))
        UpgradeType.HANDLING -> copy(handlingLevel = (handlingLevel + 1).coerceAtMost(CarSpec.MAX_UPGRADE_LEVEL))
        UpgradeType.TIRES -> copy(tiresLevel = (tiresLevel + 1).coerceAtMost(CarSpec.MAX_UPGRADE_LEVEL))
    }
}

enum class TrackId {
    COASTAL_HIGHWAY, MOUNTAIN_ROAD, CITY_EXPRESSWAY
}

data class TrackSpec(
    val id: TrackId,
    val name: String,
    val subtitle: String,
    val gemPrice: Int,
    val rewardMultiplier: Float,
    val skyTopColor: Color,
    val skyBottomColor: Color,
    val sunColor: Color,
    val roadColor: Color,
    val roadEdgeColor: Color,
    val laneLineColor: Color,
    val shoulderColor: Color,
    val foliageColor: Color,
    val guardrailColor: Color,
    val trafficDensityFactor: Float
)

data class GemPack(
    val id: String,
    val gems: Int,
    val priceCents: Int,
    val bonusTag: String?,
    val displayPrice: String
)

data class PurchaseRecord(
    val id: Long,
    val productId: String,
    val gemsAdded: Int,
    val priceDisplay: String,
    val purchasedAtMillis: Long
)

data class DailyRewardDay(
    val day: Int,
    val coins: Int,
    val gems: Int,
    val label: String
)

data class SpinSegment(
    val label: String,
    val coins: Int,
    val gems: Int,
    val color: Color
)

data class MilestoneSpec(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val gemReward: Int,
    val metric: MilestoneMetric
)

enum class MilestoneMetric {
    TOTAL_DISTANCE_METERS,
    BEST_SCORE,
    TOTAL_NEAR_MISSES,
    TOTAL_COINS_COLLECTED,
    CARS_UNLOCKED,
    RACES_COMPLETED
}

enum class SteeringMode(val label: String, val subtitle: String) {
    WHEEL("Steering Wheel", "Touch and rotate on-screen wheel"),
    TILT("Tilt Phone", "Steer smoothly using motion sensor"),
    BUTTONS("Simple Buttons", "Left & right steering buttons")
}

enum class CameraMode(val label: String, val subtitle: String) {
    CHASE("Chase View", "Dynamic follow camera behind car"),
    HOOD("Hood View", "Low aerodynamic hood perspective"),
    COCKPIT("Cockpit View", "Interior dashboard with steering wheel")
}

enum class GraphicsQuality(val label: String, val subtitle: String) {
    LOW("Low", "Best battery & 60 FPS on older phones"),
    MEDIUM("Medium", "Balanced PBR reflections & particles"),
    HIGH("High", "Full bloom, normal maps, FXAA & max detail")
}

object GameCatalog {
    val cars: List<CarSpec> = listOf(
        CarSpec(
            id = "pulse",
            name = "Apex Hatchback",
            category = "Sport Hatch",
            tier = 1,
            gemPrice = 0,
            bodyStyle = CarBodyStyle.HATCH,
            defaultPaint = CarPaintColor.WHITE,
            baseSpeedKmh = 195,
            baseSpeedNorm = 0.42f,
            baseHandlingNorm = 0.54f,
            baseNitroNorm = 0.40f,
            baseTiresNorm = 0.45f,
            massKg = 1280,
            gripRating = 0.72f,
            turnAgility = 0.78f
        ),
        CarSpec(
            id = "viper",
            name = "V8 Track Coupe",
            category = "Muscle Coupe",
            tier = 2,
            gemPrice = 120,
            bodyStyle = CarBodyStyle.MUSCLE,
            defaultPaint = CarPaintColor.RED,
            baseSpeedKmh = 225,
            baseSpeedNorm = 0.52f,
            baseHandlingNorm = 0.58f,
            baseNitroNorm = 0.50f,
            baseTiresNorm = 0.52f,
            massKg = 1680,
            gripRating = 0.68f,
            turnAgility = 0.70f
        ),
        CarSpec(
            id = "phantom",
            name = "Bavaria M-GT",
            category = "Grand Tourer",
            tier = 3,
            gemPrice = 300,
            bodyStyle = CarBodyStyle.GT,
            defaultPaint = CarPaintColor.BLUE,
            baseSpeedKmh = 255,
            baseSpeedNorm = 0.62f,
            baseHandlingNorm = 0.66f,
            baseNitroNorm = 0.60f,
            baseTiresNorm = 0.62f,
            massKg = 1520,
            gripRating = 0.78f,
            turnAgility = 0.80f
        ),
        CarSpec(
            id = "volt",
            name = "Stuttgart RS",
            category = "Track Coupe",
            tier = 4,
            gemPrice = 650,
            bodyStyle = CarBodyStyle.TRACK_COUPE,
            defaultPaint = CarPaintColor.SILVER,
            baseSpeedKmh = 285,
            baseSpeedNorm = 0.72f,
            baseHandlingNorm = 0.74f,
            baseNitroNorm = 0.70f,
            baseTiresNorm = 0.70f,
            massKg = 1390,
            gripRating = 0.86f,
            turnAgility = 0.88f
        ),
        CarSpec(
            id = "solaris",
            name = "Monza 720",
            category = "Mid-Engine Supercar",
            tier = 5,
            gemPrice = 1400,
            bodyStyle = CarBodyStyle.SUPERCAR,
            defaultPaint = CarPaintColor.MATTE_GRAY,
            baseSpeedKmh = 315,
            baseSpeedNorm = 0.80f,
            baseHandlingNorm = 0.80f,
            baseNitroNorm = 0.78f,
            baseTiresNorm = 0.78f,
            massKg = 1340,
            gripRating = 0.90f,
            turnAgility = 0.92f
        ),
        CarSpec(
            id = "nebula",
            name = "Valkyrie LM",
            category = "Le Mans Hypercar",
            tier = 6,
            gemPrice = 2800,
            bodyStyle = CarBodyStyle.HYPERCAR,
            defaultPaint = CarPaintColor.RED,
            baseSpeedKmh = 345,
            baseSpeedNorm = 0.86f,
            baseHandlingNorm = 0.84f,
            baseNitroNorm = 0.84f,
            baseTiresNorm = 0.84f,
            massKg = 1180,
            gripRating = 0.96f,
            turnAgility = 0.98f
        )
    )

    val tracks: List<TrackSpec> = listOf(
        TrackSpec(
            id = TrackId.COASTAL_HIGHWAY,
            name = "Coastal Highway",
            subtitle = "Golden-hour cliffside coast • 1.0x Rewards",
            gemPrice = 0,
            rewardMultiplier = 1.0f,
            skyTopColor = Color(0xFF4A78A6),
            skyBottomColor = Color(0xFFFDE6C3),
            sunColor = Color(0xFFFFF7E2),
            roadColor = Color(0xFF34383F),
            roadEdgeColor = Color(0xFFF8FAFC),
            laneLineColor = Color(0xFFF6E9C8),
            shoulderColor = Color(0xFF8C7A5B),
            foliageColor = Color(0xFF4A6B29),
            guardrailColor = Color(0xFFD4DCE6),
            trafficDensityFactor = 1.0f
        ),
        TrackSpec(
            id = TrackId.MOUNTAIN_ROAD,
            name = "Mountain Road",
            subtitle = "Golden hour alpine pass • 1.25x Rewards",
            gemPrice = 150,
            rewardMultiplier = 1.25f,
            skyTopColor = Color(0xFF334155),
            skyBottomColor = Color(0xFFF59E0B),
            sunColor = Color(0xFFFDE68A),
            roadColor = Color(0xFF33363C),
            roadEdgeColor = Color(0xFFFACC15),
            laneLineColor = Color(0xFFF1F5F9),
            shoulderColor = Color(0xFF5C5042),
            foliageColor = Color(0xFF1E4D2B),
            guardrailColor = Color(0xFF9CA3AF),
            trafficDensityFactor = 1.08f
        ),
        TrackSpec(
            id = TrackId.CITY_EXPRESSWAY,
            name = "City Expressway",
            subtitle = "Overcast dusk & light rain • 1.5x Rewards",
            gemPrice = 350,
            rewardMultiplier = 1.5f,
            skyTopColor = Color(0xFF1E242E),
            skyBottomColor = Color(0xFF475569),
            sunColor = Color(0xFFCBD5E1),
            roadColor = Color(0xFF23272F),
            roadEdgeColor = Color(0xFFD1D5DB),
            laneLineColor = Color(0xFFE2E8F0),
            shoulderColor = Color(0xFF2D323B),
            foliageColor = Color(0xFF273445),
            guardrailColor = Color(0xFF6B7280),
            trafficDensityFactor = 1.18f
        )
    )

    val gemPacks: List<GemPack> = listOf(
        GemPack("gems_8", 8, 10, null, "$0.10"),
        GemPack("gems_40", 40, 50, null, "$0.50"),
        GemPack("gems_41", 41, 51, null, "$0.51"),
        GemPack("gems_80", 80, 99, null, "$0.99"),
        GemPack("gems_80b", 80, 100, null, "$1.00"),
        GemPack("gems_160", 160, 200, null, "$2.00"),
        GemPack("gems_320", 320, 400, null, "$4.00"),
        GemPack("gems_400", 400, 500, null, "$5.00"),
        GemPack("gems_800", 800, 1000, "Popular", "$10.00"),
        GemPack("gems_3200", 3200, 4000, null, "$40.00"),
        GemPack("gems_4000", 4000, 5020, null, "$50.20"),
        GemPack("gems_8000", 8000, 9900, "Best Value", "$99.00")
    )

    val dailyRewards: List<DailyRewardDay> = listOf(
        DailyRewardDay(1, 250, 10, "250 Coins + 10 Gems"),
        DailyRewardDay(2, 400, 15, "400 Coins + 15 Gems"),
        DailyRewardDay(3, 600, 25, "600 Coins + 25 Gems"),
        DailyRewardDay(4, 850, 35, "850 Coins + 35 Gems"),
        DailyRewardDay(5, 1200, 50, "1.2K Coins + 50 Gems"),
        DailyRewardDay(6, 1600, 75, "1.6K Coins + 75 Gems"),
        DailyRewardDay(7, 2500, 150, "JACKPOT 150 Gems")
    )

    val spinSegments: List<SpinSegment> = listOf(
        SpinSegment("150 Coins", 150, 0, CoinAmber),
        SpinSegment("15 Gems", 0, 15, GemSky),
        SpinSegment("350 Coins", 350, 0, Color(0xFFD97706)),
        SpinSegment("30 Gems", 0, 30, Color(0xFF0284C7)),
        SpinSegment("600 Coins", 600, 0, PositiveGreen),
        SpinSegment("100 Gems!", 0, 100, RacingAccent),
        SpinSegment("250 Coins", 250, 0, CoinAmber),
        SpinSegment("20 Gems", 0, 20, GemSky)
    )

    val milestones: List<MilestoneSpec> = listOf(
        MilestoneSpec("dist_2k", "Street Warmup", "Drive 2,000m total", 2000, 20, MilestoneMetric.TOTAL_DISTANCE_METERS),
        MilestoneSpec("dist_10k", "Highway Veteran", "Drive 10,000m total", 10000, 60, MilestoneMetric.TOTAL_DISTANCE_METERS),
        MilestoneSpec("score_5k", "Clean Lap", "Reach 5,000 score in one run", 5000, 25, MilestoneMetric.BEST_SCORE),
        MilestoneSpec("score_20k", "Track Record", "Reach 20,000 score in one run", 20000, 80, MilestoneMetric.BEST_SCORE),
        MilestoneSpec("near_20", "Apex Precision", "Score 20 traffic near-misses", 20, 35, MilestoneMetric.TOTAL_NEAR_MISSES),
        MilestoneSpec("coins_1k", "Prize Money", "Collect 1,000 road coins", 1000, 40, MilestoneMetric.TOTAL_COINS_COLLECTED),
        MilestoneSpec("cars_3", "Car Collector", "Unlock 3 cars in Garage", 3, 75, MilestoneMetric.CARS_UNLOCKED),
        MilestoneSpec("races_5", "Season Driver", "Complete 5 races", 5, 25, MilestoneMetric.RACES_COMPLETED)
    )

    fun carById(id: String): CarSpec = cars.firstOrNull { it.id == id } ?: cars.first()
    fun trackById(id: TrackId): TrackSpec = tracks.firstOrNull { it.id == id } ?: tracks.first()
    fun paintById(id: String): CarPaintColor = CarPaintColor.entries.firstOrNull { it.id == id } ?: CarPaintColor.RED
    fun rimById(id: String): RimStyle = RimStyle.entries.firstOrNull { it.id == id } ?: RimStyle.SILVER_5
    fun spoilerById(id: String): SpoilerStyle = SpoilerStyle.entries.firstOrNull { it.id == id } ?: SpoilerStyle.CARBON_GT
}
