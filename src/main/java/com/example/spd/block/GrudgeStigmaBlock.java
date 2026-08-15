package com.example.spd.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class GrudgeStigmaBlock extends Block {
    private static final float MINING_SPEED_MULTIPLIER = 0.7F;

    public GrudgeStigmaBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return super.getDestroyProgress(state, player, level, pos) * MINING_SPEED_MULTIPLIER;
    }
}
