package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import com.example.spd.sound.SpdSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
    /**
     * 污染水检测的间隔（tick）。
     *
     * <p>检测本身要扫 5×4×5 共 100 格的方块状态：之前每 tick 都扫一次，水里刷出的每一只怨渊溺尸
     * 都要吃掉 100 次 {@code getBlockState}／tick，是主世界 TPS 的主要拖累之一。隐身效果时长
     * 60 tick、刷新阈值 10 tick，因此每 20 tick 采样一次完全够用，行为不变。</p>
     */
    private static final int POLLUTED_WATER_CHECK_INTERVAL_TICKS = 20;
    // Use ASCII animation identifiers so GeckoLib can resolve the resource consistently
    // across development and packaged clients.
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("mold_drowned.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("mold_drowned.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("mold_drowned.run");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 最近一次污染水采样的结果；两次采样之间复用，避免每 tick 扫 100 格。 */
    private boolean pollutedWater;
    private int pollutedWaterCheckTimer;

    public AbyssalDrownedEntity(EntityType<? extends Drowned> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Drowned.createAttributes();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SpdSounds.INFECTED_MOB_VOICE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SpdSounds.INFECTED_MOB_VOICE.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SpdSounds.INFECTED_MOB_VOICE.get();
    }

    @Override
    protected void addBehaviourGoals() {
        super.addBehaviourGoals();
        this.goalSelector.addGoal(3, new DeepWaterDragGoal(this));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // 默认敌视一切非本模组生物（优先级 4：低于原版的玩家/村民/铁傀儡/美西螈目标，高于乌龟目标）。
        this.targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    // Select swimming navigation before checking the route of a new underwater reinforcement.
    void prepareSwimNavigation() {
        updateInWaterStateAndDoFluidPushing();
        updateSwimming();
    }

    @Override
    public boolean okTarget(LivingEntity target) {
        // 原版溺尸近战不打白天在陆地上的目标。保留对玩家的原版限制。
        return SpdPrey.isValidPrey(target) || super.okTarget(target);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (this.pollutedWaterCheckTimer > 0) {
            this.pollutedWaterCheckTimer--;
        } else {
            this.pollutedWaterCheckTimer = POLLUTED_WATER_CHECK_INTERVAL_TICKS;
            this.pollutedWater = this.isInWater() && isPollutedWater();
        }
        if (this.isInWater() && this.pollutedWater) {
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
            if (this.isInWater() && this.getTarget() != null) {
                state.setAndContinue(RUN);
            } else if (state.isMoving()) {
                state.setAndContinue(WALK);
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
