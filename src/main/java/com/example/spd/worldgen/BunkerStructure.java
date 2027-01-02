package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

public final class BunkerStructure extends Structure {
    public static final MapCodec<BunkerStructure> CODEC = simpleCodec(BunkerStructure::new);

    private BunkerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos center = context.chunkPos().getMiddleBlockPosition(0);
        int surface = height(context, center);
        if (surface <= context.chunkGenerator().getSeaLevel()) return Optional.empty();
        for (int x = -24; x <= 24; x += 12) {
            for (int z = -24; z <= 24; z += 12) {
                int y = height(context, center.offset(x, 0, z));
                if (Math.abs(y - surface) > (x == 0 && z == 24 ? 1 : 4)) return Optional.empty();
            }
        }
        BlockPos floor = center.atY(surface - 1);
        return Optional.of(new GenerationStub(floor, builder -> builder.addPiece(
                new LaboratoryStructure.Tile(context.structureTemplateManager(),
                        ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "bunker/surface"),
                        floor.offset(-24, -4, -24)))));
    }

    private static int height(GenerationContext context, BlockPos pos) {
        return context.chunkGenerator().getBaseHeight(pos.getX(), pos.getZ(),
                Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return Spd.BUNKER.get();
    }
}
