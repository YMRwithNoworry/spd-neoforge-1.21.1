package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.common.Tags;

/** Run after ore placement so vanilla veins still have stone and deepslate to replace. */
public final class SaltCaveRockFeature extends Feature<NoneFeatureConfiguration> {
    public SaltCaveRockFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState salt = Spd.SALT_CRYSTAL_BLOCK.get().defaultBlockState();
        boolean changed = false;
        for (int dx = 0; dx < 16; dx++) {
            int x = context.origin().getX() + dx;
            for (int dz = 0; dz < 16; dz++) {
                int z = context.origin().getZ() + dz;
                // Leave the surface intact. Include buried rock so passages carved by adjacent chunks match.
                int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                for (int y = surface - 1; y >= level.getMinBuildHeight(); y--) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (!isTerrain(state) || isMineral(state) || state.hasBlockEntity()
                            || !state.getFluidState().isEmpty() || !level.getBiome(pos).is(SpdBiomes.SALT_CRYSTAL_LAND)) continue;
                    changed |= level.setBlock(pos, salt, Block.UPDATE_CLIENTS);
                }
            }
        }
        return changed;
    }

    static boolean isMineral(BlockState state) {
        return state.is(Tags.Blocks.ORES) || state.is(Blocks.RAW_IRON_BLOCK)
                || state.is(Blocks.RAW_COPPER_BLOCK) || state.is(Blocks.RAW_GOLD_BLOCK);
    }

    private static boolean isTerrain(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE);
    }
}
