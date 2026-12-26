package com.tacz.legacy.client.resource.gltf

import com.tacz.legacy.client.resource.mesh.StaticMeshData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GltfMeshParserTest {

    @Test
    fun `primitives split by material into named groups`() {
        val json = """
            {
              "asset": {"version": "2.0"},
              "materials": [{"name": "mat_a"}, {"name": "mat_b"}],
              "meshes": [{
                "primitives": [
                  {"attributes": {"POSITION": 0}, "material": 0, "mode": 4},
                  {"attributes": {"POSITION": 1}, "material": 1, "mode": 4}
                ]
              }],
              "accessors": [
                {"componentType": 5126, "count": 3, "type": "VEC3"},
                {"componentType": 5126, "count": 3, "type": "VEC3"}
              ],
              "bufferViews": [],
              "buffers": []
            }
        """.trimIndent()

        val mesh: StaticMeshData = GltfMeshParser.parse(json, null)

        assertEquals(2, mesh.groupCount)
        assertEquals("mat_a", mesh.groups[0].materialKey)
        assertEquals("mat_b", mesh.groups[1].materialKey)
        // Each primitive is one triangle: 3 vertices, 3 indices, kept in its own group.
        assertEquals(3, mesh.groups[0].vertexCount)
        assertEquals(3, mesh.groups[0].indices.size)
        assertEquals(3, mesh.groups[1].vertexCount)
        assertEquals(3, mesh.groups[1].indices.size)
    }

    @Test
    fun `primitive without material falls into the default null-key group`() {
        val json = """
            {
              "asset": {"version": "2.0"},
              "meshes": [{
                "primitives": [
                  {"attributes": {"POSITION": 0}, "mode": 4},
                  {"attributes": {"POSITION": 0}, "mode": 4}
                ]
              }],
              "accessors": [
                {"componentType": 5126, "count": 3, "type": "VEC3"}
              ],
              "bufferViews": [],
              "buffers": []
            }
        """.trimIndent()

        val mesh: StaticMeshData = GltfMeshParser.parse(json, null)

        assertEquals(1, mesh.groupCount)
        assertEquals(null, mesh.groups[0].materialKey)
        // Two primitives merged into the single default group: 6 vertices, 6 indices.
        assertEquals(6, mesh.groups[0].vertexCount)
        assertEquals(6, mesh.groups[0].indices.size)
    }

    @Test
    fun `node translation is composed into the world transform`() {
        val json = """
            {
              "asset": {"version": "2.0"},
              "nodes": [{"translation": [1.0, 2.0, 3.0], "mesh": 0}],
              "meshes": [{
                "primitives": [{"attributes": {"POSITION": 0}, "mode": 4}]
              }],
              "accessors": [
                {"componentType": 5126, "count": 3, "type": "VEC3"}
              ],
              "bufferViews": [],
              "buffers": []
            }
        """.trimIndent()

        val mesh: StaticMeshData = GltfMeshParser.parse(json, null)

        assertEquals(1, mesh.groupCount)
        // Zero base vertices land at the node translation after T * R * S.
        val p = mesh.groups[0].positions
        assertEquals(1.0F, p[0], 1.0E-6F)
        assertEquals(2.0F, p[1], 1.0E-6F)
        assertEquals(3.0F, p[2], 1.0E-6F)
    }

    @Test
    fun `triangle strip primitive is triangulated to flat indices`() {
        val json = """
            {
              "asset": {"version": "2.0"},
              "meshes": [{
                "primitives": [{"attributes": {"POSITION": 0}, "mode": 5}]
              }],
              "accessors": [
                {"componentType": 5126, "count": 4, "type": "VEC3"}
              ],
              "bufferViews": [],
              "buffers": []
            }
        """.trimIndent()

        val mesh: StaticMeshData = GltfMeshParser.parse(json, null)

        assertEquals(1, mesh.groupCount)
        // 4 strip vertices -> 2 triangles = 6 indices.
        assertEquals(4, mesh.groups[0].vertexCount)
        assertEquals(6, mesh.groups[0].indices.size)
    }

    @Test
    fun `material base color image uri is captured as a texture hint`() {
        val json = """
            {
              "asset": {"version": "2.0"},
              "materials": [{"pbrMetallicRoughness": {"baseColorTexture": {"index": 0}}}],
              "textures": [{"source": 0}],
              "images": [{"uri": "weapon/wood.png"}],
              "meshes": [{
                "primitives": [{"attributes": {"POSITION": 0}, "material": 0, "mode": 4}]
              }],
              "accessors": [
                {"componentType": 5126, "count": 3, "type": "VEC3"}
              ],
              "bufferViews": [],
              "buffers": []
            }
        """.trimIndent()

        val mesh: StaticMeshData = GltfMeshParser.parse(json, null)

        assertEquals(1, mesh.groupCount)
        assertEquals("weapon/wood", mesh.groups[0].textureHint)
    }

    @Test
    fun `sparse descriptor without buffers degrades gracefully instead of aborting`() {
        val json = """
            {
              "asset": {"version": "2.0"},
              "meshes": [{
                "primitives": [{"attributes": {"POSITION": 0}, "mode": 4}]
              }],
              "accessors": [
                {"componentType": 5126, "count": 3, "type": "VEC3",
                 "sparse": {"count": 1, "indices": {"bufferView": 9, "componentType": 5123},
                            "values": {"bufferView": 9}}}
              ],
              "bufferViews": [],
              "buffers": []
            }
        """.trimIndent()

        // Must not throw: missing sparse views are skipped, base zero data still decodes.
        val mesh: StaticMeshData = GltfMeshParser.parse(json, null)
        assertNotNull(mesh)
        assertEquals(1, mesh.groupCount)
        assertTrue(mesh.groups[0].indices.isNotEmpty())
    }
}
