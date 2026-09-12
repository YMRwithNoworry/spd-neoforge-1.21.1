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
    protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override
    public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        return false;
    }
}
