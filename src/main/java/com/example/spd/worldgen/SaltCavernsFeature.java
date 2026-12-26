package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Two intersecting cave networks, sampled in world coordinates and written only in the current chunk. */
public final class SaltCavernsFeature extends Feature<NoneFeatureConfiguration> {
    private static final Direction[] NEIGHBORS = Direction.values();
    private static final int BOTTOM = -50;
    private static final int TOP = 46;

    public SaltCavernsFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource seed = RandomSource.create(level.getSeed() ^ 0x52B15A17L);
        SimplexNoise halls = new SimplexNoise(seed);
        SimplexNoise faults = new SimplexNoise(seed);
        SimplexNoise relief = new SimplexNoise(seed);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos adjacent = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int dx = 0; dx < 16; dx++) {
            int x = context.origin().getX() + dx;
            for (int dz = 0; dz < 16; dz++) {
                int z = context.origin().getZ() + dz;
                int roof = Math.min(TOP, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 12);
                if (roof <= BOTTOM) continue;
                double bend = relief.getValue(x / 59.0, z / 59.0);
                double rough = relief.getValue(x / 17.0, z / 17.0);
                double hall = Math.abs(halls.getValue(x / 145.0, z / 145.0) + rough * 0.055);
                double fault = Math.abs(faults.getValue(x / 108.0, z / 108.0) + rough * 0.04);
                // Broad vaulted galleries with uneven ledges, cut by narrower, deeper ravines.
                double span = arch(hall / (0.43 + 0.09 * bend));
                double cut = arch(fault / 0.24);
                double center = 14 + bend * 10 + rough * 2;
                double depth = -16 + 7 * relief.getValue(z / 85.0, x / 85.0);
                int high = (int) Math.floor(center + span * (20 + 5 * bend));
                int low = (int) Math.ceil(center - span * 11 + rough * 2);
                int ridge = (int) Math.floor(depth + cut * 25);
                int trench = (int) Math.ceil(depth - cut * (23 + 5 * rough));
                int start = Math.min(roof, Math.max(high, ridge));
                int end = Math.max(BOTTOM, Math.min(low, trench));
                for (int y = start; y >= end; y--) {
                    if (!(span > 0 && y >= low && y <= high) && !(cut > 0 && y >= trench && y <= ridge)) continue;
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if ((!state.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) && !state.is(Spd.SALT_CRYSTAL_BLOCK.get()))
                            || !state.getFluidState().isEmpty() || state.hasBlockEntity()
                            || !level.getBiome(pos).is(SpdBiomes.SALT_CRYSTAL_LAND)
                            || touchesFluid(level, pos, adjacent)) continue;
                    level.setBlock(pos, Blocks.CAVE_AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    changed = true;
                }
                // Outcrops follow the floor contours rather than the chunk boundaries.
                if (rough + bend * 0.45 > 0.1) {
                    if (span > 0 && low <= high && low <= roof) saltLedge(level, pos.set(x, low - 1, z));
                    if (cut > 0 && trench <= ridge && trench <= roof) saltLedge(level, pos.set(x, trench - 1, z));
                }
                // Also decorate pre-existing caves where they meet the new passages.
                if (context.random().nextInt(56) == 0) {
                    changed |= placeCluster(level, pos, x, z, roof, context.random());
                }
            }
        }
        return changed;
    }

    private static boolean touchesFluid(WorldGenLevel level, BlockPos pos, BlockPos.MutableBlockPos adjacent) {
        for (Direction direction : NEIGHBORS) {
            if (!level.getFluidState(adjacent.setWithOffset(pos, direction)).isEmpty()) return true;
        }
        return false;
    }

    private static void saltLedge(WorldGenLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(BlockTags.BASE_STONE_OVERWORLD)
                && level.getBlockState(pos.above()).isAir() && level.getBiome(pos).is(SpdBiomes.SALT_CRYSTAL_LAND)) {
            level.setBlock(pos, Spd.SALT_CRYSTAL_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static double arch(double distance) {
        return distance >= 1 ? 0 : Math.sqrt(1 - distance * distance);
    }

    private static boolean placeCluster(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z,
            int roof, RandomSource random) {
        int start = BOTTOM + random.nextInt(roof - BOTTOM + 1);
        for (int i = 0; i <= roof - BOTTOM; i++) {
            int y = start - i;
            if (y < BOTTOM) y += roof - BOTTOM + 1;
            pos.set(x, y, z);
            if (!level.getBlockState(pos).isAir()) continue;
            BlockPos floor = pos.below();
            BlockState base = level.getBlockState(floor);
            if ((!base.is(BlockTags.BASE_STONE_OVERWORLD) && !base.is(Spd.SALT_CRYSTAL_BLOCK.get()))
                    || !base.isFaceSturdy(level, floor, Direction.UP) || !level.getBlockState(pos.above()).isAir()
                    || !level.getBiome(pos).is(SpdBiomes.SALT_CRYSTAL_LAND) || level.canSeeSky(pos)) continue;
            return level.setBlock(pos, Spd.RUBY_CLUSTER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return false;
    }
}
