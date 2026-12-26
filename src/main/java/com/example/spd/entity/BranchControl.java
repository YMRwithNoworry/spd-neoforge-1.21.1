package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.item.ResonanceProbeItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class BranchControl {
    private BranchControl() {}

    public static boolean restricted(ItemStack stack) {
        return stack.is(Tags.Items.TOOLS) || stack.has(DataComponents.TOOL)
                || stack.getItem() instanceof ProjectileWeaponItem || stack.is(Items.SHIELD)
                || stack.is(Items.SPYGLASS) || stack.is(Items.FLINT_AND_STEEL)
                || stack.is(Items.BRUSH) || stack.is(Items.FISHING_ROD)
                || stack.getItem() instanceof ResonanceProbeItem
                || stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().stream()
                        .anyMatch(entry -> entry.attribute().equals(Attributes.ATTACK_DAMAGE));
    }

    private static boolean frozen(LivingEntity entity) {
        return !(entity instanceof Player) && (entity.hasEffect(Spd.BEWILDERMENT) || entity.hasEffect(Spd.PARALYSIS));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventAttack(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity attacker && frozen(attacker)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void preventBreak(BlockEvent.BreakEvent event) {
        Player player = event.getPlayer();
        if (player.hasEffect(Spd.BEWILDERMENT) && restricted(player.getMainHandItem())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void freeze(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !(entity.level() instanceof ServerLevel level)
                || !entity.isAlive() || !frozen(entity)) return;
        // Suspend custom tick-based attacks as well as vanilla goals. Keep damage windows and both timers running.
        event.setCanceled(true);
        entity.setDeltaMovement(Vec3.ZERO);

        if (entity.hasEffect(Spd.PARALYSIS) && entity.tickCount % 2 == 0) {
            double a = entity.tickCount * 0.42;
            double radius = entity.getBbWidth() * 0.6 + 0.3;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX() + radius * Math.cos(a),
                    entity.getY(0.5 + 0.35 * Math.sin(a * 0.6)), entity.getZ() + radius * Math.sin(a),
                    9, 0.12, 0.12, 0.12, 0.045);
        }
        MobEffectInstance confusion = entity.getEffect(Spd.BEWILDERMENT);
        entity.baseTick();
        if (confusion != null && confusion.getDuration() == 0 && !entity.hasEffect(Spd.BEWILDERMENT)
                && entity.isAlive() && entity.getHealth() <= 10) BranchSkills.convert(level, entity);
    }
}
