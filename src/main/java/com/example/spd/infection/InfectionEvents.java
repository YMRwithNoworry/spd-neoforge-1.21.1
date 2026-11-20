package com.example.spd.infection;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Low-frequency infection exposure, bounded memory consumption and quiet-region recovery. */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class InfectionEvents {
    private InfectionEvents() {}

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Post event) {
        Entity ticked = event.getEntity();
        if (!(ticked instanceof LivingEntity entity)) return;
        if (entity.level().isClientSide || (entity.tickCount + entity.getId()) % 200 != 0
                || !(entity.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        int exposure = EntityInfectionState.decay(entity, now);
        WorldInfectionData world = WorldInfectionData.get(level);
        if (world.isLocallyActive(level, entity.blockPosition())
                && !(entity instanceof Player player && player.hasEffect(Spd.PURIFIED))) {
            exposure = EntityInfectionState.addExposure(entity, 1, now);
        }
        if (entity instanceof Mob mob && mob instanceof Monster && exposure >= 60) {
            UUID remembered = EntityInfectionState.strongestRecentTarget(mob, now);
            Entity candidate = remembered == null ? null : level.getEntity(remembered);
            if (candidate instanceof LivingEntity target && target.isAlive()) {
                double followRange = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
                if (mob.distanceToSqr(target) <= followRange * followRange
                        && mob.getSensing().hasLineOfSight(target)) {
                    mob.setTarget(target);
                }
            }
        }
        if (exposure >= 40 && (entity.tickCount + entity.getId()) % 400 == 0) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.6D, entity.getZ(),
                    2, 0.18D, 0.2D, 0.18D, 0.01D);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 6000 != 0) return;
        ServerLevel overworld = event.getServer().overworld();
        WorldInfectionData.get(overworld).decayQuietRegions(overworld.getGameTime());
    }
}
