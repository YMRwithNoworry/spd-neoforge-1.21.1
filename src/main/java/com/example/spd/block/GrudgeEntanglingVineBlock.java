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
    /**
     * 可以攀附的"感染地形"。
     *
     * <p>刻意与 {@code spd:infectious_blocks} 分开：那个 tag 还兼作模组生物的生成判据
     * （{@code MoldZombieEntity#checkSpawnRules} 等要求脚下是感染方块），把它扩到整片感染地面会
     * 顺带改掉刷怪平衡。这里只描述"藤蔓能爬什么"，并用 tag 嵌套保留神殿砖。</p>
     */
    private static final TagKey<Block> INFECTED_TERRAIN =
            BlockTags.create(ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infected_terrain"));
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
        growOne(level, pos);
        // 上方被占用时不再无条件续排下一轮：updateShape（上面这格一旦被清空就会触发）
        // 会重新排程，所以“等空间空出来再长”的行为保留，但每根藤不再挂一个永不释放的方块刻。
    }

    /**
     * 往上长一格（方块刻与"血雨疯长"共用的唯一实现）。
     *
     * <p>为什么要单独暴露出来：血雨里想让藤蔓长得快，<b>不能</b>靠反复
     * {@code level.scheduleTick(pos, vine, 1)} —— 原版的方块刻调度对同一格会去重（已经排了一个
     * 更晚的刻时，再排一个更早的会被丢掉），实测排 6 次只长了 1 格。所以血雨直接调这里，
     * 而方块刻走的也是同一条路径，规则只有一份。</p>
     *
     * @param pos 必须是这一列的<b>最上面一节</b>：下面各节的上方已经是自己，本来就不会长
     * @return 是否真的长出了一格
     */
    public static boolean growOne(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GrudgeEntanglingVineBlock vine)) {
            return false;
        }
        BlockPos above = pos.above();
        if (above.getY() >= level.getMaxBuildHeight() || level.getBlockState(above).is(vine)) {
            return false;
        }
        if (columnHeight(level, pos) >= MAX_HEIGHT) {
            return false;
        }
        if (!level.isEmptyBlock(above)) {
            return false;
        }
        level.setBlockAndUpdate(above, vine.defaultBlockState());
        return true;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) || below.is(INFECTED_TERRAIN);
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

    private static int columnHeight(LevelReader level, BlockPos topPos) {
        int height = 1;
        BlockPos cursor = topPos.below();
        Block vine = level.getBlockState(topPos).getBlock();
        while (height < MAX_HEIGHT && level.getBlockState(cursor).is(vine)) {
            height++;
            cursor = cursor.below();
        }
        return height;
    }
}
