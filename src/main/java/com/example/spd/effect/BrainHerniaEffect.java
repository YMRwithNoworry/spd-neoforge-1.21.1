package com.example.spd.effect;

import javax.annotation.Nullable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * 脑疝：被"只剩两成血的感染生物"砸中之后，受害者的脑子被从里面顶穿 —— 它接下来只会做两件事：
 * <b>掉头打自己人</b>，或者<b>打不到就自己耗死自己</b>。
 *
 * <p>两条规则：</p>
 * <ol>
 *   <li><b>发疯</b>：把最近的一只"自己人"设成攻击目标，并且<b>每 tick 重新压一次</b>。
 *       自己人 = <b>同类</b>（同一种实体，也就是平时绝不会互殴的那些：僵尸打僵尸、牛打牛）
 *       <b>或者盟友</b>（{@code isAlliedTo}，同队 / 驯服关系）。做法与 {@link HatredEffect} 相同：
 *       在效果自己的 tick 里直接 {@code Mob#setTarget}，把"怎么追、怎么打"交给该生物原有的近战
 *       行为目标 —— 这个效果可以挂在<b>任何</b>生物身上，而给原版类加目标 AI 是做不到的。</li>
 *   <li><b>自毁</b>：这一秒里<b>没有打到任何东西</b>，就扣掉自己最大生命值的
 *       {@value #SELF_DAMAGE_FRACTION}。判定读的是原版 {@code Mob#doHurtTarget} 命中成功时写下的
 *       时间戳（见 {@link #hasLandedHit}）。连着十秒打不中正好掉满 100%，也就是"直至死亡"。</li>
 * </ol>
 *
 * <p><b>为什么要每 tick 重压目标</b>：原版的目标 AI 会自己往回抢。目标选择器（
 * {@code NearestAttackableTargetGoal} 之类）的 {@code canContinueToUse} 里有一步
 * {@code mob.setTarget(...)}，而 {@code stop()} 又会把目标清成 null —— 只在每秒结算一次的话，
 * 僵尸会在"打自己人"和"打玩家"之间来回切，近战目标（{@code MeleeAttackGoal}）的
 * {@code canUse} 又是每 20 tick 才查一次，一被清空就要再等一秒才重新追击。
 * 好消息是这条路的判定很宽松：{@code LivingEntity#canAttack} 只要求目标
 * "活着、不是旁观者、不是无敌"，<b>不看同类也不看队友</b>，所以只要每 tick 把目标压回去，
 * 原版那套目标选择器反而会帮忙把它维持住（{@code canContinueToUse} 末尾就是
 * {@code setTarget(当前目标)}）。</p>
 *
 * <p><b>玩家不受影响</b>：{@code Spd} 里那个施加点会跳过玩家；即使被 {@code /effect} 硬挂上，
 * 这里的提前返回也让它对玩家什么都不做 —— 不会被逼着打自己人，更不会被扣血扣死。</p>
 *
 * <p>与 {@link HatredEffect} 的关键区别：仇恨<b>不</b>把模组自己的生物算进目标（保持"模组生物之间
 * 不互殴"的既有约定），而脑疝的全部内容就是<b>打自己人</b>，所以同类与盟友一起算，模组生物也不例外。</p>
 */
public final class BrainHerniaEffect extends MobEffect {

    /** 施加时长：30 秒。 */
    public static final int DURATION_TICKS = 30 * 20;

    /** 触发门槛：感染生物的生命低于最大生命的这个比例时，它打出的攻击才会挂上脑疝。 */
    public static final float APPLY_HEALTH_THRESHOLD = 0.2F;

    /** 每次自毁扣掉的比例：最大生命值的 10%。 */
    public static final float SELF_DAMAGE_FRACTION = 0.1F;

    /** 自毁结算间隔（tick）：每秒一次，十次就是 100%。 */
    public static final int SELF_DAMAGE_INTERVAL_TICKS = 20;

    /**
     * "刚刚打到过"的时间窗（tick）。
     *
     * <p>比结算间隔宽一点：命中与结算很难正好同 tick，慢一点的攻击（原版僵尸约 1 秒一次）在窗口边缘
     * 也不该被算成"没打到"。</p>
     */
    private static final int HIT_WINDOW_TICKS = SELF_DAMAGE_INTERVAL_TICKS + 10;

    /** 重新索敌的间隔（tick）：只在手上没有自己人时才需要扫实体，所以扫得不用太勤。 */
    private static final int RETARGET_SEARCH_INTERVAL_TICKS = 10;

    /** 搜索自己人的横向距离上限（格）：{@code FOLLOW_RANGE} 可能有 35，全量扫描太贵。 */
    private static final double FRIENDLY_SEARCH_RANGE = 16.0D;

    /** 搜索盒的垂直半径（格）：地面生物不需要把查询盒垂直膨胀到 FOLLOW_RANGE 那么大。 */
    private static final double SEARCH_VERTICAL_RANGE = 8.0D;

    public BrainHerniaEffect() {
        // 暗红偏紫：与怨恨（0x9B3427）区分开，一眼能看出"这只已经疯了"。
        super(MobEffectCategory.HARMFUL, 0x6E1B3A);
    }

    /**
     * 每 tick 都要看一眼。
     *
     * <p>不能像 {@link BleedEffect} 那样每秒才进来一次：目标必须比原版的目标 AI 抢得更勤
     * （见类注释里"Why 每 tick"那段），自毁那部分再由 {@link #applyEffectTick} 自己按
     * {@code tickCount} 每秒结算一次。</p>
     */
    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        // 客户端不结算；玩家直接从规则里排除掉：不索敌、不掉血。
        if (entity.level().isClientSide || entity instanceof Player) {
            return true;
        }
        if (entity instanceof Mob mob) {
            keepFightingOwnKind(mob);
        }
        if (entity.tickCount % SELF_DAMAGE_INTERVAL_TICKS == 0 && !hasLandedHit(entity)) {
            selfDestruct(entity);
        }
        return true;
    }

    // ---------- 发疯：打自己人 ----------

    /** 手上没有"自己人"目标时，把最近的一只压成目标（已经在自己人身上就什么都不做）。 */
    private static void keepFightingOwnKind(Mob mob) {
        LivingEntity current = mob.getTarget();
        if (current != null && current.isAlive() && isFriendly(mob, current)) {
            // 已经锁着自己人了（哪怕还没走到跟前）：不抢、也不扫实体。
            // 这一步本身也很便宜 —— 绝大多数的 tick 都走这条。
            return;
        }
        if (mob.tickCount % RETARGET_SEARCH_INTERVAL_TICKS != 0) {
            return;
        }
        Mob friend = findNearestFriendly(mob);
        if (friend != null) {
            mob.setTarget(friend);
        }
    }

    @Nullable
    private static Mob findNearestFriendly(Mob mob) {
        double range = Math.min(mob.getAttributeValue(Attributes.FOLLOW_RANGE), FRIENDLY_SEARCH_RANGE);
        AABB searchArea = mob.getBoundingBox().inflate(range, SEARCH_VERTICAL_RANGE, range);
        Mob nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        // 只查 Mob：玩家天然不在里面，所以"疯子不会把玩家当自己人打"是结构上的保证，
        // 而不是又一条要记得写的判断。
        for (Mob candidate : mob.level().getEntitiesOfClass(Mob.class, searchArea)) {
            if (candidate == mob || !candidate.isAlive() || !isFriendly(mob, candidate)) {
                continue;
            }
            double distance = mob.distanceToSqr(candidate);
            if (distance <= range * range && distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    /**
     * 是不是"自己人"：同类（同一种实体）或者原版意义上的盟友。
     *
     * <p>同类是重点 —— 原版的目标选择器永远挑不中它们（{@code TargetingConditions} 会把同类与队友
     * 过滤掉），而脑疝要的正是"平时绝不会互殴的两种生物打起来"。没有队伍的普通生物之间
     * {@code isAlliedTo} 是 false，所以同类必须单独判一条。</p>
     */
    private static boolean isFriendly(LivingEntity self, LivingEntity other) {
        return other.getType() == self.getType() || self.isAlliedTo(other);
    }

    // ---------- 自毁：打不到就耗死自己 ----------

    /**
     * 这一秒里有没有打到过东西。
     *
     * <p>读 {@code getLastHurtMobTimestamp()}：原版 {@code Mob#doHurtTarget} 只在<b>命中成功</b>
     * （{@code LivingEntity#hurt} 返回 true）的那一次才写它，正是"攻击到了"的定义。</p>
     *
     * <p>不能改用 {@code getLastHurtMob()}：那只会在"打到的那只正好死了"时被原版清成 null
     * （{@code LivingEntity#baseTick} 里干的），而那一秒明明打中了。时间戳为 0 表示从来没命中过。</p>
     */
    private static boolean hasLandedHit(LivingEntity entity) {
        int lastHit = entity.getLastHurtMobTimestamp();
        return lastHit > 0 && entity.tickCount - lastHit <= HIT_WINDOW_TICKS;
    }

    /**
     * 扣掉最大生命值的 10%。
     *
     * <p>伤害类型用 {@code generic_kill}（= {@code /kill} 那一支）：它同时属于
     * {@code bypasses_armor} / {@code bypasses_resistance} / {@code bypasses_invulnerability}，
     * 所以"10%"是实打实的 10% —— 换成魔法伤害的话，一只带抗性提升的生物只会掉 4%～6%，
     * 十秒就掉不满 100%，"直至死亡"这条就不成立了。</p>
     */
    private static void selfDestruct(LivingEntity entity) {
        float amount = entity.getMaxHealth() * SELF_DAMAGE_FRACTION;
        DamageSource source = entity.damageSources().genericKill();
        if (entity.hurt(source, amount)) {
            return;
        }
        // 走到这里说明这一击被"受击无敌帧"整个吞掉了：这一秒里刚挨过不比自己轻的伤害，原版只会补扣
        // 两者的差值，10% 这种小额就是 0。自毁是一笔硬账（十秒掉满 100%），所以按同样的量直接补扣；
        // 致死的那一下仍然走 hurt()，掉落、死亡事件、死亡信息都不会少。
        if (entity.getHealth() <= amount) {
            entity.hurt(source, Float.MAX_VALUE);
        } else {
            entity.setHealth(entity.getHealth() - amount);
        }
    }
}
