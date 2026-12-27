package com.example.spd.entity.gaze;

import com.example.spd.Spd;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class GazeResentment extends MobEffect {
    public GazeResentment() {
        super(MobEffectCategory.HARMFUL, 0xAB192C);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, ResourceLocation.fromNamespaceAndPath("spd", "furnace_rage"),
                .08, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    public static MobEffect fracture() {
        return new MobEffect(MobEffectCategory.HARMFUL, 0xDC945C) {}
                .addAttributeModifier(Attributes.ARMOR, ResourceLocation.fromNamespaceAndPath("spd", "forge_fracture"),
                        -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    static int stacks(LivingEntity target) {
        var effect = target.getEffect(Spd.FURNACE_RESENTMENT);
        return effect == null ? 0 : Math.min(5, effect.getAmplifier() + 1);
    }

    static void add(ForgingGazeEntity boss, LivingEntity target, int count) {
        if (!target.isAlive() || target instanceof ForgingGazeEntity || target instanceof ForgeSpawnEntity) return;
        int previous = stacks(target);
        int next = Math.min(5, previous + count);
        // 不把旧层数留在隐藏效果链中，最后一次叠层 15 秒后统一消退。
        target.addEffect(new MobEffectInstance(Spd.FURNACE_RESENTMENT, 300, next - 1), boss);
        if (previous == 5 || stacks(target) != 5 || !(target instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY(.5), target.getZ(),
                70, 1.8, .8, 1.8, .08);
        for (var other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(6),
                e -> e != target && e.distanceToSqr(target) <= 36 && !e.isSpectator())) {
            add(boss, other, 2);
        }
        ForgeSpawnEntity.summon(boss, player, 2);
    }
}
