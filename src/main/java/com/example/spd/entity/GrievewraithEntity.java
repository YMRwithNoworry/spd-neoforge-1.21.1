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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;


/** 怨骸末影：短距离追猎玩家与外来生物，并召集感染援军。 */
public class GrievewraithEntity extends Monster implements GeoEntity {
    public static final double EYE_HEIGHT = 3.25D;
    public static final double EYE_FORWARD = 0.66D;
    public static final double EYE_HALF_SPACING = 0.16D;
    public static final double MAX_HEALTH = 60.0D;
    public static final double ARMOR = 6.0D;
    public static final double ATTACK_DAMAGE = 6.0D;
    public static final double MOVEMENT_SPEED = 0.10D;
    public static final double FOLLOW_RANGE = 6.0D;
    public static final double KNOCKBACK_RESISTANCE = 0.5D;
    public static final int ATTACK_INTERVAL_TICKS = 20;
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
    private static final double GAZE_APPROACH_DISTANCE_SQR = 9.0D;
    // 怨潮回响会先锁定目标脚下的位置，再给目标 24 tick 躲开范围。
    private static final int PURSUIT_RANGE = 24;
    private static final double RUSH_SPEED = 3.1D;
    private static final int RALLY_BLINKS = 3;
    private static final int BLINK_INTERVAL = 12;
    private static final int RESONANCE_WINDUP_TICKS = 24;
    private static final int RESONANCE_COOLDOWN_TICKS = 160;
    private static final int RESONANCE_CANCEL_COOLDOWN_TICKS = 80;
    private static final double RESONANCE_BLAST_RADIUS = 2.25D;
    private static final double RESONANCE_BLAST_DAMAGE = 6.0D;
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
    private int attackCooldown;
    private int attackAnimationCooldown;
    private boolean rushing;
    private boolean rallyTriggered;
    private int blinksLeft;
    private int blinkDelay;
    private int reinforcementCooldown;
    private int gazeFlightTicks;
    private int resonanceCooldown;
    private int resonanceWindupTicks;
    private double resonanceX;
    private double resonanceY;
    private double resonanceZ;

