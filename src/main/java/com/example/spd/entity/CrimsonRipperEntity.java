package com.example.spd.entity;

import com.example.spd.entity.ai.SpdPreyTargetGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 赤臂裂口者：长臂的怨林猎食者。
 *
 * <p>近距离会挥动长臂猛击，额外 1 点攻击击退属性让它能把目标拍飞约 5 格；
 * 远距离则会喷吐粘液，粘液命中造成 2 点伤害，并附加缓慢 II、虚弱 II、中毒 I，
 * 另有 30% 概率附加 30 秒黑暗 I。</p>
 */
public final class CrimsonRipperEntity extends Monster implements GeoEntity, RangedAttackMob {

    /** 进入这个距离后不再喷吐，交给近战。 */
    private static final double MELEE_RANGE = 4.0D;
    private static final double MELEE_RANGE_SQR = MELEE_RANGE * MELEE_RANGE;

    private static final float SPIT_SPEED = 1.6F;
    private static final float SPIT_INACCURACY = 4.0F;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation SPIT = RawAnimation.begin().thenPlay("spit");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public CrimsonRipperEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 25.0D)
                .add(Attributes.ATTACK_DAMAGE, 13.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.30D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                // 原版 Mob#doHurtTarget 会把该值乘 0.5 后作为击退强度；
                // 1.0 对应约 5 格的平坦地面击飞距离。
                .add(Attributes.ATTACK_KNOCKBACK, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        // 优先远距离喷吐；目标靠近到 MELEE_RANGE 内时这个目标自行退出，让位给近战。
        this.goalSelector.addGoal(3, new RangedSpitGoal(this));
        this.goalSelector.addGoal(4, new CloseMeleeGoal(this));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        // 与模组其它生物一致：也会主动猎杀非 spd 命名空间的生物。
        this.targetSelector.addGoal(4, new SpdPreyTargetGoal(this));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            // 由服务端触发 GeckoLib 的一次性攻击动画，客户端会自动收到触发包。
            this.triggerAnim("main", "attack");
        }
        return hit;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (this.level().isClientSide) {
            return;
        }

        CrimsonSpitEntity spit = new CrimsonSpitEntity(this.level(), this);
        double dx = target.getX() - this.getX();
        // 瞄准目标碰撞箱中心，而不是眼睛：赤臂裂口者比玩家高得多，按眼位瞄准再叠加抬升
        // 会让喷吐在常见交战距离全部从目标头顶飞过。
        double targetY = target.getY() + target.getBbHeight() * 0.5D;
        double dy = targetY - spit.getY();
        double dz = target.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        // 速度 1.6、重力 0.03 的抛射物在 4～16 格距离约需 0.1×水平距离的抬升量。
        spit.shoot(dx, dy + horizontal * 0.1D, dz, SPIT_SPEED, SPIT_INACCURACY);
        this.level().addFreshEntity(spit);
        this.playSound(SoundEvents.LLAMA_SPIT, 1.0F, 1.0F);
        this.triggerAnim("main", "spit");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CrimsonRipperEntity> controller = new AnimationController<>(
                this,
                "main",
                4,
                state -> {
                    // 静止时待机，移动时切换到行走动画；攻击/喷吐通过 triggerAnim 覆盖播放一次后自动回到这里。
                    state.setAndContinue(state.isMoving() ? WALK : IDLE);
                    return PlayState.CONTINUE;
                });
        controller.triggerableAnim("attack", ATTACK);
        controller.triggerableAnim("spit", SPIT);
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    public static boolean checkSpawnRules(
            EntityType<CrimsonRipperEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return SpdSpawnRules.monsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    /** 远距离喷吐：目标深入 {@link #MELEE_RANGE} 内后停止，让位给近战。 */
    private static final class RangedSpitGoal extends RangedAttackGoal {
        private final CrimsonRipperEntity ripper;

        private RangedSpitGoal(CrimsonRipperEntity ripper) {
            super(ripper, 1.0D, 30, 16.0F);
            this.ripper = ripper;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.ripper.getTarget();
            return target != null && target.isAlive() && this.ripper.distanceToSqr(target) > MELEE_RANGE_SQR && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.ripper.getTarget();
            return target != null
                    && target.isAlive()
                    && this.ripper.distanceToSqr(target) > MELEE_RANGE_SQR
                    && super.canContinueToUse();
        }
    }

    /** 近距离近战：目标进入 {@link #MELEE_RANGE} 后接管，远距离时退出让位给喷吐。 */
    private static final class CloseMeleeGoal extends MeleeAttackGoal {
        private final CrimsonRipperEntity ripper;

        private CloseMeleeGoal(CrimsonRipperEntity ripper) {
            super(ripper, 1.15D, true);
            this.ripper = ripper;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.ripper.getTarget();
            return target != null && target.isAlive() && this.ripper.distanceToSqr(target) <= MELEE_RANGE_SQR && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.ripper.getTarget();
            return target != null
                    && target.isAlive()
                    && this.ripper.distanceToSqr(target) <= MELEE_RANGE_SQR
                    && super.canContinueToUse();
        }
    }
    @Override
    protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions dimensions) {
        return 3.4F;
    }
}
