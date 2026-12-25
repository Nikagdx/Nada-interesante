package com.example.render

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved vertex buffer (pos3 + normal3) for crisp Blinn-Phong 3D rendering.
 */
class MeshGeometry(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }

    companion object {
        const val FLOATS_PER_VERTEX = 6 // x, y, z, nx, ny, nz
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

        /**
         * Unit cube centered at origin (-0.5..0.5) with flat outward normals per face.
         */
        fun unitCube(): MeshGeometry {
            val v = floatArrayOf(
                // Front (+Z)
                -0.5f, -0.5f,  0.5f,  0f,  0f,  1f,
                 0.5f, -0.5f,  0.5f,  0f,  0f,  1f,
                 0.5f,  0.5f,  0.5f,  0f,  0f,  1f,
                -0.5f, -0.5f,  0.5f,  0f,  0f,  1f,
                 0.5f,  0.5f,  0.5f,  0f,  0f,  1f,
                -0.5f,  0.5f,  0.5f,  0f,  0f,  1f,
                // Back (-Z)
                 0.5f, -0.5f, -0.5f,  0f,  0f, -1f,
                -0.5f, -0.5f, -0.5f,  0f,  0f, -1f,
                -0.5f,  0.5f, -0.5f,  0f,  0f, -1f,
                 0.5f, -0.5f, -0.5f,  0f,  0f, -1f,
                -0.5f,  0.5f, -0.5f,  0f,  0f, -1f,
                 0.5f,  0.5f, -0.5f,  0f,  0f, -1f,
                // Right (+X)
                 0.5f, -0.5f,  0.5f,  1f,  0f,  0f,
                 0.5f, -0.5f, -0.5f,  1f,  0f,  0f,
                 0.5f,  0.5f, -0.5f,  1f,  0f,  0f,
                 0.5f, -0.5f,  0.5f,  1f,  0f,  0f,
                 0.5f,  0.5f, -0.5f,  1f,  0f,  0f,
                 0.5f,  0.5f,  0.5f,  1f,  0f,  0f,
                // Left (-X)
                -0.5f, -0.5f, -0.5f, -1f,  0f,  0f,
                -0.5f, -0.5f,  0.5f, -1f,  0f,  0f,
                -0.5f,  0.5f,  0.5f, -1f,  0f,  0f,
                -0.5f, -0.5f, -0.5f, -1f,  0f,  0f,
                -0.5f,  0.5f,  0.5f, -1f,  0f,  0f,
                -0.5f,  0.5f, -0.5f, -1f,  0f,  0f,
                // Top (+Y)
                -0.5f,  0.5f,  0.5f,  0f,  1f,  0f,
                 0.5f,  0.5f,  0.5f,  0f,  1f,  0f,
                 0.5f,  0.5f, -0.5f,  0f,  1f,  0f,
                -0.5f,  0.5f,  0.5f,  0f,  1f,  0f,
                 0.5f,  0.5f, -0.5f,  0f,  1f,  0f,
                -0.5f,  0.5f, -0.5f,  0f,  1f,  0f,
                // Bottom (-Y)
                -0.5f, -0.5f, -0.5f,  0f, -1f,  0f,
                 0.5f, -0.5f, -0.5f,  0f, -1f,  0f,
                 0.5f, -0.5f,  0.5f,  0f, -1f,  0f,
                -0.5f, -0.5f, -0.5f,  0f, -1f,  0f,
                 0.5f, -0.5f,  0.5f,  0f, -1f,  0f,
                -0.5f, -0.5f,  0.5f,  0f, -1f,  0f
            )
            return MeshGeometry(v)
        }

        /**
         * Large arena floor quad at y = 0 facing +Y.
         */
        fun floorPlane(halfSize: Float): MeshGeometry {
            val v = floatArrayOf(
                -halfSize, 0f,  halfSize, 0f, 1f, 0f,
                 halfSize, 0f,  halfSize, 0f, 1f, 0f,
                 halfSize, 0f, -halfSize, 0f, 1f, 0f,
                -halfSize, 0f,  halfSize, 0f, 1f, 0f,
                 halfSize, 0f, -halfSize, 0f, 1f, 0f,
                -halfSize, 0f, -halfSize, 0f, 1f, 0f
            )
            return MeshGeometry(v)
        }

        /**
         * Flat expanding ring for impact shockwaves and dash pulses.
         */
        fun ring(segments: Int = 24, innerRadius: Float = 0.72f, outerRadius: Float = 1.0f): MeshGeometry {
            val out = FloatArray(segments * 6 * FLOATS_PER_VERTEX)
            var idx = 0
            fun put(x: Float, z: Float) {
                out[idx++] = x; out[idx++] = 0f; out[idx++] = z
                out[idx++] = 0f; out[idx++] = 1f; out[idx++] = 0f
            }
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * (2.0 * PI).toFloat()
                val a1 = ((i + 1).toFloat() / segments) * (2.0 * PI).toFloat()
                val ix0 = cos(a0) * innerRadius; val iz0 = sin(a0) * innerRadius
                val ox0 = cos(a0) * outerRadius; val oz0 = sin(a0) * outerRadius
                val ix1 = cos(a1) * innerRadius; val iz1 = sin(a1) * innerRadius
                val ox1 = cos(a1) * outerRadius; val oz1 = sin(a1) * outerRadius
                put(ix0, iz0); put(ox0, oz0); put(ox1, oz1)
                put(ix0, iz0); put(ox1, oz1); put(ix1, iz1)
            }
            return MeshGeometry(out)
        }

        /**
         * Faceted octahedron/diamond for glowing plasma projectiles and muzzle flash cores.
         */
        fun octahedron(): MeshGeometry {
            val top = floatArrayOf(0f, 1f, 0f)
            val bot = floatArrayOf(0f, -1f, 0f)
            val ringPts = arrayOf(
                floatArrayOf(1f, 0f, 0f),
                floatArrayOf(0f, 0f, 1f),
                floatArrayOf(-1f, 0f, 0f),
                floatArrayOf(0f, 0f, -1f)
            )
            val list = ArrayList<Float>(8 * 3 * FLOATS_PER_VERTEX)
            fun addTri(a: FloatArray, b: FloatArray, c: FloatArray) {
                val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
                val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
                var nx = uy * vz - uz * vy
                var ny = uz * vx - ux * vz
                var nz = ux * vy - uy * vx
                val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                nx /= len; ny /= len; nz /= len
                for (p in arrayOf(a, b, c)) {
                    list.add(p[0]); list.add(p[1]); list.add(p[2])
                    list.add(nx); list.add(ny); list.add(nz)
                }
            }
            for (i in 0 until 4) {
                val a = ringPts[i]
                val b = ringPts[(i + 1) % 4]
                addTri(top, b, a)
                addTri(bot, a, b)
            }
            return MeshGeometry(list.toFloatArray())
        }
    }
}
