package com.example.spd.effect;

import com.example.spd.Spd;
import com.example.spd.weather.SpdAcidRain;
import com.example.spd.entity.ai.SpdPrey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class ErosionEvents {
    private ErosionEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void reduceDamageAgainstSpd(LivingDamageEvent.Pre event) {
        LivingEntity attacker = responsibleLivingAttacker(event.getSource());
        if (event.getNewDamage() > 0.0F
                && SpdPrey.isSpdEntity(event.getEntity())
                && attacker != null
                && attacker.hasEffect(Spd.EROSION)) {
            event.setNewDamage(event.getNewDamage() * ErosionEffect.SPD_DAMAGE_MULTIPLIER);
        }
    }

    @SubscribeEvent
    public static void applyErosionAfterSpdAttack(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        LivingEntity attacker = responsibleLivingAttacker(event.getSource());
        if (event.getNewDamage() > 0.0F
                && attacker != null
                && attacker != victim
                && SpdPrey.isSpdEntity(attacker)) {
            if (SpdAcidRain.isActive(victim.level())) {
                CorrosionEffect.inflict(victim);
            }
            victim.addEffect(new MobEffectInstance(Spd.EROSION, ErosionEffect.DURATION_TICKS));
        }
    }

    private static LivingEntity responsibleLivingAttacker(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null) {
            attacker = source.getDirectEntity();
        }
        if (attacker instanceof Projectile projectile && projectile.getOwner() != null) {
            attacker = projectile.getOwner();
        }
        return attacker instanceof LivingEntity living ? living : null;
    }
}
