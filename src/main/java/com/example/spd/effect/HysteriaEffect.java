package com.example.spd.effect;

import com.example.spd.Spd;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class HysteriaEffect extends MobEffect {
    private static final ResourceLocation ATTACK_DAMAGE_MODIFIER = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "hysteria_attack_damage");
    private static final ResourceLocation ARMOR_MODIFIER = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "hysteria_armor");
    private static final ResourceLocation MAX_HEALTH_MODIFIER = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "hysteria_max_health");

    public HysteriaEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x6E1721);
        this.addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                ATTACK_DAMAGE_MODIFIER,
                0.2D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        this.addAttributeModifier(
                Attributes.ARMOR,
                ARMOR_MODIFIER,
                0.2D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        this.addAttributeModifier(
                Attributes.MAX_HEALTH,
                MAX_HEALTH_MODIFIER,
                0.5D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
