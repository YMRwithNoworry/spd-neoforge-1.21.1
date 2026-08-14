package com.example.spd.block;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;

public final class HatefulGrassBlock extends GrassBlock {
    public HatefulGrassBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    private static boolean canRemainGrass(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (aboveState.is(Blocks.SNOW) && aboveState.getValue(SnowLayerBlock.LAYERS) == 1) {
            return true;
        }
        if (aboveState.getFluidState().getAmount() == 8) {
            return false;
        }

        int blockedLight = LightEngine.getLightBlockInto(
                level,
                state,
                pos,
                aboveState,
                abovePos,
                Direction.UP,
                aboveState.getLightBlock(level, abovePos));
        return blockedLight < level.getMaxLightLevel();
    }

    private static boolean canSpreadTo(BlockState state, LevelReader level, BlockPos pos) {
        return canRemainGrass(state, level, pos) && !level.getFluidState(pos.above()).is(FluidTags.WATER);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!canRemainGrass(state, level, pos)) {
            if (level.isAreaLoaded(pos, 1)) {
                level.setBlockAndUpdate(pos, Spd.HATEFUL_DIRT.get().defaultBlockState());
            }
            return;
        }

        if (!level.isAreaLoaded(pos, 3) || level.getMaxLocalRawBrightness(pos.above()) < 9) {
            return;
        }

        BlockState grassState = this.defaultBlockState();
        for (int attempt = 0; attempt < 4; attempt++) {
            BlockPos targetPos = pos.offset(
                    random.nextInt(3) - 1,
                    random.nextInt(5) - 3,
                    random.nextInt(3) - 1);
            if (level.getBlockState(targetPos).is(Spd.HATEFUL_DIRT.get())
                    && canSpreadTo(grassState, level, targetPos)) {
                boolean snowy = level.getBlockState(targetPos.above()).is(Blocks.SNOW);
                level.setBlockAndUpdate(targetPos, grassState.setValue(SNOWY, snowy));
            }
        }
    }
}
