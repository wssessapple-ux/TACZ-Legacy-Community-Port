@file:Suppress("DEPRECATION")

package com.tacz.legacy.common.block

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.block.entity.ChunkLoaderTileEntity
import com.tacz.legacy.common.block.entity.GunSmithTableTileEntity
import com.tacz.legacy.common.block.entity.StatueTileEntity
import com.tacz.legacy.common.block.entity.TargetTileEntity
import com.tacz.legacy.common.config.LegacyConfigManager
import com.tacz.legacy.common.gui.LegacyGuiIds
import com.tacz.legacy.common.item.LegacyBlockItem
import com.tacz.legacy.common.registry.LegacyCreativeTabs
import com.tacz.legacy.common.registry.LegacySoundEvents
import net.minecraft.block.BlockContainer
import net.minecraft.block.BlockDoublePlant
import net.minecraft.block.BlockHorizontal
import net.minecraft.block.SoundType
import net.minecraft.block.material.Material
import net.minecraft.block.properties.PropertyBool
import net.minecraft.block.properties.PropertyDirection
import net.minecraft.block.properties.PropertyEnum
import net.minecraft.block.state.BlockStateContainer
import net.minecraft.block.state.IBlockState
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.init.Items
import net.minecraft.init.SoundEvents
import net.minecraft.inventory.InventoryHelper
import net.minecraft.tileentity.TileEntity
import net.minecraft.util.EnumBlockRenderType
import net.minecraft.util.EnumFacing
import net.minecraft.util.EnumHand
import net.minecraft.util.Mirror
import net.minecraft.util.NonNullList
import net.minecraft.util.Rotation
import net.minecraft.util.ResourceLocation
import net.minecraft.util.math.AxisAlignedBB
import net.minecraft.util.math.RayTraceResult
import net.minecraft.util.SoundCategory
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import net.minecraft.util.text.TextComponentTranslation
import net.minecraft.world.IBlockAccess
import net.minecraft.world.World
import net.minecraftforge.registries.IForgeRegistry
import java.util.Random

internal object LegacyBlocks {
    internal val GUN_SMITH_TABLE: LegacyGunSmithTableBlock = LegacyGunSmithTableBlock("gun_smith_table")
    internal val WORKBENCH_A: LegacyGunSmithTableBlock = LegacyGunSmithTableBlock("workbench_a")
    internal val WORKBENCH_B: LegacyGunSmithTableBlock = LegacyGunSmithTableBlock("workbench_b")
    internal val WORKBENCH_C: LegacyGunSmithTableBlock = LegacyGunSmithTableBlock("workbench_c")
    internal val TARGET: LegacyTargetBlock = LegacyTargetBlock("target")
    internal val STATUE: LegacyStatueBlock = LegacyStatueBlock("statue")
    internal val CHUNK_LOADER: LegacyChunkLoaderBlock = LegacyChunkLoaderBlock("chunk_loader")
    internal val AMMO_STORAGE: LegacyAmmoStorageBlock = LegacyAmmoStorageBlock(
        "ammo_storage", LegacyAmmoStorageBlock.IRON_CAPACITY_STACKS,
    )
    internal val AMMO_STORAGE_GOLD: LegacyAmmoStorageBlock = LegacyAmmoStorageBlock(
        "ammo_storage_gold", LegacyAmmoStorageBlock.GOLD_CAPACITY_STACKS,
    )
    internal val AMMO_STORAGE_DIAMOND: LegacyAmmoStorageBlock = LegacyAmmoStorageBlock(
        "ammo_storage_diamond", LegacyAmmoStorageBlock.DIAMOND_CAPACITY_STACKS,
    )
    // 挂板（普通+发光；发光只影响模型资源选择）。
    internal val GUN_PEGBOARD: LegacyGunPegboardBlock = LegacyGunPegboardBlock("gun_pegboard", glowing = false)
    internal val GLOW_GUN_PEGBOARD: LegacyGunPegboardBlock = LegacyGunPegboardBlock("glow_gun_pegboard", glowing = true)
    // 展示柜（4x4 玻璃柜，默认锁定，可拼接）。
    internal val GUN_DISPLAY_CASE: LegacyGunDisplayCaseBlock = LegacyGunDisplayCaseBlock("gun_display_case")

