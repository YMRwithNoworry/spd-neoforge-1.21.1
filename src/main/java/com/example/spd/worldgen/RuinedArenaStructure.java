package com.example.spd.worldgen;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

public final class RuinedArenaStructure extends Structure {
    public static final MapCodec<RuinedArenaStructure> CODEC = simpleCodec(RuinedArenaStructure::new);
    public static final StructurePieceType.ContextlessType PIECE_TYPE = Piece::new;

    private RuinedArenaStructure(StructureSettings settings) {
        super(settings);
    }

    // 使用原版随机分布的定位搜索，候选区块与地形共用同一个山间平地中心。
    public static final class Placement extends RandomSpreadStructurePlacement {
        public static final MapCodec<Placement> CODEC = MapCodec.unit(Placement::new);

        private Placement() {
            super(CystHighlandsFeature.CELL / 16, 0, RandomSpreadType.LINEAR, 0);
        }

        @Override
        public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
            return new ChunkPos(CystHighlandsFeature.basinCenter(seed, x << 4, z << 4));
        }

        @Override
        public StructurePlacementType<?> type() {
            return Spd.BASIN_PLACEMENT.get();
        }
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        BlockPos center = CystHighlandsFeature.basinCenter(context.seed(), chunk.getMinBlockX(), chunk.getMinBlockZ());
        if (!chunk.equals(new ChunkPos(center))
                || !CystHighlandsFeature.hasRoom(context.biomeSource(), context.randomState().sampler(), center)) {
            return Optional.empty();
        }
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new Piece(center))));
    }

    @Override
    public StructureType<?> type() {
        return Spd.RUINED_ARENA.get();
    }

    private static final class Piece extends StructurePiece {
        Piece(BlockPos center) {
            super(Spd.RUINED_ARENA_PIECE.get(), 0, BoundingBox.fromCorners(
                    center.offset(-RuinedArena.RADIUS, 1 + RuinedArena.FOUNDATION, -RuinedArena.RADIUS),
                    center.offset(RuinedArena.RADIUS, RuinedArena.HEIGHT, RuinedArena.RADIUS)));
        }

        Piece(CompoundTag tag) {
            super(Spd.RUINED_ARENA_PIECE.get(), tag);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            // 基类保存包围盒，足以还原场心。
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
                                RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos origin) {
            BlockPos center = new BlockPos(boundingBox.getCenter().getX(),
                    boundingBox.minY() - 1 - RuinedArena.FOUNDATION, boundingBox.getCenter().getZ());
            RuinedArena arena = new RuinedArena(level, center);
            int maxX = Math.min(chunkBox.maxX(), boundingBox.maxX());
            int maxZ = Math.min(chunkBox.maxZ(), boundingBox.maxZ());
            for (int x = Math.max(chunkBox.minX(), boundingBox.minX()); x <= maxX; x++) {
                for (int z = Math.max(chunkBox.minZ(), boundingBox.minZ()); z <= maxZ; z++) {
                    arena.build(x, z);
                }
            }
        }
    }
}
