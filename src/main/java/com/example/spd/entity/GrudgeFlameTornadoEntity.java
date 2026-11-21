package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.fx.GrudgeTornadoFxDispatcher;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 服务端控制龙卷风越障移动、卷吸、伤害和存续时间。 */
public final class GrudgeFlameTornadoEntity extends Entity {
    private static final ResourceKey<DamageType> TORNADO_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "fire_tornado"));
    private static final String NBT_OWNER = "Owner";
    private static final String NBT_AGE = "Age";
    private static final String NBT_HIT_AGE = "FirstHitAge";
    private static final int MIN_LIFETIME_TICKS = 10 * 20;
    private static final int AFTER_HIT_LIFETIME_TICKS = 5 * 20;
    private static final int DAMAGE_INTERVAL_TICKS = 5;
    private static final float DAMAGE = 3.0F;
    private static final double MOVE_SPEED = 0.34D;
    private static final double MAX_STEP_HEIGHT = 2.0D;
    private static final double GROUND_EPSILON = 1.0E-5D;
    private static final double SUCTION_RADIUS = 2.4D;

    private final Map<UUID, Integer> lastDamageTick = new HashMap<>();
    private UUID ownerUuid;
    private int ageTicks;
    private int firstHitAge = -1;

    public GrudgeFlameTornadoEntity(EntityType<? extends GrudgeFlameTornadoEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public GrudgeFlameTornadoEntity(Level level, Player owner, Vec3 direction) {
        this(Spd.GRUDGE_FLAME_TORNADO.get(), level);
        this.ownerUuid = owner.getUUID();
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        setYRot(yaw);
        yRotO = yaw;

        double spawnX = owner.getX() + direction.x * 1.1D;
        double spawnZ = owner.getZ() + direction.z * 1.1D;
        setPos(spawnX, owner.getY(), spawnZ);
        double groundY = findGroundY(getBoundingBox());
        if (Double.isFinite(groundY)) {
            setPos(spawnX, groundY, spawnZ);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID(NBT_OWNER)) {
            ownerUuid = tag.getUUID(NBT_OWNER);
        }
        ageTicks = tag.getInt(NBT_AGE);
        firstHitAge = tag.contains(NBT_HIT_AGE) ? tag.getInt(NBT_HIT_AGE) : -1;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerUuid != null) {
            tag.putUUID(NBT_OWNER, ownerUuid);
        }
        tag.putInt(NBT_AGE, ageTicks);
        tag.putInt(NBT_HIT_AGE, firstHitAge);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            GrudgeTornadoFxDispatcher.dispatch(this);
            return;
        }
        if (!(level() instanceof ServerLevel serverLevel)) {
            discard();
            return;
        }
        ageTicks++;
        if (ageTicks >= MIN_LIFETIME_TICKS
                && (firstHitAge < 0 || ageTicks - firstHitAge >= AFTER_HIT_LIFETIME_TICKS)) {
            discard();
            return;
        }

        Player owner = resolveOwner(serverLevel);
        if (owner == null || !owner.isAlive() || owner.level() != level()) {
            discard();
            return;
        }

        double yaw = Math.toRadians(getYRot());
        double dx = -Math.sin(yaw) * MOVE_SPEED;
        double dz = Math.cos(yaw) * MOVE_SPEED;
        boolean advanced = tryAdvance(dx, dz);
        pullTargets(serverLevel, owner, advanced ? dx : 0.0D, advanced ? dz : 0.0D);
    }

    private Player resolveOwner(ServerLevel serverLevel) {
        return ownerUuid == null ? null : serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
    }

    private boolean tryAdvance(double dx, double dz) {
        AABB destinationFootprint = getBoundingBox().move(dx, 0.0D, dz);
        double groundY = findGroundY(destinationFootprint);
        if (!Double.isFinite(groundY)) {
            return false;
        }

        AABB destination = getBoundingBox().move(dx, groundY - getY(), dz);
        if (!level().noBlockCollision(this, destination)) {
            return false;
        }

        // Move to the clear destination directly so two-block ledges do not clip the intermediate wall face.
        setPos(getX() + dx, groundY, getZ() + dz);
        return true;
    }

    private double findGroundY(AABB footprint) {
        double minY = getY() - MAX_STEP_HEIGHT;
        double maxY = getY() + MAX_STEP_HEIGHT;
        AABB scan = new AABB(
                footprint.minX + GROUND_EPSILON,
                minY - GROUND_EPSILON,
                footprint.minZ + GROUND_EPSILON,
                footprint.maxX - GROUND_EPSILON,
                maxY + GROUND_EPSILON,
                footprint.maxZ - GROUND_EPSILON);
        double groundY = Double.NEGATIVE_INFINITY;
        for (var shape : level().getBlockCollisions(this, scan)) {
            for (AABB surface : shape.toAabbs()) {
                if (surface.maxY >= minY && surface.maxY <= maxY
                        && surface.maxY > groundY
                        && surface.maxX > scan.minX && surface.minX < scan.maxX
                        && surface.maxZ > scan.minZ && surface.minZ < scan.maxZ) {
                    groundY = surface.maxY;
                }
            }
        }
        return groundY;
    }

    private void pullTargets(ServerLevel serverLevel, Player owner, double travelX, double travelZ) {
        double radiusSqr = SUCTION_RADIUS * SUCTION_RADIUS;
        boolean dealDamage = ageTicks % DAMAGE_INTERVAL_TICKS == 0;
        for (LivingEntity target : level().getEntitiesOfClass(
                LivingEntity.class,
                getBoundingBox().inflate(SUCTION_RADIUS, 1.2D, SUCTION_RADIUS))) {
            if (!isEnemy(target, owner)) {
                continue;
            }
            double offsetX = getX() - target.getX();
            double offsetZ = getZ() - target.getZ();
            double distanceSqr = offsetX * offsetX + offsetZ * offsetZ;
            if (distanceSqr > radiusSqr) {
                continue;
            }

            Vec3 velocity = target.getDeltaMovement();
            double pullScale = 0.38D / Math.max(1.0D, Math.sqrt(distanceSqr));
            double lift = Mth.clamp((getY() + 0.65D - target.getY()) * 0.18D, -0.18D, 0.32D);
            target.push(
                    (travelX + offsetX * pullScale - velocity.x) * 0.55D,
                    (lift - velocity.y) * 0.45D,
                    (travelZ + offsetZ * pullScale - velocity.z) * 0.55D);

            int previousHit = lastDamageTick.getOrDefault(target.getUUID(), Integer.MIN_VALUE / 2);
            if (dealDamage && ageTicks - previousHit >= DAMAGE_INTERVAL_TICKS) {
                DamageSource source = serverLevel.damageSources().source(TORNADO_DAMAGE, this, owner);
                if (target.hurt(source, DAMAGE)) {
                    lastDamageTick.put(target.getUUID(), ageTicks);
                    if (firstHitAge < 0) {
                        firstHitAge = ageTicks;
                    }
                }
            }
        }
        lastDamageTick.entrySet().removeIf(entry -> ageTicks - entry.getValue() > 40);
    }

    private static boolean isEnemy(LivingEntity target, Player owner) {
        if (!target.isAlive() || target.isRemoved() || target.isInvulnerable() || target == owner
                || target.isAlliedTo(owner)) {
            return false;
        }
        if (target instanceof Player player) {
            return owner.canHarmPlayer(player);
        }
        return target instanceof Enemy;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
