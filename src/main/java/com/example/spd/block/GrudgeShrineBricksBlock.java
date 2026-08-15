package com.example.spd.block;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class GrudgeShrineBricksBlock extends Block {
    public static final int SPREAD_INTERVAL_TICKS = 2 * 60 * 20;

    public GrudgeShrineBricksBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, SPREAD_INTERVAL_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        spreadToNeighbors(level, pos);
        level.scheduleTick(pos, this, SPREAD_INTERVAL_TICKS);
    }

    private void spreadToNeighbors(ServerLevel level, BlockPos sourcePos) {
        for (Direction direction : Direction.values()) {
            BlockPos targetPos = sourcePos.relative(direction);
            BlockState targetState = level.getBlockState(targetPos);
            if (!canInfect(level, targetPos, targetState)) {
                continue;
            }
            level.setBlock(targetPos, Spd.GRUDGE_SHRINE_BRICKS.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private boolean canInfect(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir()
                && !state.is(Spd.GRUDGE_SHRINE_BRICKS.get())
                && state.getFluidState().isEmpty()
                && !state.hasBlockEntity()
                && state.getDestroySpeed(level, pos) >= 0.0F;
    }
}
