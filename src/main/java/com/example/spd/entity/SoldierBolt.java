package com.example.spd.entity;

import com.example.spd.infection.SpdEvolution;
import com.example.spd.Spd;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class SoldierBolt extends Arrow {
    private UUID targetId;
    private int remaining = 40;
    private float damage = 5;

    public SoldierBolt(EntityType<? extends SoldierBolt> type, Level level) {
        super(type, level);
    }

    SoldierBolt(SoldierEntity shooter, LivingEntity target) {
        this(Spd.SOLDIER_BOLT.get(), shooter, target);
        damage = (float) (5 * shooter.combatScale() * SpdEvolution.multiplier(shooter));
    }

    SoldierBolt(SaltSkeletonEntity shooter, LivingEntity target) {
        this(Spd.SALT_ARROW.get(), shooter, target);
        damage = target instanceof Player ? 3 : 9;
    }

    private SoldierBolt(EntityType<? extends SoldierBolt> type, LivingEntity shooter, LivingEntity target) {
        this(type, shooter.level());
        setOwner(shooter);
        pickup = Pickup.DISALLOWED;
        setPos(shooter.getX(), shooter.getEyeY() - .1, shooter.getZ());
        targetId = target.getUUID();
        Vec3 aim = target.getBoundingBox().getCenter().subtract(position());
        shoot(aim.x, aim.y, aim.z, 2.5F, 0);
    }

    float damage() {
        return damage;
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server) {
            if (inGround || remaining-- <= 0 || targetId == null
                    || !(server.getEntity(targetId) instanceof LivingEntity target)
                    || !target.isAlive() || target.isSpectator()) {
                discard();
                return;
            }
            // Correct every flight segment before vanilla performs its swept block and entity tests.
            Vec3 toTarget = target.getBoundingBox().getCenter().subtract(position());
            setDeltaMovement(toTarget.normalize().scale(2.5));
            hasImpulse = true;
        }
        super.tick();
        if (inGround && !level().isClientSide) discard();
    }

    @Override
    protected boolean canHitEntity(Entity other) {
        return other.getUUID().equals(targetId) && super.canHitEntity(other);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        // A blocked or deflected bolt must not keep attacking during the invulnerability window.
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (targetId != null) tag.putUUID("BoltTarget", targetId);
        tag.putFloat("BoltDamage", damage);
        tag.putInt("FlightLeft", remaining);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        targetId = tag.hasUUID("BoltTarget") ? tag.getUUID("BoltTarget") : null;
        damage = tag.getFloat("BoltDamage");
        remaining = tag.getInt("FlightLeft");
    }
}
