package com.example.spd.entity.ai;

import com.example.spd.entity.GrievewraithEntity;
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
 *   <li>搜索距离取 {@code min(FOLLOW_RANGE, }{@value #MAX_SEARCH_RANGE})，垂直只留
 *       {@value #SEARCH_VERTICAL_RANGE} 格，避免为追猎物把查询盒膨胀到 70 格高。</li>
 * </ul>
 */
public class SpdPreyTargetGoal extends Goal {

    /** 搜索间隔（tick）。用实体 id 做相位错开，避免同一批刷出的怪同时查询实体。 */
    private static final int SEARCH_INTERVAL_TICKS = 20;

    /**
     * 最大横向搜索距离（格）。
     *
     * <p>{@code FOLLOW_RANGE} 对僵尸 / 溺尸等原版怪默认是 35，直接用它会让每只模组怪每 20 tick
     * 构造一次 70×70 的查询盒并遍历里面的所有实体；模组怪越多，这个 O(n²) 的实体查询就越贵。
     * 主动索敌只需要一个近距范围，真正追击仍由各生物原有的目标行为负责。</p>
     */
    private static final double MAX_SEARCH_RANGE = 16.0D;

    /**
     * 搜索盒的垂直半径（格）。
     *
     * <p>原版 {@code AABB.inflate(range)} 会连垂直方向一起膨胀，地面怪的 70 格高查询盒里绝大多数
     * 分节都是空的。模组怪基本都是地面 / 浅水活动，8 格垂直余量已经足够覆盖坡地与水面差异。</p>
     */
    private static final double SEARCH_VERTICAL_RANGE = 8.0D;

    private final Mob mob;

    @Nullable
    private LivingEntity prey;

    public SpdPreyTargetGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        // 相位错开：不再使用“每 tick 自减”的冷却，避免同 tick 刷出的一群怪同时搜索。
        if ((this.mob.tickCount + this.mob.getId()) % SEARCH_INTERVAL_TICKS != 0) {
            return false;
        }
        // 怨骸末影正在锁定 / 注视某个目标时，别用猎物把它拉走：它的目标由仇恨系统
        // （HatredTracker）决定，一只路过的牛不该把已经盯上的玩家顶掉。
        // 处于战斗状态时直接让位，其余情况仍然可以给它捡一个猎物。
        if (this.mob instanceof GrievewraithEntity wraith && wraith.isFighting()) {
            return false;
        }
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
        double range = Math.min(this.mob.getAttributeValue(Attributes.FOLLOW_RANGE), MAX_SEARCH_RANGE);
        List<Mob> candidates = this.mob
                .level()
                .getEntitiesOfClass(
                        Mob.class,
                        this.mob.getBoundingBox().inflate(range, SEARCH_VERTICAL_RANGE, range),
                        SpdPrey::isValidPrey);
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Mob candidate : candidates) {
            double distance = this.mob.distanceToSqr(candidate);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }
}
