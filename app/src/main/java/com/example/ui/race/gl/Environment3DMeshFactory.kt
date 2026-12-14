package com.example.ui.race.gl

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates pooled 3D geometry for roadside environment props (palm trees, pine trees,
 * street lights, guardrails, signs, boulders, bushes), distant horizon mountains,
 * 3D pickups (coins, faceted gems, nitro canisters), crash debris shards, and light beams.
 */
object Environment3DMeshFactory {

    fun buildPalmTreeMesh(): CpuMesh {
        val mb = MeshBuilder(280)
        // Curved segmented trunk (matId = MAT_CARBON_RUBBER tinted brown via uniform)
        val segs = 6
        val rBase = 0.24f
        val rTop = 0.12f
        val height = 7.4f
        val sides = 6
        val rings = Array(segs + 1) { s ->
            val t = s.toFloat() / segs
            val cx = sin(t * 1.4f) * 0.45f
            val cy = t * height
            val r = rBase + (rTop - rBase) * t
            IntArray(sides) { k ->
                val ang = (k.toFloat() / sides) * 2f * PI.toFloat()
                mb.addVertex(cx + cos(ang) * r, cy, sin(ang) * r, cos(ang), 0.1f, sin(ang), 0f, t, MAT_CARBON_RUBBER)
            }
        }
        for (s in 0 until segs) {
            for (k in 0 until sides) {
                val kn = (k + 1) % sides
                mb.addQuad(rings[s][k], rings[s][kn], rings[s + 1][kn], rings[s + 1][k])
            }
        }
        // Layered drooping 3D palm fronds (matId = MAT_BODY_PAINT tinted foliage green)
        val topX = sin(1.4f) * 0.45f
        val topY = height
        val frondCount = 7
        for (f in 0 until frondCount) {
            val yaw = (f.toFloat() / frondCount) * 2f * PI.toFloat()
            val dirX = cos(yaw)
            val dirZ = sin(yaw)
            val perpX = -dirZ * 0.48f
            val perpZ = dirX * 0.48f

            val a0 = mb.addVertex(topX - perpX * 0.2f, topY, -perpZ * 0.2f, 0f, 1f, 0f, 0f, 0f, MAT_BODY_PAINT)
            val a1 = mb.addVertex(topX + perpX * 0.2f, topY, perpZ * 0.2f, 0f, 1f, 0f, 1f, 0f, MAT_BODY_PAINT)
            val b0 = mb.addVertex(topX + dirX * 1.4f - perpX, topY + 0.45f, dirZ * 1.4f - perpZ, dirX * 0.2f, 0.95f, dirZ * 0.2f, 0f, 0.5f, MAT_BODY_PAINT)
            val b1 = mb.addVertex(topX + dirX * 1.4f + perpX, topY + 0.45f, dirZ * 1.4f + perpZ, dirX * 0.2f, 0.95f, dirZ * 0.2f, 1f, 0.5f, MAT_BODY_PAINT)
            val tip = mb.addVertex(topX + dirX * 2.75f, topY - 0.55f, dirZ * 2.75f, dirX * 0.5f, 0.7f, dirZ * 0.5f, 0.5f, 1f, MAT_BODY_PAINT)

            mb.addQuad(a0, a1, b1, b0)
            mb.addTriangle(b0, b1, tip)
        }
        return mb.buildCpuMesh()
    }

    fun buildPineTreeMesh(): CpuMesh {
        val mb = MeshBuilder(240)
        // Trunk
        mb.addBox(0f, 1.1f, 0f, 0.22f, 1.1f, 0.22f, MAT_CARBON_RUBBER)
        // 3 stacked evergreen cones
        val sides = 7
        for (tier in 0..2) {
            val baseY = 1.6f + tier * 1.6f
            val tipY = baseY + 2.8f - tier * 0.3f
            val r = 1.75f - tier * 0.35f
            val apex = mb.addVertex(0f, tipY, 0f, 0f, 1f, 0f, 0.5f, 1f, MAT_BODY_PAINT)
            val basePts = IntArray(sides) { k ->
                val ang = (k.toFloat() / sides) * 2f * PI.toFloat()
                mb.addVertex(cos(ang) * r, baseY, sin(ang) * r, cos(ang), 0.45f, sin(ang), k.toFloat() / sides, 0f, MAT_BODY_PAINT)
            }
            for (k in 0 until sides) {
                mb.addTriangle(basePts[k], basePts[(k + 1) % sides], apex)
            }
        }
        return mb.buildCpuMesh()
    }

