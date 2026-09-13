package com.example.spd.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * 黯金沉泥：怨渊海海床与沉没怨祠周围的淤泥层方块。
 *
 * <p>它是可放置、可挖取的普通方块，并可作为黯蚀反应釜的输入（30% 概率产出模组矿石）。</p>
 *
 * <p><b>当前状态：B 环骨架。</b>刻意继承原版 {@link Block}（<b>不</b>继承 {@code BlightGritBlock}），
 * 以避免与另一条工作线耦合（PLAN §3.2 / §8-R5）；本类只需 {@code codec()}。</p>
 */
public class DarkGoldSiltBlock extends Block {

    public static final MapCodec<DarkGoldSiltBlock> CODEC = simpleCodec(DarkGoldSiltBlock::new);

    public DarkGoldSiltBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }
}