    internal val allBlocks: List<BlockContainer> = listOf(
        GUN_SMITH_TABLE,
        WORKBENCH_A,
        WORKBENCH_B,
        WORKBENCH_C,
        TARGET,
        STATUE,
        CHUNK_LOADER,
        AMMO_STORAGE,
        AMMO_STORAGE_GOLD,
        AMMO_STORAGE_DIAMOND,
        GUN_PEGBOARD,
        GLOW_GUN_PEGBOARD,
        GUN_DISPLAY_CASE,
    )

    internal fun registerAll(registry: IForgeRegistry<net.minecraft.block.Block>): Unit {
        allBlocks.forEach(registry::register)
    }
}

internal abstract class LegacyBaseBlock(path: String, material: Material, soundType: SoundType) : BlockContainer(material) {
    init {
        registryName = ResourceLocation(TACZLegacy.MOD_ID, path)
        setTranslationKey("${TACZLegacy.MOD_ID}.$path")
        setCreativeTab(LegacyCreativeTabs.DECORATION)
        setSoundType(soundType)
        setHardness(2.0f)
        setResistance(3.0f)
        setTickRandomly(false)
    }

    override fun getRenderType(state: IBlockState): EnumBlockRenderType = EnumBlockRenderType.MODEL

    override fun isOpaqueCube(state: IBlockState): Boolean = false

    override fun isFullCube(state: IBlockState): Boolean = false
}

internal class LegacyGunSmithTableBlock(path: String) : LegacyBaseBlock(path, Material.WOOD, SoundType.WOOD) {
    override fun getRenderType(state: IBlockState): EnumBlockRenderType = EnumBlockRenderType.ENTITYBLOCK_ANIMATED

    override fun createNewTileEntity(worldIn: World, meta: Int): TileEntity = GunSmithTableTileEntity().apply {
        blockId = GunSmithTableTileEntity.resolveWorkbenchBlockId(requireNotNull(this@LegacyGunSmithTableBlock.registryName))
    }

    /**
     * 掉落物要带上 TileEntity 里的 BlockId，否则枪包工作台（配件台/弹药台等）被破坏后
     * 会变回没有 BlockId 的默认枪匠台。
     */
    override fun getDrops(
        drops: NonNullList<ItemStack>,
        world: IBlockAccess,
        pos: BlockPos,
        state: IBlockState,
        fortune: Int,
    ) {
        val item = Item.getItemFromBlock(this)
        if (item == Items.AIR) return
        val stack = ItemStack(item)
        val tile = world.getTileEntity(pos) as? GunSmithTableTileEntity
        if (item is LegacyBlockItem && tile != null) {
            item.setBlockId(stack, tile.blockId)
        }
        drops += stack
    }

    override fun getPickBlock(
        state: IBlockState,
        target: RayTraceResult,
        world: World,
        pos: BlockPos,
        player: EntityPlayer,
    ): ItemStack {
        val item = Item.getItemFromBlock(this)
        val stack = ItemStack(item)
        val tile = world.getTileEntity(pos) as? GunSmithTableTileEntity
        if (item is LegacyBlockItem && tile != null) {
            item.setBlockId(stack, tile.blockId)
        }
        return stack
    }

    /**
     * 推迟方块移除：收获破坏时先不拆，让 [harvestBlock] 收集掉落物时 TileEntity 仍在，
     * 掉落物才能带上 BlockId（与上游花盆式做法一致）。
     */
    override fun removedByPlayer(
        state: IBlockState,
        world: World,
        pos: BlockPos,
        player: EntityPlayer,
        willHarvest: Boolean,
    ): Boolean {
        if (willHarvest) return true
        return super.removedByPlayer(state, world, pos, player, willHarvest)
    }

