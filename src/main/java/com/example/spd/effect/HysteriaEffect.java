package com.example.spd.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class HysteriaEffect extends MobEffect {
    private static final java.util.UUID ATTACK_DAMAGE_MODIFIER = java.util.UUID.nameUUIDFromBytes("spd:hysteria_attack_damage".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final java.util.UUID ARMOR_MODIFIER = java.util.UUID.nameUUIDFromBytes("spd:hysteria_armor".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final java.util.UUID MAX_HEALTH_MODIFIER = java.util.UUID.nameUUIDFromBytes("spd:hysteria_max_health".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    public HysteriaEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x6E1721);
        this.addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                ATTACK_DAMAGE_MODIFIER.toString(),
                0.2D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(
                Attributes.ARMOR,
                ARMOR_MODIFIER.toString(),
                0.2D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
        this.addAttributeModifier(
                Attributes.MAX_HEALTH,
                MAX_HEALTH_MODIFIER.toString(),
                0.5D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}
