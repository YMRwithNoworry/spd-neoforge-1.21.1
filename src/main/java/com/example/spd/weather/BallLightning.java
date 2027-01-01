package com.example.spd.weather;

import com.example.spd.Spd;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class BallLightning extends Entity {
    public static final int BURST_DURATION = 14;
    private static final EntityDataAccessor<Boolean> BURST =
            SynchedEntityData.defineId(BallLightning.class, EntityDataSerializers.BOOLEAN);
    private int groundedTicks;
    private int burstTicks;

    public BallLightning(EntityType<? extends BallLightning> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BURST, false);
    }

    public int burstTicks() { return burstTicks; }

    public boolean bursting() { return entityData.get(BURST); }

    @Override
    public boolean isPickable() { return !bursting(); }

    @Override
    public void tick() {
        super.tick();
        if (bursting()) {
            if (++burstTicks >= BURST_DURATION && !level().isClientSide) discard();
            return;
        }
        if (!(level() instanceof ServerLevel level)) return;
        double floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + .15;
        if (getY() > floor) {
            setPos(getX(), Math.max(floor, getY() - .31), getZ());
            return;
        }
        if (groundedTicks++ == 0) {
            level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.WEATHER, 1, 1.8F);
        }
        if (groundedTicks >= 160) {
            discard();
            return;
        }
        if (groundedTicks % 3 != 1) return;
        for (var target : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3))) {
            if (!target.isAlive() || target.isSpectator() || target instanceof Player player && player.isCreative()) continue;
            if (target.getBoundingBox().distanceToSqr(getEyePosition()) <= 9 && target.hasLineOfSight(this)) {
                detonate();
                return;
            }
        }
    }

    @SubscribeEvent
    public static void impact(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof BallLightning orb
                && !orb.level().isClientSide && !orb.bursting()) {
            orb.detonate();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (bursting() || !(source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)) {
            return false;
        }
        if (!level().isClientSide) detonate();
        return true;
    }

    private void detonate() {
        entityData.set(BURST, true);
        level().playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 4, .75F);
        level().explode(this, getX(), getEyeY(), getZ(), 6F, Level.ExplosionInteraction.TNT);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