    override fun harvestBlock(
        worldIn: World,
        player: EntityPlayer,
        pos: BlockPos,
        state: IBlockState,
        te: TileEntity?,
        stack: ItemStack,
    ) {
        super.harvestBlock(worldIn, player, pos, state, te, stack)
        worldIn.setBlockToAir(pos)
    }

    override fun onBlockActivated(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        playerIn: EntityPlayer,
        hand: EnumHand,
        facing: EnumFacing,
        hitX: Float,
        hitY: Float,
        hitZ: Float,
    ): Boolean {
        if (worldIn.isRemote) {
            return true
        }
        if (worldIn.getTileEntity(pos) !is GunSmithTableTileEntity) {
            return true
        }
        playerIn.openGui(TACZLegacy, LegacyGuiIds.GUN_SMITH_TABLE, worldIn, pos.x, pos.y, pos.z)
        worldIn.playSound(null, pos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1.0f, 1.0f)
        return true
    }
}

internal class LegacyTargetBlock(path: String) : LegacyBaseBlock(path, Material.WOOD, SoundType.WOOD) {
    init {
        defaultState = blockState.baseState
            .withProperty(FACING, EnumFacing.NORTH)
            .withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
            .withProperty(STAND, true)
    }

    override fun createBlockState(): BlockStateContainer = BlockStateContainer(this, FACING, HALF, STAND)

