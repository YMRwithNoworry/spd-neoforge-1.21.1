package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import com.example.spd.sound.SpdSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MoldZombieEntity extends Zombie implements GeoEntity {
    private static final int HYSTERIA_DURATION_TICKS = 5 * 60 * 20;
    private static final int HYSTERIA_REFRESH_INTERVAL_TICKS = 20;
    private static final TagKey<Block> INFECTIOUS_BLOCKS = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "infectious_blocks"));
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("mold_zombie.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("mold_zombie.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("mold_zombie.run");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public MoldZombieEntity(EntityType<? extends Zombie> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes();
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
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(
                this,
                Player.class,
                1,
                true,
                false,
                target -> target instanceof Player player
                        && player.isHolding(Spd.GRUDGE_CONDENSATE.get())));
        // 默认敌视一切非本模组生物（优先级 4：低于上面的玩家目标与原版的村民/铁傀儡目标，
        // 高于原版的乌龟目标，不改变任何既有目标的相对次序）。
        this.targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return (!(target instanceof Player player) || player.isHolding(Spd.GRUDGE_CONDENSATE.get()))
                && super.canAttack(target);
    }

    public static boolean checkSpawnRules(
            EntityType<MoldZombieEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        // 自然刷怪只落在感染地形上，感染地形内忽略亮度；刷怪蛋与命令生成沿用原版规则。
        return SpdSpawnRules.monsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide
                && this.tickCount % HYSTERIA_REFRESH_INTERVAL_TICKS == 0
                && this.onGround()
                && this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).is(INFECTIOUS_BLOCKS)) {
            this.addEffect(new MobEffectInstance(Spd.HYSTERIA, HYSTERIA_DURATION_TICKS));
            SpdAdvancements.awardNearby(
                    this.level(),
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    16.0D,
                    SpdAdvancements.HYSTERIA_WITNESS);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (!state.isMoving()) {
                state.setAndContinue(IDLE);
                return PlayState.CONTINUE;
            }

            state.setAndContinue(this.isAggressive() ? RUN : WALK);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }
}
