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

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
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
        if (mob.tickCount % TARGET_SEARCH_INTERVAL_TICKS == 0) {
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
