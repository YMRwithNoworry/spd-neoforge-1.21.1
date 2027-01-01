package com.example.spd.effect;

import com.example.spd.Spd;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

public final class CorrosionEffect extends MobEffect {
    private static final int INTERVAL = 5 * 20;
    private static final int DURATION = 30 * 20;
    private static final String ELAPSED = "SpdCorrosionTicks";
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY
    };

    public CorrosionEffect() {
        super(MobEffectCategory.HARMFUL, 0xACDE32);
    }

    public static void inflict(LivingEntity victim) {
        victim.addEffect(new MobEffectInstance(Spd.CORROSION, DURATION));
    }

    @Override
    public void onEffectAdded(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide) entity.getPersistentData().remove(ELAPSED);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) return true;
        // Repeated hits refresh duration without delaying the next durability loss.
        var data = entity.getPersistentData();
        int elapsed = data.getInt(ELAPSED) + 1;
        if (elapsed < INTERVAL) {
            data.putInt(ELAPSED, elapsed);
            return true;
        }
        data.remove(ELAPSED);
        for (var slot : ARMOR) {
            var stack = entity.getItemBySlot(slot);
            if (!stack.isDamageableItem()) continue;
            // Corrosion removes a fixed amount even on enchanted armor.
            int damage = stack.getDamageValue() + 2;
            if (damage >= stack.getMaxDamage()) {
                var item = stack.getItem();
                stack.shrink(1);
                entity.onEquippedItemBroken(item, slot);
            } else {
                stack.setDamageValue(damage);
            }
        }
        return true;
    }
}
