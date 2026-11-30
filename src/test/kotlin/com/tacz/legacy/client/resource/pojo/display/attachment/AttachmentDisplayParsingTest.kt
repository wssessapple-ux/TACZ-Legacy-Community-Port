package com.tacz.legacy.client.resource.pojo.display.attachment

import com.google.gson.GsonBuilder
import net.minecraft.util.ResourceLocation
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for AttachmentDisplay POJO deserialization and texture path expansion.
 */
class AttachmentDisplayParsingTest {

    private val gson = GsonBuilder()
        .registerTypeAdapter(ResourceLocation::class.java,
            com.google.gson.JsonDeserializer<ResourceLocation> { json, _, _ -> ResourceLocation(json.asString) })
        .create()

    @Test
    fun `parse minimal attachment display JSON`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope"
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        assertNotNull(display)
        assertEquals(ResourceLocation("tacz", "attachment/model/scope_geo"), display.model)
        assertEquals(ResourceLocation("tacz", "attachment/uv/scope"), display.texture)
    }

    @Test
    fun `init expands texture paths`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope",
          "slot": "tacz:attachment/slot/scope"
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        display.init()

        assertEquals(ResourceLocation("tacz", "textures/attachment/uv/scope.png"), display.texture)
        assertEquals(ResourceLocation("tacz", "textures/attachment/slot/scope.png"), display.slotTextureLocation)
    }

    @Test
    fun `parse attachment display keeps scope metadata`() {
        val json = """
        {
          "slot": "tacz:attachment/slot/test_scope",
          "model": "tacz:attachment/model/test_scope_geo",
          "texture": "tacz:attachment/uv/test_scope",
          "adapter": "scope_adapter",
          "show_muzzle": true,
          "zoom": [2.0, 4.0],
          "views": [1, 4],
          "scope": true,
          "sight": true,
          "fov": 55,
          "views_fov": [60.0, 40.0]
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        display.init()

        assertEquals(ResourceLocation("tacz", "textures/attachment/slot/test_scope.png"), display.slotTextureLocation)
        assertEquals(ResourceLocation("tacz", "attachment/model/test_scope_geo"), display.model)
        assertEquals(ResourceLocation("tacz", "textures/attachment/uv/test_scope.png"), display.texture)
        assertEquals("scope_adapter", display.adapterNodeName)
        assertTrue(display.isShowMuzzle)
        assertArrayEquals(floatArrayOf(2.0f, 4.0f), display.zoom, 0.001f)
        assertArrayEquals(intArrayOf(1, 4), display.views)
        assertTrue(display.isScope)
        assertTrue(display.isSight)
        assertEquals(55.0f, display.fov, 0.001f)
        assertArrayEquals(floatArrayOf(60.0f, 40.0f), display.viewsFov, 0.001f)
    }

    @Test
    fun `parse attachment display with text_show map`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope",
          "text_show": {
            "status_label": {
              "scale": 0.75,
              "align": "center",
              "color": "#91FFF2",
              "text": "%ammo_count%"
            }
          }
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        assertEquals(1, display.textShows.size)
        val textShow = display.textShows["status_label"]
        assertNotNull(textShow)
        assertEquals(0.75f, textShow!!.scale, 0.001f)
        assertEquals("#91FFF2", textShow.colorText)
        assertEquals("%ammo_count%", textShow.textKey)
    }

    @Test
    fun `parse attachment display with lod`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope",
          "lod": {
            "model": "tacz:attachment/model/scope_lod_geo",
            "texture": "tacz:attachment/uv/scope_lod"
          }
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        assertNotNull(display.attachmentLod)
        assertEquals(ResourceLocation("tacz", "attachment/model/scope_lod_geo"), display.attachmentLod!!.modelLocation)
        assertEquals(ResourceLocation("tacz", "attachment/uv/scope_lod"), display.attachmentLod!!.modelTexture)
    }

    @Test
    fun `attachment display defaults stay compatible when optional fields are absent`() {
        val json = """
        {
          "model": "tacz:attachment/model/test_scope_geo",
          "texture": "tacz:attachment/uv/test_scope"
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)

        assertNull(display.slotTextureLocation)
        assertNull(display.adapterNodeName)
        assertNull(display.zoom)
        assertNull(display.views)
        assertFalse(display.isShowMuzzle)
        assertFalse(display.isScope)
        assertFalse(display.isSight)
        assertEquals(70.0f, display.fov, 0.001f)
        assertNull(display.viewsFov)
        assertNotNull(display.model)
        assertNotNull(display.texture)
    }

    @Test
    fun `parse attachment display laser config with third person overrides`() {
        val json = """
        {
          "model": "tacz:attachment/model/laser_geo",
          "texture": "tacz:attachment/uv/laser",
          "laser": {
            "default_color": "0xFF6060",
            "can_edit": false,
            "length": 75,
            "width": 0.01,
            "third_person_length": 3.5,
            "third_person_width": 0.02
          }
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        assertNotNull(display.laserConfig)
        assertEquals(0xFF6060, display.laserConfig!!.defaultColor)
        assertFalse(display.laserConfig!!.canEdit())
        assertEquals(75, display.laserConfig!!.length)
        assertEquals(0.01f, display.laserConfig!!.width, 0.0001f)
        assertEquals(3.5f, display.laserConfig!!.lengthThird, 0.0001f)
        assertEquals(0.02f, display.laserConfig!!.widthThird, 0.0001f)
    }

    @Test
    fun `parse attachment display with variant mode mount offset and scope lens`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope",
          "mode": "overlay",
          "mount_offset": [0.5, -1.0, 0.25],
          "scope_lens": {
            "tint": "#70AEE8",
            "tint_strength": 0.3,
            "vision_mode": "THERMAL_WHITE_HOT"
          }
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        display.init()

        assertEquals("overlay", display.variantMode)
        assertArrayEquals(floatArrayOf(0.5f, -1.0f, 0.25f), display.mountOffset, 0.001f)
        assertNotNull(display.scopeLens)
        assertEquals("#70AEE8", display.scopeLens!!.tint)
        assertEquals(0.3f, display.scopeLens!!.tintStrength, 0.001f)
        assertEquals(ScopeVisionMode.THERMAL_WHITE_HOT, display.scopeLens!!.visionMode)
    }

    @Test
    fun `variant mount offset and lens defaults stay compatible when absent`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope"
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)
        display.init()

        assertEquals("replace", display.variantMode)
        assertNull(display.mountOffset)
        assertNotNull(display.scopeLens)
        assertEquals(ScopeVisionMode.NORMAL, display.scopeLens!!.visionMode)
    }

    @Test
    fun `parse attachment display mount height and muzzle offset fields`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope",
          "show_mount": false,
          "idle_scope_height_adjust": 0.75,
          "muzzle_flash_offset": 1.25
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)

        assertFalse(display.isShowMount)
        assertEquals(0.75f, display.idleScopeHeightAdjust, 0.001f)
        assertEquals(1.25f, display.muzzleFlashOffset, 0.001f)
    }

    @Test
    fun `mount height and muzzle offset defaults stay compatible when absent`() {
        val json = """
        {
          "model": "tacz:attachment/model/scope_geo",
          "texture": "tacz:attachment/uv/scope"
        }
        """.trimIndent()

        val display = gson.fromJson(json, AttachmentDisplay::class.java)

        assertTrue(display.isShowMount)
        assertEquals(0f, display.idleScopeHeightAdjust, 0.001f)
        assertEquals(0f, display.muzzleFlashOffset, 0.001f)
    }
}
