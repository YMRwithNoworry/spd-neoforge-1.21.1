package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.fx.GrudgeTornadoFxDispatcher;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 服务端控制龙卷风的贴地移动、卷吸、伤害和首次命中后的存续时间。 */
public final class GrudgeFlameTornadoEntity extends Entity {
    private static final ResourceKey<DamageType> TORNADO_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "fire_tornado"));
    private static final String NBT_OWNER = "Owner";
    private static final String NBT_AGE = "Age";
    private static final String NBT_HIT_AGE = "FirstHitAge";
    private static final int LIFETIME_TICKS = 90;
    private static final int AFTER_HIT_LIFETIME_TICKS = 5 * 20;
    private static final int DAMAGE_INTERVAL_TICKS = 5;
    private static final float DAMAGE = 3.0F;
    private static final double MOVE_SPEED = 0.34D;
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
        double groundY = findGroundY(level, spawnX, spawnZ, owner.getY());
        setPos(spawnX, Double.isNaN(groundY) ? owner.getY() : groundY, spawnZ);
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
        if (firstHitAge >= 0
                ? ageTicks - firstHitAge > AFTER_HIT_LIFETIME_TICKS
                : ageTicks >= LIFETIME_TICKS) {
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
        double nextX = getX() + dx;
        double nextZ = getZ() + dz;
        double groundY = findGroundY(level(), nextX, nextZ, getY());
        if (Double.isNaN(groundY) || isBlocked(nextX, groundY, nextZ)) {
            discard();
            return;
        }

        setPos(nextX, groundY, nextZ);
        pullTargets(serverLevel, owner, ageTicks % DAMAGE_INTERVAL_TICKS == 0);
    }

    private Player resolveOwner(ServerLevel serverLevel) {
        return ownerUuid == null ? null : serverLevel.getServer().getPlayerList().getPlayer(ownerUuid);
    }

    private boolean isBlocked(double x, double y, double z) {
        var bounds = getType().getDimensions().makeBoundingBox(x, y, z);
        return !level().noBlockCollision(this, bounds);
    }

    private double findGroundY(Level level, double x, double z, double referenceY) {
        BlockPos start = BlockPos.containing(x, referenceY, z);
        BlockPos.MutableBlockPos floor = new BlockPos.MutableBlockPos(start.getX(), 0, start.getZ());
        for (int feetY = start.getY() + 1; feetY >= start.getY() - 3; feetY--) {
            floor.setY(feetY - 1);
            var support = level.getBlockState(floor).getCollisionShape(level, floor);
            if (!support.isEmpty()) {
                double surfaceY = floor.getY() + support.max(Direction.Axis.Y);
                if (!isBlocked(x, surfaceY, z)) {
                    return surfaceY;
                }
            }
        }
        return Double.NaN;
    }

    private void pullTargets(ServerLevel serverLevel, Player owner, boolean dealDamage) {
        double radiusSqr = SUCTION_RADIUS * SUCTION_RADIUS;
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
            double distance = Math.sqrt(Math.max(distanceSqr, 1.0E-4D));
            double pull = 0.035D + (SUCTION_RADIUS - distance) * 0.035D;
            double swirl = 0.075D;
            target.push(
                    offsetX / distance * pull - offsetZ / distance * swirl,
                    0.025D + (SUCTION_RADIUS - distance) * 0.015D,
                    offsetZ / distance * pull + offsetX / distance * swirl);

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
