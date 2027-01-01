package com.example.spd.entity;

import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.worldgen.SpdBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class SaltSkeletonEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> AIM = SynchedEntityData.defineId(
            SaltSkeletonEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.rime_archer.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.rime_archer.walk");
    private static final RawAnimation SHOOT = RawAnimation.begin().thenPlay("animation.rime_archer.shoot");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int nextShot;
    private int release;

    public SaltSkeletonEntity(EntityType<? extends SaltSkeletonEntity> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.ARMOR, 5).add(Attributes.MOVEMENT_SPEED, .23)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    public static boolean checkSpawnRules(EntityType<SaltSkeletonEntity> type, ServerLevelAccessor level,
                                          MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getLevel().isNight() && level.getBiome(pos).is(SpdBiomes.SALT_CRYSTAL_LAND)
                && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 10, 1, 1));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .8) {
            @Override
            public boolean canUse() {
                return getTarget() == null && super.canUse();
            }
        });
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, this::isOutsider));
    }

    private boolean isOutsider(LivingEntity other) {
        if (!SpdPrey.isSpdEntity(other) || other instanceof SaltSkeletonEntity) return false;
        var spawns = level().registryAccess().holderOrThrow(SpdBiomes.SALT_CRYSTAL_LAND).value().getMobSettings();
        for (var entry : spawns.getMobs(other.getType().getCategory()).unwrap()) {
            if (entry.type == other.getType()) return false;
        }
        return true;
    }

    @Override
    public void aiStep() {
        if (isAlive() && isSunBurnTick()) igniteForSeconds(8);
        super.aiStep();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        var target = getTarget();
        if (target == null || !target.isAlive() || !canAttack(target)) {
            entityData.set(AIM, 0);
            release = 0;
            return;
        }
        getLookControl().setLookAt(target, 40, 40);
        if (entityData.get(AIM) != target.getId()) {
            entityData.set(AIM, target.getId());
            release = 0;
        }
        // Aiming is independent of the MOVE goal so retreating never interrupts the draw.
        boolean visible = getSensing().hasLineOfSight(target) && distanceToSqr(target) <= 24 * 24;
        if (release != 0 && tickCount >= release) {
            release = 0;
            if (visible) {
                level().addFreshEntity(new SoldierBolt(this, target));
                playSound(SoundEvents.SKELETON_SHOOT, 1, 1);
            }
        }
        if (visible && tickCount >= nextShot) {
            triggerAnim("motion", "shoot");
            release = tickCount + 28; // Frame 34 at 24 fps.
            nextShot = tickCount + 48;
        }
    }

    public int aimId() { return entityData.get(AIM); }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 0,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)).triggerableAnim("shoot", SHOOT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
