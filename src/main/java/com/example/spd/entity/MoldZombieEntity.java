package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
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
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MoldZombieEntity extends Zombie implements GeoEntity {
    private static final int HYSTERIA_DURATION_TICKS = 5 * 60 * 20;
    private static final int HYSTERIA_REFRESH_INTERVAL_TICKS = 20;
    private static final TagKey<Block> INFECTIOUS_BLOCKS = BlockTags.create(
            new ResourceLocation(Spd.MOD_ID, "infectious_blocks"));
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
        // 以前只允许"站在感染方块上"才刷，而 spd:infectious_blocks 里只有怨祠砖 —— 等于这只怪
        // 永远刷不出来。现在按普通地面怪刷，感染地形上再额外无视亮度（见 SpdSpawnRules）。
        return SpdSpawnRules.monsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide
                && this.tickCount % HYSTERIA_REFRESH_INTERVAL_TICKS == 0
                && this.onGround()
                && this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).is(INFECTIOUS_BLOCKS)) {
            this.addEffect(new MobEffectInstance(Spd.HYSTERIA.get(), HYSTERIA_DURATION_TICKS));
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
