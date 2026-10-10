package com.example.spd.infection;

import com.example.spd.Spd;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** Low-frequency infection exposure, bounded memory consumption and quiet-region recovery. */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.FORGE)
public final class InfectionEvents {
    private InfectionEvents() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || entity.tickCount % 200 != 0
                || !(entity.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        int exposure = EntityInfectionState.decay(entity, now);
        WorldInfectionData world = WorldInfectionData.get(level);
        if (world.isLocallyActive(level, entity.blockPosition())
                && !(entity instanceof Player player && player.hasEffect(Spd.PURIFIED.get()))) {
            exposure = EntityInfectionState.addExposure(entity, 1, now);
        }
        if (entity instanceof Mob mob && mob instanceof Monster && exposure >= 60) {
            UUID remembered = EntityInfectionState.strongestRecentTarget(mob, now);
            Entity candidate = remembered == null ? null : level.getEntity(remembered);
            if (candidate instanceof LivingEntity target && target.isAlive()
                    && mob.distanceToSqr(target) <= Math.pow(mob.getAttributeValue(
                            net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE), 2)
                    && mob.getSensing().hasLineOfSight(target)) {
                mob.setTarget(target);
            }
        }
        if (exposure >= 40 && entity.tickCount % 400 == 0) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                    2, 0.18D, 0.2D, 0.18D, 0.01D);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 6000 != 0) return;
        ServerLevel overworld = event.getServer().overworld();
        WorldInfectionData.get(overworld).decayQuietRegions(overworld.getGameTime());
    }
}