    override fun getMetaFromState(state: IBlockState): Int {
        var meta = state.getValue(FACING).horizontalIndex
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) meta = meta or 4
        if (!state.getValue(STAND)) meta = meta or 8
        return meta
    }

    override fun getStateFromMeta(meta: Int): IBlockState =
        defaultState
            .withProperty(FACING, EnumFacing.byHorizontalIndex(meta and 3))
            .withProperty(
                HALF,
                if (meta and 4 != 0) BlockDoublePlant.EnumBlockHalf.UPPER else BlockDoublePlant.EnumBlockHalf.LOWER,
            )
            .withProperty(STAND, meta and 8 == 0)

    override fun withRotation(state: IBlockState, rot: Rotation): IBlockState =
        state.withProperty(FACING, rot.rotate(state.getValue(FACING)))

    override fun withMirror(state: IBlockState, mirrorIn: Mirror): IBlockState =
        state.withProperty(FACING, mirrorIn.mirror(state.getValue(FACING)))

    override fun getRenderType(state: IBlockState): EnumBlockRenderType = EnumBlockRenderType.INVISIBLE

    override fun createNewTileEntity(worldIn: World, meta: Int): TileEntity? =
        if (meta and 4 == 0) TargetTileEntity() else null

    override fun canPlaceBlockAt(worldIn: World, pos: BlockPos): Boolean =
        super.canPlaceBlockAt(worldIn, pos) &&
            worldIn.getBlockState(pos).block.isReplaceable(worldIn, pos) &&
            worldIn.getBlockState(pos.up()).block.isReplaceable(worldIn, pos.up())

    override fun onBlockPlacedBy(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        placer: EntityLivingBase?,
        stack: ItemStack,
    ) {
        if (worldIn.isRemote) return
        val facing = (placer as? EntityPlayer)?.horizontalFacing ?: EnumFacing.NORTH
        val lower = state
            .withProperty(FACING, facing)
            .withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
            .withProperty(STAND, true)
        worldIn.setBlockState(pos, lower, 3)
        worldIn.setBlockState(pos.up(), lower.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 3)
        if (stack.hasDisplayName()) {
            (worldIn.getTileEntity(pos) as? TargetTileEntity)?.ownerName = stack.displayName
        }
        worldIn.notifyBlockUpdate(pos, lower, lower, 3)
    }

    override fun getDrops(
        blockAccess: IBlockAccess,
        pos: BlockPos,
        state: IBlockState,
        fortune: Int,
    ): List<ItemStack> {
        // 上半格不掉落；整座靶子只在下半格结算一次。
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
            return emptyList()
        }
        return super.getDrops(blockAccess, pos, state, fortune)
    }

    override fun breakBlock(worldIn: World, pos: BlockPos, state: IBlockState) {
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER) {
            removeIfSame(worldIn, pos.up())
        } else {
            val lowerPos = pos.down()
            val lowerState = worldIn.getBlockState(lowerPos)
            if (lowerState.block === this) {
                worldIn.setBlockToAir(lowerPos)
                dropBlockAsItem(worldIn, lowerPos, lowerState, 0)
            }
        }
        super.breakBlock(worldIn, pos, state)
    }

    override fun neighborChanged(
        state: IBlockState,
        worldIn: World,
        pos: BlockPos,
        blockIn: net.minecraft.block.Block,
        fromPos: BlockPos,
    ) {
        if (worldIn.isRemote) return
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER) {
            val above = worldIn.getBlockState(pos.up())
            if (above.block !== this || above.getValue(HALF) != BlockDoublePlant.EnumBlockHalf.UPPER) {
                worldIn.setBlockToAir(pos)
                dropBlockAsItem(worldIn, pos, state, 0)
            }
        } else {
            val below = worldIn.getBlockState(pos.down())
            if (below.block !== this || below.getValue(HALF) != BlockDoublePlant.EnumBlockHalf.LOWER) {
                worldIn.setBlockToAir(pos)
                dropBlockAsItem(worldIn, pos, state.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER), 0)
            }
        }
    }

    override fun getBoundingBox(state: IBlockState, source: IBlockAccess, pos: BlockPos): AxisAlignedBB =
        resolveShape(state, state.getValue(FACING))

    override fun getCollisionBoundingBox(
        state: IBlockState,
        worldIn: IBlockAccess,
        pos: BlockPos,
    ): AxisAlignedBB? = resolveShape(state, state.getValue(FACING))

    override fun isFullCube(state: IBlockState): Boolean = false

    override fun isOpaqueCube(state: IBlockState): Boolean = false

    override fun canProvidePower(state: IBlockState): Boolean = true

    override fun getWeakPower(
        state: IBlockState,
        blockAccess: IBlockAccess,
        pos: BlockPos,
        side: EnumFacing,
    ): Int = tileAt(blockAccess, pos, state)?.power ?: 0

    override fun getStrongPower(
        state: IBlockState,
        blockAccess: IBlockAccess,
        pos: BlockPos,
        side: EnumFacing,
    ): Int = getWeakPower(state, blockAccess, pos, side)

    override fun updateTick(worldIn: World, pos: BlockPos, state: IBlockState, rand: Random) {
        if (worldIn.isRemote) return
        val lowerPos = if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) pos.down() else pos
        val lowerState = worldIn.getBlockState(lowerPos)
        if (lowerState.block !== this || lowerState.getValue(STAND)) return
        (worldIn.getTileEntity(lowerPos) as? TargetTileEntity)?.reset()
        worldIn.setBlockState(lowerPos, lowerState.withProperty(STAND, true), 3)
        val upperPos = lowerPos.up()
        val upperState = worldIn.getBlockState(upperPos)
        if (upperState.block === this) {
            worldIn.setBlockState(upperPos, upperState.withProperty(STAND, true), 3)
        }
        worldIn.notifyBlockUpdate(lowerPos, lowerState, lowerState.withProperty(STAND, true), 3)
        worldIn.notifyNeighborsOfStateChange(lowerPos, this, false)
    }

    /**
     * 子弹命中。与上游 TargetBlock.onProjectileReed 一致：只有命中正面
     * （命中面法线朝外且与 FACING 相反）且靶子站立时才触发；红石强度按命中点离靶心距离衰减。
     */
    internal fun onBulletHit(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        hitVec: Vec3d,
        side: EnumFacing,
        damage: Float,
        shooter: EntityPlayer?,
    ): Unit {
        if (worldIn.isRemote) return
        TACZLegacy.logger.info("[TargetDebug] onBulletHit enter side={} side.opposite={} facing={} stand={} half={}", side, side.opposite, state.getValue(FACING), state.getValue(STAND), state.getValue(HALF))
        if (side.opposite != state.getValue(FACING)) {
            TACZLegacy.logger.info("[TargetDebug] blocked: facing mismatch (opposite={} facing={})", side.opposite, state.getValue(FACING))
            return
        }
        if (!state.getValue(STAND)) {
            TACZLegacy.logger.info("[TargetDebug] blocked: already down (stand=false)")
            return
        }
        val lowerPos = if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) pos.down() else pos
        val lowerState = worldIn.getBlockState(lowerPos)
        if (lowerState.block !== this || !lowerState.getValue(STAND)) {
            TACZLegacy.logger.info("[TargetDebug] blocked: lower state invalid block={} stand={}", lowerState.block.registryName, lowerState.getValue(STAND))
            return
        }
        val tile = worldIn.getTileEntity(lowerPos) as? TargetTileEntity ?: run {
            TACZLegacy.logger.info("[TargetDebug] blocked: target tile entity missing at {}", lowerPos)
            return
        }
        val isUpper = state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER
        tile.power = TargetLogic.redstoneStrength(
            hitVec.x - lowerPos.x,
            hitVec.y - lowerPos.y,
            hitVec.z - lowerPos.z,
            side.axis.ordinal,
            isUpper,
        )
        tile.trigger()
        worldIn.setBlockState(lowerPos, lowerState.withProperty(STAND, false), 3)
        val upperPos = lowerPos.up()
        val upperState = worldIn.getBlockState(upperPos)
        if (upperState.block === this) {
            worldIn.setBlockState(upperPos, upperState.withProperty(STAND, false), 3)
        }
        worldIn.notifyBlockUpdate(lowerPos, lowerState, lowerState.withProperty(STAND, false), 3)
        worldIn.notifyNeighborsOfStateChange(lowerPos, this, false)
        worldIn.playSound(
            null,
            lowerPos,
            LegacySoundEvents.TARGET_BLOCK_HIT,
            SoundCategory.BLOCKS,
            1.0f,
            0.9f + worldIn.rand.nextFloat() * 0.1f,
        )
        worldIn.scheduleUpdate(lowerPos, this, TargetLogic.RESET_TIME_TICKS)
        if (shooter is net.minecraft.entity.player.EntityPlayerMP) {
            val distance = hitVec.distanceTo(Vec3d(shooter.posX, shooter.posY + shooter.eyeHeight, shooter.posZ))
            shooter.sendStatusMessage(
                net.minecraft.util.text.TextComponentTranslation(
                    "message.tacz.target_minecart.hit",
                    String.format("%.1f", damage),
                    String.format("%.2f", distance),
                ),
                true,
            )
        }
    }

    private fun resolveShape(state: IBlockState, facing: EnumFacing): AxisAlignedBB {
        val upper = state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER
        if (upper) {
            if (!state.getValue(STAND)) {
                return net.minecraft.block.Block.NULL_AABB ?: AxisAlignedBB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
            }
            return if (facing.axis == EnumFacing.Axis.X) {
                AxisAlignedBB(6.0 / 16, 0.0, 2.0 / 16, 10.0 / 16, 1.0, 14.0 / 16)
            } else {
                AxisAlignedBB(2.0 / 16, 0.0, 6.0 / 16, 14.0 / 16, 1.0, 10.0 / 16)
            }
        }
        if (!state.getValue(STAND)) {
            return AxisAlignedBB(6.0 / 16, 0.0, 6.0 / 16, 10.0 / 16, 4.0 / 16, 10.0 / 16)
        }
        return if (facing.axis == EnumFacing.Axis.X) {
            AxisAlignedBB(6.0 / 16, 0.0, 2.0 / 16, 10.0 / 16, 1.0, 14.0 / 16)
        } else {
            AxisAlignedBB(2.0 / 16, 0.0, 6.0 / 16, 14.0 / 16, 1.0, 10.0 / 16)
        }
    }

    private fun tileAt(blockAccess: IBlockAccess, pos: BlockPos, state: IBlockState): TargetTileEntity? {
        val lowerPos = if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) pos.down() else pos
        return blockAccess.getTileEntity(lowerPos) as? TargetTileEntity
    }

    private fun removeIfSame(worldIn: World, pos: BlockPos) {
        val state = worldIn.getBlockState(pos)
        if (state.block === this) {
            worldIn.setBlockToAir(pos)
        }
    }

    internal companion object {
        internal val FACING: PropertyDirection = BlockHorizontal.FACING
        internal val HALF: PropertyEnum<BlockDoublePlant.EnumBlockHalf> =
            PropertyEnum.create("half", BlockDoublePlant.EnumBlockHalf::class.java)
        internal val STAND: PropertyBool = PropertyBool.create("stand")
    }
}

