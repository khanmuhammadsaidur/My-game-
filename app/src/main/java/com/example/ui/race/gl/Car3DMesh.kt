package com.example.ui.race.gl

import com.example.model.CarBodyStyle
import com.example.model.RimStyle
import com.example.model.SpoilerStyle
import com.example.ui.race.TrafficKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates sculpted 3D meshes for all 6 player cars, 4 rim styles, 4 spoilers,
 * 6 distinct traffic vehicle classes (sedan, taxi, coupe, SUV, truck, van),
 * LOD1 simplified traffic meshes, and the cockpit interior + steering wheel.
 *
 * Coordinate system:
 *  +Y = Up (0 = asphalt ground)
 *  +Z = Forward (+nose, -rear)
 *  +X = Right
 */
object Car3DMeshFactory {

    data class CarBodyDimensions(
        val halfWidth: Float,
        val length: Float,
        val bodyTopY: Float,
        val roofY: Float,
        val wheelRadius: Float,
        val wheelBaseFrontZ: Float,
        val wheelBaseRearZ: Float,
        val trackHalfWidth: Float,
        val spoilerZ: Float,
        val spoilerY: Float
    )

    fun dimensionsFor(style: CarBodyStyle): CarBodyDimensions = when (style) {
        CarBodyStyle.HATCH -> CarBodyDimensions(
            halfWidth = 0.90f, length = 4.10f, bodyTopY = 0.74f, roofY = 1.32f,
            wheelRadius = 0.33f, wheelBaseFrontZ = 1.28f, wheelBaseRearZ = -1.24f,
            trackHalfWidth = 0.84f, spoilerZ = -1.78f, spoilerY = 1.28f
        )
        CarBodyStyle.MUSCLE -> CarBodyDimensions(
            halfWidth = 0.96f, length = 4.55f, bodyTopY = 0.74f, roofY = 1.22f,
            wheelRadius = 0.35f, wheelBaseFrontZ = 1.44f, wheelBaseRearZ = -1.36f,
            trackHalfWidth = 0.90f, spoilerZ = -2.02f, spoilerY = 0.78f
        )
        CarBodyStyle.GT -> CarBodyDimensions(
            halfWidth = 0.97f, length = 4.68f, bodyTopY = 0.72f, roofY = 1.18f,
            wheelRadius = 0.35f, wheelBaseFrontZ = 1.48f, wheelBaseRearZ = -1.38f,
            trackHalfWidth = 0.91f, spoilerZ = -2.06f, spoilerY = 0.76f
        )
        CarBodyStyle.TRACK_COUPE -> CarBodyDimensions(
            halfWidth = 0.99f, length = 4.48f, bodyTopY = 0.68f, roofY = 1.14f,
            wheelRadius = 0.34f, wheelBaseFrontZ = 1.38f, wheelBaseRearZ = -1.34f,
            trackHalfWidth = 0.93f, spoilerZ = -1.98f, spoilerY = 0.76f
        )
        CarBodyStyle.SUPERCAR -> CarBodyDimensions(
            halfWidth = 1.03f, length = 4.54f, bodyTopY = 0.64f, roofY = 1.07f,
            wheelRadius = 0.35f, wheelBaseFrontZ = 1.42f, wheelBaseRearZ = -1.38f,
            trackHalfWidth = 0.96f, spoilerZ = -1.96f, spoilerY = 0.70f
        )
        CarBodyStyle.HYPERCAR -> CarBodyDimensions(
            halfWidth = 1.06f, length = 4.72f, bodyTopY = 0.60f, roofY = 1.02f,
            wheelRadius = 0.36f, wheelBaseFrontZ = 1.48f, wheelBaseRearZ = -1.44f,
            trackHalfWidth = 0.99f, spoilerZ = -2.05f, spoilerY = 0.69f
        )
    }

