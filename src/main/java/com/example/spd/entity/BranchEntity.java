package com.example.spd.entity;

import com.example.spd.entity.ai.DreamerCombat;
import java.util.ArrayDeque;
import java.util.Queue;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class BranchEntity extends Monster implements GeoEntity {
    private enum Skill {
        ROAR("roar", 72), THUNDER("thunder", 96);

        final String name;
        final int duration;

        Skill(String name, int duration) {
            this.name = name;
            this.duration = duration;
        }
    }

    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("animation.garnet_wyrm.flight");
    private static final EntityDataAccessor<BlockPos> CENTER =
            SynchedEntityData.defineId(BranchEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Vector3f> OFFSET =
            SynchedEntityData.defineId(BranchEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> COUNTDOWN =
            SynchedEntityData.defineId(BranchEntity.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Queue<Skill> pending = new ArrayDeque<>();
    private int roarAge;
    private int thunderAge;
    private Skill casting;
    private int elapsed;
    private Player focus;
    private Vec3 patrol;

    public BranchEntity(EntityType<? extends BranchEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 160)
                .add(Attributes.FOLLOW_RANGE, 80).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    public static boolean checkSpawnRules(EntityType<BranchEntity> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return OriginEntity.checkSpawnRulesForSky(level, reason, pos)
                && (reason != MobSpawnType.NATURAL || random.nextDouble() < 3.0E-8);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return reason == MobSpawnType.NATURAL ? OriginEntity.placeInSky(this, level)
                : super.checkSpawnRules(level, reason);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CENTER, BlockPos.ZERO);
        builder.define(OFFSET, new Vector3f());
        builder.define(COUNTDOWN, 0);
    }

    public int countdown() {
        return entityData.get(COUNTDOWN);
    }

    public Vec3 mark() {
        return Vec3.atLowerCornerOf(entityData.get(CENTER)).add(new Vec3(entityData.get(OFFSET)));
    }

    @Override
    protected void customServerAiStep() {
        ServerLevel server = (ServerLevel) level();
        if (!DreamerCombat.isAttackable(focus, server) || distanceToSqr(focus) > 6400
                || tickCount % 10 == 0 && !hasLineOfSight(focus)) focus = null;
        if (focus == null && (tickCount <= 1 || tickCount % 10 == 0)) {
            double nearest = 6400;
            for (Player player : server.players()) {
                if (DreamerCombat.isAttackable(player, server) && distanceToSqr(player) <= nearest
                        && !isAlliedTo(player) && hasLineOfSight(player)) {
                    focus = player;
                    nearest = distanceToSqr(player);
                }
            }
        }
        fly();
        if (focus != null) {
            int cooldown = 60 + Math.round(140 * Mth.clamp((getHealth() / getMaxHealth() - 0.1F) / 0.9F, 0, 1));
            // Each skill may occupy only one queue slot, even if another cast runs past its cooldown.
            if (++roarAge >= cooldown && !pending.contains(Skill.ROAR)) pending.add(Skill.ROAR);
            if (++thunderAge >= cooldown && !pending.contains(Skill.THUNDER)) pending.add(Skill.THUNDER);
            if (casting == null && !pending.isEmpty()) {
                casting = pending.remove();
                if (casting == Skill.ROAR) roarAge = 0;
                else thunderAge = 0;
                elapsed = 0;
                triggerAnim("flight", casting.name);
            }
        }
        if (casting == null) return;
        elapsed++;
        if (casting == Skill.ROAR && elapsed == 24) {
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.76F);
            BranchSkills.roar(server, this, focus);
        }
        if (casting == Skill.THUNDER) {
            if (elapsed == 28 && focus != null) {
                BlockPos center = focus.blockPosition();
                entityData.set(CENTER, center);
                entityData.set(OFFSET, focus.position().subtract(Vec3.atLowerCornerOf(center)).toVector3f());
                entityData.set(COUNTDOWN, 60);
                playSound(SoundEvents.TRIDENT_THUNDER.value(), 3, 1.45F);
            } else if (countdown() > 0) {
                entityData.set(COUNTDOWN, countdown() - 1);
                if (countdown() == 0) BranchSkills.condemn(server, this, mark());
            }
        }
        if (elapsed >= casting.duration) casting = null;
    }

    private void fly() {
        Vec3 goal;
        if (focus != null) {
            Vec3 away = position().subtract(focus.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(0, 0, 1);
            goal = focus.position().add(away.normalize().scale(9.5)).add(0, 6.5, 0);
        } else {
            if (patrol == null || distanceToSqr(patrol) < 4 || tickCount % 100 == 0) {
                int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ()) + 12;
                patrol = new Vec3(getX() + random.nextInt(33) - 16, y, getZ() + random.nextInt(33) - 16);
            }
            goal = patrol;
        }
        Vec3 delta = goal.subtract(position());
        if (horizontalCollision || onGround()) delta = new Vec3(delta.x, Math.max(4, delta.y), delta.z);
        if (getY() >= level().getMaxBuildHeight() - 4 && delta.y > 0) delta = delta.multiply(1, 0, 1);
        Vec3 motion = delta.normalize().scale(Math.min(delta.length() * 0.18, focus == null ? 0.28 : 0.66));
        setDeltaMovement(getDeltaMovement().lerp(motion, 0.42));
        Vec3 facing = focus == null ? delta : focus.position().subtract(position());
        float yaw = (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
        setYRot(Mth.approachDegrees(getYRot(), yaw, 12));
        yBodyRot = yHeadRot = getYRot();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "flight", 1, state -> state.setAndContinue(FLIGHT))
                .triggerableAnim("roar", RawAnimation.begin().thenPlay("animation.garnet_wyrm.roar"))
                .triggerableAnim("thunder", RawAnimation.begin().thenPlay("animation.garnet_wyrm.thunder")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
