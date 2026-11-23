package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The consumed weapon becomes a projectile, not a pickup or a dropped item. */
public final class GrudgeRemainsSpearEntity extends ThrowableItemProjectile {
    public GrudgeRemainsSpearEntity(EntityType<? extends GrudgeRemainsSpearEntity> type, Level level) {
        super(type, level);
    }

    public GrudgeRemainsSpearEntity(ServerLevel level, Player owner, ItemStack stack) {
        super(Spd.GRUDGE_REMAINS_SPEAR_PROJECTILE.get(), owner, level);
        setItem(stack);
    }

    @Override
    protected Item getDefaultItem() {
        return Spd.GRUDGE_REMAINS_SPEAR.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05D;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount >= 200) {
            discard();
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server) || isRemoved() || hit.getType() == HitResult.Type.MISS) {
            return;
        }
        Vec3 center = switch (hit) {
            case BlockHitResult block -> block.getLocation().add(Vec3.atLowerCornerOf(block.getDirection().getNormal())
                    .scale(block.getDirection().getAxis().isVertical() ? 0.9D : 0.25D));
            case EntityHitResult entity -> entity.getEntity().getBoundingBox().getCenter();
            default -> hit.getLocation();
        };
        if (getOwner() instanceof Player owner) {
            NewbornBlackHoleEntity.spawnFromSpear(server, center, owner);
        }
        discard();
    }
}