    public GrievewraithEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        reinforcementCooldown = 20 + random.nextInt(20);
        resonanceCooldown = 100 + random.nextInt(81);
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
        if (!isGazeVariant()) {
            tag.putBoolean("RallyTriggered", rallyTriggered);
            tag.putInt("RallyBlinks", blinksLeft);
            tag.putInt("RallyDelay", blinkDelay);
        }
        tag.putBoolean("GazeVariant", isGazeVariant());
        tag.putInt("GazeFlightPhase", getGazeFlightPhase());
        tag.putInt("GazeFlightTicks", gazeFlightTicks);
        tag.putInt("ResonanceCooldown", resonanceCooldown);
        tag.putInt("ResonanceWindupTicks", resonanceWindupTicks);
        tag.putDouble("ResonanceX", resonanceX);
        tag.putDouble("ResonanceY", resonanceY);
        tag.putDouble("ResonanceZ", resonanceZ);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_GAZE_VARIANT, tag.getBoolean("GazeVariant"));
        rushing = false;
        rallyTriggered = !isGazeVariant() && tag.getBoolean("RallyTriggered");
        blinksLeft = rallyTriggered ? Math.clamp(tag.getInt("RallyBlinks"), 0, RALLY_BLINKS) : 0;
        blinkDelay = Math.clamp(tag.getInt("RallyDelay"), 0, BLINK_INTERVAL);
        int phase = tag.contains("GazeFlightPhase") ? tag.getInt("GazeFlightPhase") : GAZE_PHASE_WALKING;
        phase = Math.max(GAZE_PHASE_WALKING, Math.min(GAZE_PHASE_LANDING, phase));
        if (!isGazeVariant()) phase = GAZE_PHASE_WALKING;
        setGazeFlightPhase(phase);
        gazeFlightTicks = Math.max(0, tag.getInt("GazeFlightTicks"));
        setNoGravity(phase == GAZE_PHASE_TAKEOFF || phase == GAZE_PHASE_FLYING);
        resonanceCooldown = Math.max(0, tag.getInt("ResonanceCooldown"));
        resonanceWindupTicks = Math.max(0, Math.min(RESONANCE_WINDUP_TICKS,
                tag.getInt("ResonanceWindupTicks")));
        if (!isGazeVariant()) resonanceWindupTicks = 0;
        resonanceX = tag.getDouble("ResonanceX");
        resonanceY = tag.getDouble("ResonanceY");
        resonanceZ = tag.getDouble("ResonanceZ");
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
    public boolean isAlliedTo(Entity other) {
        return NewbornSummons.isProtectedTarget(this, other) || super.isAlliedTo(other);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FrenziedHuntGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D, 60));
        targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    private boolean isHuntTarget(LivingEntity target) {
        return target instanceof Player player ? !isAlliedTo(player) && DreamerCombat.isAttackable(player, level())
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
        if (attackCooldown > 0) attackCooldown--;
        if (attackAnimationCooldown > 0) attackAnimationCooldown--;
        if (reinforcementCooldown > 0) reinforcementCooldown--;
        if (resonanceCooldown > 0) resonanceCooldown--;

        LivingEntity target = getTarget();
        double followRange = getAttributeValue(Attributes.FOLLOW_RANGE);
        if (!isGazeVariant() && (rushing || blinksLeft > 0)) {
            followRange = Math.max(followRange, PURSUIT_RANGE);
        }
        if (target != null && (!isHuntTarget(target) || distanceToSqr(target) > followRange * followRange)) {
            setTarget(null);
            target = null;
        }
        if (!(target instanceof Player) && (tickCount == 1 || (tickCount + getId()) % 10 == 0)) {
            Player playerTarget = level().getNearestPlayer(getX(), getY(), getZ(), getAttributeValue(Attributes.FOLLOW_RANGE),
                    entity -> entity instanceof Player player && isHuntTarget(player));
            if (playerTarget != null) {
                setTarget(playerTarget);
                target = getTarget();
            }
        }
        if (!isGazeVariant()) {
            tickGroundHunt((ServerLevel) level(), target);
            return;
        }
        if (tickGazeFlight(target)) return;
        if (tickResonance(target)) return;
        if (target == null) return;
        if (reinforcementCooldown <= 0 && target instanceof Player player && level() instanceof ServerLevel server) {
            InfectedReinforcements.recruit(server, this, player);
            reinforcementCooldown = 160 + random.nextInt(160);
        }
    }

    private void tickGroundHunt(ServerLevel server, LivingEntity target) {
        // Check health, not the attacker: fall damage and other mobs can trigger the same rally.
        if (!rallyTriggered && getHealth() < getMaxHealth() * .5F) {
            rallyTriggered = true;
            blinksLeft = RALLY_BLINKS;
        }
        if (blinkDelay > 0) blinkDelay--;
        if (blinksLeft > 0 && !(target instanceof Player) && blinkDelay == 0) {
            Player player = server.getNearestPlayer(getX(), getY(), getZ(), PURSUIT_RANGE,
                    e -> e instanceof Player p && isHuntTarget(p));
            if (player != null) {
                setTarget(player);
                target = getTarget();
            } else {
                blinkDelay = 10;
            }
        }
        if (target == null) {
            if (rushing) {
                rushing = false;
                setAggressive(false);
                getNavigation().stop();
            }
            return;
        }
        if (!rushing) {
            if (!DreamerCombat.acquireTeleportBudget(server)) return;
            getNavigation().stop();
            DreamerCombat.blinkAround(server, this, target, 10);
            lookAt(target, 360, 360);
            rushing = true;
            setAggressive(true);
            playSound(SpdSounds.GRIEVEWRAITH_GAZE.get(), .9F, 1.15F);
            server.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getEyeY(), getZ(), 5, .3, .2, .3, 0);
            if (blinksLeft > 0) blinkDelay = BLINK_INTERVAL;
            return;
        }
        if (blinksLeft > 0 && blinkDelay == 0 && target instanceof Player player
                && DreamerCombat.acquireTeleportBudget(server)) {
            DreamerCombat.blinkAround(server, this, player, 5);
            InfectedReinforcements.blinkAlly(server, this, player);
            blinksLeft--;
            blinkDelay = BLINK_INTERVAL;
        }
    }

    private boolean tickResonance(LivingEntity target) {
        if (resonanceWindupTicks > 0) {
            if (target == null || distanceToSqr(target) > FOLLOW_RANGE * FOLLOW_RANGE
                    || !getSensing().hasLineOfSight(target)) {
                resonanceWindupTicks = 0;
                resonanceCooldown = Math.max(resonanceCooldown, RESONANCE_CANCEL_COOLDOWN_TICKS);
                return false;
            }

            getNavigation().stop();
            getLookControl().setLookAt(target, 360.0F, 360.0F);
            resonanceWindupTicks--;
            if (resonanceWindupTicks % 4 == 0) sendResonanceWarning();
            if (resonanceWindupTicks == 0) releaseResonance();
            return true;
        }

        if (target == null || resonanceCooldown > 0 || distanceToSqr(target) > FOLLOW_RANGE * FOLLOW_RANGE
                || !getSensing().hasLineOfSight(target)) {
            return false;
        }

        resonanceX = target.getX();
        resonanceY = target.getY();
        resonanceZ = target.getZ();
        resonanceWindupTicks = RESONANCE_WINDUP_TICKS;
        getNavigation().stop();
        if (attackAnimationCooldown <= 0) {
            triggerAnim(ATTACK_ANIMATION_CONTROLLER, ATTACK_ANIMATION_TRIGGER);
            attackAnimationCooldown = ATTACK_ANIMATION_DURATION_TICKS;
        }
        if (level() instanceof ServerLevel server) {
            server.playSound(null, resonanceX, resonanceY, resonanceZ, SoundEvents.ENDERMAN_STARE,
                    SoundSource.HOSTILE, 0.55F, 0.75F);
            sendResonanceWarning();
        }
        return true;
    }

    private void sendResonanceWarning() {
        if (!(level() instanceof ServerLevel server)) return;
        double progress = 1.0D - resonanceWindupTicks / (double) RESONANCE_WINDUP_TICKS;
        double radius = 0.45D + (RESONANCE_BLAST_RADIUS - 0.45D) * progress;
        for (int index = 0; index < 16; index++) {
            double angle = Math.PI * 2.0D * index / 16.0D;
            server.sendParticles(ParticleTypes.PORTAL,
                    resonanceX + Math.cos(angle) * radius, resonanceY + 0.08D,
                    resonanceZ + Math.sin(angle) * radius, 1, 0.0D, 0.025D, 0.0D, 0.0D);
        }
    }

    private void releaseResonance() {
        resonanceCooldown = RESONANCE_COOLDOWN_TICKS;
        if (!(level() instanceof ServerLevel server)) return;

        server.playSound(null, resonanceX, resonanceY, resonanceZ, SoundEvents.ENDERMAN_SCREAM,
                SoundSource.HOSTILE, 0.65F, 0.65F);
        server.sendParticles(ParticleTypes.SOUL, resonanceX, resonanceY + 0.2D, resonanceZ,
                24, RESONANCE_BLAST_RADIUS * 0.55D, 0.15D, RESONANCE_BLAST_RADIUS * 0.55D, 0.02D);
        server.sendParticles(ParticleTypes.CRIT, resonanceX, resonanceY + 0.25D, resonanceZ,
                18, RESONANCE_BLAST_RADIUS * 0.5D, 0.08D, RESONANCE_BLAST_RADIUS * 0.5D, 0.0D);

        AABB impactArea = new AABB(resonanceX - RESONANCE_BLAST_RADIUS, resonanceY - 1.5D,
                resonanceZ - RESONANCE_BLAST_RADIUS, resonanceX + RESONANCE_BLAST_RADIUS,
                resonanceY + 1.5D, resonanceZ + RESONANCE_BLAST_RADIUS);
        Vec3 blastOrigin = new Vec3(resonanceX, resonanceY + 0.5D, resonanceZ);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, impactArea,
                candidate -> candidate != this && candidate.isAlive() && isHuntTarget(candidate))) {
            Vec3 offset = victim.position().subtract(resonanceX, resonanceY, resonanceZ);
            Vec3 horizontalOffset = offset.multiply(1.0D, 0.0D, 1.0D);
            if (horizontalOffset.lengthSqr() > RESONANCE_BLAST_RADIUS * RESONANCE_BLAST_RADIUS
                    || Math.abs(offset.y) > 1.5D) {
                continue;
            }
            HitResult obstruction = level().clip(new ClipContext(blastOrigin, victim.getEyePosition(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (obstruction.getType() != HitResult.Type.MISS) continue;

            victim.hurt(damageSources().mobAttack(this), (float) RESONANCE_BLAST_DAMAGE);
            if (horizontalOffset.lengthSqr() < 1.0E-4D) {
                horizontalOffset = victim.position().subtract(position()).multiply(1.0D, 0.0D, 1.0D);
            }
            if (horizontalOffset.lengthSqr() < 1.0E-4D) horizontalOffset = new Vec3(0.0D, 0.0D, 1.0D);
            victim.knockback(0.55D, horizontalOffset.x, horizontalOffset.z);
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

    public static boolean checkSpawnRules(EntityType<? extends GrievewraithEntity> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override protected SoundEvent getAmbientSound() { return SpdSounds.GRIEVEWRAITH_IDLE.get(); }
    @Override protected SoundEvent getDeathSound() { return SpdSounds.GRIEVEWRAITH_DEATH.get(); }
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, ANIMATION_CONTROLLER, 2, state -> {
            if (isGazeFlightActive()) {
                return state.setAndContinue(getGazeFlightPhase() == GAZE_PHASE_TAKEOFF ? WING_SPREAD : WING_FLAP);
            }
            state.getController().setAnimationSpeed(!isGazeVariant() && isAggressive() && state.isMoving()
                    ? RUSH_SPEED / 1.2D : 1.0D);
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
            if (!dreamer.isGazeVariant() && !dreamer.rushing) return;
            if (dreamer.resonanceWindupTicks > 0) {
                dreamer.getNavigation().stop();
                dreamer.getLookControl().setLookAt(target, 360.0F, 360.0F);
                return;
            }
            if (dreamer.isGazeFlightActive()) {
                dreamer.getNavigation().stop();
                dreamer.getLookControl().setLookAt(target, 360.0F, 360.0F);
                dreamer.attackTarget(target);
                return;
            }
            dreamer.getLookControl().setLookAt(target, 360.0F, 360.0F);
            if (--pathCooldown <= 0) {
                pathCooldown = 8;
                if (dreamer.isGazeVariant()) {
                    dreamer.getNavigation().moveTo(target, 1.2D);
                } else {
                    // Pathfinding normally stops at the six-block detection radius.
                    var navigation = dreamer.getNavigation();
                    navigation.moveTo(navigation.createPath(target.blockPosition(), 1, PURSUIT_RANGE), RUSH_SPEED);
                }
            }
            dreamer.attackTarget(target);
        }
    }
}