    fun buildStreetLampMesh(): CpuMesh {
        val mb = MeshBuilder(140)
        // Tapered steel post
        mb.addBox(0f, 4.1f, 0f, 0.12f, 4.1f, 0.12f, MAT_CHROME)
        // Cantilever arm extending inward (+X)
        mb.addBox(1.1f, 8.1f, 0f, 1.15f, 0.08f, 0.08f, MAT_CHROME)
        // Lamp luminaire housing + glowing warm LED bulb
        mb.addBox(2.05f, 8.02f, 0f, 0.26f, 0.07f, 0.16f, MAT_CARBON_RUBBER)
        mb.addBox(2.05f, 7.93f, 0f, 0.20f, 0.04f, 0.12f, MAT_HEADLIGHT)
        return mb.buildCpuMesh()
    }

    fun buildRoadSignMesh(): CpuMesh {
        val mb = MeshBuilder(100)
        mb.addBox(0f, 1.6f, 0f, 0.07f, 1.6f, 0.07f, MAT_CHROME)
        mb.addBox(0f, 2.75f, 0.06f, 0.85f, 0.52f, 0.04f, MAT_BODY_PAINT)
        mb.addBox(0f, 2.75f, 0.105f, 0.72f, 0.08f, 0.01f, MAT_CHROME)
        mb.addBox(0f, 2.52f, 0.105f, 0.54f, 0.06f, 0.01f, MAT_CHROME)
        return mb.buildCpuMesh()
    }

    fun buildRockMesh(): CpuMesh {
        val mb = MeshBuilder(120)
        // Faceted angular roadside boulder
        val r = 0.95f
        val top = mb.addVertex(0.1f, 1.05f, -0.05f, 0.1f, 1f, 0f, 0.5f, 1f, MAT_BODY_PAINT)
        val sides = 6
        val ring = IntArray(sides) { k ->
            val ang = (k.toFloat() / sides) * 2f * PI.toFloat()
            val rad = r * if (k % 2 == 0) 1.05f else 0.82f
            mb.addVertex(cos(ang) * rad, 0.22f, sin(ang) * rad, cos(ang), 0.35f, sin(ang), 0f, 0f, MAT_BODY_PAINT)
        }
        val base = IntArray(sides) { k ->
            val ang = (k.toFloat() / sides) * 2f * PI.toFloat()
            val rad = r * 1.1f
            mb.addVertex(cos(ang) * rad, 0f, sin(ang) * rad, cos(ang), 0f, sin(ang), 0f, 0f, MAT_BODY_PAINT)
        }
        for (k in 0 until sides) {
            val kn = (k + 1) % sides
            mb.addTriangle(ring[k], ring[kn], top)
            mb.addQuad(base[k], base[kn], ring[kn], ring[k])
        }
        return mb.buildCpuMesh()
    }

    fun buildBushMesh(): CpuMesh {
        val mb = MeshBuilder(180)
        // Triple overlapping organic foliage pods
        fun addPod(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float) {
            val segs = 6
            val top = mb.addVertex(cx, cy + ry, cz, 0f, 1f, 0f, 0f, 1f, MAT_BODY_PAINT)
            val bot = mb.addVertex(cx, cy - ry * 0.4f, cz, 0f, -1f, 0f, 0f, 0f, MAT_BODY_PAINT)
            val mid = IntArray(segs) { k ->
                val a = (k.toFloat() / segs) * 2f * PI.toFloat()
                mb.addVertex(cx + cos(a) * rx, cy, cz + sin(a) * rz, cos(a), 0.25f, sin(a), 0f, 0.5f, MAT_BODY_PAINT)
            }
            for (k in 0 until segs) {
                val kn = (k + 1) % segs
                mb.addTriangle(mid[k], mid[kn], top)
                mb.addTriangle(mid[kn], mid[k], bot)
            }
        }
        addPod(0f, 0.55f, 0f, 0.85f, 0.65f, 0.85f)
        addPod(-0.55f, 0.40f, 0.25f, 0.62f, 0.48f, 0.62f)
        addPod(0.55f, 0.38f, -0.20f, 0.58f, 0.45f, 0.58f)
        return mb.buildCpuMesh()
    }

    fun buildGuardrailPostMesh(): CpuMesh {
        val mb = MeshBuilder(48)
        mb.addBox(0f, 0.45f, 0f, 0.08f, 0.45f, 0.08f, MAT_CHROME)
        return mb.buildCpuMesh()
    }

