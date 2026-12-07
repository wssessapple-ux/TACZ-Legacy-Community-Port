package com.tacz.legacy.client.resource.obj

import com.tacz.legacy.client.resource.mesh.StaticMeshData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObjMeshParserTest {

    @Test
    fun `triangle plus quad are merged, fanned and flat-normalized`() {
        val obj = """
            # test plane
            v 0 0 0
            v 1 0 0
            v 1 1 0
            v 0 1 0
            vt 0 0
            vt 1 0
            vt 1 1
            vt 0 1
            f 1/1 2/2 3/3
            f 1/1 2/2 3/3 4/4
        """.trimIndent()

        val mesh: StaticMeshData = ObjMeshParser.parse(obj)

        assertEquals(4, mesh.vertexCount)
        assertEquals(12, mesh.positions.size)
        assertEquals(8, mesh.uvs.size)
        // one triangle + one quad fanned into two triangles = 3 triangles = 9 indices
        assertEquals(9, mesh.indices.size)

        val normals = mesh.normals
        for (v in 0 until mesh.vertexCount) {
            val nx = normals[v * 3]
            val ny = normals[v * 3 + 1]
            val nz = normals[v * 3 + 2]
            val len = Math.sqrt((nx * nx + ny * ny + nz * nz).toDouble())
            assertTrue("normal $v is a unit vector, got $len", len > 0.99 && len < 1.01)
        }
    }

    @Test
    fun `negative indices resolve relative to end and explicit normals are kept`() {
        val obj = """
            v 0 0 0
            v 1 0 0
            v 0 1 0
            vn 0 0 1
            vn 0 0 1
            vn 0 0 1
            f -1/-1/-1 -2/-2/-2 -3/-3/-3
        """.trimIndent()

        val mesh: StaticMeshData = ObjMeshParser.parse(obj)

        assertEquals(3, mesh.vertexCount)
        assertEquals(3, mesh.indices.size)
        // explicit +Z normals must survive
        for (v in 0 until mesh.vertexCount) {
            assertEquals(0.0F, mesh.normals[v * 3], 1.0E-6F)
            assertEquals(0.0F, mesh.normals[v * 3 + 1], 1.0E-6F)
            assertEquals(1.0F, mesh.normals[v * 3 + 2], 1.0E-6F)
        }
    }

    @Test
    fun `faces split by usemtl into material groups`() {
        val obj = """
            v 0 0 0
            v 1 0 0
            v 1 1 0
            v 0 1 0
            vt 0 0
            vt 1 0
            vt 1 1
            vt 0 1
            usemtl wood
            f 1/1 2/2 3/3
            usemtl metal
            f 1/1 2/2 3/3 4/4
        """.trimIndent()

        val mesh: StaticMeshData = ObjMeshParser.parse(obj)

        assertEquals(2, mesh.groupCount)
        assertEquals("wood", mesh.groups[0].materialKey)
        assertEquals("metal", mesh.groups[1].materialKey)

        // wood: one triangle = 3 indices, 3 vertices
        assertEquals(3, mesh.groups[0].indices.size)
        assertEquals(3, mesh.groups[0].vertexCount)
        // metal: one quad fanned into two triangles = 6 indices, 4 vertices
        assertEquals(6, mesh.groups[1].indices.size)
        assertEquals(4, mesh.groups[1].vertexCount)
    }

    @Test
    fun `face without texture coordinates falls back to zero uv`() {
        val obj = """
            v 0 0 0
            v 1 0 0
            v 0 1 0
            f 1 2 3
        """.trimIndent()

        val mesh: StaticMeshData = ObjMeshParser.parse(obj)

        assertEquals(3, mesh.vertexCount)
        for (i in 0 until mesh.uvs.size) {
            assertEquals(0.0F, mesh.uvs[i], 1.0E-6F)
        }
    }

    @Test
    fun `dirty numeric tokens and short coordinate lines do not abort the mesh`() {
        val obj = """
            v abc 1 2
            v 1 2
            v 3 4 5
            vt x y
            f 1 x 3
        """.trimIndent()

        // Must not throw; dirty coordinates are padded and unparseable faces are skipped.
        val mesh: StaticMeshData = ObjMeshParser.parse(obj)
        assertNotNull(mesh)
    }

    @Test
    fun `explicit normals are normalized to unit length`() {
        val obj = """
            v 0 0 0
            v 1 0 0
            v 0 1 0
            vn 0 0 3
            f 1//1 2//1 3//1
        """.trimIndent()

        val mesh: StaticMeshData = ObjMeshParser.parse(obj)

        assertEquals(3, mesh.vertexCount)
        for (v in 0 until mesh.vertexCount) {
            assertEquals(0.0F, mesh.normals[v * 3], 1.0E-6F)
            assertEquals(0.0F, mesh.normals[v * 3 + 1], 1.0E-6F)
            assertEquals(1.0F, mesh.normals[v * 3 + 2], 1.0E-6F)
        }
    }

    @Test
    fun `collinear and duplicated-vertex triangles are dropped`() {
        val collinear = """
            v 0 0 0
            v 1 0 0
            v 2 0 0
            v 3 0 0
            f 1 2 3
            f 1 2 3 4
        """.trimIndent()

        val mesh1: StaticMeshData = ObjMeshParser.parse(collinear)
        assertTrue("collinear fan should yield no indices", mesh1.indices.isEmpty())

        val duplicated = """
            v 0 0 0
            v 1 0 0
            v 0 1 0
            f 1 1 1
        """.trimIndent()

        val mesh2: StaticMeshData = ObjMeshParser.parse(duplicated)
        assertTrue("duplicated-vertex face should yield no indices", mesh2.indices.isEmpty())
    }

    @Test
    fun `mtllib library is read and material names are normalized`() {
        val obj = """
            mtllib weapon.mtl
            usemtl "  Wood   Metal "
            v 0 0 0
            v 1 0 0
            v 0 1 0
            f 1 2 3
        """.trimIndent()
        val mtl = """
            newmtl "Wood Metal"
            map_Kd -bm 0.5 gun/wood.png
            Kd 0.8 0.4 0.2
        """.trimIndent()

        val mesh: StaticMeshData = ObjMeshParser.parse(obj) { path ->
            if (path == "weapon.mtl") mtl else null
        }

        assertEquals(1, mesh.groupCount)
        // Surrounding quotes stripped, internal whitespace collapsed to one space.
        assertEquals("Wood Metal", mesh.groups[0].materialKey)
        // map_Kd path captured as a texture hint, extension stripped.
        assertEquals("gun/wood", mesh.groups[0].textureHint)
    }
}
