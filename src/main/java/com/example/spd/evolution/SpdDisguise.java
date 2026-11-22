package com.example.spd.evolution;

import com.example.spd.Spd;
import com.example.spd.entity.AbyssalDrownedEntity;
import com.example.spd.entity.GrudgeGuardianEntity;
import com.example.spd.entity.MoldHuskEntity;
import com.example.spd.entity.MoldZombieEntity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class SpdDisguise {
    private static final double REVEAL_RANGE = 4.0D;
    private static final int RECOVERY_TICKS = 15 * 20;
    private static final int UPDATE_INTERVAL = 5;
    private static final String READY_AT = "SpdDisguiseReadyAt";
    private static final DustParticleOptions REVEAL_DUST =
            new DustParticleOptions(new Vector3f(0.57F, 0.06F, 0.12F), 0.9F);

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Spd.MOD_ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> DISGUISED = ATTACHMENTS.register(
            "disguise", () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());

    private SpdDisguise() {
    }

    public static boolean isDisguised(Mob mob) {
        return Boolean.TRUE.equals(mob.getExistingDataOrNull(DISGUISED.get()));
    }

    static void reveal(Entity entity, ServerLevel level) {
        if (!(entity instanceof Mob mob) || mob.level() != level || !canDisguise(mob)
                || SpdEvolutionData.get(level.getServer()).stage() != SpdEvolutionStage.MIMICRY) {
            return;
        }
        mob.getPersistentData().putLong(READY_AT, level.getGameTime() + RECOVERY_TICKS);
        if (isDisguised(mob)) {
            mob.removeData(DISGUISED.get());
            level.sendParticles(REVEAL_DUST, mob.getX(), mob.getY(0.55), mob.getZ(), 10, 0.28, 0.52, 0.28, 0);
        }
    }

    @SubscribeEvent
    public static void onMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !mob.isAlive()
                || !canDisguise(mob) || (mob.tickCount + mob.getId()) % UPDATE_INTERVAL != 0
                || SpdEvolutionData.get(level.getServer()).stage() != SpdEvolutionStage.MIMICRY) {
            return;
        }

        LivingEntity target = mob.getTarget();
        boolean canHide = !mob.isInWaterOrBubble()
                && !(target != null && target.isAlive() && target.level() == level
                        && mob.distanceToSqr(target) <= REVEAL_RANGE * REVEAL_RANGE)
                && level.getNearestPlayer(mob, REVEAL_RANGE) == null;
        if (isDisguised(mob)) {
            if (!canHide) {
                reveal(mob, level);
            }
        } else if (canHide && level.getGameTime() >= mob.getPersistentData().getLong(READY_AT)) {
            mob.setData(DISGUISED.get(), true);
        }
    }

    @SubscribeEvent
    public static void onProjectileJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level
                && event.getEntity() instanceof Projectile projectile && projectile.getOwner() instanceof Mob owner
                && canDisguise(owner) && isDisguised(owner)) {
            reveal(owner, level);
        }
    }

    private static boolean canDisguise(Mob mob) {
        return mob instanceof MoldZombieEntity || mob instanceof MoldHuskEntity
                || mob instanceof AbyssalDrownedEntity || mob instanceof GrudgeGuardianEntity;
    }
}
