package com.example.spd.entity;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Applies a crawler pounce's true-health loss and physical damage. */
public final class CrawlerPounceDamage {
    private static final float TRUE_DAMAGE = 3.0F;
    private static final float MAX_HEALTH_FRACTION = 0.30F;

    private CrawlerPounceDamage() {
    }

    /**
     * Removes three health points directly, then applies ordinary damage equal to 30% of the target's
     * maximum health. Direct health loss bypasses armor, absorption, damage reductions, shields,
     * cooldowns, invulnerability checks, and totems.
     */
    public static void hit(LivingEntity target, GrudgeRemainsCrawlerEntity crawler) {
        if (!target.isAlive() || target.isSpectator()) {
            return;
        }

        DamageSource source = crawler.damageSources().mobAttack(crawler);
        target.setLastHurtByMob(crawler);

        float health = target.getHealth();
        float remainingHealth = Math.max(0.0F, health - TRUE_DAMAGE);
        target.setHealth(remainingHealth);
        if (remainingHealth <= 0.0F) {
            target.die(source);
            return;
        }

        if (target.isAlive()) {
            target.hurt(source, target.getMaxHealth() * MAX_HEALTH_FRACTION);
        }
    }
}
