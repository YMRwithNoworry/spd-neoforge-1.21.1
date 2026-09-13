package com.example.spd.block;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class GrudgeShrineBricksBlock extends Block {
    public static final int SPREAD_INTERVAL_TICKS = 2 * 60 * 20;
    private static final float VINE_SPAWN_CHANCE = 0.3F;

    public GrudgeShrineBricksBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, SPREAD_INTERVAL_TICKS);
            if (level.getRandom().nextFloat() < VINE_SPAWN_CHANCE) {
                trySpawnVine(level, pos);
            }
        }
    }

    /**
     * 扩散一轮：感染相邻六个方块，<b>只有真的感染到了才续排下一轮</b>。
     *
     * <p>原先无条件 {@code scheduleTick}，导致每一块怨祠砖（包括被感染的）都永久占着一个方块刻
     * 槽位；而扩散本身是无上界的——被感染的方块会在下一轮继续感染它的邻居，于是砖块数量与
     * “永久刻数量”一起无限增长，还会每 2 分钟成片触发 {@code setBlock(UPDATE_ALL)} 级联
     * （光照 + 6 次邻居更新），造成周期性卡顿。</p>
     *
     * <p>改成“感染到东西才续排”之后：一旦某块砖周围已经全是砖/空气/流体，它就彻底静默，
     * 永久刻数量从“与砖块体积同阶”降到“与砖块表面积同阶”。被围住而暂时查不出目标的砖块
     * 也仍然会在邻居变化（{@code onPlace}）时重新排程，因此视觉上的扩散行为不变。</p>
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (spreadToNeighbors(level, pos)) {
            level.scheduleTick(pos, this, SPREAD_INTERVAL_TICKS);
        }
    }

    /**
     * @return 本轮是否感染了至少一个方块
     */
    private boolean spreadToNeighbors(ServerLevel level, BlockPos sourcePos) {
        boolean infected = false;
        for (Direction direction : Direction.values()) {
            BlockPos targetPos = sourcePos.relative(direction);
            BlockState targetState = level.getBlockState(targetPos);
            if (!canInfect(level, targetPos, targetState)) {
                continue;
            }
            level.setBlock(targetPos, Spd.GRUDGE_SHRINE_BRICKS.get().defaultBlockState(), Block.UPDATE_ALL);
            infected = true;
        }
        return infected;
    }

    private boolean canInfect(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir()
                && !state.is(Spd.GRUDGE_SHRINE_BRICKS.get())
                && !state.is(Spd.GRUDGE_ENTANGLING_VINE.get())
                && state.getFluidState().isEmpty()
                && !state.hasBlockEntity()
                && state.getDestroySpeed(level, pos) >= 0.0F;
    }

    private void trySpawnVine(Level level, BlockPos infectedPos) {
        BlockPos vinePos = infectedPos.above();
        BlockState vineState = Spd.GRUDGE_ENTANGLING_VINE.get().defaultBlockState();
        if (level.isEmptyBlock(vinePos) && vineState.canSurvive(level, vinePos)) {
            level.setBlockAndUpdate(vinePos, vineState);
        }
    }
}
