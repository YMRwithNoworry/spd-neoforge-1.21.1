package com.example.spd.item;

import com.example.spd.Spd;
import com.example.spd.dimension.AfterlifeCommands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SocketCombatEvents {
    private static final String LAST_BLOODLEECH = "SpdLastBloodleech";

    private SocketCombatEvents() {
    }

    @SubscribeEvent
    public static void modifyDamage(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        if (event.getNewDamage() <= 0 || !(target.level() instanceof ServerLevel level)) {
            return;
        }
        SocketCrystal crystal = WeaponSocket.crystal(event.getSource());
        if (crystal == null) {
            return;
        }
        float healthFraction = target.getHealth() / target.getMaxHealth();
        float multiplier = switch (crystal) {
            case EXECUTION -> healthFraction <= 0.30F ? 1.30F : 1.0F;
            case AMBUSH -> healthFraction >= 0.90F ? 1.25F : 1.0F;
            case AFTERLIFE -> level.dimension().equals(AfterlifeCommands.AFTERLIFE) ? 1.25F : 1.0F;
            default -> 1.0F;
        };
        if (multiplier != 1.0F) {
            event.setNewDamage(event.getNewDamage() * multiplier);
        }
    }

    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (event.getNewDamage() <= 0 || !(target.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == target) {
            return;
        }
        SocketCrystal crystal = WeaponSocket.crystal(event.getSource());
        if (crystal == null) {
            return;
        }
        if (target.isAlive()) {
            switch (crystal) {
                case FROSTBIND -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), attacker);
                case CINDER -> target.igniteForSeconds(3);
                case VENOM -> {
                    // Refreshing on every tornado tick could delay the poison's periodic damage.
                    if (!target.hasEffect(MobEffects.POISON)) {
                        target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), attacker);
                    }
                }
                case WITHERING -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0), attacker);
                default -> { }
            }
        }
        if (!attacker.isAlive()) {
            return;
        }
        switch (crystal) {
            case BLOODLEECH -> bloodleech(attacker, level, event.getNewDamage());
            case IRONWARD -> {
                if (target.isDeadOrDying()) {
                    attacker.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0));
                }
            }
            case GALE -> attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0));
            default -> { }
        }
    }

    private static void bloodleech(LivingEntity attacker, ServerLevel level, float damage) {
        long now = level.getServer().overworld().getGameTime();
        var data = attacker.getPersistentData();
        long last = data.getLong(LAST_BLOODLEECH);
        if (attacker.getHealth() < attacker.getMaxHealth()
                && (!data.contains(LAST_BLOODLEECH) || now < last || now - last >= 20)) {
            attacker.heal(Math.min(2.0F, damage * 0.20F));
            data.putLong(LAST_BLOODLEECH, now);
        }
    }
}
