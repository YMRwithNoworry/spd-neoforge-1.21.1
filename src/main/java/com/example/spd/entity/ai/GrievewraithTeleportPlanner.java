package com.example.spd.entity.ai;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 感染末影人的瞬移落点规划：<b>五类瞬移共用一套安全检测</b>。
 *
 * <p>需求列了五种瞬移（追击拦截 / 侧翼 / 背刺 / 躲避 / 狂暴），它们的差别只在"落点相对目标
 * 在哪"；安全性与"落点还能不能继续攻击目标"是共通的，所以这里把两部分分开：
 * {@link Style} 负责生成候选点，{@link #isSafe} 负责筛掉不能用的。</p>
 *
 * <p><b>安全检测逐条对应需求</b>：</p>
 * <ul>
 *   <li>不得生成在方块内部 —— 落点格与上一格的碰撞形状必须为空（{@code noCollision} 再兜一次）；</li>
 *   <li>不应生成在虚空 —— 脚下必须有可站立的方块（{@link #hasGroundBelow}），并且落点要在
 *       世界最低建造高度之上；</li>
 *   <li>优先选择可站立位置 —— 候选点先被 {@link #snapToGround} 贴到最近的可站立格，贴不到就丢弃；</li>
 *   <li>优先选择能够继续攻击目标的位置 —— {@link #canStillReach} 要求落点仍在交战距离内，
 *       否则就是白瞬移一次；躲避瞬移反过来要求够远；</li>
 *   <li>水里 / 火里 / 仙人掌 / 细雪 / 曝雨 —— 与旧版落地检测一致，一并排除。</li>
 * </ul>
 *
 * <p><b>性能闸门</b>：落点搜索要试多个候选点、每个点若干次方块查询，一群末影人同 tick 齐搜
 * 会堆出上千次方块读取。{@link #tryAcquireBudget} 用一个每 tick 重置的计数器把并发搜索限制在
 * {@link HatredProfile#TELEPORT_SEARCH_BUDGET_PER_TICK} 只以内；拿不到预算的个体这一 tick 不搜
 * （观感上只是"晚一点再瞬移"），下一 tick 再试。因为这个闸门只是"软限流"，多维度之间互相
 * 借用几个名额无伤大雅，所以用静态计数器而不是每个 level 一份。</p>
 */
public final class GrievewraithTeleportPlanner {

    /** 瞬移类别：决定候选点围绕目标的哪个方位生成。 */
    public enum Style {
        /** A. 追击瞬移：落在目标<b>前方</b>（按目标移动方向预测），用于拦截逃跑。 */
        CHASE,
        /** B. 侧翼瞬移：落在目标左 / 右侧，破"一直绕圈"。 */
        FLANK,
        /** C. 背刺瞬移：落在目标背后（视角盲区），瞬移后立刻攻击。 */
        BACKSTAB,
        /** D. 躲避瞬移：受伤后拉开距离，避开持续输出。 */
        EVADE,
        /** E. 狂暴瞬移：低血量时绕目标一圈连续压迫。 */
        BERSERK
    }

    /** 本 tick 剩余的搜索名额。 */
    private static int budget;

    /** 上一次重置名额的时间戳（用 {@code ServerLevel#getGameTime()}）。 */
    private static long budgetStamp = Long.MIN_VALUE;

    private GrievewraithTeleportPlanner() {
    }

    /**
     * 申请一次落点搜索的名额。
     *
     * @return 拿到名额返回 true；false 表示这一 tick 名额已满，调用方应当放弃本次瞬移
     */
    public static boolean tryAcquireBudget(ServerLevel level) {
        long now = level.getGameTime();
        if (now != budgetStamp) {
            budgetStamp = now;
            budget = HatredProfile.TELEPORT_SEARCH_BUDGET_PER_TICK;
        }
        if (budget <= 0) {
            return false;
        }
        budget--;
        return true;
    }

    /**
     * 按指定风格找一个安全落点。
     *
     * @return 安全落点；没有可用落点时返回 {@code null}（调用方必须保持原位，不要硬瞬移）
     */
    @Nullable
    public static Vec3 findDestination(Mob mob, LivingEntity target, Style style) {
        if (!(mob.level() instanceof ServerLevel server)) {
            return null;
        }
        Vec3 origin = mob.position();
        Vec3[] candidates = switch (style) {
            case CHASE -> chaseCandidates(target);
            case FLANK -> flankCandidates(target);
            case BACKSTAB -> backstabCandidates(target);
            case EVADE -> evadeCandidates(mob, target);
            case BERSERK -> berserkCandidates(target);
        };
        int tried = 0;
        for (Vec3 raw : candidates) {
            if (++tried > HatredProfile.TELEPORT_MAX_CANDIDATES) {
                break;
            }
            Vec3 destination = snapToGround(server, raw);
            if (destination == null) {
                continue;
            }
            // 落点几乎就是原地：那不是"瞬移"，是原地抽搐 —— 直接跳过。
            if (destination.distanceToSqr(origin) < 1.0D) {
                continue;
            }
            if (!isSafe(mob, server, destination)) {
                continue;
            }
            if (!canStillReach(mob, target, destination, style)) {
                continue;
            }
            return destination;
        }
        return null;
    }

    // ---------- 候选点生成 ----------

    /**
     * A. 追击拦截：按目标的当前速度预测它 {@link HatredProfile#INTERCEPT_LEAD} 秒后的位置，
     * 落在它<b>前方</b>。目标中途变向时下一次调用会重新预测（调用方每 5 tick 重算一次）。
     */
    private static Vec3[] chaseCandidates(LivingEntity target) {
        Vec3 lead = target.getDeltaMovement().scale(20.0D * HatredProfile.INTERCEPT_LEAD);
        if (lead.length() > HatredProfile.INTERCEPT_MAX_LEAD_BLOCKS) {
            lead = lead.normalize().scale(HatredProfile.INTERCEPT_MAX_LEAD_BLOCKS);
        }
        Vec3 ahead = target.position().add(lead);
        Vec3 back = facingAway(target);
        Vec3 side = new Vec3(-back.z, 0.0D, back.x);
        return new Vec3[] {
            ahead,
            ahead.add(side.scale(1.0D)),
            ahead.subtract(side.scale(1.0D)),
            ahead.add(back.scale(1.5D)),
            target.position(),
        };
    }

    /** B. 侧翼：落在目标左 / 右侧。 */
    private static Vec3[] flankCandidates(LivingEntity target) {
        Vec3 back = facingAway(target);
        Vec3 side = new Vec3(-back.z, 0.0D, back.x);
        Vec3 left = target.position().add(side.scale(HatredProfile.FLANK_OFFSET));
        Vec3 right = target.position().subtract(side.scale(HatredProfile.FLANK_OFFSET));
        return new Vec3[] {left, right, left.add(back.scale(1.0D)), right.add(back.scale(1.0D))};
    }

    /** C. 背刺：落在目标背后（视角盲区）。 */
    private static Vec3[] backstabCandidates(LivingEntity target) {
        Vec3 back = facingAway(target);
        Vec3 side = new Vec3(-back.z, 0.0D, back.x);
        Vec3 behind = target.position().add(back.scale(HatredProfile.BACKSTAB_OFFSET));
        return new Vec3[] {
            behind,
            behind.add(side.scale(0.8D)),
            behind.subtract(side.scale(0.8D)),
            behind.add(back.scale(1.0D)),
        };
    }

    /** D. 躲避：沿"目标 → 自己"的方向再退开一段。 */
    private static Vec3[] evadeCandidates(Mob mob, LivingEntity target) {
        Vec3 away = mob.position().subtract(target.position());
        away = away.lengthSqr() < 1.0E-4D ? facingAway(target) : away.normalize();
        Vec3 side = new Vec3(-away.z, 0.0D, away.x);
        Vec3 base = target.position().add(away.scale(HatredProfile.EVADE_DISTANCE));
        return new Vec3[] {
            base,
            base.add(side.scale(2.0D)),
            base.subtract(side.scale(2.0D)),
            base.add(0.0D, 1.0D, 0.0D),
        };
    }

    /** E. 狂暴：绕目标一圈全试一遍，取最近的可站处 —— 纯粹的位置压迫。 */
    private static Vec3[] berserkCandidates(LivingEntity target) {
        int steps = 8;
        Vec3[] raw = new Vec3[steps];
        for (int i = 0; i < steps; i++) {
            double angle = (Math.PI * 2.0D / steps) * i;
            raw[i] = target.position().add(Math.cos(angle) * 2.0D, 0.0D, Math.sin(angle) * 2.0D);
        }
        return raw;
    }

    /** 目标"背后"的水平单位向量（目标朝向退化时用 -Z 兜底）。 */
    private static Vec3 facingAway(LivingEntity target) {
        Vec3 look = target.getLookAngle();
        Vec3 back = new Vec3(-look.x, 0.0D, -look.z);
        return back.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, -1.0D) : back.normalize();
    }

    /**
     * 把候选点贴到最近的可站立格：先往下找（目标站在地上，最常见），再往上找（目标在高台）。
     *
     * @return 贴好的落点；上下都找不到可站立格时返回 {@code null}（该候选点作废）
     */
    @Nullable
    private static Vec3 snapToGround(ServerLevel server, Vec3 raw) {
        BlockPos base = BlockPos.containing(raw);
        for (int dy = 0; dy >= -3; dy--) {
            BlockPos candidate = base.offset(0, dy, 0);
            if (isStandingSpot(server, candidate)) {
                return Vec3.atBottomCenterOf(candidate);
            }
        }
        for (int dy = 1; dy <= 3; dy++) {
            BlockPos candidate = base.offset(0, dy, 0);
            if (isStandingSpot(server, candidate)) {
                return Vec3.atBottomCenterOf(candidate);
            }
        }
        return null;
    }

    /** 该格能不能站：脚下有碰撞形状（不是虚空），本格与上一格都是空的。 */
    private static boolean isStandingSpot(Level level, BlockPos pos) {
        return hasGroundBelow(level, pos)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    /** 脚下有可站立的方块：真正的"不是虚空"判据。 */
    private static boolean hasGroundBelow(Level level, BlockPos feet) {
        return !level.getBlockState(feet.below())
                .getCollisionShape(level, feet.below())
                .isEmpty();
    }

    // ---------- 安全检查 ----------

    /** 完整安全检查：世界边界 / 虚空 / 流体 / 曝雨 / 危险方块 / 碰撞箱。 */
    public static boolean isSafe(Mob mob, ServerLevel server, Vec3 destination) {
        if (!server.getWorldBorder().isWithinBounds(destination.x, destination.z)) {
            return false;
        }
        BlockPos feet = BlockPos.containing(destination);
        // 虚空：贴着世界底部一律拒绝。
        if (feet.getY() <= server.getMinBuildHeight()) {
            return false;
        }
        BlockPos head = feet.above();
        if (server.isRainingAt(feet)
                || !server.getFluidState(feet).isEmpty()
                || !server.getFluidState(head).isEmpty()) {
            return false;
        }
        if (isHarmful(server, feet) || isHarmful(server, head)) {
            return false;
        }
        if (!isStandingSpot(server, feet)) {
            return false;
        }
        AABB destinationBox = mob.getBoundingBox().move(
                destination.x - mob.getX(),
                destination.y - mob.getY(),
                destination.z - mob.getZ());
        return server.noCollision(mob, destinationBox);
    }

    /** 危险方块：窒息 / 仙人掌 / 甜浆果 / 细雪 / 火 / 岩浆块 / 营火。 */
    public static boolean isHarmful(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isSuffocating(level, pos)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE);
    }

    /**
     * 落到这里之后还能不能打到目标。
     *
     * <p>需求："优先选择能够继续攻击目标的位置"。追击 / 侧翼 / 背刺 / 狂暴要求落点仍在交战
     * 距离内（否则就是白瞬移一次）；躲避瞬移<b>反过来</b>要求落点够远，否则躲不掉。</p>
     */
    private static boolean canStillReach(Mob mob, LivingEntity target, Vec3 destination, Style style) {
        double distance = Math.sqrt(destination.distanceToSqr(target.position()));
        if (style == Style.EVADE) {
            return distance >= HatredProfile.EVADE_DISTANCE * 0.5D;
        }
        return distance <= HatredProfile.CHASE_BLINK_MAX_RANGE;
    }
}
