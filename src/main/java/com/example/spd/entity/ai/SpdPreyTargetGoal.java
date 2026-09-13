package com.example.spd.entity.ai;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

/**
 * 「敌视一切非本模组生物」的共享目标 AI。
 *
 * <p><b>为什么不用 {@code NearestAttackableTargetGoal}：</b>那条路要经过原版一整套目标筛选——
 * {@code TargetingConditions} 的战斗条件（{@code canAttack} / {@code canAttackType} /
 * {@code !isAlliedTo}）、{@code GoalSelector} 的旗标抢占、以及各生物原有的目标目标——出问题时
 * 很难定位，而且这些规则本来就是为“同类不互殴 / 打不了恶鬼”设计的，与“模组外一切都是猎物”
 * 的需求相反。</p>
 *
 * <p>所以这里自己实现最小逻辑：每 {@value #SEARCH_INTERVAL_TICKS} tick 用
 * {@link SpdPrey#isValidPrey} 做一次半径内的实体查询，把最近的猎物直接
 * {@code mob.setTarget(...)} 下去；之后交给该生物<b>原有的近战行为目标</b>（如
 * {@code ZombieAttackGoal}）去追打——那些行为目标本来就只看 {@code getTarget()}，与目标是怎么
 * 选出来的无关。</p>
 *
 * <p>三条刻意的克制，避免抢掉生物原本的智能：</p>
 * <ul>
 *   <li>生物<b>已有存活目标时完全不动</b>（玩家、村民、铁傀儡等原版目标始终优先）；</li>
 *   <li>只在 {@link #canUse()} 里赋一次值，随即结束（{@code canContinueToUse} 恒为 false），
 *       因此只短暂占用 TARGET 旗标，不会长期压住任何原有目标；</li>
 *   <li>按等级 {@code FOLLOW_RANGE} 限距，不做全维度扫描。</li>
 * </ul>
 */
public class SpdPreyTargetGoal extends Goal {

    /** 搜索间隔（tick）。每 tick 只做一次计数器自减，真正查实体平均每 10 tick 一次。 */
    private static final int SEARCH_INTERVAL_TICKS = 10;

    private final Mob mob;

    @Nullable
    private LivingEntity prey;

    /** 距离下次实体查询还剩多少 tick。 */
    private int cooldown;

    public SpdPreyTargetGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        this.cooldown = SEARCH_INTERVAL_TICKS;
        // 已经有活着的目标（玩家、村民、铁傀儡……）：原版目标优先，这里绝不抢。
        LivingEntity current = this.mob.getTarget();
        if (current != null && current.isAlive()) {
            return false;
        }
        this.prey = findNearestPrey();
        return this.prey != null;
    }

    @Override
    public void start() {
        if (this.prey != null) {
            this.mob.setTarget(this.prey);
        }
    }

    @Override
    public void stop() {
        this.prey = null;
    }

    /** 一次赋值就结束，不长期占用 TARGET 旗标。 */
    @Override
    public boolean canContinueToUse() {
        return false;
    }

    @Nullable
    private LivingEntity findNearestPrey() {
        double range = this.mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        List<Mob> candidates = this.mob
                .level()
                .getEntitiesOfClass(Mob.class, this.mob.getBoundingBox().inflate(range), SpdPrey::isValidPrey);
        return candidates.stream()
                .min(Comparator.comparingDouble(this.mob::distanceToSqr))
                .orElse(null);
    }
}