    fun buildHighwayGantryMesh(): CpuMesh {
        val mb = MeshBuilder(160)
        // Left & right truss columns + overhead beam + green direction board
        mb.addBox(-8.6f, 3.6f, 0f, 0.22f, 3.6f, 0.22f, MAT_CHROME)
        mb.addBox(8.6f, 3.6f, 0f, 0.22f, 3.6f, 0.22f, MAT_CHROME)
        mb.addBox(0f, 6.8f, 0f, 8.9f, 0.25f, 0.22f, MAT_CHROME)
        mb.addBox(0f, 6.85f, -0.18f, 4.6f, 1.15f, 0.08f, MAT_BODY_PAINT)
        mb.addBox(0f, 7.15f, -0.27f, 3.4f, 0.14f, 0.02f, MAT_HEADLIGHT)
        mb.addBox(0f, 6.65f, -0.27f, 2.5f, 0.12f, 0.02f, MAT_HEADLIGHT)
        return mb.buildCpuMesh()
    }

    fun buildCoinMesh(): CpuMesh {
        val mb = MeshBuilder(180)
        val segs = 16
        val r = 0.52f
        val ht = 0.08f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val x0 = cos(a0) * r; val y0 = sin(a0) * r
            val x1 = cos(a1) * r; val y1 = sin(a1) * r
            // Edge rim
            val e0 = mb.addVertex(x0, y0, -ht, cos(a0), sin(a0), 0f, 0f, 0f, MAT_CHROME)
            val e1 = mb.addVertex(x1, y1, -ht, cos(a1), sin(a1), 0f, 1f, 0f, MAT_CHROME)
            val e2 = mb.addVertex(x1, y1, ht, cos(a1), sin(a1), 0f, 1f, 1f, MAT_CHROME)
            val e3 = mb.addVertex(x0, y0, ht, cos(a0), sin(a0), 0f, 0f, 1f, MAT_CHROME)
            mb.addQuad(e0, e1, e2, e3)
            // Front & back embossed faces
            for (fz in listOf(-1f, 1f)) {
                val c = mb.addVertex(0f, 0f, fz * ht, 0f, 0f, fz, 0.5f, 0.5f, MAT_BODY_PAINT)
                val f0 = mb.addVertex(x0, y0, fz * ht, 0f, 0f, fz, 0f, 0f, MAT_BODY_PAINT)
                val f1 = mb.addVertex(x1, y1, fz * ht, 0f, 0f, fz, 1f, 0f, MAT_BODY_PAINT)
                if (fz > 0f) mb.addTriangle(c, f0, f1) else mb.addTriangle(c, f1, f0)
            }
        }
        return mb.buildCpuMesh()
    }

    fun buildGemMesh(): CpuMesh {
        val mb = MeshBuilder(120)
        // Multi-faceted brilliant-cut 3D crystal gem
        val facets = 8
        val rCrown = 0.52f
        val rTable = 0.30f
        val yTable = 0.48f
        val yCrown = 0.14f
        val yTip = -0.64f

        val topCenter = mb.addVertex(0f, yTable, 0f, 0f, 1f, 0f, 0.5f, 0.5f, MAT_CHROME)
        val botTip = mb.addVertex(0f, yTip, 0f, 0f, -1f, 0f, 0.5f, 0f, MAT_BODY_PAINT)

        for (i in 0 until facets) {
            val a0 = (i.toFloat() / facets) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / facets) * 2f * PI.toFloat()
            val t0 = mb.addVertex(cos(a0) * rTable, yTable, sin(a0) * rTable, cos(a0) * 0.3f, 0.95f, sin(a0) * 0.3f, 0f, 0f, MAT_CHROME)
            val t1 = mb.addVertex(cos(a1) * rTable, yTable, sin(a1) * rTable, cos(a1) * 0.3f, 0.95f, sin(a1) * 0.3f, 1f, 0f, MAT_CHROME)
            val c0 = mb.addVertex(cos(a0) * rCrown, yCrown, sin(a0) * rCrown, cos(a0), 0.35f, sin(a0), 0f, 1f, MAT_BODY_PAINT)
            val c1 = mb.addVertex(cos(a1) * rCrown, yCrown, sin(a1) * rCrown, cos(a1), 0.35f, sin(a1), 1f, 1f, MAT_BODY_PAINT)
            mb.addTriangle(topCenter, t1, t0)
            mb.addQuad(t0, t1, c1, c0)
            mb.addTriangle(c0, c1, botTip)
        }
        return mb.buildCpuMesh()
    }

    fun buildNitroCanisterMesh(): CpuMesh {
        val mb = MeshBuilder(140)
        val segs = 12
        val r = 0.32f
        val botY = -0.45f
        val topY = 0.38f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val x0 = cos(a0) * r; val z0 = sin(a0) * r
            val x1 = cos(a1) * r; val z1 = sin(a1) * r
            val b0 = mb.addVertex(x0, botY, z0, cos(a0), 0f, sin(a0), 0f, 0f, MAT_BODY_PAINT)
            val b1 = mb.addVertex(x1, botY, z1, cos(a1), 0f, sin(a1), 1f, 0f, MAT_BODY_PAINT)
            val t1 = mb.addVertex(x1, topY, z1, cos(a1), 0f, sin(a1), 1f, 1f, MAT_BODY_PAINT)
            val t0 = mb.addVertex(x0, topY, z0, cos(a0), 0f, sin(a0), 0f, 1f, MAT_BODY_PAINT)
            mb.addQuad(b0, b1, t1, t0)
        }
        mb.addBox(0f, topY + 0.12f, 0f, 0.14f, 0.12f, 0.14f, MAT_CHROME)
        return mb.buildCpuMesh()
    }

    fun buildDebrisShardMesh(): CpuMesh {
        val mb = MeshBuilder(40)
        mb.addBox(0f, 0f, 0f, 0.22f, 0.05f, 0.16f, MAT_BODY_PAINT)
        return mb.buildCpuMesh()
    }

    /**
     * Builds a jagged 3D horizon mountain ring arc in the distance behind the road.
     */
    fun buildMountainRangeMesh(): CpuMesh {
        val mb = MeshBuilder(160)
        val segs = 36
        val radius = 260f
        for (i in 0 until segs) {
            val t0 = (i.toFloat() / segs) * 2f * PI.toFloat()
            val t1 = ((i + 1).toFloat() / segs) * 2f * PI.toFloat()
            val h0 = 16f + 18f * abs(sin(t0 * 3.5f + 0.4f)) + 8f * cos(t0 * 7f)
            val h1 = 16f + 18f * abs(sin(t1 * 3.5f + 0.4f)) + 8f * cos(t1 * 7f)
            val x0 = sin(t0) * radius; val z0 = cos(t0) * radius
            val x1 = sin(t1) * radius; val z1 = cos(t1) * radius

            val b0 = mb.addVertex(x0, -8f, z0, -sin(t0), 0.35f, -cos(t0), 0f, 0f, MAT_BODY_PAINT)
            val b1 = mb.addVertex(x1, -8f, z1, -sin(t1), 0.35f, -cos(t1), 1f, 0f, MAT_BODY_PAINT)
            val p1 = mb.addVertex(x1, h1, z1, -sin(t1), 0.55f, -cos(t1), 1f, 1f, MAT_BODY_PAINT)
            val p0 = mb.addVertex(x0, h0, z0, -sin(t0), 0.55f, -cos(t0), 0f, 1f, MAT_BODY_PAINT)
            mb.addQuad(b0, b1, p1, p0)
        }
        return mb.buildCpuMesh()
    }

    /**
     * Unit quad in XY plane [-0.5..0.5] with normal +Z for billboards, clouds, particles, and lens flares.
     */
    fun buildUnitQuadMesh(): CpuMesh {
        val mb = MeshBuilder(8)
        val a = mb.addVertex(-0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 0f, MAT_BODY_PAINT)
        val b = mb.addVertex(0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 0f, MAT_BODY_PAINT)
        val c = mb.addVertex(0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 1f, MAT_BODY_PAINT)
        val d = mb.addVertex(-0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 1f, MAT_BODY_PAINT)
        mb.addQuad(a, b, c, d)
        return mb.buildCpuMesh()
    }

    /**
     * Headlight beam light cone lying slightly above the road surface extending +Z forward.
     */
    fun buildHeadlightConeMesh(): CpuMesh {
        val mb = MeshBuilder(16)
        val l0 = mb.addVertex(-0.55f, 0.04f, 0f, 0f, 1f, 0f, 0f, 0f, MAT_HEADLIGHT)
        val r0 = mb.addVertex(0.55f, 0.04f, 0f, 0f, 1f, 0f, 1f, 0f, MAT_HEADLIGHT)
        val r1 = mb.addVertex(2.90f, 0.06f, 24f, 0f, 1f, 0f, 1f, 1f, MAT_HEADLIGHT)
        val l1 = mb.addVertex(-2.90f, 0.06f, 24f, 0f, 1f, 0f, 0f, 1f, MAT_HEADLIGHT)
        mb.addQuad(l0, r0, r1, l1)
        return mb.buildCpuMesh()
    }
}
