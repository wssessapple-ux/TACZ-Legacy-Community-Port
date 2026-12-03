package com.tacz.legacy.common.block

import net.minecraft.init.Bootstrap
import net.minecraft.util.EnumFacing
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

/**
 * 展示柜槽位几何纯函数回归（上游 GunDisplayCaseSlotHelper 等价）。
 *
 * 4x4=16 槽单面；row=y*4（row 0 在底部）。SOUTH u=1-x，EAST u=z，WEST u=1-z，NORTH u=x。
 */
class LegacyGunDisplayCaseSlotHelperTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun setUp() {
            Bootstrap.register()
        }

        // lazy：Block 构造会触发 SoundType/SoundEvents clinit，必须晚于 Bootstrap.register()。
        private val displayCase: LegacyGunDisplayCaseBlock by lazy { LegacyGunDisplayCaseBlock("test_display_case") }

        private fun caseState(facing: EnumFacing) =
            displayCase.defaultState.withProperty(LegacyGunDisplayCaseBlock.FACING, facing)

        /** 柜面点击点：u/v 为板面网格（0-1），命中贴柜面薄片。 */
        private fun caseHit(facing: EnumFacing, u: Double, v: Double): Vec3d {
            val t = LegacyGunDisplayCaseSlotHelper.BACK_PANEL_THICKNESS
            return when (facing) {
                EnumFacing.SOUTH -> Vec3d(1.0 - u, v, t)
                EnumFacing.NORTH -> Vec3d(u, v, 1.0 - t)
                EnumFacing.EAST -> Vec3d(t, v, u)
                EnumFacing.WEST -> Vec3d(1.0 - t, v, 1.0 - u)
                else -> throw IllegalArgumentException()
            }
        }
    }

    @Test
    fun `展示柜点击命中网格`() {
        val state = caseState(EnumFacing.SOUTH)
        val pos = BlockPos.ORIGIN
        // row=y*4：v=0.125（底）→row 0；u=0.125→col 0→slot 0。
        assertEquals(0, LegacyGunDisplayCaseSlotHelper.getSlot(state, pos, caseHit(EnumFacing.SOUTH, 0.125, 0.125)))
        assertEquals(3, LegacyGunDisplayCaseSlotHelper.getSlot(state, pos, caseHit(EnumFacing.SOUTH, 0.875, 0.125)))
        assertEquals(12, LegacyGunDisplayCaseSlotHelper.getSlot(state, pos, caseHit(EnumFacing.SOUTH, 0.125, 0.875)))
        assertEquals(5, LegacyGunDisplayCaseSlotHelper.getSlot(state, pos, caseHit(EnumFacing.SOUTH, 0.375, 0.375)))
    }

    @Test
    fun `展示柜四朝向 u 映射与上游一致`() {
        val pos = BlockPos.ORIGIN
        val north = caseState(EnumFacing.NORTH)
        assertEquals(0, LegacyGunDisplayCaseSlotHelper.getSlot(north, pos, caseHit(EnumFacing.NORTH, 0.125, 0.125)))
        assertEquals(3, LegacyGunDisplayCaseSlotHelper.getSlot(north, pos, caseHit(EnumFacing.NORTH, 0.875, 0.125)))
        val east = caseState(EnumFacing.EAST)
        assertEquals(0, LegacyGunDisplayCaseSlotHelper.getSlot(east, pos, caseHit(EnumFacing.EAST, 0.125, 0.125)))
        val west = caseState(EnumFacing.WEST)
        assertEquals(3, LegacyGunDisplayCaseSlotHelper.getSlot(west, pos, caseHit(EnumFacing.WEST, 0.875, 0.125)))
    }

    @Test
    fun `展示柜越界返回 -1`() {
        val state = caseState(EnumFacing.SOUTH)
        val pos = BlockPos.ORIGIN
        // helper 不判深度：u/y 界内即命中；只有 u/y 出界才拒绝。
        assertEquals(-1, LegacyGunDisplayCaseSlotHelper.getSlot(state, pos, Vec3d(-0.1, 0.125, 0.125)))
        assertEquals(-1, LegacyGunDisplayCaseSlotHelper.getSlot(state, pos, Vec3d(0.125, 1.1, 0.125)))
    }

    @Test
    fun `展示柜逐槽 AABB 贴柜面`() {
        val state = caseState(EnumFacing.SOUTH)
        val pos = BlockPos.ORIGIN
        val t = LegacyGunDisplayCaseSlotHelper.BACK_PANEL_THICKNESS
        // slot 0（row 0 col 0）：SOUTH u=1-x→x∈[0.75,1]；y∈[0,0.25]；z 贴背板厚。
        val aabb = LegacyGunDisplayCaseSlotHelper.getSlotAabb(state, pos, 0)
        assertTrue(aabb.minX >= 0.74 && aabb.maxX <= 1.01)
        assertTrue(aabb.minY >= -0.01 && aabb.maxY <= 0.26)
        assertTrue(aabb.minZ >= t - 0.01 && aabb.maxZ <= t + 0.03)
        // slot 15（row 3 col 3）：x∈[0,0.25]，y∈[0.75,1]。
        val last = LegacyGunDisplayCaseSlotHelper.getSlotAabb(state, pos, 15)
        assertTrue(last.maxX <= 0.26 && last.minY >= 0.74)
    }
}
