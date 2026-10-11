package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;

import org.joml.Vector3f;

import java.util.UUID;

/**
 * 血雨中从湿地面升起的血手。实体本身只负责时序与惩罚，外观由客户端方块渲染器组合成手掌和手指。
 */
public final class BloodHandEntity extends Entity {
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(BloodHandEntity.class, EntityDataSerializers.INT);
    private static final int RISE_TICKS = 24;
    private static final int HOLD_TICKS = 48;
    private static final int SINK_TICKS = 24;
    private static final int LIFE_TICKS = RISE_TICKS + HOLD_TICKS + SINK_TICKS;
    private static final ResourceLocation MAX_HEALTH_PENALTY =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "blood_hand_max_health");

    private UUID targetUuid;
    private double groundY;
    private boolean consequenceApplied;

    public BloodHandEntity(EntityType<BloodHandEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public BloodHandEntity(EntityType<BloodHandEntity> type, Level level, ServerPlayer target, BlockPos ground) {
        this(type, level);
        this.targetUuid = target.getUUID();
        this.groundY = ground.getY() + 1.0D;
        this.setPos(target.getX(), this.groundY, target.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(AGE, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Target")) {
            targetUuid = tag.getUUID("Target");
        }
        groundY = tag.getDouble("GroundY");
        consequenceApplied = tag.getBoolean("Consequence");
        entityData.set(AGE, tag.getInt("Age"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (targetUuid != null) {
            tag.putUUID("Target", targetUuid);
        }
        tag.putDouble("GroundY", groundY);
        tag.putBoolean("Consequence", consequenceApplied);
        tag.putInt("Age", getAge());
    }

    @Override
    public void tick() {
        super.tick();
        int age = getAge() + 1;
        entityData.set(AGE, age);
        if (groundY == 0.0D) {
            groundY = getY();
        }
        setPos(getX(), groundY + heightOffset(age), getZ());

        if (level().isClientSide) {
            if (age % 4 == 0 && riseProgress(0.0F) > 0.15F) {
                level().addParticle(new DustParticleOptions(new Vector3f(0.42F, 0.005F, 0.01F), 0.45F),
                        getX() + (random.nextDouble() - 0.5D) * 0.35D,
                        getY() + 0.6D * riseProgress(0.0F),
                        getZ() + (random.nextDouble() - 0.5D) * 0.35D,
                        0.0D, -0.08D, 0.0D);
            }
            return;
        }
        ServerPlayer target = findTarget();
        if (target == null || !target.isAlive() || target.level() != level()) {
            discard();
            return;
        }
        if (age < RISE_TICKS + HOLD_TICKS) {
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 12, 4, false, false, true));
            target.setDeltaMovement(Vec3.ZERO);
        }
        if (age >= LIFE_TICKS) {
            applyConsequence(target);
            discard();
        }
    }

    /** 0 到 1 的上升/下沉比例，供渲染器做液态伸缩。 */
    public float riseProgress(float partialTick) {
        float age = getAge() + partialTick;
        if (age < RISE_TICKS) {
            return Math.min(1.0F, age / RISE_TICKS);
        }
        if (age >= RISE_TICKS + HOLD_TICKS) {
            return Math.max(0.0F, 1.0F - (age - RISE_TICKS - HOLD_TICKS) / SINK_TICKS);
        }
        return 1.0F;
    }

    public int getAge() {
        return entityData.get(AGE);
    }

    private double heightOffset(int age) {
        if (age < RISE_TICKS) {
            return 0.65D * Math.min(1.0D, age / (double) RISE_TICKS);
        }
        if (age >= RISE_TICKS + HOLD_TICKS) {
            return 0.65D * Math.max(0.0D, 1.0D - (age - RISE_TICKS - HOLD_TICKS) / (double) SINK_TICKS);
        }
        return 0.65D;
    }

    private ServerPlayer findTarget() {
        if (!(level() instanceof ServerLevel server) || targetUuid == null) {
            return null;
        }
        return server.getServer().getPlayerList().getPlayer(targetUuid);
    }

    private void applyConsequence(ServerPlayer target) {
        if (consequenceApplied) {
            return;
        }
        consequenceApplied = true;
        AttributeInstance maxHealth = target.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null && !maxHealth.hasModifier(MAX_HEALTH_PENALTY)) {
            maxHealth.addPermanentModifier(new AttributeModifier(
                    MAX_HEALTH_PENALTY, -0.5D, AttributeModifier.Operation.ADD_VALUE));
            target.setHealth(Math.min(target.getHealth(), target.getMaxHealth()));
        }
        target.hurt(target.damageSources().magic(), 5.0F);
        level().playSound(null, blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK,
                SoundSource.HOSTILE, 0.65F, 0.65F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR,
                    target.getX(), target.getY() + 0.8D, target.getZ(), 8, 0.25D, 0.35D, 0.25D, 0.1D);
        }
    }

    @Override
    protected void doWaterSplashEffect() {
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        // The hand is anchored to the wet block where it emerged.
    }
}
