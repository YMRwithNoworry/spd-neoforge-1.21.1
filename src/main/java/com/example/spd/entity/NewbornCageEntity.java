package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A stationary spell with a warning phase and a single capture check. */
public final class NewbornCageEntity extends Entity {
    public static final int WARNING_TICKS = 60;
    public static final int ESCAPE_PRESSES = 10;
    public static final double CAPTURE_RADIUS = 1.65D;
    private static final double CAGE_HEIGHT = 3.0D;
    private static final int DAMAGE_INTERVAL = 20;
    private static final int EMPTY_CAGE_TICKS = 16;
    private static final ResourceKey<DamageType> CAGE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_cage"));
    private static final EntityDataAccessor<Boolean> ACTIVE =
            SynchedEntityData.defineId(NewbornCageEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> CAPTIVES =
            SynchedEntityData.defineId(NewbornCageEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private final Map<UUID, Captive> captives = new HashMap<>();
    private NewbornEntity caster;
    private long startAt;
    private long damageAt;

    public NewbornCageEntity(EntityType<? extends NewbornCageEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Nullable
    public static NewbornCageEntity cast(ServerLevel level, NewbornEntity caster, LivingEntity target) {
        Vec3 feet = target.position();
        var ground = level.clip(new ClipContext(feet.add(0, 0.1, 0), feet.add(0, -8, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        if (ground.getType() == HitResult.Type.MISS) {
            return null;
        }
        NewbornCageEntity cage = Spd.NEWBORN_CAGE.get().create(level);
        if (cage == null) {
            return null;
        }
        cage.setPos(ground.getLocation());
        cage.caster = caster;
        cage.startAt = level.getGameTime() + WARNING_TICKS;
        return level.addFreshEntity(cage) ? cage : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (caster == null || !caster.isAlive() || caster.isRemoved()
                || caster.level() != level || level.getDifficulty() == Difficulty.PEACEFUL) {
            discard();
            return;
        }

        long now = level.getGameTime();
        if (!isActive()) {
            if (now >= startAt) {
                activate(level);
            }
            return;
        }

        if (captives.isEmpty()) {
            if (now >= startAt + EMPTY_CAGE_TICKS) {
                discard();
            }
            return;
        }

        boolean damageNow = now >= damageAt;
        boolean changed = false;
        var iterator = captives.values().iterator();
        while (iterator.hasNext()) {
            Captive captive = iterator.next();
            ServerPlayer player = captive.player;
            if (!eligible(level, player)) {
                iterator.remove();
                changed = true;
                continue;
            }
            if (!containsPlayer(player)) {
                player.stopRiding();
                Vec3 safe = captive.lastPosition;
                player.connection.teleport(safe.x, safe.y, safe.z, player.getYRot(), player.getXRot());
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
                player.fallDistance = 0;
            } else {
                captive.lastPosition = player.position();
            }
            if (damageNow) {
                player.hurt(level.damageSources().source(CAGE_DAMAGE, this, caster), 4.0F);
                if (!player.isAlive()) {
                    iterator.remove();
                    changed = true;
                }
            }
        }
        if (damageNow) {
            damageAt = now + DAMAGE_INTERVAL;
        }
        if (changed) {
            syncCaptives();
            if (captives.isEmpty()) {
                discard();
            }
        }
    }

    private void activate(ServerLevel level) {
        entityData.set(ACTIVE, true);
        damageAt = level.getGameTime() + DAMAGE_INTERVAL;
        for (ServerPlayer player : level.players()) {
            if (eligible(level, player) && containsPlayer(player) && findCaptiveCage(player) == null) {
                player.stopRiding();
                captives.put(player.getUUID(), new Captive(player));
            }
        }
        syncCaptives();
    }

    private static boolean eligible(ServerLevel level, ServerPlayer player) {
        return player.level() == level && player.isAlive() && !player.hasDisconnected()
                && !player.isSpectator() && !player.isCreative();
    }

    public boolean containsPlayer(LivingEntity player) {
        double dx = player.getX() - getX();
        double dz = player.getZ() - getZ();
        return dx * dx + dz * dz <= CAPTURE_RADIUS * CAPTURE_RADIUS
                && player.getY() >= getY() - 0.25D
                && player.getBoundingBox().maxY <= getY() + CAGE_HEIGHT;
    }

    @Nullable
    public static NewbornCageEntity findCaptiveCage(LivingEntity player) {
        for (NewbornCageEntity cage : player.level().getEntitiesOfClass(NewbornCageEntity.class,
                player.getBoundingBox().inflate(CAPTURE_RADIUS + 1.0D))) {
            if (cage.escapeProgress(player.getId()) >= 0) {
                return cage;
            }
        }
        return null;
    }

    public boolean isActive() {
        return entityData.get(ACTIVE);
    }

    public int escapeProgress(int playerId) {
        CompoundTag data = entityData.get(CAPTIVES);
        String key = Integer.toString(playerId);
        return data.contains(key) ? data.getInt(key) : -1;
    }

    public void struggle(ServerPlayer player) {
        Captive captive = captives.get(player.getUUID());
        if (isRemoved() || !(level() instanceof ServerLevel level) || captive == null || captive.player != player
                || !eligible(level, player)) {
            return;
        }
        if (++captive.presses >= ESCAPE_PRESSES) {
            captives.remove(player.getUUID());
            if (captives.isEmpty()) {
                discard();
            }
        }
        syncCaptives();
    }

    private void syncCaptives() {
        CompoundTag state = new CompoundTag();
        captives.values().forEach(captive -> state.putInt(Integer.toString(captive.player.getId()), captive.presses));
        entityData.set(CAPTIVES, state);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ACTIVE, false).define(CAPTIVES, new CompoundTag());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    private static final class Captive {
        private final ServerPlayer player;
        private Vec3 lastPosition;
        private int presses;

        private Captive(ServerPlayer player) {
            this.player = player;
            this.lastPosition = player.position();
        }
    }
}
