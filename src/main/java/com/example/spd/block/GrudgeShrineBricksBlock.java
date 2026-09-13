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
     * 永久刻数量从“与砖块体积同阶”降到“与砖块表面积同阶”。被围住的砖块不会因此漏掉后来才
     * 出现的结构：{@link #neighborChanged} 会在旁边出现可感染方块时补排一次（见下）。</p>
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (spreadToNeighbors(level, pos)) {
            level.scheduleTick(pos, this, SPREAD_INTERVAL_TICKS);
        }
    }

    /**
     * 补排扩散刻：静默后的砖块一旦旁边出现可感染的新方块（玩家砌墙、水流退去后露出的干方块、
     * 世界生成写下的方块被扰动等），重新排一次扩散刻，保持“怨祠砖会吃掉后来出现的结构”这一既有表现。
     *
     * <p>只在邻居<b>自身发生变化</b>时触发；而且扩散出来的新砖块彼此不满足 {@link #canInfect}
     * （砖块被 {@link #canInfect} 显式排除），所以不会和扩散过程互相放大成常驻刻。</p>
     */
    @Override
    protected void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (level instanceof ServerLevel serverLevel
                && canInfect(serverLevel, fromPos, serverLevel.getBlockState(fromPos))) {
            serverLevel.scheduleTick(pos, this, SPREAD_INTERVAL_TICKS);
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
