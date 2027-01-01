package com.example.spd.entity;

import com.example.spd.infection.SpdEvolution;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class SpiritEntity extends Mob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> WATCHING =
            SynchedEntityData.defineId(SpiritEntity.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation HOVER = RawAnimation.begin().thenLoop("spirit.hover");
    private static final DustParticleOptions ASH = new DustParticleOptions(new Vector3f(.035F, .025F, .045F), .7F);
    private static final DustParticleOptions JADE = new DustParticleOptions(new Vector3f(.21F, 1F, .49F), .8F);
    private static final int WATCH_TICKS = 25;
    private static final int DASH_TICKS = 5;
    private static final double GUARD_RANGE = 8;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID companion;
    private int watchTicks;
    private int dashTicks;
    private UUID assaultTarget;
    private int approachTicks;

    public SpiritEntity(EntityType<? extends SpiritEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WATCHING, false);
    }

    public boolean isWatching() {
        return entityData.get(WATCHING);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void travel(Vec3 input) {
        // 位移由服务端控制，客户端只插值，避免原版地面摩擦和水流改变冲刺轨迹。
        if (isEffectiveAi() && dashTicks == 0) {
            move(MoverType.SELF, getDeltaMovement());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (!(level() instanceof ServerLevel server)) {
            Vec3 back = Vec3.directionFromRotation(0, yBodyRot).scale(-.32);
            level().addParticle(ASH, getX() + back.x + random.nextGaussian() * .13,
                    getY(.55) + random.nextGaussian() * .13, getZ() + back.z + random.nextGaussian() * .13,
                    back.x * .15, .04, back.z * .15);
            return;
        }
        if (isNoAi()) return;
        if (assaultTarget != null && assault(server)) return;

        Player player = companion == null ? null : server.getPlayerByUUID(companion);
        if (player == null || !player.isAlive() || player.isSpectator() || distanceToSqr(player) > 32 * 32) {
            if (dashTicks > 0) {
                discard();
                return;
            }
            companion = null;
            if (tickCount % 10 == 1) {
                player = server.getNearestPlayer(getX(), getY(), getZ(), 12,
                        p -> p.isAlive() && !p.isSpectator() && hasLineOfSight(p));
                if (player != null) {
                    companion = player.getUUID();
                    watchTicks = WATCH_TICKS;
                }
            } else {
                player = null;
            }
        }
        entityData.set(WATCHING, player != null);
        if (player == null) {
            hover();
            return;
        }

        Vec3 gaze = player.getEyePosition().subtract(getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-gaze.x, gaze.z));
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        if (dashTicks > 0) {
            dash(server, player);
        } else if (watchTicks > 0) {
            watchTicks--;
            hover();
        } else {
            double side = (getUUID().getLeastSignificantBits() & 1) == 0 ? 1.25 : -1.25;
            Vec3 offset = new Vec3(side, -getEyeHeight(), -.35).yRot(-player.getYRot() * ((float) Math.PI / 180));
            Vec3 delta = player.getEyePosition().add(offset).subtract(position());
            setDeltaMovement(delta.scale(Math.min(.25, .65 / Math.max(.01, delta.length()))));
        }
    }

    void assault(SoldierEntity soldier, int delay) {
        assaultTarget = soldier.getUUID();
        setTarget(soldier);
        approachTicks = delay;
        entityData.set(WATCHING, true);
    }

    // 只有竞技场突袭的灵会追兵。普通灵仍然跟随并保护玩家。
    private boolean assault(ServerLevel server) {
        SoldierEntity soldier = getTarget() instanceof SoldierEntity current && current.isAlive() ? current
                : server.getEntity(assaultTarget) instanceof SoldierEntity saved && saved.isAlive() ? saved : null;
        if (soldier == null || distanceToSqr(soldier) > 40 * 40) {
            soldier = server.getEntitiesOfClass(SoldierEntity.class, getBoundingBox().inflate(24), SoldierEntity::isAlive)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (soldier == null) {
                assaultTarget = null;
                setTarget(null);
                setDeltaMovement(Vec3.ZERO);
                return false;
            }
        }
        if (getTarget() != soldier) setTarget(soldier);
        assaultTarget = soldier.getUUID();
        entityData.set(WATCHING, true);
        lookAt(soldier, 90, 60);
        setYBodyRot(getYRot());
        Vec3 delta = soldier.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
        if (approachTicks > 0) {
            approachTicks--;
            Vec3 orbit = new Vec3(-delta.z, 0, delta.x).normalize().scale(.13);
            setDeltaMovement(orbit.add(0, .04 * Math.sin(tickCount * .18), 0));
            if (approachTicks == 0) playSound(SoundEvents.TRIDENT_THROW.value(), .8F, 1.3F);
        } else if (delta.lengthSqr() <= .9) {
            if (soldier.hurt(damageSources().mobAttack(this), 20F * (float) SpdEvolution.multiplier(this))) {
                server.sendParticles(JADE, getX(), getY(.5), getZ(), 32, .34, .45, .34, .1);
                playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1, .7F);
                discard();
            } else setDeltaMovement(Vec3.ZERO);
        } else {
            setDeltaMovement(delta.normalize().scale(hasEffect(MobEffects.MOVEMENT_SLOWDOWN) ? .612 : .72));
            server.sendParticles(JADE, getX(), getY(.5), getZ(), 4, .09, .09, .09, .02);
        }
        return true;
    }

    private void hover() {
        BlockPos pos = blockPosition();
        for (int i = 0; i < 8; i++, pos = pos.below()) {
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty()) {
                double floor = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                setDeltaMovement(0, (floor + 1.62 - getEyeY()) * .2, 0);
                return;
            }
        }
        setDeltaMovement(0, getY() > level().getMinBuildHeight() + 2 ? -.12 : 0, 0);
    }

    // 先锁定一只灵并取消本次伤害，后续动画不再参与伤害判定。
    public static boolean intercept(Player player, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || player.isSpectator()) return false;
        SpiritEntity guard = player.level().getEntitiesOfClass(SpiritEntity.class,
                player.getBoundingBox().inflate(GUARD_RANGE),
                spirit -> spirit.isAlive() && !spirit.isNoAi() && spirit.dashTicks == 0
                        && player.getUUID().equals(spirit.companion)
                        && spirit.distanceToSqr(player) <= GUARD_RANGE * GUARD_RANGE)
                .stream().min(Comparator.comparingDouble(spirit -> spirit.distanceToSqr(player))).orElse(null);
        if (guard == null) return false;
        guard.dashTicks = DASH_TICKS;
        guard.setDeltaMovement(Vec3.ZERO);
        guard.playSound(SoundEvents.TRIDENT_THROW.value(), .8F, .8F);
        return true;
    }

    private void dash(ServerLevel server, Player player) {
        Vec3 heart = player.getBoundingBox().getCenter();
        Vec3 step = heart.subtract(getBoundingBox().getCenter()).scale(1.0 / dashTicks);
        move(MoverType.SELF, step);
        server.sendParticles(JADE, getX(), getY(.5), getZ(), 8, .09, .09, .09, .02);
        if (--dashTicks == 0) {
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI / 16;
                server.sendParticles(JADE, heart.x + .65 * Math.cos(angle), heart.y + .14 * Math.sin(angle * 2),
                        heart.z + .65 * Math.sin(angle), 1, 0, 0, 0, 0);
            }
            server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, heart.x, heart.y, heart.z, 22, .24, .34, .24, .28);
            server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, .8F);
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (companion != null) tag.putUUID("Companion", companion);
        tag.putInt("DashTicks", dashTicks);
        if (assaultTarget != null) tag.putUUID("AssaultTarget", assaultTarget);
        tag.putInt("ApproachTicks", approachTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        companion = tag.hasUUID("Companion") ? tag.getUUID("Companion") : null;
        dashTicks = tag.getInt("DashTicks");
        assaultTarget = tag.hasUUID("AssaultTarget") ? tag.getUUID("AssaultTarget") : null;
        approachTicks = tag.getInt("ApproachTicks");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "hover", 0, state -> state.setAndContinue(HOVER)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
