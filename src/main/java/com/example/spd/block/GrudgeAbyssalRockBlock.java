package com.example.spd.block;

import com.example.spd.Spd;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 怨渊海岩：怨渊海海床与地下的重力岩块。
 *
 * <p>与普通重力方块的区别有两点：</p>
 * <ol>
 *   <li>下落时会强制把正下方那一格方块也变成下落实体；该行为每块岩块<b>至多一次</b>，由 {@link #SPENT} 记录
 *       （防止无限自挖，见 PLAN §0.1）。</li>
 *   <li>按 Y 高度切换浅档 / 深档视觉，由整数属性 {@link #DEPTH} 表达。</li>
 * </ol>
 */
public class GrudgeAbyssalRockBlock extends FallingBlock {

    /** 浅档：Y &gt;= {@link #SHALLOW_MIN_Y} 时使用。 */
    public static final int SHALLOW = 0;

    /** 深档：Y &lt; {@link #SHALLOW_MIN_Y} 时使用。 */
    public static final int DEEP = 1;

    /** 浅档 / 深档的 Y 分界高度（大于等于该值为浅档）。 */
    public static final int SHALLOW_MIN_Y = 20;

    /** 视觉渐变属性：0 = 浅档，1 = 深档。 */
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", SHALLOW, DEEP);

    /** 是否已经泄力：true 表示这块岩块已经带动过下方一次，不再重复带动（默认 false）。 */
    public static final BooleanProperty SPENT = BooleanProperty.create("spent");

    /** 放置 / 形状更新后触发自身重力判定的延迟（tick）。 */
    public static final int FALL_DELAY_TICKS = 2;

    public static final MapCodec<GrudgeAbyssalRockBlock> CODEC = simpleCodec(GrudgeAbyssalRockBlock::new);

    /**
     * 每 tick、每个维度最多执行多少次“带动下方”。
     *
     * <p>一次带动会生成 <b>2</b> 个下落实体，而每次 {@code setBlock(UPDATE_ALL)} 又会给 6 个邻居
     * 派发 {@code updateShape}，于是邻居里的怨渊海岩会被排程、2 tick 后重复同样的动作——一次挖掘
     * 或一次水流更新就能唤醒整片岩层。没有上限时，成片岩层（每区块约 180～210 块）会在同一 tick
     * 里刷出上千个下落实体并触发上万次方块更新，直接把 TPS 打下去。</p>
     *
     * <p>加了这个额度之后，超出部分只是顺延到后续 tick（每块岩块仍然恰好带动一次，行为不变），
     * 峰值被摊平成最多 {@code MAX_DRAGS_PER_TICK × 2} 个实体/tick。</p>
     */
    private static final int MAX_DRAGS_PER_TICK = 16;

    /** 每个维度的带动额度：{@code [0]} = 上次结算的游戏刻，{@code [1]} = 本 tick 已用次数。 */
    private static final Map<ResourceKey<Level>, long[]> DRAG_BUDGET = new ConcurrentHashMap<>();

    public GrudgeAbyssalRockBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any()
                .setValue(DEPTH, SHALLOW)
                .setValue(SPENT, false));
    }

    /**
     * 领取本 tick 的一次带动额度。
     *
     * <p>服务端主线程串行执行，这里不加锁；即使偶发竞争（如多线程区块 tick）最坏也只是少放行几次，
     * 额度本身只是个软上限。</p>
     *
     * @return false 表示本 tick 额度已用完，调用方应顺延到下一 tick
     */
    private static boolean consumeDragBudget(ServerLevel level) {
        long[] slot = DRAG_BUDGET.computeIfAbsent(level.dimension(), key -> new long[] {Long.MIN_VALUE, 0L});
        long now = level.getGameTime();
        if (slot[0] != now) {
            slot[0] = now;
            slot[1] = 0L;
        }
        if (slot[1] >= MAX_DRAGS_PER_TICK) {
            return false;
        }
        slot[1]++;
        return true;
    }

    @Override
    protected MapCodec<? extends FallingBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DEPTH, SPENT);
    }

    @Override
    protected int getDelayAfterPlace() {
        return FALL_DELAY_TICKS;
    }

    /**
     * 放置时按 Y 定档。
     */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withDepth(super.getStateForPlacement(context), context.getClickedPos().getY());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            SpdDepthPressure.schedule(level, pos, this);
            refreshDepth(level, pos, state);
        }
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighborState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighborPos) {
        return withDepth(super.updateShape(state, direction, neighborState, level, pos, neighborPos), pos.getY());
    }

    @Override
    protected void neighborChanged(
            BlockState state,
            Level level,
            BlockPos pos,
            Block block,
            BlockPos fromPos,
            boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        refreshDepth(level, pos, state);
        // 兜底补排深度压力自检：世界生成写下的方块不经过 onPlace，
        // 被扰动时在这里补排一次（schedule 在崩解高度以下会自行跳过）。
        SpdDepthPressure.schedule(level, pos, this);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // ① 深度压力优先：已崩解（变成沙砾）就直接结束，方块已经不是自己了
        if (SpdDepthPressure.run(level, pos, state)) {
            return;
        }

        // ② 视觉渐变兜底：若 depth 与当前 Y 不符则纠正
        state = refreshDepth(level, pos, state);

        // ③ 未泄力时：先带动正下方一格，再让自己下落（同一个 tick 内只推进这一层）
        BlockPos below = pos.below();
        if (!state.getValue(SPENT) && canDragDown(level, below)) {
            if (!consumeDragBudget(level)) {
                // 本 tick 的带动额度已用完：下一 tick 再排队重试。
                // 成片岩层被一次挖掘/水流唤醒时，这一步把“一瞬间上千个下落实体”摊成几十 tick。
                level.scheduleTick(pos, this, 1);
                return;
            }
            BlockState belowState = level.getBlockState(below);
            BlockState spent = state.setValue(SPENT, true);
            // ★ 先标记已泄力，再让双方下落；spent 会随下落实体落地一起写回
            level.setBlock(pos, spent, Block.UPDATE_ALL);
            FallingBlockEntity.fall(level, below, belowState);
            FallingBlockEntity.fall(level, pos, spent);
            return;
        }

        // ④ 已泄力 / 无法带动 → 走原版重力
        super.tick(state, level, pos, random);
    }

    /**
     * 判断正下方那一格能否被强制带动下落。
     *
     * <p>排除对象：空气、任何含流体的方块、带方块实体的方块、基岩类不可破坏方块、超出世界高度。</p>
     */
    private static boolean canDragDown(Level level, BlockPos below) {
        if (below.getY() < level.getMinBuildHeight() || below.getY() >= level.getMaxBuildHeight()) {
            return false;
        }
        BlockState state = level.getBlockState(below);
        if (state.isAir()) {
            return false;
        }
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        // 怨渊海岩互相带动 → 堆叠逐格塌陷
        if (state.is(Spd.GRUDGE_ABYSSAL_ROCK.get())) {
            return true;
        }
        if (state.hasBlockEntity()) {
            return false;
        }
        return state.getDestroySpeed(level, below) >= 0.0F;
    }

    /**
     * 按 Y 高度计算应有的档位。
     */
    private static int depthFor(int y) {
        return y >= SHALLOW_MIN_Y ? SHALLOW : DEEP;
    }

    /**
     * 把给定状态改成该 Y 高度对应的档位。
     */
    private static BlockState withDepth(BlockState state, int y) {
        return state.setValue(DEPTH, depthFor(y));
    }

    /**
     * 视觉渐变兜底：若 {@code depth} 与当前 Y 不符则就地纠正，返回纠正后的状态。
     */
    private static BlockState refreshDepth(Level level, BlockPos pos, BlockState current) {
        BlockState wanted = withDepth(current, pos.getY());
        if (wanted != current) {
            level.setBlock(pos, wanted, Block.UPDATE_ALL);
            return wanted;
        }
        return current;
    }
}
