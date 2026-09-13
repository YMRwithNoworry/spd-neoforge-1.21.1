package com.example.spd.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 恨脉海刺：怨渊海海床的光源植物，替代原版海泡菜在该群系里的生态位。
 *
 * <p>行为照原版海泡菜：可叠 1～4 株、需水、亮度随数量提升、骨粉可增殖。光色由贴图表现，光等级由方块属性给出。</p>
 */
public class HateveinSeaPickleBlock extends SeaPickleBlock {

    public static final MapCodec<HateveinSeaPickleBlock> CODEC = simpleCodec(HateveinSeaPickleBlock::new);

    public HateveinSeaPickleBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /**
     * 返回本模组方块自己的 CODEC。
     *
     * <p>{@link SeaPickleBlock#codec()} 已把返回类型固定为 {@code MapCodec<SeaPickleBlock>}（泛型不变，
     * {@code MapCodec<HateveinSeaPickleBlock>} 不是它的子类型），因此这里做一次受控的未检查转换。</p>
     */
    @Override
    @SuppressWarnings("unchecked")
    public MapCodec<SeaPickleBlock> codec() {
        return (MapCodec<SeaPickleBlock>) (MapCodec<?>) CODEC;
    }

    /**
     * 骨粉增殖：在原版半径内找海床播种本模组海刺；一株都没种上才退回原版逻辑。
     *
     * <p>原版 {@link SeaPickleBlock#performBonemeal} 硬编码了 {@code minecraft:coral_blocks} 与
     * {@code minecraft:sea_pickle}，直接继承会种出原版海泡菜，因此必须覆写。</p>
     */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (isDead(state)) {
            return;
        }
        boolean planted = false;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                // 与原版 performBonemeal 的 1/6 概率保持一致
                if (random.nextInt(6) != 0) {
                    continue;
                }
                BlockPos target = pos.offset(dx, 0, dz);
                if (!level.getBlockState(target).is(Blocks.WATER)) {
                    continue;
                }
                BlockState candidate = defaultBlockState()
                        .setValue(PICKLES, random.nextInt(MAX_PICKLES) + 1)
                        .setValue(WATERLOGGED, true);
                if (!candidate.canSurvive(level, target)) {
                    continue;
                }
                level.setBlock(target, candidate, 3);
                planted = true;
            }
        }
        if (planted) {
            level.setBlock(pos, state.setValue(PICKLES, MAX_PICKLES), 2);
        } else {
            super.performBonemeal(level, random, pos, state);
        }
    }
}
