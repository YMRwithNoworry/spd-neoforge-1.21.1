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
 * 黯金沉泥层特征：在怨渊海海床铺一层 {@code spd:dark_gold_silt}，并在沉没怨祠周围补一圈淤泥环带。
 *
 * <p>只替换 {@code spd:blightgrit} / {@code minecraft:gravel} / {@code minecraft:sand}，
 * 不替换水、空气、岩石与已有植被（PLAN §5.5-4）。</p>
 *
 * <p>放置参数（PLAN §5.5「放置参数初稿」）：主斑块半径 {@code 3 + random.nextInt(4)} → 3～6，
 * 厚度 {@code 1 + random.nextInt(2)} → 1～2 格；只在 {@code y < 62} 且 {@code y > level.getMinBuildHeight()}、
 * 且目标格正上方是 {@code minecraft:water} 时铺设。若在 base 的径向 8～14、向下 0～4 内找到
 * {@code spd:grudge_shrine_bricks}，额外铺 1～3 格厚的环形淤泥。返回 {@code placed > 0}。</p>
 */
public class DarkGoldSiltLayerFeature extends Feature<NoneFeatureConfiguration> {

    /** 主淤泥斑块的最小半径。 */
    private static final int MIN_PATCH_RADIUS = 3;

    /** 主淤泥斑块半径的随机上限（不含），{@code 3 + nextInt(4)} → 3～6。 */
    private static final int MAX_EXTRA_PATCH_RADIUS = 4;

    /** 淤泥层的最小厚度（格）。 */
    private static final int MIN_THICKNESS = 1;

    /** 淤泥层厚度的随机上限（不含），{@code 1 + nextInt(2)} → 1～2。 */
    private static final int MAX_EXTRA_THICKNESS = 2;

    /** 沉没怨祠环带的厚度随机上限（不含），{@code 1 + nextInt(3)} → 1～3。 */
    private static final int MAX_EXTRA_RING_THICKNESS = 3;

    /** 淤泥的 Y 上限：只有 {@code y < 62} 才铺（§5.5 的“只在海床附近”）。 */
    private static final int MAX_SILT_Y = 62;

    /** 怨祠探测环带的内径（水平）。 */
    private static final int SHRINE_RING_MIN_RADIUS = 8;

    /** 怨祠探测环带的外径（水平），同时也是环带淤泥的外径。 */
    private static final int SHRINE_RING_MAX_RADIUS = 14;

    /** 怨祠探测的向下深度（从海床基准起 0～4 格）。 */
    private static final int SHRINE_SEARCH_DEPTH = 4;

    /** 怨祠探测的取样步长（格）。怨祠砖成片分布，隔一格取样即可稳定命中，成本降到约 1/4。 */
    private static final int SHRINE_PROBE_STRIDE = 2;

    /**
     * 局部找海床时从基准 Y 往上预留的高度。
     *
     * <p>特征原点已经由 placed_feature 的 {@code OCEAN_FLOOR_WG} 高度图放好，因此同一片
     * 淤泥斑块内不必为每一列再调一次 {@code level.getHeight()}（后者会触发整块高度图重建）。
     * 从已知海床附近往下扫即可；只有极端陡坡才会超出局部扫描范围。</p>
     */
    private static final int SEA_FLOOR_SCAN_UP = 4;

    /** 局部海床扫描的最大下落距离（格），防止在无底洞/深海沟里扫到世界底部。 */
    private static final int SEA_FLOOR_MAX_DROP = 32;

    /** 整柱都是水/空气（找不到海床）时的哨兵值。 */
    private static final int NO_SEAFLOOR = Integer.MIN_VALUE;

    public DarkGoldSiltLayerFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int baseX = origin.getX();
        int baseZ = origin.getZ();

        // 先在原点柱上定位海床表层；原点柱不在水下（露头/岸边）就直接放弃。
        // 原点 Y 已经来自 OCEAN_FLOOR_WG 高度图，这里直接往下扫，不再重复调用 getHeight。
        int baseY = findSeafloorY(level, baseX, baseZ, origin.getY());
        if (baseY == NO_SEAFLOOR || !isWaterAbove(level, baseX, baseY, baseZ)) {
            return false;
        }

        BlockState silt = Spd.DARK_GOLD_SILT.get().defaultBlockState();
        int radius = MIN_PATCH_RADIUS + random.nextInt(MAX_EXTRA_PATCH_RADIUS);
        int thickness = MIN_THICKNESS + random.nextInt(MAX_EXTRA_THICKNESS);
        int placed = 0;

