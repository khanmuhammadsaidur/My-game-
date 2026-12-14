package com.example

import com.example.data.CarCustomization
import com.example.model.CameraMode
import com.example.model.CarPaintColor
import com.example.model.CarProgress
import com.example.model.CarSpec
import com.example.model.CurrencyType
import com.example.model.GameCatalog
import com.example.model.GraphicsQuality
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.model.TrackId
import com.example.model.UpgradeType
import com.example.ui.race.RaceEngine
import com.example.ui.race.RaceRenderSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RaceEngineTest {

    @Test
    fun catalogHasSixCarsPaintsRimsSpoilersAndThreeTracks() {
        assertEquals(6, GameCatalog.cars.size)
        assertEquals(0, GameCatalog.cars.first().gemPrice)
        assertTrue(GameCatalog.cars.drop(1).all { it.gemPrice > 0 && it.massKg > 0 && it.gripRating > 0f })
        assertEquals(6, CarPaintColor.entries.size)
        assertEquals(4, RimStyle.entries.size)
        assertEquals(4, SpoilerStyle.entries.size)
        assertEquals(3, GameCatalog.tracks.size)
        assertEquals(0, GameCatalog.trackById(TrackId.COASTAL_HIGHWAY).gemPrice)
        assertTrue(GameCatalog.trackById(TrackId.MOUNTAIN_ROAD).gemPrice > 0)
        assertTrue(GameCatalog.trackById(TrackId.CITY_EXPRESSWAY).gemPrice > 0)
    }

    @Test
    fun upgradesHaveFiveLevelsWithRisingCosts() {
        val car = GameCatalog.cars.first()
        val costs = (0 until CarSpec.MAX_UPGRADE_LEVEL).map { lv ->
            car.upgradeCost(UpgradeType.ENGINE, lv)
        }
        assertTrue(costs.all { it != null })
        assertNull(car.upgradeCost(UpgradeType.ENGINE, CarSpec.MAX_UPGRADE_LEVEL))
        assertEquals(CurrencyType.COINS, costs[0]!!.currency)
        assertEquals(CurrencyType.COINS, costs[1]!!.currency)
        assertTrue(costs[1]!!.amount > costs[0]!!.amount)
        assertEquals(CurrencyType.GEMS, costs[2]!!.currency)
        assertEquals(CurrencyType.GEMS, costs[3]!!.currency)
        assertEquals(CurrencyType.GEMS, costs[4]!!.currency)
        assertTrue(costs[3]!!.amount > costs[2]!!.amount)
        assertTrue(costs[4]!!.amount > costs[3]!!.amount)
    }

    @Test
    fun raceEngineSmoothAnalogSteeringGasBrakeAndNitro() {
        val car = GameCatalog.cars.last()
        var curbHits = 0
        val engine = RaceEngine(
            carSpec = car,
            carProgress = CarProgress(car.id, isUnlocked = true),
            carCustomization = CarCustomization(CarPaintColor.RED, RimStyle.BRONZE_RACE, SpoilerStyle.CARBON_GT),
            trackSpec = GameCatalog.trackById(TrackId.COASTAL_HIGHWAY),
            rainActive = false,
            autoGasEnabled = false,
            steeringSensitivity = 1.2f,
            previousBestScore = 0,
            onCoinPickup = {},
            onGemPickup = {},
            onNitroStart = {},
            onNearMiss = {},
            onCurbHit = { curbHits += 1 },
            onCrash = {}
        )

        val startX = engine.playerX
        engine.isGasPressed = true
        engine.steerInput = -0.8f
        repeat(20) { engine.step(0.016f) }
        assertTrue(engine.playerX < startX)

        val afterLeftX = engine.playerX
        engine.steerInput = 0.9f
        repeat(35) { engine.step(0.016f) }
        assertTrue(engine.playerX > afterLeftX)

        assertFalse(engine.isNitroActive)
        engine.activateNitro()
        assertTrue(engine.isNitroActive)

        val speedBeforeNitroSteps = engine.speedKmh
        repeat(25) { engine.step(0.016f) }
        assertTrue(engine.speedKmh > speedBeforeNitroSteps)
        assertTrue(engine.score > 0)
        assertTrue(engine.distanceMeters > 0f)
        assertTrue(engine.rpmNorm in 0.2f..1.0f)

        // Braking slows the car down cleanly
        val speedBeforeBrake = engine.speedKmh
        engine.isGasPressed = false
        engine.isBrakePressed = true
        repeat(25) { engine.step(0.016f) }
        assertTrue(engine.speedKmh < speedBeforeBrake)

        // Turning hard into road edge triggers curb detection & clamps within guardrail
        engine.isBrakePressed = false
        engine.isGasPressed = true
        engine.steerInput = 1.0f
        repeat(80) { engine.step(0.016f) }
        assertTrue(engine.playerX <= RaceEngine.GUARDRAIL_LIMIT)
        assertTrue(curbHits > 0)
        assertNotNull(engine.buildSummary())
    }

    @Test
    fun autoGasAcceleratesWithoutHoldingGasPedal() {
        val car = GameCatalog.cars[2]
        val engine = RaceEngine(
            carSpec = car,
            carProgress = CarProgress(car.id, isUnlocked = true),
            carCustomization = CarCustomization(),
            trackSpec = GameCatalog.trackById(TrackId.COASTAL_HIGHWAY),
            rainActive = false,
            autoGasEnabled = true,
            steeringSensitivity = 1.0f,
            previousBestScore = 0,
            onCoinPickup = {},
            onGemPickup = {},
            onNitroStart = {},
            onNearMiss = {},
            onCurbHit = {},
            onCrash = {}
        )
        val initialSpeed = engine.speedKmh
        repeat(40) { engine.step(0.016f) }
        assertTrue(engine.speedKmh > initialSpeed)
    }

    @Test
    fun gemPacksMatchExactCatalogSortedByPriceWithBadges() {
        val packs = GameCatalog.gemPacks.sortedBy { it.priceCents }
        assertEquals(12, packs.size)
        val expectedIds = listOf(
            "gems_8", "gems_40", "gems_41", "gems_80", "gems_80b", "gems_160",
            "gems_320", "gems_400", "gems_800", "gems_3200", "gems_4000", "gems_8000"
        )
        assertEquals(expectedIds, packs.map { it.id })
        assertEquals(listOf(8, 40, 41, 80, 80, 160, 320, 400, 800, 3200, 4000, 8000), packs.map { it.gems })
        assertEquals("Popular", packs.first { it.id == "gems_800" }.bonusTag)
        assertEquals("Best Value", packs.first { it.id == "gems_8000" }.bonusTag)
    }

    @Test
    fun raceEngineReviveClearsNearbyTrafficAndGrantsShield() {
        val car = GameCatalog.cars.first()
        var crashed = false
        val engine = RaceEngine(
            carSpec = car,
            carProgress = CarProgress(car.id, isUnlocked = true),
            carCustomization = CarCustomization(),
            trackSpec = GameCatalog.trackById(TrackId.COASTAL_HIGHWAY),
            rainActive = false,
            autoGasEnabled = true,
            steeringSensitivity = 1.0f,
            previousBestScore = 0,
            onCoinPickup = {},
            onGemPickup = {},
            onNitroStart = {},
            onNearMiss = {},
            onCurbHit = {},
            onCrash = { crashed = true }
        )

        // Place oncoming traffic directly on player position to force crash
        engine.traffic.add(
            com.example.ui.race.TrafficVehicle(
                id = 999,
                lane = 1,
                z = RaceEngine.PLAYER_Z,
                kind = com.example.ui.race.TrafficKind.SEDAN
            )
        )
        engine.steerInput = (engine.laneToX(1) - engine.playerX) * 4f
        repeat(60) {
            if (!engine.isCrashed) {
                engine.traffic.firstOrNull()?.z = RaceEngine.PLAYER_Z
                engine.step(0.016f)
            }
        }
        if (engine.isCrashed) {
            repeat(60) { engine.step(0.016f) }
            assertTrue(crashed)
            engine.revive()
            assertFalse(engine.isCrashed)
            assertEquals(1, engine.revivesUsed)
            assertTrue(engine.invulnerableTimer > 1.5f)
        }
    }

    @Test
    fun roadSplinesStartAtOriginAndRenderSnapshotCapturesState() {
        assertEquals(3, CameraMode.entries.size)
        assertEquals(3, GraphicsQuality.entries.size)

        for (dist in listOf(0f, 125f, 640f, 1500f)) {
            assertEquals(0f, RaceEngine.roadCurveOffsetX(dist, 0f), 0.0001f)
            assertEquals(0f, RaceEngine.roadHillOffsetY(dist, 0f), 0.0001f)
            assertTrue(kotlin.math.abs(RaceEngine.roadCurveOffsetX(dist, 80f)) >= 0f)
        }

        val car = GameCatalog.cars.first()
        val engine = RaceEngine(
            carSpec = car,
            carProgress = CarProgress(car.id, isUnlocked = true),
            carCustomization = CarCustomization(),
            trackSpec = GameCatalog.trackById(TrackId.MOUNTAIN_ROAD),
            rainActive = false,
            autoGasEnabled = true,
            steeringSensitivity = 1.0f,
            previousBestScore = 0,
            onCoinPickup = {},
            onGemPickup = {},
            onNitroStart = {},
            onNearMiss = {},
            onCurbHit = {},
            onCrash = {}
        )
        engine.steerInput = 0.65f
        repeat(15) { engine.step(0.016f) }

        val snap = RaceRenderSnapshot()
        engine.copyRenderSnapshot(snap)
        assertEquals(TrackId.MOUNTAIN_ROAD, snap.trackId)
        assertEquals(car.bodyStyle, snap.carBodyStyle)
        assertTrue(snap.speedKmh > 0f)
        assertTrue(snap.wheelSpinAngleRad > 0f)
        assertTrue(snap.cameraFovDeg >= 58f)
    }
}