    /**
     * Builds the sculpted 3D chassis (body, hood, wheel arches, side mirrors, tinted cabin,
     * headlights, brake/tail lights, chrome grille & exhausts) without the 4 rotating wheels
     * or spoiler (rendered separately so wheels spin/turn and spoilers swap cleanly).
     */
    fun buildPlayerCarBody(style: CarBodyStyle): CpuMesh {
        val mb = MeshBuilder(1400)
        val dim = dimensionsFor(style)
        val hw = dim.halfWidth
        val hl = dim.length * 0.5f

        // Smooth rounded 10-point cross-section ring helper
        fun bodyRing(widthFactor: Float, bottomY: Float, midY: Float, topY: Float, deckWidthFactor: Float): List<Pair<Float, Float>> {
            val wBot = hw * widthFactor * 0.94f
            val wMid = hw * widthFactor * 1.02f
            val wShoulder = hw * deckWidthFactor * 0.94f
            val wDeck = hw * deckWidthFactor * 0.72f
            return listOf(
                -wBot to bottomY,
                0f to bottomY,
                wBot to bottomY,
                wMid to (bottomY + midY) * 0.5f,
                wMid * 0.99f to midY,
                wShoulder to topY * 0.94f,
                wDeck to topY,
                0f to (topY + 0.025f),
                -wDeck to topY,
                -wShoulder to topY * 0.94f,
                -wMid * 0.99f to midY,
                -wMid to (bottomY + midY) * 0.5f
            )
        }

        val stations = when (style) {
            CarBodyStyle.HATCH -> listOf(
                (hl * 1.00f) to bodyRing(0.84f, 0.17f, 0.38f, 0.52f, 0.80f),
                (hl * 0.82f) to bodyRing(0.96f, 0.16f, 0.48f, 0.68f, 0.92f),
                (hl * 0.42f) to bodyRing(1.01f, 0.16f, 0.52f, 0.75f, 0.95f),
                (hl * 0.05f) to bodyRing(0.98f, 0.16f, 0.52f, 0.76f, 0.94f),
                (-hl * 0.55f) to bodyRing(1.02f, 0.16f, 0.54f, 0.78f, 0.96f),
                (-hl * 0.94f) to bodyRing(0.96f, 0.18f, 0.56f, 0.76f, 0.92f),
                (-hl * 1.00f) to bodyRing(0.88f, 0.22f, 0.52f, 0.72f, 0.86f)
            )
            CarBodyStyle.MUSCLE -> listOf(
                (hl * 1.00f) to bodyRing(0.88f, 0.16f, 0.40f, 0.56f, 0.86f),
                (hl * 0.78f) to bodyRing(0.99f, 0.16f, 0.50f, 0.70f, 0.94f),
                (hl * 0.35f) to bodyRing(1.00f, 0.15f, 0.52f, 0.74f, 0.95f),
                (-hl * 0.15f) to bodyRing(0.99f, 0.15f, 0.52f, 0.75f, 0.95f),
                (-hl * 0.65f) to bodyRing(1.05f, 0.16f, 0.55f, 0.78f, 0.98f), // muscular rear haunches
                (-hl * 0.95f) to bodyRing(0.98f, 0.19f, 0.54f, 0.73f, 0.92f),
                (-hl * 1.00f) to bodyRing(0.92f, 0.22f, 0.50f, 0.69f, 0.88f)
            )
            CarBodyStyle.GT -> listOf(
                (hl * 1.00f) to bodyRing(0.82f, 0.14f, 0.34f, 0.48f, 0.78f),
                (hl * 0.74f) to bodyRing(0.97f, 0.14f, 0.46f, 0.66f, 0.92f),
                (hl * 0.28f) to bodyRing(1.00f, 0.14f, 0.48f, 0.72f, 0.94f),
                (-hl * 0.20f) to bodyRing(0.99f, 0.14f, 0.50f, 0.72f, 0.94f),
                (-hl * 0.68f) to bodyRing(1.04f, 0.15f, 0.52f, 0.74f, 0.96f),
                (-hl * 0.95f) to bodyRing(0.95f, 0.18f, 0.50f, 0.69f, 0.90f),
                (-hl * 1.00f) to bodyRing(0.88f, 0.21f, 0.46f, 0.65f, 0.85f)
            )
            CarBodyStyle.TRACK_COUPE -> listOf(
                (hl * 1.00f) to bodyRing(0.84f, 0.13f, 0.32f, 0.44f, 0.78f),
                (hl * 0.76f) to bodyRing(0.98f, 0.13f, 0.44f, 0.62f, 0.90f),
                (hl * 0.30f) to bodyRing(0.97f, 0.13f, 0.46f, 0.67f, 0.91f),
                (-hl * 0.25f) to bodyRing(1.00f, 0.13f, 0.48f, 0.69f, 0.94f),
                (-hl * 0.68f) to bodyRing(1.07f, 0.14f, 0.52f, 0.72f, 0.99f), // iconic wide rear track hips
                (-hl * 0.94f) to bodyRing(0.96f, 0.17f, 0.49f, 0.66f, 0.90f),
                (-hl * 1.00f) to bodyRing(0.86f, 0.20f, 0.44f, 0.60f, 0.82f)
            )
            CarBodyStyle.SUPERCAR -> listOf(
                (hl * 1.00f) to bodyRing(0.85f, 0.11f, 0.27f, 0.38f, 0.80f), // low wedge nose
                (hl * 0.74f) to bodyRing(0.99f, 0.11f, 0.38f, 0.54f, 0.92f),
                (hl * 0.32f) to bodyRing(0.98f, 0.11f, 0.42f, 0.61f, 0.92f),
                (-hl * 0.20f) to bodyRing(1.03f, 0.11f, 0.46f, 0.65f, 0.96f), // side intake flanks
                (-hl * 0.66f) to bodyRing(1.06f, 0.12f, 0.48f, 0.66f, 0.98f),
                (-hl * 0.95f) to bodyRing(0.98f, 0.16f, 0.46f, 0.63f, 0.92f),
                (-hl * 1.00f) to bodyRing(0.92f, 0.19f, 0.42f, 0.58f, 0.88f)
            )
            CarBodyStyle.HYPERCAR -> listOf(
                (hl * 1.00f) to bodyRing(0.86f, 0.10f, 0.25f, 0.36f, 0.78f),
                (hl * 0.76f) to bodyRing(1.03f, 0.10f, 0.38f, 0.53f, 0.92f), // front aero wheel pods
                (hl * 0.32f) to bodyRing(0.94f, 0.10f, 0.38f, 0.55f, 0.86f), // sculpted aero waist
                (-hl * 0.22f) to bodyRing(1.02f, 0.10f, 0.42f, 0.59f, 0.94f),
                (-hl * 0.70f) to bodyRing(1.07f, 0.11f, 0.45f, 0.62f, 0.98f),
                (-hl * 0.95f) to bodyRing(1.00f, 0.15f, 0.44f, 0.60f, 0.92f),
                (-hl * 1.00f) to bodyRing(0.94f, 0.18f, 0.40f, 0.55f, 0.86f)
            )
        }
        mb.addLoftedProfile(stations, closeCaps = true)

        // Car-specific sculpted hood features
        if (style == CarBodyStyle.MUSCLE) {
            // Raised muscular V8 power-dome hood scoop
            mb.addBox(0f, dim.bodyTopY + 0.035f, hl * 0.44f, hw * 0.28f, 0.045f, hl * 0.28f, MAT_BODY_PAINT)
            mb.addBox(0f, dim.bodyTopY + 0.04f, hl * 0.17f, hw * 0.22f, 0.025f, 0.04f, MAT_CARBON_RUBBER)
        } else if (style == CarBodyStyle.HYPERCAR) {
            // Le Mans dorsal shark-fin spine along engine cover
            mb.addBox(0f, dim.bodyTopY + 0.17f, -hl * 0.56f, 0.03f, 0.16f, hl * 0.34f, MAT_CARBON_RUBBER)
        }

        // Smooth curved Tinted Glass Cabin Canopy (varying per car class!)
        fun cabinRing(wf: Float, baseY: Float, topY: Float): List<Pair<Float, Float>> {
            val wBase = hw * wf * 0.80f
            val wMid = hw * wf * 0.72f
            val wTop = hw * wf * 0.56f
            return listOf(
                -wBase to baseY,
                wBase to baseY,
                wMid to (baseY + topY) * 0.55f,
                wTop to topY * 0.98f,
                0f to topY,
                -wTop to topY * 0.98f,
                -wMid to (baseY + topY) * 0.55f
            )
        }

        val cabinStations = when (style) {
            CarBodyStyle.HATCH -> listOf(
                (hl * 0.34f) to cabinRing(0.94f, dim.bodyTopY - 0.04f, dim.bodyTopY + 0.04f),
                (hl * 0.12f) to cabinRing(0.96f, dim.bodyTopY - 0.02f, dim.roofY),
                (-hl * 0.52f) to cabinRing(0.96f, dim.bodyTopY - 0.02f, dim.roofY - 0.02f),
                (-hl * 0.86f) to cabinRing(0.90f, dim.bodyTopY - 0.02f, dim.bodyTopY + 0.06f)
            )
            CarBodyStyle.SUPERCAR, CarBodyStyle.HYPERCAR -> listOf(
                (hl * 0.46f) to cabinRing(0.86f, dim.bodyTopY - 0.03f, dim.bodyTopY + 0.03f),
                (hl * 0.18f) to cabinRing(0.90f, dim.bodyTopY - 0.02f, dim.roofY),
                (-hl * 0.22f) to cabinRing(0.86f, dim.bodyTopY - 0.02f, dim.roofY - 0.03f),
                (-hl * 0.64f) to cabinRing(0.74f, dim.bodyTopY - 0.02f, dim.bodyTopY + 0.03f)
            )
            else -> listOf(
                (hl * 0.28f) to cabinRing(0.92f, dim.bodyTopY - 0.03f, dim.bodyTopY + 0.04f),
                (hl * 0.04f) to cabinRing(0.94f, dim.bodyTopY - 0.02f, dim.roofY),
                (-hl * 0.36f) to cabinRing(0.92f, dim.bodyTopY - 0.02f, dim.roofY - 0.04f),
                (-hl * 0.78f) to cabinRing(0.86f, dim.bodyTopY - 0.02f, dim.bodyTopY + 0.03f)
            )
        }
        mb.addLoftedProfile(
            stations = cabinStations,
            matIdsPerRingEdge = { r, i ->
                // Painted roof crown on center stations (top edges 3,4,5), dark tinted glass on windshield & side windows
                if ((r == 1 || r == 2) && (i in 3..5) && style != CarBodyStyle.HYPERCAR) MAT_BODY_PAINT else MAT_GLASS
            },
            closeCaps = true
        )

        // Flared 3D Wheel Arch Fender Flares (4 corners)
        for (wz in listOf(dim.wheelBaseFrontZ, dim.wheelBaseRearZ)) {
            for (side in listOf(-1f, 1f)) {
                addWheelArchFlare(mb, side * (hw * 0.93f), dim.wheelRadius + 0.02f, wz, dim.wheelRadius + 0.08f, side)
            }
        }

        // Aerodynamic Side Mirrors (left + right)
        val mirrorZ = if (style == CarBodyStyle.SUPERCAR || style == CarBodyStyle.HYPERCAR) hl * 0.30f else hl * 0.18f
        val mirrorY = dim.bodyTopY + 0.05f
        for (side in listOf(-1f, 1f)) {
            mb.addBox(side * (hw * 0.98f), mirrorY, mirrorZ, 0.06f, 0.03f, 0.04f, MAT_CARBON_RUBBER)
            mb.addBox(side * (hw * 1.07f), mirrorY + 0.02f, mirrorZ - 0.02f, 0.09f, 0.045f, 0.065f, MAT_BODY_PAINT)
        }

        // Carbon Front Aero Splitter & Side Skirts
        mb.addBox(0f, 0.11f, hl * 0.97f, hw * 0.90f, 0.025f, 0.14f, MAT_CARBON_RUBBER)
        for (side in listOf(-1f, 1f)) {
            mb.addBox(side * hw * 0.94f, 0.13f, 0f, 0.04f, 0.025f, hl * 0.56f, MAT_CARBON_RUBBER)
        }

        // Front Chrome / Carbon Grille & Recessed Headlights
        mb.addBox(0f, 0.30f, hl * 1.005f, hw * 0.44f, 0.09f, 0.025f, MAT_CARBON_RUBBER)
        mb.addBox(0f, 0.35f, hl * 1.015f, hw * 0.42f, 0.015f, 0.015f, MAT_CHROME)
        for (side in listOf(-1f, 1f)) {
            mb.addBox(side * hw * 0.65f, 0.41f, hl * 0.995f, hw * 0.18f, 0.045f, 0.04f, MAT_HEADLIGHT)
        }

        // Rear Carbon Diffuser + Vertical Aero Fins + Chrome Exhaust Tips + License Plate
        mb.addBox(0f, 0.17f, -hl * 0.99f, hw * 0.62f, 0.075f, 0.05f, MAT_CARBON_RUBBER)
        for (finX in listOf(-0.32f, -0.11f, 0.11f, 0.32f)) {
            mb.addBox(hw * finX, 0.16f, -hl * 1.01f, 0.015f, 0.065f, 0.05f, MAT_CARBON_RUBBER)
        }
        // Exhaust tips (center twin on Track Coupe/Hypercar, wide quad on GT/Muscle/Supercar)
        val exhaustOffsets = when (style) {
            CarBodyStyle.TRACK_COUPE, CarBodyStyle.HYPERCAR -> listOf(-0.14f, 0.14f)
            CarBodyStyle.HATCH -> listOf(-0.48f, 0.48f)
            else -> listOf(-0.62f, -0.48f, 0.48f, 0.62f)
        }
        for (ex in exhaustOffsets) {
            mb.addBox(hw * ex, 0.19f, -hl * 1.02f, 0.048f, 0.036f, 0.04f, MAT_CHROME)
        }

        // Signature Taillights (full-width lightbar for Supercar/Hypercar, dual blades for others)
        val tailY = dim.bodyTopY * 0.72f
        if (style == CarBodyStyle.HYPERCAR || style == CarBodyStyle.TRACK_COUPE) {
            mb.addBox(0f, tailY, -hl * 1.005f, hw * 0.78f, 0.032f, 0.028f, MAT_TAILLIGHT)
        } else {
            for (side in listOf(-1f, 1f)) {
                mb.addBox(side * hw * 0.64f, tailY, -hl * 1.005f, hw * 0.22f, 0.048f, 0.03f, MAT_TAILLIGHT)
            }
        }

        return mb.buildCpuMesh()
    }

