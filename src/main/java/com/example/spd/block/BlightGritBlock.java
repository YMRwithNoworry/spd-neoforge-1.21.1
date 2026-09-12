package com.example.spd.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 黯蚀黑砂：海底的黑色金属砂砾。
 *
 * <p>保留原版沙子的重力行为，但行走速度系数更低，踩上去有下陷、粘滞的感觉。</p>
 */
public class BlightGritBlock extends FallingBlock {

    public static final MapCodec<BlightGritBlock> CODEC = simpleCodec(BlightGritBlock::new);

    public BlightGritBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends FallingBlock> codec() {
        return CODEC;
    }
}
