package com.example.spd.block;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GrudgeEntanglingVineBlock extends BushBlock {
    public static final MapCodec<GrudgeEntanglingVineBlock> CODEC =
            simpleCodec(GrudgeEntanglingVineBlock::new);
    public static final int GROWTH_INTERVAL_TICKS = 30 * 20;
    private static final int MAX_HEIGHT = 16;
    private static final TagKey<Block> INFECTIOUS_BLOCKS = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infectious_blocks"));
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 16.0, 13.0);

    public GrudgeEntanglingVineBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, GROWTH_INTERVAL_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            return;
        }

        BlockPos above = pos.above();
        if (above.getY() >= level.getMaxBuildHeight() || level.getBlockState(above).is(this)) {
            return;
        }

        if (columnHeight(level, pos) >= MAX_HEIGHT) {
            return;
        }

        if (level.isEmptyBlock(above)) {
            level.setBlockAndUpdate(above, defaultBlockState());
        }
        // 上方被占用时不再无条件续排下一轮：updateShape（上面这格一旦被清空就会触发）
        // 会重新排程，所以“等空间空出来再长”的行为保留，但每根藤不再挂一个永不释放的方块刻。
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) || below.is(INFECTIOUS_BLOCKS);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighborState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighborPos) {
        BlockState updatedState = super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        if (updatedState.is(this) && direction == Direction.UP && !neighborState.is(this)) {
            level.scheduleTick(pos, this, GROWTH_INTERVAL_TICKS);
        }
        return updatedState;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    private int columnHeight(LevelReader level, BlockPos topPos) {
        int height = 1;
        BlockPos cursor = topPos.below();
        while (height < MAX_HEIGHT && level.getBlockState(cursor).is(this)) {
            height++;
            cursor = cursor.below();
        }
        return height;
    }
}
