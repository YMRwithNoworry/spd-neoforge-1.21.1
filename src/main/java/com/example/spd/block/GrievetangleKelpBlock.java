package com.example.spd.block;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 怨绞藻的顶端方块（对应原版海带 {@code minecraft:kelp}）。
 *
 * <p>只能在水源方块中生长，随机刻向上延伸，底端由 {@link GrievetangleKelpPlantBlock} 承接。
 * 接触效果（减速与怨恨）由事件监听统一处理。</p>
 */
public class GrievetangleKelpBlock extends GrowingPlantHeadBlock implements LiquidBlockContainer {

    public static final MapCodec<GrievetangleKelpBlock> CODEC = simpleCodec(GrievetangleKelpBlock::new);
    protected static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 9.0, 16.0);
    private static final double GROW_PER_TICK_PROBABILITY = 0.14;

    public GrievetangleKelpBlock(BlockBehaviour.Properties properties) {
        // 与原版海带一致：scheduleFluidTicks = true，水流更新才会作用到藻体所在的这一格。
        super(properties, Direction.UP, SHAPE, true, GROW_PER_TICK_PROBABILITY);
    }

    @Override
    protected MapCodec<? extends GrowingPlantHeadBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean canGrowInto(BlockState state) {
        return state.is(Blocks.WATER);
    }

    @Override
    protected Block getBodyBlock() {
        return com.example.spd.Spd.GRIEVETANGLE_KELP_PLANT.get();
    }

    @Override
    protected boolean canAttachTo(BlockState state) {
        return !state.is(com.example.spd.Spd.DARK_ERODED_LIQUID_GOLD_BLOCK.get());
    }

    @Override
    public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        return false;
    }

    /**
     * 藻体所在的这一格永久含水（与原版海带一致）。
     *
     * <p>不覆写时父类返回 {@code Fluids.EMPTY}，游戏内这一格就是“干”的：水体在该处断开、
     * 实体也不会被判定为在水里。海带类方块靠这个流体状态而不是 {@code WATERLOGGED} 属性含水。</p>
     */
    @Override
    protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override
    protected int getBlocksToGrowWhenBonemealed(RandomSource random) {
        return 1;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluidState = context.getLevel().getFluidState(context.getClickedPos());
        return fluidState.is(FluidTags.WATER) && fluidState.getAmount() == 8
                ? super.getStateForPlacement(context)
                : null;
    }
}
