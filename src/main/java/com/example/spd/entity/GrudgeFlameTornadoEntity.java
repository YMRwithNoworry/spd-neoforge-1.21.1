package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.GazePart;
import com.example.spd.fx.GrudgeTornadoFxDispatcher;
import com.example.spd.item.SocketCrystal;
import com.example.spd.item.WeaponSocket;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoublePredicate;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 服务端控制龙卷风越障移动、卷吸、伤害和存续时间。 */
public final class GrudgeFlameTornadoEntity extends Entity {
    static final ResourceKey<DamageType> TORNADO_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "fire_tornado"));
    // 母炉和所有部位免疫火焰，仅在命中其部位时结算风压伤害。
    private static final ResourceKey<DamageType> TORNADO_IMPACT = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "tornado_impact"));
    private static final String NBT_OWNER = "Owner";
    private static final String NBT_AGE = "Age";
    private static final String NBT_HIT_AGE = "FirstHitAge";
    private static final String NBT_SOCKET_CRYSTAL = "SocketCrystal";
    private static final int MIN_LIFETIME_TICKS = 10 * 20;
    private static final int AFTER_HIT_LIFETIME_TICKS = 5 * 20;
    private static final int DAMAGE_INTERVAL_TICKS = 5;
    private static final float DAMAGE = 3.0F;
    private static final double MOVE_SPEED = 0.34D;
    private static final double MAX_STEP_HEIGHT = 2.0D;
    private static final double LAUNCH_DISTANCE = 1.1D;
    private static final double MAX_LAUNCH_DROP = 16.0D;
    private static final double TERRAIN_HALF_WIDTH = 0.29D;
    private static final double TERRAIN_HEIGHT = 1.0D;
    private static final double GROUND_EPSILON = 1.0E-5D;
    private static final double SUCTION_RADIUS = 2.4D;

    private final Map<UUID, Integer> lastDamageTick = new HashMap<>();
    private UUID ownerUuid;
    private int ageTicks;
    private int firstHitAge = -1;
    private SocketCrystal socketCrystal;

    public GrudgeFlameTornadoEntity(EntityType<? extends GrudgeFlameTornadoEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static boolean launch(ServerLevel level, Player owner, ItemStack weapon) {
        GrudgeFlameTornadoEntity tornado = new GrudgeFlameTornadoEntity(Spd.GRUDGE_FLAME_TORNADO.get(), level);
        tornado.ownerUuid = owner.getUUID();
        tornado.socketCrystal = WeaponSocket.crystal(weapon);
        float yaw = owner.getYRot();
        tornado.setYRot(yaw);
        tornado.yRotO = yaw;
        tornado.setPos(owner.getX(), owner.getY(), owner.getZ());

        AABB base = tornado.terrainBox();
        double groundY = tornado.findGroundY(base, Math.max(level.getMinBuildHeight(), owner.getY() - MAX_LAUNCH_DROP),
                owner.getY(), y -> level.noBlockCollision(tornado, base.expandTowards(0.0D, y - owner.getY(), 0.0D)));
        if (!Double.isFinite(groundY)) {
            return false;
        }
        tornado.setPos(owner.getX(), groundY, owner.getZ());

        // Advance from the grounded position so the cast cannot skip through a wall or snap to a roof.
        Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
        for (double distance = LAUNCH_DISTANCE; distance > GROUND_EPSILON; distance -= MOVE_SPEED) {
            double step = Math.min(distance, MOVE_SPEED);
            if (!tornado.tryAdvance(forward.x * step, forward.z * step)) {
                break;
            }
        }
        return level.addFreshEntity(tornado);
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
        socketCrystal = SocketCrystal.CODEC.byName(tag.getString(NBT_SOCKET_CRYSTAL));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (ownerUuid != null) {
            tag.putUUID(NBT_OWNER, ownerUuid);
        }
        tag.putInt(NBT_AGE, ageTicks);
        tag.putInt(NBT_HIT_AGE, firstHitAge);
        if (socketCrystal != null) {
            tag.putString(NBT_SOCKET_CRYSTAL, socketCrystal.getSerializedName());
        }
    }

    public SocketCrystal socketCrystal(DamageSource source) {
        return source.is(TORNADO_DAMAGE) || source.is(TORNADO_IMPACT) ? socketCrystal : null;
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
        AABB base = terrainBox();
        AABB destination = base.move(dx, 0.0D, dz);
        double groundY = findGroundY(destination, getY() - MAX_STEP_HEIGHT, getY() + MAX_STEP_HEIGHT,
                y -> canReach(base, destination, dx, dz, y - getY()));
        if (!Double.isFinite(groundY)) {
            return false;
        }

        setPos(getX() + dx, groundY, getZ() + dz);
        return true;
    }

    private AABB terrainBox() {
        // Only the base collides with terrain; the funnel can extend above it in low passages.
        return new AABB(getX() - TERRAIN_HALF_WIDTH, getY(), getZ() - TERRAIN_HALF_WIDTH,
                getX() + TERRAIN_HALF_WIDTH, getY() + TERRAIN_HEIGHT, getZ() + TERRAIN_HALF_WIDTH);
    }

    private boolean canReach(AABB base, AABB destination, double dx, double dz, double dy) {
        // On ascent, rise before crossing the step. On descent, clear the edge before dropping.
        if (dy > 0.0D && !level().noBlockCollision(this, base.expandTowards(0.0D, dy, 0.0D))) {
            return false;
        }
        if (dy < 0.0D && !level().noBlockCollision(this, destination.expandTowards(0.0D, dy, 0.0D))) {
            return false;
        }
        return level().noBlockCollision(this, base.move(0.0D, Math.max(0.0D, dy), 0.0D).expandTowards(dx, 0.0D, dz));
    }

    private double findGroundY(AABB footprint, double minY, double maxY, DoublePredicate canReach) {
        AABB scan = new AABB(
                footprint.minX + GROUND_EPSILON,
                minY - GROUND_EPSILON,
                footprint.minZ + GROUND_EPSILON,
                footprint.maxX - GROUND_EPSILON,
                maxY + GROUND_EPSILON,
                footprint.maxZ - GROUND_EPSILON);
        double groundY = Double.NaN;
        double closest = Double.POSITIVE_INFINITY;
        for (var shape : level().getBlockCollisions(this, scan)) {
            for (AABB surface : shape.toAabbs()) {
                double distance = Math.abs(surface.maxY - getY());
                if (surface.maxY >= minY && surface.maxY <= maxY
                        && distance < closest
                        && surface.maxX > scan.minX && surface.minX < scan.maxX
                        && surface.maxZ > scan.minZ && surface.minZ < scan.maxZ
                        && canReach.test(surface.maxY)) {
                    groundY = surface.maxY;
                    closest = distance;
                }
            }
        }
        return groundY;
    }

    private void pullTargets(ServerLevel serverLevel, Player owner, double travelX, double travelZ) {
        double radiusSqr = SUCTION_RADIUS * SUCTION_RADIUS;
        boolean dealDamage = ageTicks % DAMAGE_INTERVAL_TICKS == 0;
        AABB bounds = getBoundingBox().inflate(SUCTION_RADIUS, 1.2D, SUCTION_RADIUS);
        if (dealDamage) {
            for (var part : GazePart.closestParts(serverLevel, bounds, position(), SUCTION_RADIUS, true)) {
                if (isEnemy(part.getParent(), owner)) damageTarget(serverLevel, owner, part, part.getParent().getUUID());
            }
        }
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (target instanceof ForgingGazeEntity || !isEnemy(target, owner)) {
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

            if (dealDamage) damageTarget(serverLevel, owner, target, target.getUUID());
        }
        lastDamageTick.entrySet().removeIf(entry -> ageTicks - entry.getValue() > 40);
    }

    private void damageTarget(ServerLevel level, Player owner, Entity target, UUID id) {
        if (ageTicks - lastDamageTick.getOrDefault(id, Integer.MIN_VALUE / 2) < DAMAGE_INTERVAL_TICKS) return;
        var type = target instanceof GazePart ? TORNADO_IMPACT : TORNADO_DAMAGE;
        DamageSource source = level.damageSources().source(type, this, owner);
        if (target.hurt(source, DAMAGE)) {
            lastDamageTick.put(id, ageTicks);
            if (firstHitAge < 0) firstHitAge = ageTicks;
        }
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
