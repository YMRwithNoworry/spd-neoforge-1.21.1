package com.example.spd.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 黯蚀黑砂：海底的黑色金属砂砾。
 *
 * <p>行走速度系数更低，踩上去有下陷、粘滞的感觉。为避免海底地形在洞穴/临空边缘大量下落并生成掉落物，
 * 该类不再继承原版下落方块。</p>
 */
public class BlightGritBlock extends Block {



    public BlightGritBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }


}
