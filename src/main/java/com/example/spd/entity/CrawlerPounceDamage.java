package com.example.spd.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/** Applies a crawler pounce's true-health loss and gestation damage. */
public final class CrawlerPounceDamage {
    private static final float MAX_HEALTH_FRACTION = 0.10F;
    private static final float DAMAGE_PER_GESTATION = 1.5F;

    private CrawlerPounceDamage() {
    }

    /**
     * Removes 10% of the player's maximum health as true damage, then applies 1.5
     * ordinary damage per gestation level. Direct health loss bypasses damage reductions,
     * absorption, shields, cooldowns, creative invulnerability, and totems.
     */
    public static void hit(ServerPlayer player, GrudgeRemainsCrawlerEntity crawler) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }

        float gestationDamage = Math.max(0, crawler.getGestation()) * DAMAGE_PER_GESTATION;
        float health = player.getHealth();
        float remainingHealth = Math.max(0.0F, health - player.getMaxHealth() * MAX_HEALTH_FRACTION);
        DamageSource source = crawler.damageSources().mobAttack(crawler);

        player.setLastHurtByMob(crawler);
        player.setHealth(remainingHealth);
        if (remainingHealth <= 0.0F && health > 0.0F) {
            player.die(source);
            return;
        }
        if (gestationDamage > 0.0F && player.isAlive()) {
            player.hurt(source, gestationDamage);
        }
    }
}
