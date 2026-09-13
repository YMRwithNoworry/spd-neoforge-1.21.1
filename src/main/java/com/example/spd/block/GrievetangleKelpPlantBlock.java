package com.example.spd.block;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.GrowingPlantBodyBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * 怨绞藻的茎干方块（对应原版海带茎 {@code minecraft:kelp_plant}）。
 *
 * <p>随机刻与顶端方块联动向上生长；接触效果（减速与怨恨）由事件监听统一处理。</p>
 */
public class GrievetangleKelpPlantBlock extends GrowingPlantBodyBlock implements LiquidBlockContainer {

    public static final MapCodec<GrievetangleKelpPlantBlock> CODEC =
            simpleCodec(GrievetangleKelpPlantBlock::new);

    public GrievetangleKelpPlantBlock(BlockBehaviour.Properties properties) {
        // 与原版海带茎一致：scheduleFluidTicks = true，水流更新才会作用到藻体所在的这一格。
        super(properties, Direction.UP, Shapes.block(), true);
    }

    @Override
    protected MapCodec<? extends GrowingPlantBodyBlock> codec() {
        return CODEC;
    }

    @Override
    protected GrowingPlantHeadBlock getHeadBlock() {
        return (GrowingPlantHeadBlock) Spd.GRIEVETANGLE_KELP.get();
    }

    @Override
    protected boolean canAttachTo(BlockState state) {
        return !state.is(Spd.DARK_ERODED_LIQUID_GOLD_BLOCK.get());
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
     * 藻茎所在的这一格永久含水（与原版海带茎一致）。
     *
     * <p>不覆写时父类返回 {@code Fluids.EMPTY}，游戏内这一格就是“干”的：水体在该处断开、
     * 实体也不会被判定为在水里。海带类方块靠这个流体状态而不是 {@code WATERLOGGED} 属性含水。</p>
     */
    @Override
    protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }
}
