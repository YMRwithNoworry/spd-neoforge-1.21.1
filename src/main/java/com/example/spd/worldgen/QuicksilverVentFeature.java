package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 液金涌泉：海底地壳裂缝。
 *
 * <p>生成一圈怨渊板岩外壳、中央数格高的黯蚀液金柱，并在周围把海床替换成高概率的赤怨矿脉，
 * 形成高风险高收益的深海采矿点。靠近涌泉的持续伤害由事件监听处理。</p>
 */
public class QuicksilverVentFeature extends Feature<NoneFeatureConfiguration> {

    private static final int MIN_RIM = 2;
    private static final int MAX_EXTRA_RIM = 2;
    private static final float ORE_CHANCE = 0.35F;

    public QuicksilverVentFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, origin.getX(), origin.getZ());
        BlockPos ventBase = new BlockPos(origin.getX(), floorY, origin.getZ());

        if (!level.getBlockState(ventBase).is(Blocks.WATER)) {
            return false;
        }
        BlockPos groundPos = ventBase.below();
        if (!level.getBlockState(groundPos).isFaceSturdy(level, groundPos, Direction.UP)) {
            return false;
        }

        BlockState crust = Spd.GRUDGE_ABYSSAL_DEEPSLATE.get().defaultBlockState();
        BlockState liquidGold = Spd.DARK_ERODED_LIQUID_GOLD_BLOCK.get().defaultBlockState();
        int rim = MIN_RIM + random.nextInt(MAX_EXTRA_RIM);

        // 1) 先立起中央的液金柱，喷口本体必须保留在中心。
        int columnHeight = 2 + random.nextInt(4);
        for (int i = 0; i < columnHeight; i++) {
            BlockPos pos = ventBase.above(i);
            if (!level.getBlockState(pos).is(Blocks.WATER)) {
                break;
            }
            level.setBlock(pos, liquidGold, 2);
        }

        // 2) 再铺开周围的板岩外壳与赤怨矿脉，中心留给液金柱。
        for (int dx = -rim; dx <= rim; dx++) {
            for (int dz = -rim; dz <= rim; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > rim + 0.4D) {
                    continue;
                }
                BlockPos base = ventBase.offset(dx, 0, dz);
                if (level.getBlockState(base).is(Blocks.WATER)) {
                    level.setBlock(base, crust, 2);
                }
                if (distance <= rim - 0.5D
                        && random.nextFloat() < ORE_CHANCE
                        && level.getBlockState(base.below()).isFaceSturdy(level, base.below(), Direction.UP)) {
                    level.setBlock(base.below(), Spd.SCARLET_GRUDGE_ORE.get().defaultBlockState(), 2);
                }
            }
        }

        return true;
    }
}
