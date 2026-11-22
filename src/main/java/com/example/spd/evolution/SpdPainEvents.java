package com.example.spd.evolution;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeFlameTornadoEntity;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.item.WeaponSocket;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdPainEvents {
    private static final float ADAPTATION_PER_HIT = 0.05F;
    private static final int MAX_ADAPTATION_HITS = 7;
    // Post reports damage after absorption, but can still include overkill. Pre and Post are synchronous.
    private static final Map<LivingEntity, ArrayDeque<Float>> HEALTH_BEFORE_HIT = new IdentityHashMap<>();

    private SpdPainEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void reduceAdaptedDamage(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        if (event.getNewDamage() <= 0 || !(victim.level() instanceof ServerLevel level)
                || !SpdPrey.isSpdEntity(victim) || !SpdEvolutionData.get(level.getServer()).stage().adapts()) {
            return;
        }
        DamageSource source = event.getSource();
        if (WeaponSocket.breaksAdaptation(source)
                || source.getDirectEntity() instanceof GrudgeFlameTornadoEntity tornado
                        && tornado.breaksAdaptation(source)) {
            return;
        }
        String key = adaptationKey(victim, source);
        if (key != null) {
            event.setNewDamage(event.getNewDamage() * (1.0F - adaptationHits(victim, key) * ADAPTATION_PER_HIT));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void captureHealth(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level() instanceof ServerLevel && !source.is(DamageTypes.GENERIC_KILL)
                && (SpdPrey.isSpdEntity(victim) || spdAttacker(responsibleEntity(source))
                        || hasSpdCredit(victim, source))) {
            HEALTH_BEFORE_HIT.computeIfAbsent(victim, entity -> new ArrayDeque<>()).push(victim.getHealth());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void recordDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (!(victim.level() instanceof ServerLevel level) || source.is(DamageTypes.GENERIC_KILL)) {
            return;
        }

        Entity attacker = responsibleEntity(source);
        boolean received = SpdPrey.isSpdEntity(victim);
        boolean dealt = spdAttacker(attacker) || hasSpdCredit(victim, source);
        if (!received && !dealt) {
            return;
        }
        var hits = HEALTH_BEFORE_HIT.get(victim);
        if (hits == null) {
            return;
        }
        float previousHealth = hits.pop();
        if (hits.isEmpty()) {
            HEALTH_BEFORE_HIT.remove(victim);
        }
        float lostHealth = Math.min(event.getNewDamage(), previousHealth - victim.getHealth());
        if (!Float.isFinite(lostHealth) || lostHealth <= 0) {
            return;
        }

        var data = SpdEvolutionData.get(level.getServer());
        if (received && data.stage().adapts()) {
            String key = adaptationKey(victim, source);
            if (key != null) {
                int hitsLearned = adaptationHits(victim, key);
                if (hitsLearned < MAX_ADAPTATION_HITS) {
                    victim.getPersistentData().putInt(key, hitsLearned + 1);
                }
            }
        }
        // SPD versus SPD contributes both the damage dealt and the damage received.
        data.record((double) lostHealth * (received && dealt ? 2 : 1));
        SpdDisguise.reveal(victim, level);
        SpdDisguise.reveal(attacker, level);
    }

    private static int adaptationHits(LivingEntity victim, String key) {
        return Math.clamp(victim.getPersistentData().getInt(key), 0, MAX_ADAPTATION_HITS);
    }

    private static String adaptationKey(LivingEntity victim, DamageSource source) {
        Entity attacker = responsibleEntity(source);
        if (attacker == victim) {
            return null;
        }
        if (attacker instanceof Player) {
            return "SpdAdaptationPlayer";
        }
        return attacker instanceof LivingEntity || SpdEffectDamage.isSpdDamage(victim, source)
                ? "SpdAdaptationCreature" : null;
    }

    private static boolean spdAttacker(Entity attacker) {
        return attacker instanceof LivingEntity && SpdPrey.isSpdEntity(attacker);
    }

    private static Entity responsibleEntity(DamageSource source) {
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        return attacker instanceof Projectile projectile ? projectile.getOwner() : attacker;
    }

    private static boolean hasSpdCredit(LivingEntity victim, DamageSource source) {
        return source instanceof CreditedSharedDamage || SpdEffectDamage.isSpdDamage(victim, source);
    }

    /** Damage sharing preserves output credit without making the summons retaliate against the attacker. */
    public static DamageSource creditSharedDamage(LivingEntity victim, DamageSource attack, DamageSource shared) {
        return spdAttacker(responsibleEntity(attack)) || SpdEffectDamage.isSpdDamage(victim, attack)
                ? new CreditedSharedDamage(shared) : shared;
    }

    private static final class CreditedSharedDamage extends DamageSource {
        private CreditedSharedDamage(DamageSource shared) {
            super(shared.typeHolder());
        }
    }
}
