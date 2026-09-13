package com.example.spd.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 黯蚀海晶石：怨渊海的深海高级建材（液态金属包裹的晶体）。
 *
 * <p>它是深度压力机制的作用对象之一：Y &ge; 40 时每 40 tick 自检一次，超压则崩解为普通沙砾并释放怨恨气体。</p>
 */
public class DarkErodedSeaCrystalBlock extends Block {

    public static final MapCodec<DarkErodedSeaCrystalBlock> CODEC =
            simpleCodec(DarkErodedSeaCrystalBlock::new);

    public DarkErodedSeaCrystalBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            SpdDepthPressure.schedule(level, pos, this);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SpdDepthPressure.run(level, pos, state);
    }

    /**
     * 兜底补排深度压力自检：世界生成写下的方块不经过 {@code onPlace}，被扰动时在这里补排一次
     * （{@link SpdDepthPressure#schedule} 在崩解高度以下会自行跳过，因此不会造成常驻 tick）。
     */
    @Override
    protected void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block block,
            BlockPos fromPos,
            boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        SpdDepthPressure.schedule(level, pos, this);
    }
}