internal class LegacyStatueBlock(path: String) : LegacyBaseBlock(path, Material.ROCK, SoundType.STONE) {
    init {
        setHardness(3.0f)
        setResistance(6.0f)
        defaultState = blockState.baseState
            .withProperty(FACING, EnumFacing.NORTH)
            .withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
    }

    override fun createBlockState(): BlockStateContainer = BlockStateContainer(this, FACING, HALF)

    override fun getMetaFromState(state: IBlockState): Int {
        var meta = state.getValue(FACING).horizontalIndex
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) meta = meta or 4
        return meta
    }

    override fun getStateFromMeta(meta: Int): IBlockState =
        defaultState
            .withProperty(FACING, EnumFacing.byHorizontalIndex(meta and 3))
            .withProperty(
                HALF,
                if (meta and 4 != 0) BlockDoublePlant.EnumBlockHalf.UPPER else BlockDoublePlant.EnumBlockHalf.LOWER,
            )

    override fun withRotation(state: IBlockState, rot: Rotation): IBlockState =
        state.withProperty(FACING, rot.rotate(state.getValue(FACING)))

    override fun withMirror(state: IBlockState, mirrorIn: Mirror): IBlockState =
        state.withProperty(FACING, mirrorIn.mirror(state.getValue(FACING)))

    override fun getRenderType(state: IBlockState): EnumBlockRenderType = EnumBlockRenderType.INVISIBLE

    override fun createNewTileEntity(worldIn: World, meta: Int): TileEntity? =
        if (meta and 4 == 0) StatueTileEntity() else null

    override fun canPlaceBlockAt(worldIn: World, pos: BlockPos): Boolean =
        super.canPlaceBlockAt(worldIn, pos) &&
            worldIn.getBlockState(pos).block.isReplaceable(worldIn, pos) &&
            worldIn.getBlockState(pos.up()).block.isReplaceable(worldIn, pos.up())

    override fun onBlockPlacedBy(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        placer: EntityLivingBase?,
        stack: ItemStack,
    ) {
        if (worldIn.isRemote) return
        val facing = (placer as? EntityPlayer)?.horizontalFacing ?: EnumFacing.NORTH
        val lower = state
            .withProperty(FACING, facing)
            .withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER)
        worldIn.setBlockState(pos, lower, 3)
        worldIn.setBlockState(pos.up(), lower.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.UPPER), 3)
    }

    override fun breakBlock(worldIn: World, pos: BlockPos, state: IBlockState) {
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER) {
            removeIfSame(worldIn, pos.up())
        } else {
            val lowerPos = pos.down()
            val lowerState = worldIn.getBlockState(lowerPos)
            if (lowerState.block === this) {
                dropStored(worldIn, lowerPos)
                worldIn.setBlockToAir(lowerPos)
                dropBlockAsItem(worldIn, lowerPos, lowerState, 0)
            }
        }
        super.breakBlock(worldIn, pos, state)
    }

    override fun getDrops(
        blockAccess: IBlockAccess,
        pos: BlockPos,
        state: IBlockState,
        fortune: Int,
    ): MutableList<ItemStack> {
        // 上半格不掉落；整座石像只在下半格结算一次（含手中枪械）。
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
            return mutableListOf()
        }
        val drops = super.getDrops(blockAccess, pos, state, fortune)
        val tile = blockAccess.getTileEntity(pos) as? StatueTileEntity
        if (tile != null && !tile.storedItem.isEmpty) {
            drops.add(tile.storedItem.copy())
        }
        return drops
    }

    override fun neighborChanged(
        state: IBlockState,
        worldIn: World,
        pos: BlockPos,
        blockIn: net.minecraft.block.Block,
        fromPos: BlockPos,
    ) {
        if (worldIn.isRemote) return
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.LOWER) {
            val above = worldIn.getBlockState(pos.up())
            if (above.block !== this || above.getValue(HALF) != BlockDoublePlant.EnumBlockHalf.UPPER) {
                worldIn.setBlockToAir(pos)
                dropBlockAsItem(worldIn, pos, state, 0)
            }
        } else {
            val below = worldIn.getBlockState(pos.down())
            if (below.block !== this || below.getValue(HALF) != BlockDoublePlant.EnumBlockHalf.LOWER) {
                worldIn.setBlockToAir(pos)
                dropBlockAsItem(worldIn, pos, state.withProperty(HALF, BlockDoublePlant.EnumBlockHalf.LOWER), 0)
            }
        }
    }

    override fun onBlockActivated(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        playerIn: EntityPlayer,
        hand: EnumHand,
        facing: EnumFacing,
        hitX: Float,
        hitY: Float,
        hitZ: Float,
    ): Boolean {
        if (worldIn.isRemote) {
            return true
        }
        val lowerPos = resolveLowerPos(pos, state)
        val tile = worldIn.getTileEntity(lowerPos) as? StatueTileEntity ?: return true
        val held = playerIn.getHeldItem(hand)
        if (!held.isEmpty && held.item is com.tacz.legacy.api.item.IGun && tile.storedItem.isEmpty) {
            val copy = held.copy()
            copy.count = 1
            tile.store(copy)
            held.shrink(1)
            // S7（§9.3）：进度 tacz:display_gun_placed。
            (playerIn as? net.minecraft.entity.player.EntityPlayerMP)?.let {
                registryName?.let { id ->
                    com.tacz.legacy.common.advancement.DisplayGunPlacedTrigger.get().trigger(it, id, copy)
                }
            }
            worldIn.playSound(null, lowerPos, SoundEvents.ENTITY_ITEMFRAME_ADD_ITEM, SoundCategory.BLOCKS, 1.0f, 1.0f)
            notifyBoth(worldIn, lowerPos)
            return true
        }
        if (held.isEmpty && !tile.storedItem.isEmpty) {
            InventoryHelper.spawnItemStack(worldIn, lowerPos.x + 0.5, lowerPos.y + 1.0, lowerPos.z + 0.5, tile.storedItem.copy())
            tile.clear()
            worldIn.playSound(null, lowerPos, SoundEvents.ENTITY_ITEMFRAME_REMOVE_ITEM, SoundCategory.BLOCKS, 1.0f, 1.0f)
            notifyBoth(worldIn, lowerPos)
            return true
        }
        return true
    }

    override fun isFullCube(state: IBlockState): Boolean = false

    override fun isOpaqueCube(state: IBlockState): Boolean = false

    private fun resolveLowerPos(pos: BlockPos, state: IBlockState): BlockPos =
        if (state.getValue(HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) pos.down() else pos

    private fun notifyBoth(worldIn: World, lowerPos: BlockPos) {
        val state = worldIn.getBlockState(lowerPos)
        worldIn.notifyBlockUpdate(lowerPos, state, state, 3)
        val upperPos = lowerPos.up()
        val upperState = worldIn.getBlockState(upperPos)
        if (upperState.block === this) {
            worldIn.notifyBlockUpdate(upperPos, upperState, upperState, 3)
        }
    }

    private fun dropStored(worldIn: World, lowerPos: BlockPos) {
        val tile = worldIn.getTileEntity(lowerPos) as? StatueTileEntity ?: return
        if (!tile.storedItem.isEmpty) {
            InventoryHelper.spawnItemStack(
                worldIn,
                lowerPos.x + 0.5,
                lowerPos.y + 1.0,
                lowerPos.z + 0.5,
                tile.storedItem.copy(),
            )
            tile.clear()
        }
    }

    private fun removeIfSame(worldIn: World, pos: BlockPos) {
        val state = worldIn.getBlockState(pos)
        if (state.block === this) {
            worldIn.setBlockToAir(pos)
        }
    }

    internal companion object {
        internal val FACING: PropertyDirection = BlockHorizontal.FACING
        internal val HALF: PropertyEnum<BlockDoublePlant.EnumBlockHalf> =
            PropertyEnum.create("half", BlockDoublePlant.EnumBlockHalf::class.java)
    }
}

