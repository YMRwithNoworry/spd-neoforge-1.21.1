package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * 沉没的怨祠：坐落在怨渊海海床上的密封祭坛。
 *
 * <p>整座建筑由怨祠砖砌成，地基与外壳完全封闭，因此内部是干燥的，充满了由黯蚀液金块照亮的
 * “液态金属蒸汽”。中心是黯蚀反应釜的残骸，四周散落液金碎块。玩家需要自己破墙进入。</p>
 */
public class SunkenGrievetempleFeature extends Feature<NoneFeatureConfiguration> {

    private static final int RADIUS = 7;
    private static final int WALL_TOP = 5;
    private static final int ROOF = 6;
    private static final double INNER_RADIUS = 4.6D;
    private static final double INNER_RADIUS_SQR = INNER_RADIUS * INNER_RADIUS;
    private static final double CRUST_EDGE = RADIUS - 1.5D;
    private static final double CRUST_EDGE_SQR = CRUST_EDGE * CRUST_EDGE;
    private static final double DEBRIS_EXCLUSION = 1.6D;
    private static final double DEBRIS_EXCLUSION_SQR = DEBRIS_EXCLUSION * DEBRIS_EXCLUSION;
    private static final int RADIUS_SQR = RADIUS * RADIUS;

    /** 四向与四角的液金/碎块偏移，避免每次生成都分配 int[]。 */
    private static final int[][] CARDINAL_OFFSETS = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};

    private static final int[][] CORNER_OFFSETS = {{3, 3}, {3, -3}, {-3, 3}, {-3, -3}};

    private static final int[][] WALL_CHECK_OFFSETS = {
        {RADIUS + 1, 0}, {-RADIUS - 1, 0}, {0, RADIUS + 1}, {0, -RADIUS - 1}
    };

    public SunkenGrievetempleFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        // 海藻、珊瑚、海床都在“海床高度”附近，直接向下找到第一块实心地面作为地基。
        // placed_feature 已用 OCEAN_FLOOR_WG 放好原点，这里直接复用 origin.y，不再查高度图。
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(origin.getX(), origin.getY(), origin.getZ());
        while (cursor.getY() > level.getMinBuildHeight() && !level.getBlockState(cursor).isSolid()) {
            cursor.move(Direction.DOWN);
        }
        BlockPos base = cursor.above();
        if (level.getBlockState(base).isSolid()) {
            return false;
        }
        BlockPos ground = base.below();
        if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
            return false;
        }
        // 需要足够的水深：祭坛顶部必须仍然没入水中，避免半座建筑露出海面。
        if (!level.getBlockState(base.above(ROOF + 1)).is(Blocks.WATER)) {
            return false;
        }
        for (int[] offset : WALL_CHECK_OFFSETS) {
            if (!level.getBlockState(base.above(ROOF + 1).offset(offset[0], 0, offset[1])).is(Blocks.WATER)) {
                return false;
            }
        }

        BlockState brick = Spd.GRUDGE_SHRINE_BRICKS.get().defaultBlockState();
        BlockState crust = Spd.GRUDGE_ABYSSAL_DEEPSLATE.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState gold = Spd.DARK_ERODED_LIQUID_GOLD_BLOCK.get().defaultBlockState();

        for (int dy = 0; dy <= ROOF; dy++) {
            for (int dx = -RADIUS; dx <= RADIUS; dx++) {
                for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                    int distanceSqr = dx * dx + dz * dz;
                    if (distanceSqr > RADIUS_SQR) {
                        continue;
                    }
                    BlockPos pos = base.offset(dx, dy, dz);
                    boolean floorLayer = dy == 0;
                    boolean roofLayer = dy == ROOF;
                    boolean inner = distanceSqr <= INNER_RADIUS_SQR && dy >= 1 && dy <= WALL_TOP;
                    if (floorLayer || roofLayer || !inner) {
                        // 地基用怨渊板岩，其余用怨祠砖
                        level.setBlock(pos, floorLayer && distanceSqr > CRUST_EDGE_SQR ? crust : brick, 2);
                    } else {
                        level.setBlock(pos, air, 2);
                    }
                }
            }
        }

        // 中央祭坛与反应釜残骸
        BlockPos floorCenter = base.above(1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(floorCenter.offset(dx, 0, dz), brick, 2);
            }
        }
        level.setBlock(floorCenter.above(1), Spd.DARK_EROSION_REACTION_VESSEL.get().defaultBlockState(), 2);
        for (int[] offset : CARDINAL_OFFSETS) {
            level.setBlock(floorCenter.offset(offset[0], 0, offset[1]), gold, 2);
            level.setBlock(floorCenter.offset(offset[0], 1, offset[1]), gold, 2);
        }
        // 内部四角的液金柱
        for (int[] offset : CORNER_OFFSETS) {
            for (int i = 0; i < 3; i++) {
                level.setBlock(floorCenter.offset(offset[0], i, offset[1]), i == 0 ? brick : gold, 2);
            }
        }
        // 内部散落的碎块
        for (int i = 0; i < 6; i++) {
            int dx = random.nextInt(9) - 4;
            int dz = random.nextInt(9) - 4;
            if (dx * dx + dz * dz < DEBRIS_EXCLUSION_SQR) {
                continue;
            }
            level.setBlock(floorCenter.offset(dx, 0, dz), random.nextBoolean() ? crust : brick, 2);
        }

        return true;
    }
}