        // 1. 主淤泥斑块：圆形，边缘做一点随机毛糙。距离比较用平方，避免每次 sqrt。
        double outerEdge = radius + 0.4D;
        double innerEdge = radius - 1.5D;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int distanceSqr = dx * dx + dz * dz;
                if (distanceSqr > outerEdge * outerEdge) {
                    continue;
                }
                if (distanceSqr > innerEdge * innerEdge && random.nextFloat() < 0.35F) {
                    continue;
                }
                placed += placeSiltColumn(level, baseX + dx, baseZ + dz, thickness, silt, baseY);
            }
        }

        // 2. 沉没怨祠环带：探测到怨祠砖才补一圈淤泥。
        if (hasShrineNearby(level, baseX, baseY, baseZ)) {
            int ringThickness = MIN_THICKNESS + random.nextInt(MAX_EXTRA_RING_THICKNESS);
            double ringMin = SHRINE_RING_MIN_RADIUS - 0.4D;
            double ringMax = SHRINE_RING_MAX_RADIUS + 0.4D;
            for (int dx = -SHRINE_RING_MAX_RADIUS; dx <= SHRINE_RING_MAX_RADIUS; dx++) {
                for (int dz = -SHRINE_RING_MAX_RADIUS; dz <= SHRINE_RING_MAX_RADIUS; dz++) {
                    int distanceSqr = dx * dx + dz * dz;
                    if (distanceSqr < ringMin * ringMin || distanceSqr > ringMax * ringMax) {
                        continue;
                    }
                    placed += placeSiltColumn(level, baseX + dx, baseZ + dz, ringThickness, silt, baseY);
                }
            }
        }

        return placed > 0;
    }

    /**
     * 在单根柱子（x, z）上自海床表层向下铺淤泥。
     *
     * <p>顶层要求正上方是水（避免在海平面以上铺淤泥）；往下每一层只要求前一层刚铺成了淤泥
     * （即“上方是水或本次刚铺下的淤泥”），并受 {@link #MAX_SILT_Y} 与 {@code level.getMinBuildHeight()} 约束。
     * 遇到不可替换的方块立即停止，不替换水、空气、岩石与海刺。</p>
     *
     * @return 该柱实际铺下的淤泥格数
     */
    private int placeSiltColumn(
            WorldGenLevel level, int x, int z, int thickness, BlockState silt, int baseY) {
        int topY = findSeafloorY(level, x, z, baseY + SEA_FLOOR_SCAN_UP);
        if (topY == NO_SEAFLOOR || !isWaterAbove(level, x, topY, z)) {
            return 0;
        }
        int placed = 0;
        for (int i = 0; i < thickness; i++) {
            int y = topY - i;
            if (y >= MAX_SILT_Y || y <= level.getMinBuildHeight()) {
                break;
            }
            BlockPos pos = new BlockPos(x, y, z);
            if (!isSiltReplaceable(level.getBlockState(pos))) {
                break;
            }
            level.setBlock(pos, silt, 2);
            placed++;
        }
        return placed;
    }

    /**
     * 从给定起始 Y 向下找到第一块海床（非水、非空气）方块。
     *
     * <p>不调用 {@code level.getHeight()}：placed_feature 已经用 {@code OCEAN_FLOOR_WG}
     * 高度图放好了原点，而 {@code WorldGenRegion.getHeight()} 在高度图未 prime 时会重建整块
     * 高度图。局部往下扫既便宜，又能和同一片淤泥斑块共享基准 Y。</p>
     *
     * @return 海床表层方块的 Y；下落超过 {@link #SEA_FLOOR_MAX_DROP} 或整柱都是水/空气时返回
     *     {@link #NO_SEAFLOOR}
     */
    private static int findSeafloorY(WorldGenLevel level, int x, int z, int startY) {
        int top = Math.min(startY, level.getMaxBuildHeight() - 1);
        int bottom = Math.max(level.getMinBuildHeight(), top - SEA_FLOOR_MAX_DROP);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, top, z);
        while (cursor.getY() > bottom && !isGround(level.getBlockState(cursor))) {
            cursor.move(Direction.DOWN);
        }
        return isGround(level.getBlockState(cursor)) ? cursor.getY() : NO_SEAFLOOR;
    }

    /** 目标格正上方（{@code y + 1}）是否是水。 */
    private static boolean isWaterAbove(WorldGenLevel level, int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y + 1, z)).is(Blocks.WATER);
    }

    /** 海床判定：非空气、非水（比 {@code isSolid()} 更稳，兼容本模组的自定义沉积物）。 */
    private static boolean isGround(BlockState state) {
        return !state.isAir() && !state.is(Blocks.WATER);
    }

    /** 淤泥可替换目标：{@code spd:blightgrit} / {@code minecraft:gravel} / {@code minecraft:sand}。 */
    private static boolean isSiltReplaceable(BlockState state) {
        return state.is(Spd.BLIGHTGRIT.get()) || state.is(Blocks.GRAVEL) || state.is(Blocks.SAND);
    }

    /**
     * 在 base 的径向 8～14、向下 0～4 内探测 {@code spd:grudge_shrine_bricks}。
     *
     * <p>按 {@link #SHRINE_PROBE_STRIDE} 格取样：完整扫描要读 π(14²−8²)≈415 列 × 5 层 ≈
     * <b>2075</b> 次 {@code getBlockState}，而本特征每个区块会尝试 {@code count=5} 次，等于每区块
     * 上万次纯探测读取。怨祠砖是成片的结构方块，隔一格取样仍能稳定命中，成本却降到约 1/4。
     * 这里本来就只是“附近有没有怨祠”的启发式判断，只决定要不要额外铺一圈淤泥。</p>
     *
     * @return 探测到任意一块怨祠砖返回 {@code true}
     */
    private static boolean hasShrineNearby(WorldGenLevel level, int baseX, int baseY, int baseZ) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double ringMin = SHRINE_RING_MIN_RADIUS - 0.4D;
        double ringMax = SHRINE_RING_MAX_RADIUS + 0.4D;
        for (int dx = -SHRINE_RING_MAX_RADIUS; dx <= SHRINE_RING_MAX_RADIUS; dx += SHRINE_PROBE_STRIDE) {
            for (int dz = -SHRINE_RING_MAX_RADIUS; dz <= SHRINE_RING_MAX_RADIUS; dz += SHRINE_PROBE_STRIDE) {
                int distanceSqr = dx * dx + dz * dz;
                if (distanceSqr < ringMin * ringMin || distanceSqr > ringMax * ringMax) {
                    continue;
                }
                for (int dy = -SHRINE_SEARCH_DEPTH; dy <= 0; dy++) {
                    int y = baseY + dy;
                    if (y <= level.getMinBuildHeight()) {
                        continue;
                    }
                    cursor.set(baseX + dx, y, baseZ + dz);
                    if (level.getBlockState(cursor).is(Spd.GRUDGE_SHRINE_BRICKS.get())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
