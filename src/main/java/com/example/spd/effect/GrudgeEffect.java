package com.example.spd.effect;

import com.example.spd.Spd;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/** Makes mobs seek and attack nearby living entities while the effect lasts. */
public final class GrudgeEffect extends MobEffect {
    public static final int DURATION_TICKS = 30 * 20;
    private static final double TARGET_SEARCH_RANGE = 16.0D;
    private static final int TARGET_SEARCH_INTERVAL_TICKS = 10;
    private static final int ATTACK_INTERVAL_TICKS = 20;
    private static final float DEFAULT_ATTACK_DAMAGE = 2.0F;

    public GrudgeEffect() {
        super(MobEffectCategory.HARMFUL, 0x571B24);
    }

    /**
     * 每 {@link #TARGET_SEARCH_INTERVAL_TICKS} tick 结算一次，而不是每 tick。
     *
     * <p>效果体内部的索敌、寻路、攻击本来就以 {@link #TARGET_SEARCH_INTERVAL_TICKS} 为节拍，
     * 原来无条件返回 {@code true} 相当于白跑 10 倍的回调；而这个效果现在会被深度压力气体与
     * 群体融合脉冲成批施加给附近生物，回调次数会随生物数量线性放大。</p>
     */
    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % TARGET_SEARCH_INTERVAL_TICKS == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!(entity instanceof Mob mob) || entity.level().isClientSide || mob.isNoAi()) {
            return true;
        }

        MobEffectInstance effect = entity.getEffect(Spd.GRUDGE);
        if (effect != null && effect.getDuration() <= 1) {
            stopAttacking(mob);
            return true;
        }

        LivingEntity target = mob.getTarget();
        if (!isValidTarget(mob, target) || mob.distanceToSqr(target) > TARGET_SEARCH_RANGE * TARGET_SEARCH_RANGE) {
            if (mob.tickCount % TARGET_SEARCH_INTERVAL_TICKS == 0) {
                target = findTarget(mob);
                mob.setTarget(target);
            }
        }

        if (target == null
                || !isValidTarget(mob, target)
                || mob.distanceToSqr(target) > TARGET_SEARCH_RANGE * TARGET_SEARCH_RANGE) {
            mob.setAggressive(false);
            mob.getNavigation().stop();
            return true;
        }

        mob.setAggressive(true);
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        // 只在当前路径走完时才重新寻路：每次 moveTo 都会跑一遍 A*（几十到几百微秒），
        // 而被怨恨驱使的个体往往成批出现，每 10 tick 无条件重算一遍是白烧 CPU。
        if (mob.tickCount % TARGET_SEARCH_INTERVAL_TICKS == 0 && mob.getNavigation().isDone()) {
            mob.getNavigation().moveTo(target, 1.15D);
        }

        // Most hostile mobs already have an attack goal. Passive mobs do not,
        // so give them a small fallback attack without assuming ATTACK_DAMAGE exists.
        if (mob.getAttribute(Attributes.ATTACK_DAMAGE) == null
                && mob.tickCount % ATTACK_INTERVAL_TICKS == 0
                && mob.isWithinMeleeAttackRange(target)
                && mob.getSensing().hasLineOfSight(target)) {
            mob.swing(InteractionHand.MAIN_HAND);
            target.hurt(mob.damageSources().mobAttack(mob), DEFAULT_ATTACK_DAMAGE);
        }

        return true;
    }

    private static LivingEntity findTarget(Mob mob) {
        AABB searchArea = mob.getBoundingBox().inflate(TARGET_SEARCH_RANGE);
        return mob.level().getEntitiesOfClass(
                        LivingEntity.class,
                        searchArea,
                        candidate -> isValidTarget(mob, candidate)
                                && mob.distanceToSqr(candidate) <= TARGET_SEARCH_RANGE * TARGET_SEARCH_RANGE)
                .stream()
                .min((first, second) -> Double.compare(mob.distanceToSqr(first), mob.distanceToSqr(second)))
                .orElse(null);
    }

    private static boolean isValidTarget(Mob mob, LivingEntity candidate) {
        return candidate != null
                && candidate != mob
                && candidate.isAlive()
                && !candidate.isSpectator()
                && !candidate.isInvulnerable()
                && !(candidate instanceof net.minecraft.world.entity.player.Player player && player.isCreative());
    }

    private static void stopAttacking(Mob mob) {
        mob.setTarget(null);
        mob.setAggressive(false);
        mob.getNavigation().stop();
    }
}
