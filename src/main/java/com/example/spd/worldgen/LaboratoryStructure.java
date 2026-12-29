package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

public final class LaboratoryStructure extends Structure {
    public static final MapCodec<LaboratoryStructure> CODEC = simpleCodec(LaboratoryStructure::new);
    public static final StructurePieceType.StructureTemplateType PIECE_TYPE = Tile::new;

    private LaboratoryStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos entrance = context.chunkPos().getMiddleBlockPosition(0).offset(0, 0, -110);
        int surface = height(context, entrance);
        if (surface <= context.chunkGenerator().getSeaLevel() || surface > 88) return Optional.empty();
        for (int side : new int[]{-5, 5}) {
            if (Math.abs(height(context, entrance.offset(side, 0, 0)) - surface) > 3) return Optional.empty();
        }
        BlockPos start = entrance.offset(-8, surface - 36, -2);
        return Optional.of(new GenerationStub(entrance.atY(surface), builder -> {
            for (int row = 0; row < 15; row++) {
                int radius = row < 7 ? 0 : 2;
                for (int column = -radius; column <= radius; column++) {
                    ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID,
                            "laboratory/tile_" + row + "_" + (column + 2));
                    builder.addPiece(new Tile(context.structureTemplateManager(), id,
                            start.offset(column * 16, 0, row * 16)));
                }
            }
        }));
    }

    private static int height(GenerationContext context, BlockPos pos) {
        return context.chunkGenerator().getBaseHeight(pos.getX(), pos.getZ(),
                Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return Spd.LABORATORY.get();
    }

    private static final class Tile extends TemplateStructurePiece {
        Tile(StructureTemplateManager manager, ResourceLocation id, BlockPos pos) {
            super(Spd.LABORATORY_PIECE.get(), 0, manager, id, id.toString(), settings(), pos);
        }

        Tile(StructureTemplateManager manager, CompoundTag tag) {
            super(Spd.LABORATORY_PIECE.get(), tag, manager, ignored -> settings());
        }

        private static StructurePlaceSettings settings() {
            return new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        }

        @Override
        protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level,
                                        RandomSource random, BoundingBox box) {}
    }
}
