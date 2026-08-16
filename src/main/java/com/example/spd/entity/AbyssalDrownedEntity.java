package com.example.spd.entity;

import com.example.spd.Spd;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class AbyssalDrownedEntity extends Drowned implements GeoEntity {
    private static final int MAX_SPAWN_Y = 30;
    private static final int STEALTH_DURATION_TICKS = 30;
    private static final int STEALTH_REFRESH_THRESHOLD_TICKS = 10;
    private static final double DRAG_RANGE_SQUARED = 64.0D;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("daizhe");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("gongji");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("paobu");
    private static final RawAnimation SWIM_CHASE = RawAnimation.begin().thenLoop("\u8ffd\u9010");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("siwang");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public AbyssalDrownedEntity(EntityType<? extends Drowned> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Drowned.createAttributes();
    }

    @Override
    protected void addBehaviourGoals() {
        super.addBehaviourGoals();
        this.goalSelector.addGoal(3, new DeepWaterDragGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.isInWater() && isPollutedWater()) {
            MobEffectInstance invisibility = this.getEffect(MobEffects.INVISIBILITY);
            if (invisibility == null || invisibility.getDuration() < STEALTH_REFRESH_THRESHOLD_TICKS) {
                this.addEffect(new MobEffectInstance(
                        MobEffects.INVISIBILITY,
                        STEALTH_DURATION_TICKS,
                        0,
                        false,
                        false,
                        false));
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean successful = super.doHurtTarget(target);
        if (successful && target instanceof Player player && this.isInWater()) {
            pullPlayer(player, 0.35D, -0.12D);
        }
        return successful;
    }

    private boolean isPollutedWater() {
        BlockPos center = this.blockPosition();
        for (int x = -2; x <= 2; x++) {
            for (int y = -2; y <= 1; y++) {
                for (int z = -2; z <= 2; z++) {
                    if (this.level().getBlockState(center.offset(x, y, z)).is(Spd.GRUDGE_STIGMA.get())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void pullPlayer(Player player, double horizontalStrength, double verticalStrength) {
        Vec3 towardsEntity = new Vec3(this.getX() - player.getX(), 0.0D, this.getZ() - player.getZ());
        if (towardsEntity.lengthSqr() > 1.0E-4D) {
            Vec3 pull = towardsEntity.normalize().scale(horizontalStrength);
            player.push(pull.x, verticalStrength, pull.z);
        } else {
            player.push(0.0D, verticalStrength, 0.0D);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (this.isDeadOrDying()) {
                state.setAndContinue(DEATH);
            } else if (this.swinging) {
                state.setAndContinue(ATTACK);
            } else if (this.isInWater() && this.getTarget() != null) {
                state.setAndContinue(SWIM_CHASE);
            } else if (state.isMoving()) {
                state.setAndContinue(RUN);
            } else {
                state.setAndContinue(IDLE);
            }
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    @SuppressWarnings("unchecked")
    public static boolean checkSpawnRules(
            EntityType<AbyssalDrownedEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        if (pos.getY() > MAX_SPAWN_Y) {
            return false;
        }

        return Drowned.checkDrownedSpawnRules(
                (EntityType<Drowned>) (EntityType<?>) entityType,
                level,
                spawnType,
                pos,
                random);
    }

    private static final class DeepWaterDragGoal extends Goal {
        private final AbyssalDrownedEntity drowned;

        private DeepWaterDragGoal(AbyssalDrownedEntity drowned) {
            this.drowned = drowned;
        }

        @Override
        public boolean canUse() {
            return isValidTarget();
        }

        @Override
        public boolean canContinueToUse() {
            return isValidTarget();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = this.drowned.getTarget();
            if (!(target instanceof Player player)) {
                return;
            }

            double distanceSquared = this.drowned.distanceToSqr(player);
            if (distanceSquared <= DRAG_RANGE_SQUARED && player.getY() > this.drowned.getY() - 1.0D) {
                this.drowned.pullPlayer(player, 0.025D, -0.018D);
            }
        }

        private boolean isValidTarget() {
            LivingEntity target = this.drowned.getTarget();
            return this.drowned.isInWater()
                    && target instanceof Player player
                    && player.isAlive()
                    && this.drowned.canAttack(player)
                    && this.drowned.distanceToSqr(player) <= DRAG_RANGE_SQUARED;
        }
    }
}
