package com.example.spd.evolution;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Keeps the source of SPD's damage over time without changing damage type or aggro. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdEffectDamage {
    private static final String POISON_SOURCE = "SpdPoisonSource";
    private static final String INJECTION_SOURCE = "SpdInjectionSource";

    private SpdEffectDamage() {
    }

    @SubscribeEvent
    public static void onEffectAdded(MobEffectEvent.Added event) {
        var victim = event.getEntity();
        MobEffectInstance effect = event.getEffectInstance();
        String key = effect.is(MobEffects.POISON) ? POISON_SOURCE
                : effect.is(Spd.GRUDGE_INJECTION) ? INJECTION_SOURCE : null;
        if (key == null || !(victim.level() instanceof ServerLevel)) {
            return;
        }
        MobEffectInstance previous = event.getOldEffectInstance();
        // This event runs before vanilla decides whether to replace or extend the active effect.
        if (previous != null && (previous.getAmplifier() > effect.getAmplifier()
                || (previous.getAmplifier() == effect.getAmplifier() && (previous.isInfiniteDuration()
                        || (!effect.isInfiniteDuration() && previous.getDuration() >= effect.getDuration()))))) {
            return;
        }
        if (event.getEffectSource() instanceof LivingEntity attacker && SpdPrey.isSpdEntity(attacker)) {
            victim.getPersistentData().putInt(key, effect.getAmplifier());
        } else {
            victim.getPersistentData().remove(key);
        }
    }

    public static DamageSource injection(LivingEntity victim, int amplifier) {
        DamageSource magic = victim.damageSources().magic();
        return hasCredit(victim, INJECTION_SOURCE, amplifier) ? new CreditedInjection(magic) : magic;
    }

    static boolean isSpdDamage(LivingEntity victim, DamageSource source) {
        if (source instanceof CreditedInjection) {
            return true;
        }
        if (source.getEntity() == null && source.getDirectEntity() == null && source.is(NeoForgeMod.POISON_DAMAGE)) {
            var poison = victim.getEffect(MobEffects.POISON);
            return poison != null && hasCredit(victim, POISON_SOURCE, poison.getAmplifier());
        }
        return false;
    }

    private static boolean hasCredit(LivingEntity victim, String key, int amplifier) {
        CompoundTag tag = victim.getPersistentData();
        return tag.contains(key, Tag.TAG_INT) && tag.getInt(key) == amplifier;
    }

    private static final class CreditedInjection extends DamageSource {
        private CreditedInjection(DamageSource magic) {
            super(magic.typeHolder());
        }
    }
}
