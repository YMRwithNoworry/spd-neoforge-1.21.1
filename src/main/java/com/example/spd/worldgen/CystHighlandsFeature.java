package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** 孕怨之地的断崖和山间平地。只修改当前区块，所有高度按世界坐标计算。 */
public final class CystHighlandsFeature extends Feature<NoneFeatureConfiguration> {
    private static final int CELL = 512;

    public CystHighlandsFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    // 中心离网格边界至少 176 格，超过环山的影响半径，负坐标处也不会出现接缝。
    static BlockPos basinCenter(long seed, int x, int z) {
        int cx = Math.floorDiv(x, CELL);
        int cz = Math.floorDiv(z, CELL);
        RandomSource random = RandomSource.create(seed ^ Mth.getSeed(cx, 73, cz));
        return new BlockPos(cx * CELL + 176 + random.nextInt(161), 124 + random.nextInt(17),
                cz * CELL + 176 + random.nextInt(161));
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        int x0 = context.origin().getX();
        int z0 = context.origin().getZ();
        BlockPos center = basinCenter(level.getSeed(), x0, z0);
        boolean basin = Math.abs(x0 + 8 - center.getX()) < 184 && Math.abs(z0 + 8 - center.getZ()) < 184
                && hasRoom(context, center);
        boolean withinArena = basin && Math.abs(x0 + 8 - center.getX()) <= 67
                && Math.abs(z0 + 8 - center.getZ()) <= 67;
        RuinedArena arena = withinArena ? new RuinedArena(level, center) : null;
        RandomSource random = RandomSource.create(level.getSeed() ^ 0x43A791DEL);
        SimplexNoise ridge = new SimplexNoise(random);
        SimplexNoise fault = new SimplexNoise(random);
        SimplexNoise detail = new SimplexNoise(random);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        var cyst = Spd.CYST.get().defaultBlockState();
        boolean changed = false;

        // 缓存附近的群系边界，向外逐渐回落到原版地表高度。
        boolean[][] outside = new boolean[12][12];
        for (int i = 0; i < 12; i++) {
            for (int k = 0; k < 12; k++) {
                outside[i][k] = !level.getNoiseBiome((x0 >> 2) + i - 4, 24, (z0 >> 2) + k - 4)
                        .is(SpdBiomes.CYST_HIGHLANDS);
            }
        }
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                if (!level.getBiome(pos.set(x, top, z)).is(SpdBiomes.CYST_HIGHLANDS)) continue;
                int distanceSq = 16 * 16;
                for (int i = 0; i < 12; i++) {
                    for (int k = 0; k < 12; k++) {
                        if (!outside[i][k]) continue;
                        int dx = x - x0 + 14 - i * 4;
                        int dz = z - z0 + 14 - k * 4;
                        distanceSq = Math.min(distanceSq, dx * dx + dz * dz);
                    }
                }
                double blend = ramp(Math.sqrt(distanceSq), 3, 16);
                double altitude = height(x, z, center, basin, ridge, fault, detail);
                int target = Math.min(level.getMaxBuildHeight() - 1, (int) Math.round(Mth.lerp(blend, top, altitude)));
                // 仅削去天然山石，保留结构方块和地下洞穴。
                for (int y = top; y > target; y--) {
                    var state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir()) continue;
                    if (!state.is(cyst.getBlock()) && !state.is(Blocks.STONE)) break;
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    changed = true;
                }
                for (int y = Math.min(top, target) - 3; y <= target; y++) {
                    var state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || state.is(Blocks.STONE) || state.is(Blocks.WATER)) {
                        level.setBlock(pos, cyst, Block.UPDATE_CLIENTS);
                        changed = true;
                    }
                }
                if (arena != null) arena.build(x, z);
            }
        }
        return changed;
    }

    // 直接采样群系源，避开群系交界，无需加载远处区块。
    private static boolean hasRoom(FeaturePlaceContext<NoneFeatureConfiguration> context, BlockPos center) {
        var source = context.chunkGenerator().getBiomeSource();
        var sampler = context.level().getLevel().getChunkSource().randomState().sampler();
        for (int dx = -144; dx <= 144; dx += 48) {
            for (int dz = -144; dz <= 144; dz += 48) {
                if (!source.getNoiseBiome((center.getX() + dx) >> 2, 24, (center.getZ() + dz) >> 2, sampler)
                        .is(SpdBiomes.CYST_HIGHLANDS)) return false;
            }
        }
        return true;
    }

    private static double height(int x, int z, BlockPos center, boolean basin, SimplexNoise ridge,
            SimplexNoise fault, SimplexNoise detail) {
        double rough = detail.getValue(x / 27.0, z / 27.0);
        double spine = 1 - Math.abs(ridge.getValue(x / 157.0, z / 157.0) + rough * 0.08);
        double fracture = fault.getValue(x / 104.0, z / 104.0) + rough * 0.07;
        double cliff = ramp(fracture, -0.09, 0.09);
        double mountains = 102 + 94 * spine * spine + 55 * cliff + 9 * rough;
        if (!basin) return mountains;

        // 圆角方形平地。中心约 220×220 格，起伏不超过两格。
        double dx = x - center.getX();
        double dz = z - center.getZ();
        // 扩大后保留约 220 格的直边，让四角也有完整的平地。
        double radius = Math.pow(Math.pow(dx, 16) + Math.pow(dz, 16), 1.0 / 16);
        if (radius >= 175) return mountains;
        double floor = center.getY() + detail.getValue(x / 150.0, z / 150.0);
        double rim = center.getY() + 55 + 40 * spine + 21 * fracture + 9 * rough;
        double peaks = Mth.lerp(ramp(radius, 151, 175), Math.max(rim, mountains), mountains);
        return Mth.lerp(ramp(radius, 115, 143 + 13 * fracture + 6 * rough), floor, peaks);
    }

    private static double ramp(double value, double start, double end) {
        double t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
