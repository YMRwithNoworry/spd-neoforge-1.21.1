package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.effect.DrowningGrudgeEffect;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 怨骸守卫者：沉没怨祠的精英守卫。
 *
 * <p>沿用怨渊溺尸的骨骼与动画，但更强壮、抗击退，命中时会直接给目标叠加两级“溺怨”，
 * 把玩家更快推向幻觉状态。</p>
 */
public final class GrudgeGuardianEntity extends Drowned implements GeoEntity {

    private static final int MAX_SPAWN_Y = 40;
    private static final int GRUDGE_ON_HIT_TICKS = 20 * 20;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("mold_drowned.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("mold_drowned.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("mold_drowned.run");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public GrudgeGuardianEntity(EntityType<? extends Drowned> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Drowned.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6D);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // 默认敌视一切非本模组生物（优先级 4：低于原版的玩家/村民/铁傀儡/美西螈目标，高于乌龟目标）。
        this.targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    @Override
    public boolean okTarget(LivingEntity target) {
        return SpdPrey.isValidPrey(target) || super.okTarget(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && !this.level().isClientSide && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(
                    Spd.DROWNING_GRUDGE, GRUDGE_ON_HIT_TICKS, 1, false, true, true));
        }
        return hurt;
    }

    public static boolean checkSpawnRules(
            EntityType<GrudgeGuardianEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        if (pos.getY() > MAX_SPAWN_Y) {
            return false;
        }
        if (!SpdSpawnRules.isAllowedOnInfectedTerrain(level, spawnType, pos)) {
            return false;
        }
        return Drowned.checkDrownedSpawnRules(
                (EntityType<Drowned>) (EntityType<?>) entityType, level, spawnType, pos, random);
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
}
