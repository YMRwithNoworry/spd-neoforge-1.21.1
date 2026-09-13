package com.example.spd.block;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 怨祠砖：怨祠、骨塔与怨祠斑块的建材。
 *
 * <p><b>不再具有感染扩散能力。</b>早期版本会在放置时给自己排一个 2 分钟（2400 tick）后的方块刻，
 * 把上、下、东、西、南、北六个相邻方块转化为怨祠砖，而被转化的方块又继续感染它们的邻居——
 * 也就是<b>无上界地向外扩张</b>。这既是设计上不需要的行为，也是主世界最重的性能负担之一：
 * 永久方块刻的数量随砖块体积一起增长，并且每 2 分钟成片触发一次 {@code setBlock} 级联
 * （光照 + 6 次邻居更新），造成周期性卡顿。</p>
 *
 * <p>现在它是一块普通装饰方块，<b>没有任何自动向外扩展的行为</b>。唯一的自动行为是<b>放置时</b>
 * 有 30% 概率在正上方长出一节 {@link GrudgeEntanglingVineBlock 怨缠藤}：那是一次性的竖向装饰，
 * 不会把别的方块变成怨祠砖（怨缠藤自身向上生长，行为与海带/藤蔓同类的“生长”而非“感染”）。</p>
 */
public final class GrudgeShrineBricksBlock extends Block {

    /** 放置时在正上方尝试长出怨缠藤的概率。 */
    private static final float VINE_SPAWN_CHANCE = 0.3F;

    public GrudgeShrineBricksBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide
                && !state.is(oldState.getBlock())
                && level.getRandom().nextFloat() < VINE_SPAWN_CHANCE) {
            trySpawnVine(level, pos);
        }
    }

    /**
     * 在正上方长出一节怨缠藤（如果那里是空气且藤能存活）。
     */
    private void trySpawnVine(Level level, BlockPos pos) {
        BlockPos vinePos = pos.above();
        BlockState vineState = Spd.GRUDGE_ENTANGLING_VINE.get().defaultBlockState();
        if (level.isEmptyBlock(vinePos) && vineState.canSurvive(level, vinePos)) {
            level.setBlockAndUpdate(vinePos, vineState);
        }
    }
}
