package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 怨绞藻森林：在海底向上生长 2～13 节的怨绞藻。
 *
 * <p>与原版海带 {@code minecraft:kelp} 的区别在于茎干与顶端使用本模组的方块，且长度更长。</p>
 */
public class GrievetangleKelpFeature extends Feature<NoneFeatureConfiguration> {

    private static final int MIN_HEIGHT = 2;
    private static final int MAX_EXTRA_HEIGHT = 12;

    public GrievetangleKelpFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, origin.getX(), origin.getZ());
        BlockPos cursor = new BlockPos(origin.getX(), floorY, origin.getZ());
        if (!level.getBlockState(cursor).is(Blocks.WATER)) {
            return false;
        }

        BlockState plant = Spd.GRIEVETANGLE_KELP_PLANT.get().defaultBlockState();
        BlockState head = Spd.GRIEVETANGLE_KELP.get().defaultBlockState();
        int height = MIN_HEIGHT + random.nextInt(MAX_EXTRA_HEIGHT);
        int placed = 0;

        for (int i = 0; i < height; i++) {
            if (!level.getBlockState(cursor).is(Blocks.WATER)) {
                break;
            }
            boolean top = i == height - 1;
            BlockState state = top
                    ? head.setValue(GrowingPlantHeadBlock.AGE, random.nextInt(6) + 19)
                    : plant;
            if (!state.canSurvive(level, cursor)) {
                break;
            }
            level.setBlock(cursor, state, 2);
            placed++;
            cursor = cursor.above();
        }

        return placed > 0;
    }
}