    private fun addWheelArchFlare(
        mb: MeshBuilder,
        edgeX: Float,
        centerY: Float,
        centerZ: Float,
        archRadius: Float,
        sideSign: Float
    ) {
        val segs = 7
        val flareW = 0.065f * sideSign
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * (i.toFloat() / segs)
            val a1 = PI.toFloat() * ((i + 1).toFloat() / segs)
            val z0 = centerZ + cos(a0) * archRadius
            val y0 = centerY + sin(a0) * archRadius * 0.85f
            val z1 = centerZ + cos(a1) * archRadius
            val y1 = centerY + sin(a1) * archRadius * 0.85f
            val v0 = mb.addVertex(edgeX, y0, z0, sideSign, 0.4f, 0f, 0f, 0f, MAT_CARBON_RUBBER)
            val v1 = mb.addVertex(edgeX, y1, z1, sideSign, 0.4f, 0f, 1f, 0f, MAT_CARBON_RUBBER)
            val v2 = mb.addVertex(edgeX + flareW, y1 * 0.96f, z1 * 0.995f, sideSign, 0.5f, 0f, 1f, 1f, MAT_BODY_PAINT)
            val v3 = mb.addVertex(edgeX + flareW, y0 * 0.96f, z0 * 0.995f, sideSign, 0.5f, 0f, 0f, 1f, MAT_BODY_PAINT)
            if (sideSign > 0f) mb.addQuad(v0, v1, v2, v3) else mb.addQuad(v3, v2, v1, v0)
        }
    }

    /**
     * Builds the 4 interchangeable rear spoiler styles centered at origin (offset on placement).
     */
    fun buildSpoilerMesh(spoiler: SpoilerStyle, halfWidth: Float): CpuMesh {
        val mb = MeshBuilder(160)
        when (spoiler) {
            SpoilerStyle.STOCK -> {
                mb.addBox(0f, 0.015f, 0f, halfWidth * 0.68f, 0.018f, 0.06f, MAT_BODY_PAINT)
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addBox(0f, 0.045f, -0.02f, halfWidth * 0.78f, 0.045f, 0.08f, MAT_BODY_PAINT)
            }
            SpoilerStyle.CARBON_GT -> {
                // Dual uprights + sculpted wing blade + side endplates
                for (side in listOf(-1f, 1f)) {
                    mb.addBox(side * halfWidth * 0.36f, 0.11f, 0.0f, 0.025f, 0.11f, 0.07f, MAT_CARBON_RUBBER)
                    mb.addBox(side * halfWidth * 0.88f, 0.22f, -0.02f, 0.018f, 0.07f, 0.14f, MAT_BODY_PAINT)
                }
                mb.addBox(0f, 0.22f, -0.02f, halfWidth * 0.88f, 0.022f, 0.12f, MAT_CARBON_RUBBER)
            }
            SpoilerStyle.DUAL_AERO -> {
                for (side in listOf(-1f, 1f)) {
                    mb.addBox(side * halfWidth * 0.40f, 0.14f, 0.0f, 0.028f, 0.14f, 0.08f, MAT_CARBON_RUBBER)
                    mb.addBox(side * halfWidth * 0.94f, 0.24f, -0.03f, 0.02f, 0.10f, 0.16f, MAT_BODY_PAINT)
                }
                mb.addBox(0f, 0.20f, 0.0f, halfWidth * 0.90f, 0.02f, 0.10f, MAT_BODY_PAINT)
                mb.addBox(0f, 0.28f, -0.04f, halfWidth * 0.94f, 0.022f, 0.12f, MAT_CARBON_RUBBER)
            }
        }
        return mb.buildCpuMesh()
    }

    /**
     * Builds a single detailed rotating wheel centered at (0, 0, 0) with radius 1.0 (scaled at draw),
     * complete with grooved rubber tire treads, alloy rim dish, spokes for [rimStyle], brake disc & red caliper.
     */
    fun buildWheelMesh(rimStyle: RimStyle, rightSide: Boolean): CpuMesh {
        val mb = MeshBuilder(500)
        val tireR = 1.0f
        val rimR = 0.66f
        val halfT = 0.40f
        val segs = 20
        val outSign = if (rightSide) 1f else -1f

        // 1. Rubber tire tread band (with periodic grooved tread ribs)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val y0 = sin(a0); val z0 = cos(a0)
            val y1 = sin(a1); val z1 = cos(a1)
            val treadScale = if (i % 2 == 0) 1.0f else 0.975f

            val v0 = mb.addVertex(-halfT, y0 * tireR * treadScale, z0 * tireR * treadScale, 0f, y0, z0, 0f, i.toFloat() / segs, MAT_CARBON_RUBBER)
            val v1 = mb.addVertex(halfT, y0 * tireR * treadScale, z0 * tireR * treadScale, 0f, y0, z0, 1f, i.toFloat() / segs, MAT_CARBON_RUBBER)
            val v2 = mb.addVertex(halfT, y1 * tireR * treadScale, z1 * tireR * treadScale, 0f, y1, z1, 1f, (i + 1f) / segs, MAT_CARBON_RUBBER)
            val v3 = mb.addVertex(-halfT, y1 * tireR * treadScale, z1 * tireR * treadScale, 0f, y1, z1, 0f, (i + 1f) / segs, MAT_CARBON_RUBBER)
            mb.addQuad(v0, v1, v2, v3)

            // Sidewalls (outer + inner)
            for (side in listOf(-1f, 1f)) {
                val x = side * halfT
                val o0 = mb.addVertex(x, y0 * tireR, z0 * tireR, side, 0f, 0f, 0f, 0f, MAT_CARBON_RUBBER)
                val o1 = mb.addVertex(x, y1 * tireR, z1 * tireR, side, 0f, 0f, 1f, 0f, MAT_CARBON_RUBBER)
                val r1 = mb.addVertex(x, y1 * rimR, z1 * rimR, side, 0f, 0f, 1f, 1f, MAT_CARBON_RUBBER)
                val r0 = mb.addVertex(x, y0 * rimR, z0 * rimR, side, 0f, 0f, 0f, 1f, MAT_CARBON_RUBBER)
                if (side > 0f) mb.addQuad(o0, o1, r1, r0) else mb.addQuad(r0, r1, o1, o0)
            }
        }

        // 2. Inner brake rotor disc + center hub
        val discX = outSign * (halfT * 0.45f)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val c = mb.addVertex(discX, 0f, 0f, outSign, 0f, 0f, 0.5f, 0.5f, MAT_CHROME)
            val p0 = mb.addVertex(discX, sin(a0) * rimR * 0.85f, cos(a0) * rimR * 0.85f, outSign, 0f, 0f, 0f, 0f, MAT_CARBON_RUBBER)
            val p1 = mb.addVertex(discX, sin(a1) * rimR * 0.85f, cos(a1) * rimR * 0.85f, outSign, 0f, 0f, 1f, 0f, MAT_CARBON_RUBBER)
            if (outSign > 0f) mb.addTriangle(c, p0, p1) else mb.addTriangle(c, p1, p0)
        }

        // Red performance brake caliper visible inside rim
        mb.addBox(outSign * (halfT * 0.60f), 0.24f, 0.30f, 0.08f, 0.18f, 0.12f, MAT_ACCENT_CALIPER)

        // 3. Rim Outer Lip & Multi-Spoke Alloy Pattern
        val spokeFaceX = outSign * (halfT * 0.92f)
        val spokeMat = MAT_CHROME
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val lipOuter = rimR * 1.02f
            val lipInner = rimR * 0.88f
            val l0 = mb.addVertex(spokeFaceX, sin(a0) * lipOuter, cos(a0) * lipOuter, outSign, 0f, 0f, 0f, 0f, spokeMat)
            val l1 = mb.addVertex(spokeFaceX, sin(a1) * lipOuter, cos(a1) * lipOuter, outSign, 0f, 0f, 1f, 0f, spokeMat)
            val l2 = mb.addVertex(spokeFaceX, sin(a1) * lipInner, cos(a1) * lipInner, outSign, 0f, 0f, 1f, 1f, spokeMat)
            val l3 = mb.addVertex(spokeFaceX, sin(a0) * lipInner, cos(a0) * lipInner, outSign, 0f, 0f, 0f, 1f, spokeMat)
            if (outSign > 0f) mb.addQuad(l0, l1, l2, l3) else mb.addQuad(l3, l2, l1, l0)
        }

        // Spokes rotated evenly around wheel face
        val spokeCount = rimStyle.spokeCount
        val spokeHalfThick = if (spokeCount >= 8) 0.048f else 0.072f
        for (s in 0 until spokeCount) {
            val ang = (s.toFloat() / spokeCount) * 2f * PI.toFloat()
            val dy = sin(ang)
            val dz = cos(ang)
            val py = -dz * spokeHalfThick
            val pz = dy * spokeHalfThick
            val rEnd = rimR * 0.90f
            val rStart = 0.14f

            val a = mb.addVertex(spokeFaceX, dy * rStart - py, dz * rStart - pz, outSign, 0f, 0f, 0f, 0f, spokeMat)
            val b = mb.addVertex(spokeFaceX, dy * rStart + py, dz * rStart + pz, outSign, 0f, 0f, 1f, 0f, spokeMat)
            val c = mb.addVertex(spokeFaceX, dy * rEnd + py * 0.7f, dz * rEnd + pz * 0.7f, outSign, 0f, 0f, 1f, 1f, spokeMat)
            val d = mb.addVertex(spokeFaceX, dy * rEnd - py * 0.7f, dz * rEnd - pz * 0.7f, outSign, 0f, 0f, 0f, 1f, spokeMat)
            if (outSign > 0f) mb.addQuad(a, b, c, d) else mb.addQuad(d, c, b, a)
        }
        // Center lug cap
        mb.addBox(spokeFaceX, 0f, 0f, 0.04f, 0.15f, 0.15f, spokeMat)

        return mb.buildCpuMesh()
    }

    /**
     * Builds distinct 3D traffic vehicles (Sedan, Taxi, Coupe, SUV, Truck, Van).
     */
    fun buildTrafficMesh(kind: TrafficKind, lodLow: Boolean = false): CpuMesh {
        val mb = MeshBuilder(if (lodLow) 240 else 650)
        when (kind) {
            TrafficKind.TRUCK -> {
                // Tall Commercial Box Truck: cab + tall cargo container + 4 dual tires + red tail lights
                mb.addBox(0f, 0.80f, 1.55f, 0.95f, 0.62f, 0.78f, MAT_BODY_PAINT) // cab
                mb.addBox(0f, 1.10f, 2.32f, 0.84f, 0.28f, 0.04f, MAT_GLASS)     // windshield
                mb.addBox(0f, 1.48f, -0.78f, 1.08f, 1.15f, 1.78f, MAT_BODY_PAINT) // cargo box
                mb.addBox(0f, 0.36f, -2.57f, 1.02f, 0.12f, 0.05f, MAT_CHROME)     // rear bumper
                for (side in listOf(-1f, 1f)) {
                    mb.addBox(side * 0.85f, 0.56f, -2.58f, 0.14f, 0.10f, 0.04f, MAT_TAILLIGHT)
                    mb.addBox(side * 0.92f, 0.36f, 1.55f, 0.15f, 0.36f, 0.36f, MAT_CARBON_RUBBER)
                    mb.addBox(side * 0.96f, 0.36f, -1.65f, 0.18f, 0.38f, 0.38f, MAT_CARBON_RUBBER)
                }
            }
            TrafficKind.VAN -> {
                // Smooth tall modern delivery / passenger van
                val stations = listOf(
                    2.15f to listOf(-0.82f to 0.18f, 0.82f to 0.18f, 0.94f to 0.62f, 0.80f to 1.04f, -0.80f to 1.04f, -0.94f to 0.62f),
                    1.45f to listOf(-0.92f to 0.18f, 0.92f to 0.18f, 1.00f to 0.85f, 0.86f to 1.66f, -0.86f to 1.66f, -1.00f to 0.85f),
                    -2.10f to listOf(-0.92f to 0.18f, 0.92f to 0.18f, 0.98f to 0.92f, 0.86f to 1.68f, -0.86f to 1.68f, -0.98f to 0.92f),
                    -2.22f to listOf(-0.84f to 0.22f, 0.84f to 0.22f, 0.92f to 0.85f, 0.80f to 1.56f, -0.80f to 1.56f, -0.92f to 0.85f)
                )
                mb.addLoftedProfile(stations, closeCaps = true)
                mb.addBox(0f, 1.24f, -2.23f, 0.72f, 0.22f, 0.03f, MAT_GLASS)
                for (side in listOf(-1f, 1f)) {
                    mb.addBox(side * 0.72f, 0.68f, -2.23f, 0.14f, 0.14f, 0.03f, MAT_TAILLIGHT)
                    mb.addBox(side * 0.88f, 0.32f, 1.38f, 0.14f, 0.32f, 0.32f, MAT_CARBON_RUBBER)
                    mb.addBox(side * 0.88f, 0.32f, -1.36f, 0.14f, 0.32f, 0.32f, MAT_CARBON_RUBBER)
                }
            }
            TrafficKind.SUV -> {
                // Wide, muscular SUV with long wagon roofline + roof rails
                val stations = listOf(
                    2.20f to listOf(-0.84f to 0.20f, 0.84f to 0.20f, 0.95f to 0.56f, 0.88f to 0.86f, -0.88f to 0.86f, -0.95f to 0.56f),
                    1.20f to listOf(-0.92f to 0.20f, 0.92f to 0.20f, 1.00f to 0.68f, 0.94f to 0.94f, -0.94f to 0.94f, -1.00f to 0.68f),
                    -2.08f to listOf(-0.92f to 0.20f, 0.92f to 0.20f, 0.98f to 0.70f, 0.92f to 0.94f, -0.92f to 0.94f, -0.98f to 0.70f),
                    -2.20f to listOf(-0.84f to 0.24f, 0.84f to 0.24f, 0.92f to 0.66f, 0.86f to 0.88f, -0.86f to 0.88f, -0.92f to 0.66f)
                )
                mb.addLoftedProfile(stations, closeCaps = true)
                val cabin = listOf(
                    0.92f to listOf(-0.82f to 0.92f, 0.82f to 0.92f, 0.68f to 1.48f, -0.68f to 1.48f),
                    0.20f to listOf(-0.84f to 0.92f, 0.84f to 0.92f, 0.72f to 1.54f, -0.72f to 1.54f),
                    -1.75f to listOf(-0.82f to 0.92f, 0.82f to 0.92f, 0.70f to 1.50f, -0.70f to 1.50f),
                    -2.06f to listOf(-0.76f to 0.88f, 0.76f to 0.88f, 0.64f to 1.38f, -0.64f to 1.38f)
                )
                mb.addLoftedProfile(cabin, matIdsPerRingEdge = { r, i -> if ((r == 1 || r == 2) && i == 2) MAT_BODY_PAINT else MAT_GLASS }, closeCaps = true)
                for (side in listOf(-1f, 1f)) {
                    mb.addBox(side * 0.66f, 0.70f, -2.21f, 0.18f, 0.06f, 0.03f, MAT_TAILLIGHT)
                    mb.addBox(side * 0.88f, 0.35f, 1.38f, 0.14f, 0.35f, 0.35f, MAT_CARBON_RUBBER)
                    mb.addBox(side * 0.88f, 0.35f, -1.36f, 0.14f, 0.35f, 0.35f, MAT_CARBON_RUBBER)
                }
            }
            TrafficKind.SEDAN, TrafficKind.TAXI, TrafficKind.COUPE -> {
                val isCoupe = kind == TrafficKind.COUPE
                val roofY = if (isCoupe) 1.18f else 1.28f
                val stations = listOf(
                    2.15f to listOf(-0.78f to 0.16f, 0.78f to 0.16f, 0.89f to 0.44f, 0.78f to 0.62f, -0.78f to 0.62f, -0.89f to 0.44f),
                    1.15f to listOf(-0.88f to 0.16f, 0.88f to 0.16f, 0.94f to 0.56f, 0.86f to 0.72f, -0.86f to 0.72f, -0.94f to 0.56f),
                    -1.45f to listOf(-0.88f to 0.16f, 0.88f to 0.16f, 0.94f to 0.58f, 0.86f to 0.74f, -0.86f to 0.74f, -0.94f to 0.58f),
                    -2.18f to listOf(-0.80f to 0.20f, 0.80f to 0.20f, 0.88f to 0.52f, 0.80f to 0.68f, -0.80f to 0.68f, -0.88f to 0.52f)
                )
                mb.addLoftedProfile(stations, closeCaps = true)
                val cabin = listOf(
                    0.75f to listOf(-0.76f to 0.70f, 0.76f to 0.70f, 0.60f to 0.78f, -0.60f to 0.78f),
                    0.12f to listOf(-0.78f to 0.70f, 0.78f to 0.70f, 0.64f to roofY, -0.64f to roofY),
                    -0.90f to listOf(-0.78f to 0.70f, 0.78f to 0.70f, 0.62f to roofY - 0.03f, -0.62f to roofY - 0.03f),
                    -1.65f to listOf(-0.74f to 0.70f, 0.74f to 0.70f, 0.58f to 0.76f, -0.58f to 0.76f)
                )
                mb.addLoftedProfile(cabin, matIdsPerRingEdge = { r, i -> if ((r == 1 || r == 2) && i == 2) MAT_BODY_PAINT else MAT_GLASS }, closeCaps = true)
                if (kind == TrafficKind.TAXI) {
                    mb.addBox(0f, roofY + 0.055f, -0.22f, 0.20f, 0.055f, 0.10f, MAT_HEADLIGHT)
                }
                for (side in listOf(-1f, 1f)) {
                    mb.addBox(side * 0.62f, 0.56f, -2.19f, 0.19f, 0.05f, 0.03f, MAT_TAILLIGHT)
                    if (!lodLow) {
                        mb.addBox(side * 0.90f, 0.72f, 0.45f, 0.07f, 0.04f, 0.05f, MAT_BODY_PAINT)
                    }
                    mb.addBox(side * 0.82f, 0.31f, 1.32f, 0.12f, 0.31f, 0.31f, MAT_CARBON_RUBBER)
                    mb.addBox(side * 0.82f, 0.31f, -1.32f, 0.12f, 0.31f, 0.31f, MAT_CARBON_RUBBER)
                }
            }
        }
        return mb.buildCpuMesh()
    }

    /**
     * Builds the 3D interior dashboard & A-pillars for Cockpit Camera View.
     */
    fun buildCockpitDashboardMesh(): CpuMesh {
        val mb = MeshBuilder(300)
        // Curved dashboard cowl across front of cabin
        mb.addBox(0f, 0.72f, 0.65f, 0.88f, 0.16f, 0.32f, MAT_CARBON_RUBBER)
        // Gauge cluster visor hood
        mb.addBox(-0.34f, 0.89f, 0.56f, 0.25f, 0.07f, 0.14f, MAT_CARBON_RUBBER)
        // Center infotainment trim & carbon air vents
        mb.addBox(0.18f, 0.82f, 0.52f, 0.24f, 0.05f, 0.04f, MAT_CHROME)
        // Left & right A-pillars framing windshield
        mb.addBox(-0.82f, 1.08f, 0.72f, 0.04f, 0.36f, 0.08f, MAT_CARBON_RUBBER)
        mb.addBox(0.82f, 1.08f, 0.72f, 0.04f, 0.36f, 0.08f, MAT_CARBON_RUBBER)
        // Roof header visor strip
        mb.addBox(0f, 1.42f, 0.56f, 0.86f, 0.05f, 0.22f, MAT_CARBON_RUBBER)
        return mb.buildCpuMesh()
    }

    /**
     * Builds an animated 3D steering wheel for Cockpit View (centered at origin, rotates around Z).
     */
    fun buildCockpitSteeringWheelMesh(): CpuMesh {
        val mb = MeshBuilder(320)
        val segs = 24
        val R = 0.20f
        val rTube = 0.024f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val isTopCenterStripe = i in 5..6
            val mat = if (isTopCenterStripe) MAT_ACCENT_CALIPER else MAT_CARBON_RUBBER
            val c0x = cos(a0) * R; val c0y = sin(a0) * R
            val c1x = cos(a1) * R; val c1y = sin(a1) * R
            // Octagonal ring tube section
            val ringPts = 6
            for (j in 0 until ringPts) {
                val b0 = (j.toFloat() / ringPts) * 2f * PI.toFloat()
                val b1 = ((j + 1).toFloat() / ringPts) * 2f * PI.toFloat()
                val nx0 = cos(a0) * cos(b0); val ny0 = sin(a0) * cos(b0); val nz0 = sin(b0)
                val nx1 = cos(a0) * cos(b1); val ny1 = sin(a0) * cos(b1); val nz1 = sin(b1)
                val v0 = mb.addVertex(c0x + nx0 * rTube, c0y + ny0 * rTube, nz0 * rTube, nx0, ny0, nz0, 0f, 0f, mat)
                val v1 = mb.addVertex(c1x + cos(a1) * cos(b0) * rTube, c1y + sin(a1) * cos(b0) * rTube, nz0 * rTube, cos(a1) * cos(b0), sin(a1) * cos(b0), nz0, 1f, 0f, mat)
                val v2 = mb.addVertex(c1x + cos(a1) * cos(b1) * rTube, c1y + sin(a1) * cos(b1) * rTube, nz1 * rTube, cos(a1) * cos(b1), sin(a1) * cos(b1), nz1, 1f, 1f, mat)
                val v3 = mb.addVertex(c0x + nx1 * rTube, c0y + ny1 * rTube, nz1 * rTube, nx1, ny1, nz1, 0f, 1f, mat)
                mb.addQuad(v0, v1, v2, v3)
            }
        }
        // Brushed aluminum 3 spokes + central hub
        mb.addBox(0f, -0.01f, -0.01f, 0.18f, 0.025f, 0.015f, MAT_CHROME)
        mb.addBox(0f, -0.10f, -0.01f, 0.028f, 0.09f, 0.015f, MAT_CHROME)
        mb.addBox(0f, 0f, 0.005f, 0.065f, 0.065f, 0.022f, MAT_CARBON_RUBBER)
        return mb.buildCpuMesh()
    }
}
