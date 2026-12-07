package com.tacz.legacy.client.resource.mesh

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class MeshBoundsTest {

    private fun sample(): StaticMeshData {
        // x in [10, 20] (extent 10), y in [0, 2], z in [-5, -3]; center (15, 1, -4).
        val positions = floatArrayOf(
            10f, 0f, -5f,
            20f, 2f, -3f,
            10f, 2f, -3f,
        )
        val uvs = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f)
        val normals = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f)
        val indices = intArrayOf(0, 1, 2)
        return StaticMeshData(listOf(MeshGroup("m", positions, uvs, normals, indices)))
    }

    /** @return [extentX, extentY, extentZ, centerX, centerY, centerZ] */
    private fun bounds(data: StaticMeshData): FloatArray {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        for (group in data.groups) {
            val p = group.positions
            var i = 0
            while (i + 2 < p.size) {
                val x = p[i]; val y = p[i + 1]; val z = p[i + 2]
                minX = minX.coerceAtMost(x); maxX = maxX.coerceAtLeast(x)
                minY = minY.coerceAtMost(y); maxY = maxY.coerceAtLeast(y)
                minZ = minZ.coerceAtMost(z); maxZ = maxZ.coerceAtLeast(z)
                i += 3
            }
        }
        return floatArrayOf(
            maxX - minX, maxY - minY, maxZ - minZ,
            (minX + maxX) * 0.5f, (minY + maxY) * 0.5f, (minZ + maxZ) * 0.5f,
        )
    }

    @Test
    fun `center and normalize scale largest edge to target size and recenter`() {
        val data = sample()
        MeshBounds.centerAndNormalize(data, true, true, 2.0f)

        val b = bounds(data)
        val ex = b[0]; val ey = b[1]; val ez = b[2]
        val cx = b[3]; val cy = b[4]; val cz = b[5]
        assertEquals(2.0f, max(max(ex, ey), ez), 1.0E-5f)
        assertEquals(0f, abs(cx), 1.0E-5f)
        assertEquals(0f, abs(cy), 1.0E-5f)
        assertEquals(0f, abs(cz), 1.0E-5f)
    }

    @Test
    fun `center only translates to origin without rescaling`() {
        val data = sample()
        MeshBounds.centerAndNormalize(data, true, false, 2.0f)

        val b = bounds(data)
        val ex = b[0]; val ey = b[1]; val ez = b[2]
        val cx = b[3]; val cy = b[4]; val cz = b[5]
        assertEquals(10f, ex, 1.0E-5f)
        assertEquals(2f, ey, 1.0E-5f)
        assertEquals(2f, ez, 1.0E-5f)
        assertEquals(0f, abs(cx), 1.0E-5f)
        assertEquals(0f, abs(cy), 1.0E-5f)
        assertEquals(0f, abs(cz), 1.0E-5f)
    }
}