internal class LegacyChunkLoaderBlock(path: String) : LegacyBaseBlock(path, Material.ROCK, SoundType.STONE) {
    init {
        setHardness(3.0f)
        setResistance(6.0f)
    }

    override fun createNewTileEntity(worldIn: World, meta: Int): TileEntity = ChunkLoaderTileEntity()

    override fun onBlockPlacedBy(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        placer: EntityLivingBase,
        stack: ItemStack,
    ) {
        super.onBlockPlacedBy(worldIn, pos, state, placer, stack)
        if (!worldIn.isRemote && placer is EntityPlayer) {
            (worldIn.getTileEntity(pos) as? ChunkLoaderTileEntity)?.let {
                it.ownerUuid = placer.uniqueID
                it.ownerName = placer.name
                it.markDirty()
            }
            enforceChunkLoaderLimit(worldIn, pos, placer, stack)
        }
    }

    /** 超过每玩家放置上限时拆除刚放的加载器，返还物品并提示；创造与 0（不限）放行。 */
    private fun enforceChunkLoaderLimit(
        world: World,
        pos: BlockPos,
        player: EntityPlayer,
        stack: ItemStack,
    ) {
        val limit = LegacyConfigManager.server.chunkLoaderLimitPerPlayer
        if (limit <= 0 || player.capabilities.isCreativeMode) return
        val uuid = player.uniqueID
        val count = world.loadedTileEntityList.count {
            it is ChunkLoaderTileEntity && it.ownerUuid == uuid
        }
        if (count <= limit) return
        world.setBlockToAir(pos)
        if (!player.inventory.addItemStackToInventory(stack)) {
            InventoryHelper.spawnItemStack(world, pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), stack)
        }
        player.sendMessage(TextComponentTranslation("message.tacz.chunk_loader.limit_reached", limit))
    }

    override fun onBlockActivated(
        worldIn: World,
        pos: BlockPos,
        state: IBlockState,
        playerIn: EntityPlayer,
        hand: EnumHand,
        facing: EnumFacing,
        hitX: Float,
        hitY: Float,
        hitZ: Float,
    ): Boolean {
        if (worldIn.isRemote) {
            return true
        }
        if (worldIn.getTileEntity(pos) !is ChunkLoaderTileEntity) {
            return true
        }
        playerIn.openGui(TACZLegacy, LegacyGuiIds.CHUNK_LOADER, worldIn, pos.x, pos.y, pos.z)
        return true
    }

    override fun onBlockAdded(worldIn: World, pos: BlockPos, state: IBlockState) {
        super.onBlockAdded(worldIn, pos, state)
        (worldIn.getTileEntity(pos) as? ChunkLoaderTileEntity)?.refresh()
    }

    override fun onNeighborChange(world: IBlockAccess, pos: BlockPos, neighbor: BlockPos) {
        val worldIn = world as? World ?: return
        (worldIn.getTileEntity(pos) as? ChunkLoaderTileEntity)?.refresh()
    }

    override fun breakBlock(worldIn: World, pos: BlockPos, state: IBlockState) {
        (worldIn.getTileEntity(pos) as? ChunkLoaderTileEntity)?.onBroken()
        super.breakBlock(worldIn, pos, state)
    }
}
