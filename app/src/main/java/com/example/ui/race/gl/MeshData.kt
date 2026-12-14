package com.example.ui.race.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.sqrt

/**
 * Interleaved 3D vertex format:
 * pos(3) + normal(3) + uv(2) + matId(1) = 9 floats per vertex.
 */
const val VERTEX_STRIDE_FLOATS = 9
const val VERTEX_STRIDE_BYTES = VERTEX_STRIDE_FLOATS * 4

// Material IDs encoded into vertex attribute aMatId for single-draw PBR shading
const val MAT_BODY_PAINT = 0f
const val MAT_GLASS = 1f
const val MAT_CHROME = 2f
const val MAT_CARBON_RUBBER = 3f
const val MAT_HEADLIGHT = 4f
const val MAT_TAILLIGHT = 5f
const val MAT_ACCENT_CALIPER = 6f

class MeshBuilder(initialCapVerts: Int = 512) {
    private val vertices = ArrayList<Float>(initialCapVerts * VERTEX_STRIDE_FLOATS)
    private val indices = ArrayList<Short>(initialCapVerts * 2)

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float = 0f, v: Float = 0f,
        matId: Float = MAT_BODY_PAINT
    ): Int {
        val idx = vertices.size / VERTEX_STRIDE_FLOATS
        val len = sqrt((nx * nx + ny * ny + nz * nz).toDouble()).toFloat()
        val inv = if (len > 1e-5f) 1f / len else 1f
        vertices.add(x); vertices.add(y); vertices.add(z)
        vertices.add(nx * inv); vertices.add(ny * inv); vertices.add(nz * inv)
        vertices.add(u); vertices.add(v)
        vertices.add(matId)
        return idx
    }

    fun addTriangle(a: Int, b: Int, c: Int) {
        indices.add(a.toShort())
        indices.add(b.toShort())
        indices.add(c.toShort())
    }

    fun addQuad(a: Int, b: Int, c: Int, d: Int) {
        addTriangle(a, b, c)
        addTriangle(a, c, d)
    }

    /**
     * Adds an oriented box with crisp outward face normals.
     */
    fun addBox(
        cx: Float, cy: Float, cz: Float,
        hx: Float, hy: Float, hz: Float,
        matId: Float
    ) {
        // +Z front
        val f0 = addVertex(cx - hx, cy - hy, cz + hz, 0f, 0f, 1f, 0f, 0f, matId)
        val f1 = addVertex(cx + hx, cy - hy, cz + hz, 0f, 0f, 1f, 1f, 0f, matId)
        val f2 = addVertex(cx + hx, cy + hy, cz + hz, 0f, 0f, 1f, 1f, 1f, matId)
        val f3 = addVertex(cx - hx, cy + hy, cz + hz, 0f, 0f, 1f, 0f, 1f, matId)
        addQuad(f0, f1, f2, f3)

        // -Z back
        val b0 = addVertex(cx + hx, cy - hy, cz - hz, 0f, 0f, -1f, 0f, 0f, matId)
        val b1 = addVertex(cx - hx, cy - hy, cz - hz, 0f, 0f, -1f, 1f, 0f, matId)
        val b2 = addVertex(cx - hx, cy + hy, cz - hz, 0f, 0f, -1f, 1f, 1f, matId)
        val b3 = addVertex(cx + hx, cy + hy, cz - hz, 0f, 0f, -1f, 0f, 1f, matId)
        addQuad(b0, b1, b2, b3)

        // +Y top
        val t0 = addVertex(cx - hx, cy + hy, cz + hz, 0f, 1f, 0f, 0f, 0f, matId)
        val t1 = addVertex(cx + hx, cy + hy, cz + hz, 0f, 1f, 0f, 1f, 0f, matId)
        val t2 = addVertex(cx + hx, cy + hy, cz - hz, 0f, 1f, 0f, 1f, 1f, matId)
        val t3 = addVertex(cx - hx, cy + hy, cz - hz, 0f, 1f, 0f, 0f, 1f, matId)
        addQuad(t0, t1, t2, t3)

        // -Y bottom
        val d0 = addVertex(cx - hx, cy - hy, cz - hz, 0f, -1f, 0f, 0f, 0f, matId)
        val d1 = addVertex(cx + hx, cy - hy, cz - hz, 0f, -1f, 0f, 1f, 0f, matId)
        val d2 = addVertex(cx + hx, cy - hy, cz + hz, 0f, -1f, 0f, 1f, 1f, matId)
        val d3 = addVertex(cx - hx, cy - hy, cz + hz, 0f, -1f, 0f, 0f, 1f, matId)
        addQuad(d0, d1, d2, d3)

        // +X right
        val r0 = addVertex(cx + hx, cy - hy, cz + hz, 1f, 0f, 0f, 0f, 0f, matId)
        val r1 = addVertex(cx + hx, cy - hy, cz - hz, 1f, 0f, 0f, 1f, 0f, matId)
        val r2 = addVertex(cx + hx, cy + hy, cz - hz, 1f, 0f, 0f, 1f, 1f, matId)
        val r3 = addVertex(cx + hx, cy + hy, cz + hz, 1f, 0f, 0f, 0f, 1f, matId)
        addQuad(r0, r1, r2, r3)

        // -X left
        val l0 = addVertex(cx - hx, cy - hy, cz - hz, -1f, 0f, 0f, 0f, 0f, matId)
        val l1 = addVertex(cx - hx, cy - hy, cz + hz, -1f, 0f, 0f, 1f, 0f, matId)
        val l2 = addVertex(cx - hx, cy + hy, cz + hz, -1f, 0f, 0f, 1f, 1f, matId)
        val l3 = addVertex(cx - hx, cy + hy, cz - hz, -1f, 0f, 0f, 0f, 1f, matId)
        addQuad(l0, l1, l2, l3)
    }

    /**
     * Adds a lofted smooth-normal tunnel/shell across Z stations.
     * Each station defines a ring of (x, y) points in consistent counter-clockwise order around the cross-section.
     */
    fun addLoftedProfile(
        stations: List<Pair<Float, List<Pair<Float, Float>>>>,
        matIdsPerRingEdge: ((ringIdx: Int, segIdx: Int) -> Float)? = null,
        closeCaps: Boolean = true
    ) {
        if (stations.size < 2) return
        val ringCount = stations.size
        val ptsPerRing = stations[0].second.size
        val baseIndices = Array(ringCount) { IntArray(ptsPerRing) }

        for (r in 0 until ringCount) {
            val z = stations[r].first
            val ring = stations[r].second
            val zPrev = stations[(r - 1).coerceAtLeast(0)].first
            val zNext = stations[(r + 1).coerceAtMost(ringCount - 1)].first

            for (i in 0 until ptsPerRing) {
                val (px, py) = ring[i]
                val (nxPrev, nyPrev) = ring[(i - 1 + ptsPerRing) % ptsPerRing]
                val (nxNext, nyNext) = ring[(i + 1) % ptsPerRing]
                // Outward cross-section tangent -> normal
                val tx = nxNext - nxPrev
                val ty = nyNext - nyPrev
                var nx = ty
                var ny = -tx
                // Subtle longitudinal slope contribution
                val (pxPrevZ, pyPrevZ) = stations[(r - 1).coerceAtLeast(0)].second[i]
                val (pxNextZ, pyNextZ) = stations[(r + 1).coerceAtMost(ringCount - 1)].second[i]
                val dz = (zNext - zPrev).coerceAtLeast(0.01f)
                val dy = pyNextZ - pyPrevZ
                val dx = pxNextZ - pxPrevZ
                val nz = -(dy / dz) * 0.45f * ny.coerceIn(-1f, 1f) - (dx / dz) * 0.35f * nx.coerceIn(-1f, 1f)
                val mat = matIdsPerRingEdge?.invoke(r, i) ?: MAT_BODY_PAINT
                baseIndices[r][i] = addVertex(
                    x = px, y = py, z = z,
                    nx = nx, ny = ny, nz = nz,
                    u = i.toFloat() / ptsPerRing,
                    v = r.toFloat() / (ringCount - 1),
                    matId = mat
                )
            }
        }

        for (r in 0 until ringCount - 1) {
            for (i in 0 until ptsPerRing) {
                val iNext = (i + 1) % ptsPerRing
                val a = baseIndices[r][i]
                val b = baseIndices[r][iNext]
                val c = baseIndices[r + 1][iNext]
                val d = baseIndices[r + 1][i]
                addQuad(a, b, c, d)
            }
        }

        if (closeCaps) {
            // Front cap (station 0)
            val fRing = stations.first().second
            val fz = stations.first().first
            val fcx = fRing.sumOf { it.first.toDouble() }.toFloat() / ptsPerRing
            val fcy = fRing.sumOf { it.second.toDouble() }.toFloat() / ptsPerRing
            val fCenter = addVertex(fcx, fcy, fz, 0f, 0f, 1f, 0.5f, 0.5f, MAT_BODY_PAINT)
            val fRingVerts = IntArray(ptsPerRing) { i ->
                val (px, py) = fRing[i]
                addVertex(px, py, fz, 0f, 0f, 1f, 0f, 0f, matIdsPerRingEdge?.invoke(0, i) ?: MAT_BODY_PAINT)
            }
            for (i in 0 until ptsPerRing) {
                val iNext = (i + 1) % ptsPerRing
                addTriangle(fCenter, fRingVerts[iNext], fRingVerts[i])
            }

            // Back cap (last station)
            val bRing = stations.last().second
            val bz = stations.last().first
            val bcx = bRing.sumOf { it.first.toDouble() }.toFloat() / ptsPerRing
            val bcy = bRing.sumOf { it.second.toDouble() }.toFloat() / ptsPerRing
            val bCenter = addVertex(bcx, bcy, bz, 0f, 0f, -1f, 0.5f, 0.5f, MAT_BODY_PAINT)
            val bRingVerts = IntArray(ptsPerRing) { i ->
                val (px, py) = bRing[i]
                addVertex(px, py, bz, 0f, 0f, -1f, 0f, 0f, matIdsPerRingEdge?.invoke(ringCount - 1, i) ?: MAT_BODY_PAINT)
            }
            for (i in 0 until ptsPerRing) {
                val iNext = (i + 1) % ptsPerRing
                addTriangle(bCenter, bRingVerts[i], bRingVerts[iNext])
            }
        }
    }

    fun buildCpuMesh(): CpuMesh {
        val vArr = FloatArray(vertices.size) { vertices[it] }
        val iArr = ShortArray(indices.size) { indices[it] }
        return CpuMesh(vArr, iArr)
    }
}

class CpuMesh(
    val vertices: FloatArray,
    val indices: ShortArray
) {
    fun uploadToGpu(): GlMesh {
        val vao = IntArray(1)
        val vbo = IntArray(1)
        val ebo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        GLES30.glGenBuffers(1, ebo, 0)

        val vBuf: FloatBuffer = ByteBuffer
            .allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        vBuf.position(0)

        val iBuf: ShortBuffer = ByteBuffer
            .allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .put(indices)
        iBuf.position(0)

        GLES30.glBindVertexArray(vao[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo[0])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iBuf, GLES30.GL_STATIC_DRAW)

        // location 0: aPos (vec3)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 0)
        // location 1: aNormal (vec3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 3 * 4)
        // location 2: aUv (vec2)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 6 * 4)
        // location 3: aMatId (float)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 8 * 4)

        GLES30.glBindVertexArray(0)
        return GlMesh(vao[0], vbo[0], ebo[0], indices.size)
    }
}

class GlMesh(
    private val vao: Int,
    private val vbo: Int,
    private val ebo: Int,
    val indexCount: Int
) {
    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    fun release() {
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        GLES30.glDeleteBuffers(1, intArrayOf(vbo, ebo), 0)
    }
}
