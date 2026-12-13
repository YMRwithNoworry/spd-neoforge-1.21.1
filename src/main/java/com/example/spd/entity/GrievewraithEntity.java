package com.example.spd.entity;

import com.example.spd.fx.EyeFxDispatcher;
import com.example.spd.entity.ai.DreamerCombat;
import com.example.spd.entity.ai.InfectedReinforcements;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import com.example.spd.sound.SpdSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;


/** 死干扰梦人：优先追杀玩家，持续背后突袭，受击时闪避并搬运感染援军。 */
public class GrievewraithEntity extends Monster implements GeoEntity {
    public static final double EYE_HEIGHT = 3.25D;
    public static final double EYE_FORWARD = 0.66D;
    public static final double EYE_HALF_SPACING = 0.16D;
    public static final double MAX_HEALTH = 60.0D;
    public static final double ARMOR = 6.0D;
    public static final double ATTACK_DAMAGE = 8.0D;
    public static final double MOVEMENT_SPEED = 0.10D;
    public static final double FOLLOW_RANGE = 48.0D;
    public static final double KNOCKBACK_RESISTANCE = 0.5D;
    public static final int BACKSTAB_INTERVAL_TICKS = 40;
    public static final int ATTACK_INTERVAL_TICKS = 10;
    private static final int FAILED_BLINK_RETRY_TICKS = 3;
    private static final int MAX_EVADE_RETRY_TICKS = 20;
    private static final String ANIMATION_CONTROLLER = "main";
    private static final String ATTACK_ANIMATION_CONTROLLER = "attack";
    private static final String ATTACK_ANIMATION_TRIGGER = "attack";
    private static final int ATTACK_ANIMATION_DURATION_TICKS = 24;
    private static final int GAZE_PHASE_WALKING = 0;
    private static final int GAZE_PHASE_TAKEOFF = 1;
    private static final int GAZE_PHASE_FLYING = 2;
    private static final int GAZE_PHASE_LANDING = 3;
    private static final int GAZE_TAKEOFF_TICKS = 30;
    private static final int GAZE_NO_TARGET_LAND_TICKS = 200;
    private static final double GAZE_VARIANT_CHANCE = 0.15D;
    private static final double GAZE_FLIGHT_HEIGHT = 4.0D;
    private static final double GAZE_APPROACH_DISTANCE_SQR = 36.0D;
    private static final EntityDataAccessor<Boolean> DATA_GAZE_VARIANT = SynchedEntityData.defineId(
            GrievewraithEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_GAZE_FLIGHT_PHASE = SynchedEntityData.defineId(
            GrievewraithEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation WING_SPREAD = RawAnimation.begin().thenPlay("wing_spread");
    private static final RawAnimation WING_FLAP = RawAnimation.begin().thenLoop("wing_flap");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int blinkCooldown;
    private int attackCooldown;
    private int attackAnimationCooldown;
    private int evadePendingTicks;
    private int evadeRecoveryTicks;
    private int reinforcementCooldown;
    private int gazeFlightTicks;
    private int backstabCount;
    private int evadeCount;

    public GrievewraithEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        reinforcementCooldown = 20 + random.nextInt(20);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, SpawnGroupData spawnData) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData);
        if (random.nextDouble() < GAZE_VARIANT_CHANCE) {
            entityData.set(DATA_GAZE_VARIANT, true);
            setGazeFlightPhase(GAZE_PHASE_TAKEOFF);
            setNoGravity(true);
            getNavigation().stop();
        }
        return result;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GAZE_VARIANT, false);
        builder.define(DATA_GAZE_FLIGHT_PHASE, GAZE_PHASE_WALKING);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("GazeVariant", isGazeVariant());
        tag.putInt("GazeFlightPhase", getGazeFlightPhase());
        tag.putInt("GazeFlightTicks", gazeFlightTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_GAZE_VARIANT, tag.getBoolean("GazeVariant"));
        int phase = tag.contains("GazeFlightPhase") ? tag.getInt("GazeFlightPhase") : GAZE_PHASE_WALKING;
        phase = Math.max(GAZE_PHASE_WALKING, Math.min(GAZE_PHASE_LANDING, phase));
        if (!isGazeVariant()) phase = GAZE_PHASE_WALKING;
        setGazeFlightPhase(phase);
        gazeFlightTicks = Math.max(0, tag.getInt("GazeFlightTicks"));
        setNoGravity(phase == GAZE_PHASE_TAKEOFF || phase == GAZE_PHASE_FLYING);
    }

    public boolean isGazeVariant() {
        return entityData.get(DATA_GAZE_VARIANT);
    }

    public int getGazeFlightPhase() {
        return entityData.get(DATA_GAZE_FLIGHT_PHASE);
    }

    public boolean isGazeFlightActive() {
        return isGazeVariant() && getGazeFlightPhase() != GAZE_PHASE_WALKING;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FrenziedHuntGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D, 60));
        targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    private boolean isHuntTarget(LivingEntity target) {
        return target instanceof Player player ? DreamerCombat.isAttackable(player, level())
                : SpdPrey.isValidPrey(target) && target.level() == level();
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(isHuntTarget(target) ? target : null);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            EyeFxDispatcher.dispatch(this);
            return;
        }
        if (!isAlive() || isNoAi()) return;
        if (blinkCooldown > 0) blinkCooldown--;
        if (attackCooldown > 0) attackCooldown--;
        if (attackAnimationCooldown > 0) attackAnimationCooldown--;
        if (evadeRecoveryTicks > 0) evadeRecoveryTicks--;
        if (reinforcementCooldown > 0) reinforcementCooldown--;

        LivingEntity target = getTarget();
        if (target != null && (!isHuntTarget(target) || distanceToSqr(target) > 96.0D * 96.0D)) {
            setTarget(null);
            target = null;
        }
        if (!(target instanceof Player) && (tickCount == 1 || (tickCount + getId()) % 10 == 0)) {
            Player playerTarget = level().getNearestPlayer(getX(), getY(), getZ(), getAttributeValue(Attributes.FOLLOW_RANGE),
                    entity -> entity instanceof Player player && DreamerCombat.isAttackable(player, level()));
            if (playerTarget != null) {
                setTarget(playerTarget);
                target = getTarget();
            }
        }
        if (tickGazeFlight(target)) return;
        if (target == null) {
            evadePendingTicks = 0;
            return;
        }
        if (evadePendingTicks > 0) {
            if (target instanceof Player player) {
                evadePendingTicks--;
                tryEvade(player);
                return;
            }
            evadePendingTicks = 0;
        }
        if (evadeRecoveryTicks > 0) return;
        if (blinkCooldown <= 0) {
            if (tryBackstab(target)) blinkCooldown = BACKSTAB_INTERVAL_TICKS;
            else blinkCooldown = FAILED_BLINK_RETRY_TICKS;
        }
        if (reinforcementCooldown <= 0 && target instanceof Player player && level() instanceof ServerLevel server) {
            InfectedReinforcements.recruit(server, this, player);
            reinforcementCooldown = 160 + random.nextInt(160);
        }
    }

    private void setGazeFlightPhase(int phase) {
        entityData.set(DATA_GAZE_FLIGHT_PHASE, phase);
    }

    private void beginGazeLanding() {
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(motion.x * 0.5D, Math.min(motion.y, 0.0D), motion.z * 0.5D);
        setNoGravity(false);
        gazeFlightTicks = 0;
        setGazeFlightPhase(GAZE_PHASE_LANDING);
    }

    private boolean tickGazeFlight(LivingEntity target) {
        int phase = getGazeFlightPhase();
        if (!isGazeVariant() || phase == GAZE_PHASE_WALKING) return false;

        getNavigation().stop();
        Vec3 motion = getDeltaMovement();
        switch (phase) {
            case GAZE_PHASE_TAKEOFF -> {
                setNoGravity(true);
                gazeFlightTicks++;
                setDeltaMovement(motion.x * 0.6D, 0.18D, motion.z * 0.6D);
                hasImpulse = true;
                if (gazeFlightTicks >= GAZE_TAKEOFF_TICKS) {
                    gazeFlightTicks = 0;
                    setGazeFlightPhase(GAZE_PHASE_FLYING);
                }
                return true;
            }
            case GAZE_PHASE_FLYING -> {
                setNoGravity(true);
                Player player = target instanceof Player candidate ? candidate : null;
                if (player == null) {
                    gazeFlightTicks++;
                    setDeltaMovement(motion.scale(0.75D));
                    if (gazeFlightTicks >= GAZE_NO_TARGET_LAND_TICKS) beginGazeLanding();
                    return true;
                }

                gazeFlightTicks = 0;
                Vec3 horizontalOffset = player.position().subtract(position()).multiply(1.0D, 0.0D, 1.0D);
                if (horizontalOffset.lengthSqr() <= GAZE_APPROACH_DISTANCE_SQR) {
                    beginGazeLanding();
                    return true;
                }

                Vec3 destination = player.position().add(0.0D, GAZE_FLIGHT_HEIGHT, 0.0D);
                Vec3 direction = destination.subtract(position()).normalize();
                double speed = getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.0D;
                setDeltaMovement(direction.scale(speed));
                hasImpulse = true;
                getLookControl().setLookAt(player, 360.0F, 360.0F);
                return true;
            }
            case GAZE_PHASE_LANDING -> {
                setNoGravity(false);
                if (onGround()) {
                    gazeFlightTicks = 0;
                    setGazeFlightPhase(GAZE_PHASE_WALKING);
                    return true;
                }

                Player player = target instanceof Player candidate ? candidate : null;
                if (player != null) {
                    Vec3 horizontalOffset = player.position().subtract(position()).multiply(1.0D, 0.0D, 1.0D);
                    if (horizontalOffset.lengthSqr() > 1.0E-4D) {
                        Vec3 direction = horizontalOffset.normalize();
                        setDeltaMovement(motion.x * 0.55D + direction.x * 0.04D, motion.y,
                                motion.z * 0.55D + direction.z * 0.04D);
                    }
                } else {
                    setDeltaMovement(motion.x * 0.55D, motion.y, motion.z * 0.55D);
                }
                return true;
            }
            default -> {
                setNoGravity(false);
                setGazeFlightPhase(GAZE_PHASE_WALKING);
                return false;
            }
        }
    }

    public boolean tryBackstab(LivingEntity target) {
        if (isGazeFlightActive() || !(level() instanceof ServerLevel server) || !isHuntTarget(target)
                || !DreamerCombat.acquireTeleportBudget(server)) return false;
        Vec3 destination = DreamerCombat.findBehind(this, target);
        if (destination == null) return false;
        blinkTo(server, destination);
        getNavigation().moveTo(target, 1.2D);
        backstabCount++;
        lookAt(target, 360.0F, 360.0F);
        setYBodyRot(getYRot());
        attackTarget(target);
        return true;
    }

    private boolean tryEvade(Player attacker) {
        if (!(level() instanceof ServerLevel server) || !DreamerCombat.acquireTeleportBudget(server)) return false;
        Vec3 destination = DreamerCombat.findEvade(this, attacker);
        if (destination == null) return false;
        blinkTo(server, destination);
        evadePendingTicks = 0;
        evadeRecoveryTicks = 2;
        blinkCooldown = 2;
        evadeCount++;
        return true;
    }

    private void blinkTo(ServerLevel server, Vec3 destination) {
        Vec3 origin = position();
        DreamerCombat.moveExistingMob(server, this, destination);
        server.playSound(null, origin.x, origin.y, origin.z, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 0.8F, 1.3F);
        server.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 0.7F, 0.65F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 先确认命中并结算伤害，再闪避；无效攻击不会触发瞬移。
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && source.getEntity() instanceof Player attacker
                && DreamerCombat.isAttackable(attacker, level())) {
            setTarget(attacker);
            if (isGazeFlightActive()) return hit;
            evadePendingTicks = MAX_EVADE_RETRY_TICKS;
            getNavigation().stop();
            if (!tryEvade(attacker)) {
                Vec3 away = position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
                Vec3 side = new Vec3(-away.z, 0, away.x).scale(random.nextBoolean() ? 0.65D : -0.65D);
                setDeltaMovement(side.x, 0.28D, side.z);
                hasImpulse = true;
            }
        }
        return hit;
    }

    private void attackTarget(LivingEntity target) {
        if (attackCooldown <= 0 && isWithinMeleeAttackRange(target) && getSensing().hasLineOfSight(target)) {
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            doHurtTarget(target);
            attackCooldown = ATTACK_INTERVAL_TICKS;
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = target instanceof LivingEntity living && isHuntTarget(living) && super.doHurtTarget(target);
        if (hit && !level().isClientSide && attackAnimationCooldown <= 0) {
            triggerAnim(ATTACK_ANIMATION_CONTROLLER, ATTACK_ANIMATION_TRIGGER);
            attackAnimationCooldown = ATTACK_ANIMATION_DURATION_TICKS;
        }
        return hit;
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        double range = 2.4D + target.getBbWidth() * 0.5D;
        return distanceToSqr(target) <= range * range && Math.abs(getY() - target.getY()) < 3.0D;
    }

    public boolean isFighting() { return isHuntTarget(getTarget()); }
    public int backstabCount() { return backstabCount; }
    public int evadeCount() { return evadeCount; }

    public static boolean checkSpawnRules(EntityType<? extends GrievewraithEntity> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return pos.getY() <= 40 && level.getRawBrightness(pos, 0) <= 7
                && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override protected SoundEvent getAmbientSound() { return SpdSounds.GRIEVEWRAITH_IDLE.get(); }
    @Override protected SoundEvent getDeathSound() { return SpdSounds.GRIEVEWRAITH_DEATH.get(); }
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, ANIMATION_CONTROLLER, 2, state -> {
            if (isGazeFlightActive()) {
                return state.setAndContinue(getGazeFlightPhase() == GAZE_PHASE_TAKEOFF ? WING_SPREAD : WING_FLAP);
            }
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        controllers.add(new AnimationController<>(this, ATTACK_ANIMATION_CONTROLLER, 0, state ->
                software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim(ATTACK_ANIMATION_TRIGGER, ATTACK));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animationCache; }

    private static final class FrenziedHuntGoal extends Goal {
        private final GrievewraithEntity dreamer;
        private int pathCooldown;
        FrenziedHuntGoal(GrievewraithEntity dreamer) {
            this.dreamer = dreamer;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() { return dreamer.isFighting(); }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { pathCooldown = 0; dreamer.setAggressive(true); }
        @Override public void stop() { dreamer.getNavigation().stop(); dreamer.setAggressive(false); }
        @Override public void tick() {
            LivingEntity target = dreamer.getTarget();
            if (target == null) return;
            if (dreamer.isGazeFlightActive()) {
                dreamer.getNavigation().stop();
                dreamer.getLookControl().setLookAt(target, 360.0F, 360.0F);
                dreamer.attackTarget(target);
                return;
            }
            if (dreamer.evadePendingTicks > 0 || dreamer.evadeRecoveryTicks > 0) return;
            dreamer.getLookControl().setLookAt(target, 360.0F, 360.0F);
            if (--pathCooldown <= 0) {
                pathCooldown = 8;
                dreamer.getNavigation().moveTo(target, 1.2D);
            }
            dreamer.attackTarget(target);
        }
    }
}
