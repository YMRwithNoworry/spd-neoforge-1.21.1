package com.example.spd.entity;

import com.example.spd.fx.EyeFxDispatcher;
import com.example.spd.entity.ai.DreamerCombat;
import com.example.spd.entity.ai.InfectedReinforcements;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import com.example.spd.sound.SpdSounds;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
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
    public static final int BACKSTAB_INTERVAL_TICKS = 12;
    public static final int ATTACK_INTERVAL_TICKS = 10;
    private static final int FAILED_BLINK_RETRY_TICKS = 3;
    private static final int MAX_EVADE_RETRY_TICKS = 20;
    private static final String ANIMATION_CONTROLLER = "main";
    private static final String ATTACK_ANIMATION_TRIGGER = "attack";
    private static final int ATTACK_ANIMATION_DURATION_TICKS = 24;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int blinkCooldown;
    private int attackCooldown;
    private int attackAnimationCooldown;
    private int evadePendingTicks;
    private int evadeRecoveryTicks;
    private int reinforcementCooldown;
    private int backstabCount;
    private int evadeCount;

    public GrievewraithEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        reinforcementCooldown = 20 + random.nextInt(20);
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

    public boolean tryBackstab(LivingEntity target) {
        if (!(level() instanceof ServerLevel server) || !isHuntTarget(target)
                || !DreamerCombat.acquireTeleportBudget(server)) return false;
        Vec3 destination = DreamerCombat.findBehind(this, target);
        if (destination == null) return false;
        blinkTo(server, destination);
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
            triggerAnim(ANIMATION_CONTROLLER, ATTACK_ANIMATION_TRIGGER);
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
        controllers.add(new AnimationController<>(this, ANIMATION_CONTROLLER, 2,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE))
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
            if (target == null || dreamer.evadePendingTicks > 0 || dreamer.evadeRecoveryTicks > 0) return;
            dreamer.getLookControl().setLookAt(target, 360.0F, 360.0F);
            if (--pathCooldown <= 0) {
                pathCooldown = 8;
                dreamer.getNavigation().moveTo(target, 1.2D);
            }
            dreamer.attackTarget(target);
        }
    }
}
