package com.example.spd.block;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * 深度压力共用工具类：集中“Y &ge; {@link #COLLAPSE_MAX_Y} 崩解为沙砾 + 释放怨恨气体”的常量与逻辑，
 * 供 {@link GrudgeAbyssalRockBlock} 与 {@link DarkErodedSeaCrystalBlock} 共用。
 *
 * <p>机制：方块放置后每 {@link #PRESSURE_INTERVAL_TICKS} tick 自检一次。只要还在 {@link #COLLAPSE_MAX_Y}
 * 以下就续排下一轮；一旦被带到浅水区（Y &ge; 40），压力骤减 → 崩解为普通沙砾并释放一团怨恨气体，
 * 使 {@link #GAS_RADIUS} 格内的玩家获得 {@link #GRUDGE_DURATION_TICKS} tick 的怨恨效果。</p>
 */
public final class SpdDepthPressure {

    /** 自检间隔：每 40 tick 检查一次。 */
    public static final int PRESSURE_INTERVAL_TICKS = 40;

    /** 崩解高度：Y &ge; 该值即崩解为普通沙砾。 */
    public static final int COLLAPSE_MAX_Y = 40;

    /** 怨恨气体影响的半径（格）。 */
    public static final double GAS_RADIUS = 4.0;

    /** 怨恨状态效果的持续时间（10 秒）。 */
    public static final int GRUDGE_DURATION_TICKS = 10 * 20;

    private SpdDepthPressure() {
    }

    /**
     * 排一次深度压力自检。
     *
     * <p><b>只有在崩解高度以上才排。</b>早期版本对每个方块都无条件排 tick，并在 {@link #run} 里
     * 一轮一轮续排，结果是世界上每一块怨渊海岩 / 黯蚀海晶石都长期占一个方块 tick 槽位
     * （每 40 tick 一次、永不结束），成片岩层时会明显拖慢主世界 TPS。</p>
     *
     * <p>而 {@link #COLLAPSE_MAX_Y} 以下的方块<b>不可能</b>崩解：{@code pos.getY()} 只会因为方块被
     * 移动到新位置而改变，而任何移动（活塞推动、下落实体落地、玩家放置、命令放置）都会在
     * <b>新位置</b>再调用一次 {@code onPlace}，也就是会重新调用本方法。因此“到达浅水区后 40 tick
     * 内崩解”这条规则完全不受影响，深处方块则一次 tick 都不用排。</p>
     */
    public static void schedule(Level level, BlockPos pos, Block block) {
        if (!level.isClientSide && pos.getY() >= COLLAPSE_MAX_Y) {
            level.scheduleTick(pos, block, PRESSURE_INTERVAL_TICKS);
        }
    }

    /**
     * 执行一次深度压力自检。
     *
     * @return true 表示本轮已经崩解（调用方必须立即 return）；false 表示尚未超压
     */
    public static boolean run(ServerLevel level, BlockPos pos, BlockState state) {
        if (pos.getY() < COLLAPSE_MAX_Y) {
            // 不再续排：没被移动过的深处方块永远不会崩解，续排只是白占 tick 槽位。
            return false;
        }
        // 防重复触发：只有在原位置仍是本方块时才替换成沙砾
        if (level.getBlockState(pos).is(state.getBlock())) {
            level.setBlock(pos, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL);
        }
        releaseGrudgeGas(level, pos);
        return true;
    }

    /**
     * 释放一团怨恨气体：粒子 + 半径内的玩家获得短时怨恨效果。
     *
     * <p>粒子沿用怨渊海群系环境粒子的同一对（{@code minecraft:ash} + {@code minecraft:lava}），
     * 保持“黑色金属颗粒 + 暗红余烬”的视觉一致性。</p>
     */
    private static void releaseGrudgeGas(ServerLevel level, BlockPos pos) {
        double centerX = pos.getX() + 0.5;
        double centerY = pos.getY() + 0.6;
        double centerZ = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.ASH, centerX, centerY, centerZ, 20, 0.6, 0.4, 0.6, 0.02);
        level.sendParticles(ParticleTypes.LAVA, centerX, centerY, centerZ, 6, 0.4, 0.3, 0.4, 0.01);

        AABB gasBox = new AABB(pos).inflate(GAS_RADIUS);
        for (Player player : level.getEntitiesOfClass(Player.class, gasBox)) {
            player.addEffect(new MobEffectInstance(Spd.GRUDGE.get(), GRUDGE_DURATION_TICKS, 0));
            if (player instanceof ServerPlayer serverPlayer) {
                SpdAdvancements.award(serverPlayer, SpdAdvancements.ABYSSAL_PRESSURE);
            }
        }
    }
}
