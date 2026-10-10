package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.effect.ThirstEffect;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MoldHuskEntity extends Husk implements GeoEntity {
    private static final int SUN_HEAL_INTERVAL_TICKS = 40;
    private static final float SUN_HEAL_AMOUNT = 1.0F;
    private static final TagKey<Biome> DRY_BIOMES = TagKey.create(
            Registries.BIOME,
            new ResourceLocation(Spd.MOD_ID, "mold_husk_spawns"));
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("daizhe");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("gongji");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("paobu");
    private static final RawAnimation CHASE = RawAnimation.begin().thenLoop("\u8ffd\u9010");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("siwang");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public MoldHuskEntity(EntityType<? extends Husk> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes();
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // 默认敌视一切非本模组生物（优先级 4：低于原版的玩家/村民/铁傀儡目标，高于乌龟目标）。
        this.targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide
                && this.tickCount % SUN_HEAL_INTERVAL_TICKS == 0
                && this.getHealth() < this.getMaxHealth()
                && isInDirectSunlight()) {
            this.heal(SUN_HEAL_AMOUNT);
        }
    }

    private boolean isInDirectSunlight() {
        BlockPos eyePos = BlockPos.containing(this.getX(), this.getEyeY(), this.getZ());
        return this.level().isDay()
                && this.level().canSeeSky(eyePos)
                && !this.level().isRainingAt(eyePos)
                && !this.isInWaterRainOrBubble()
                && this.level().getBrightness(LightLayer.SKY, eyePos) >= 14;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean successful = super.doHurtTarget(target);
        if (successful && target instanceof LivingEntity livingTarget) {
            livingTarget.addEffect(new MobEffectInstance(
                    Spd.THIRST.get(),
                    ThirstEffect.DURATION_TICKS,
                    0,
                    false,
                    false,
                    false), this);
        }
        return successful;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (this.isDeadOrDying()) {
                state.setAndContinue(DEATH);
            } else if (this.swinging) {
                state.setAndContinue(ATTACK);
            } else if (this.isAggressive() && state.isMoving()) {
                state.setAndContinue(CHASE);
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

    public static boolean checkSpawnRules(
            EntityType<MoldHuskEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        // 干旱群系 + 头顶见天（原版尸壳的两条身份判据），亮度那一条换成 SPD 自己的 ——
        // 感染地形上白天也刷。
        return level.getBiome(pos).is(DRY_BIOMES)
                && SpdSpawnRules.dryGroundSpawnRules(entityType, level, spawnType, pos, random);
    }
    @Override
    protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions dimensions) {
        return 1.74F;
    }
}
