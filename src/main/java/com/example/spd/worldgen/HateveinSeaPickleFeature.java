package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 恨脉海刺成簇特征：在怨渊海海床（OCEAN_FLOOR）附近成簇放置 {@code spd:hatevein_sea_pickle}。
 *
 * <p>结构照原版 {@code minecraft:sea_pickle} 特征与项目现有的 {@code GrievetangleKelpFeature}，
 * 配置用 {@link NoneFeatureConfiguration}（与 {@code QuicksilverVentFeature} / {@code GrievetangleKelpFeature} 一致，
 * 不用 {@code CountConfiguration}）。</p>
 *
 * <p>单次特征实例最多试 {@value #TRIES} 株：每株在原点 ±8 的抖动范围内取 {@code OCEAN_FLOOR} 高度，
 * 只有目标格是水、且海刺的 {@code canSurvive} 通过时才落块（PLAN §5.6）。</p>
 */
public class HateveinSeaPickleFeature extends Feature<NoneFeatureConfiguration> {

    /** 单次特征实例最多尝试的海刺株数（PLAN §5.6 的 {@code TRIES = 8}）。 */
    private static final int TRIES = 8;

    /** 与原版 {@code SeaPickleFeature} 一致的 ±8 格抖动半径（取模上限）。 */
    private static final int JITTER = 8;

    public HateveinSeaPickleFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int placed = 0;

        for (int i = 0; i < TRIES; i++) {
            int x = origin.getX() + random.nextInt(JITTER) - random.nextInt(JITTER);
            int z = origin.getZ() + random.nextInt(JITTER) - random.nextInt(JITTER);
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            BlockPos target = new BlockPos(x, y, z);

            // 1～4 株、含水，与原版海泡菜一致；能不能长由 canSurvive（父类 mayPlaceOn）判定。
            BlockState state = Spd.HATEVEIN_SEA_PICKLE.get().defaultBlockState()
                    .setValue(SeaPickleBlock.PICKLES, random.nextInt(SeaPickleBlock.MAX_PICKLES) + 1)
                    .setValue(SeaPickleBlock.WATERLOGGED, true);

            if (level.getBlockState(target).is(Blocks.WATER) && state.canSurvive(level, target)) {
                level.setBlock(target, state, 2);
                placed++;
            }
        }

        return placed > 0;
    }
}
