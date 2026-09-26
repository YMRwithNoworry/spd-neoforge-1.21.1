package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.effect.MindErosionEffect;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * 怨骸末影·觉醒态：设计稿 §6.2 的 Boss 形态。
 *
 * <p>与基础形态的差别：体型 1.5 倍、生命 150、攻击更高；处决斩升级为「怨恨收割」（格挡可以减免，
 * 否则 20 点无视护甲的魔法伤害）；并常驻一个半径 8 格的「怨恨领域」，领域内玩家无法使用末影珍珠
 * 与紫颂果等传送道具（由 {@code ThirstGameplayEvents} 统一拦截）。</p>
 *
 * <p><b>已知偏差</b>：设计稿要求「翅膀完全展开并持续飞行」，但用户提供的三个动画片段只有
 * {@code idle}/{@code walk}/{@code roar}，没有展翅动画，因此觉醒态只放大体型而未实现真正的飞行 AI。</p>
 */
public class AwakenedGrievewraithEntity extends GrievewraithEntity {

    public static final double AWAKENED_MAX_HEALTH = 150.0D;
    public static final double AWAKENED_ATTACK_DAMAGE = 12.0D;
    /** 怨恨领域半径。 */
    public static final double FIELD_RADIUS = 8.0D;
    /** 怨恨收割的伤害。 */
    private static final float REAP_DAMAGE = 20.0F;
    /** 成功格挡怨恨收割后的减伤伤害。 */
    private static final float REAP_BLOCKED_DAMAGE = 6.0F;
    /** 体型倍数。 */
    private static final float AWAKENED_SCALE = 1.5F;

    /** 飞行：目标眼部高度之上悬停多少格。压低一点，既更像“罩在你头上”，也保证够得着目标。 */
    private static final double HOVER_ABOVE_EYES = 1.5D;
    /** 高度修正的比例系数（调高让它升降更跟手）。 */
    private static final double HOVER_LIFT = 0.12D;
    /** 垂直速度上限（格/tick）。 */
    private static final double MAX_VERTICAL_SPEED = 0.18D;
    /** 飞行时的最大水平速度（格/tick），约 5.6 格/秒。 */
    private static final double FLY_SPEED = 0.28D;
    /** 接近目标时的减速系数：越近越慢，避免贴脸抖动。 */
    private static final double APPROACH_GAIN = 0.18D;
    /** 水平距离小于该值就停止推进、原地悬停开打。 */
    private static final double STOP_DISTANCE = 2.5D;

    /**
     * 飞行状态。
     *
     * <p>必须走同步数据：动画是在<b>客户端</b>选的，服务端字段客户端看不到，否则展翅/振翅永远不会播。</p>
     */
    private static final EntityDataAccessor<Boolean> DATA_FLYING =
            SynchedEntityData.defineId(AwakenedGrievewraithEntity.class, EntityDataSerializers.BOOLEAN);

    public AwakenedGrievewraithEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, AWAKENED_MAX_HEALTH)
                .add(Attributes.ARMOR, GrievewraithEntity.ARMOR)
                .add(Attributes.ATTACK_DAMAGE, AWAKENED_ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, GrievewraithEntity.MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, GrievewraithEntity.FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, GrievewraithEntity.KNOCKBACK_RESISTANCE)
                .add(Attributes.ENTITY_INTERACTION_RANGE, GrievewraithEntity.INTERACTION_RANGE);
    }

    /**
     * 体型 1.5 倍。
     *
     * <p>{@code LivingEntity.getDimensions(Pose)} 是 final 且内部就是
     * {@code getDefaultDimensions(pose).scale(getScale())}，而 GeckoLib 渲染时同样乘这个值，
     * 所以覆写这一处即可同时放大碰撞箱、视高与模型；渲染器里不要再叠一次缩放。</p>
     */
    @Override
    public float getScale() {
        return AWAKENED_SCALE;
    }

    /** 觉醒态用基础贴图，不参与陆地变种分配。 */
    @Override
    protected int defaultLandVariant() {
        return VARIANT_DEFAULT;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        updateFlight();
        syncGrudgeField();
        updateBossPhases();
        if (this.tickCount % 10 != 0) {
            return;
        }
        // 怨恨领域：一圈血色粒子，提示“这里不能传送”。
        if (this.level() instanceof ServerLevel server) {
            for (int i = 0; i < 12; i++) {
                double angle = (Math.PI * 2.0D / 12.0D) * i + this.tickCount * 0.05D;
                double x = this.getX() + Math.cos(angle) * FIELD_RADIUS;
                double z = this.getZ() + Math.sin(angle) * FIELD_RADIUS;
                server.sendParticles(ParticleTypes.DUST_PLUME, x, this.getY() + 0.3D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    /**
     * 觉醒态的「怨恨领域」：只要有活着的目标就维持领域特效，目标消失就收起来。
     *
     * <p>领域本身是一个<b>常驻</b>的 Photon2 演出（地面裂纹 / 悬浮微尘 / 边缘薄环 / 屏幕边缘压暗），
     * 由客户端播放、服务端只在开始与结束各广播一次，不占每 tick 的网络与 CPU。
     * 原来这里每 10 tick 自己发一圈原版粒子，现在换成真正的领域演出，粒子环保留作为低配回退。</p>
     */
    private void syncGrudgeField() {
        LivingEntity target = this.getTarget();
        boolean wantsField = target != null && target.isAlive();
        if (wantsField == this.hasGrudgeField) {
            return;
        }
        this.hasGrudgeField = wantsField;
        if (wantsField) {
            com.example.spd.vfx.SpdVfxTriggers.cast(
                    this, com.example.spd.vfx.SpdVfxTriggers.HATRED_FIELD, 1.0F);
        } else {
            com.example.spd.vfx.SpdVfxTriggers.stop(
                    this, com.example.spd.vfx.SpdVfxTriggers.HATRED_FIELD);
        }
    }

    /** 怨恨领域当前是否已经展开（避免每 tick 重复广播开始/结束）。 */
    private boolean hasGrudgeField;

    /** 已经播报到第几个阶段（0 = 还没进阶段），避免同一个阶段反复播。 */
    private int bossPhase;
    /** 血肉重构的冷却（tick）。30 秒一次，免得它被打成筛子时每两下就重构一次。 */
    private int reconstructionCooldown;

    /**
     * 觉醒态的 Boss 阶段演出。
     *
     * <p>世界级 Boss 需要有「打到某个血线，它换了一种打法」的节奏感，而不只是血条变短：</p>
     * <ul>
     *   <li>血量 ≤ 60%：进入第二阶段，放「黑色日蚀」——环境压暗 + 巨大黑球 + 扩散黑环。</li>
     *   <li>血量 ≤ 30%：进入第三阶段，放「感染神经网络」——把整个场景罩进一张黑色神经网。</li>
     *   <li>阶段推进期间挨打：交替放「血肉重构」，让玩家看到「它的身体自己长回来了」。</li>
     * </ul>
     *
     * <p>三个技能都是常驻/长演出，服务端只在血线跨越的那一帧广播一次。</p>
     */
    private void updateBossPhases() {
        if (reconstructionCooldown > 0) {
            reconstructionCooldown--;
        }
        float ratio = this.getHealth() / this.getMaxHealth();
        int wanted = ratio <= 0.30F ? 2 : ratio <= 0.60F ? 1 : 0;
        if (wanted > bossPhase) {
            bossPhase = wanted;
            if (wanted == 1) {
                com.example.spd.vfx.SpdVfxTriggers.cast(this, com.example.spd.vfx.SpdVfxTriggers.BLACK_ECLIPSE, 1.0F);
            } else {
                com.example.spd.vfx.SpdVfxTriggers.cast(this, com.example.spd.vfx.SpdVfxTriggers.NEURAL_NETWORK, 1.15F);
            }
            playWraithSound(SoundEvents.ENDER_DRAGON_GROWL, 1.2F, 0.5F);
        }
    }

    /**
     * 挨了重击之后的再生演出。
     *
     * <p>感染生物与普通生物的区别就在这里：普通生物受伤只是掉血，感染生物是<b>身体重构</b>。
     * 所以这里不改任何血量数值（保持服务端权威的既有伤害/回复逻辑），只补一次视觉事件。</p>
     */
    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && amount >= 6.0F && reconstructionCooldown <= 0) {
            reconstructionCooldown = RECONSTRUCTION_COOLDOWN_TICKS;
            com.example.spd.vfx.SpdVfxTriggers.cast(
                    this, com.example.spd.vfx.SpdVfxTriggers.FLESH_RECONSTRUCTION, 1.0F);
        }
        return hurt;
    }

    /** 血肉重构的冷却：30 秒。 */
    private static final int RECONSTRUCTION_COOLDOWN_TICKS = 600;

    /**
     * 持续飞行：有目标时取消重力，把自己缓慢拉到目标眼部上方约两格处悬停，并借由地面寻路滑翔接近；
     * 失去目标（或正在俯冲）就恢复重力落回地面。
     *
     * <p><b>已知简化</b>：这不是完整的三维飞行寻路（那需要替换 {@code MoveControl} + 飞行导航），
     * 而是“悬停 + 滑翔接近”。俯冲期间主动让位，避免两套垂直速度互相打架。</p>
     */
    private void updateFlight() {
        LivingEntity target = this.getTarget();
        boolean wantsToFly = target != null && target.isAlive();
        setFlying(wantsToFly);
        this.setNoGravity(wantsToFly);
        if (!wantsToFly || this.isDiving()) {
            return;
        }
        // 高度：拉到目标眼部上方 HOVER_ABOVE_EYES 格处悬停。
        double wanted = target.getEyeY() + HOVER_ABOVE_EYES;
        double dy = Mth.clamp((wanted - this.getY()) * HOVER_LIFT, -MAX_VERTICAL_SPEED, MAX_VERTICAL_SPEED);
        // 水平：**主动**朝目标飞。原来只靠地面寻路推动，而地面寻路在取消了重力的空中生物身上推不动，
        // 于是它只会原地悬停——既显得呆，动画也会因为“没在移动”而退回静态姿势。
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > STOP_DISTANCE) {
            double speed = Math.min(FLY_SPEED, distance * APPROACH_GAIN);
            this.setDeltaMovement(dx / distance * speed, dy, dz / distance * speed);
        } else {
            // 已经贴上目标：只维持高度，原地悬停开打。
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x, dy, motion.z);
        }
        // 飞行时不让地面寻路参与，免得和上面的直接速度互相打架。
        this.getNavigation().stop();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FLYING, false);
    }

    private void setFlying(boolean value) {
        this.entityData.set(DATA_FLYING, value);
    }

    public boolean isFlying() {
        return this.entityData.get(DATA_FLYING);
    }

    /**
     * 飞行期间**一律循环振翅**。
     *
     * <p>原来写的是 {@code state.isMoving() ? WING_FLAP : WING_SPREAD}，而 {@code WING_SPREAD} 是
     * “播一次然后定格在最后一帧”的动画：悬停/静止滑翔时 {@code isMoving()} 为 false，模型就定格成
     * 一个静态姿势——看起来正是「飞在天上却没有动画」。这里不再依赖 {@code isMoving()}：只要在飞就
     * 一直循环振翅，任何飞行状态下都有动画。（展翅定格仍保留给地面俯冲。）</p>
     */
    @Override
    protected RawAnimation selectAnimation(AnimationState<GrievewraithEntity> state) {
        if (isFlying()) {
            return WING_FLAP;
        }
        return super.selectAnimation(state);
    }

    /** 处决斩升级为怨恨收割。 */
    @Override
    public void performExecute(LivingEntity target) {
        if (target instanceof ServerPlayer serverPlayer) {
            SpdAdvancements.award(serverPlayer, SpdAdvancements.EXECUTED);
        }
        var behind = target.position().subtract(target.getLookAngle().scale(1.5D));
        if (this.randomTeleport(behind.x, behind.y, behind.z, true)) {
            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }
        playWraithSound(SoundEvents.ENDERMAN_SCREAM, 1.2F, 0.5F);
        // 觉醒态的收割 = Boss 级远程演出：背后触手展开 → 锁定 → 齐射 → 命中。
        // 服务端只负责广播，命中判定仍由下面的 damage 决定。
        com.example.spd.vfx.SpdVfxTriggers.cast(
                this, com.example.spd.vfx.SpdVfxTriggers.INFECTION_SPEARS, 1.15F, target.position().add(0.0, target.getBbHeight() * 0.5, 0.0));
        // 格挡可以减免，否则吃满无视护甲的魔法伤害。
        float damage = target.isBlocking() ? REAP_BLOCKED_DAMAGE : REAP_DAMAGE;
        target.hurt(this.damageSources().indirectMagic(this, this), damage);
        target.addEffect(new MobEffectInstance(
                Spd.MIND_EROSION, MindErosionEffect.DURATION_TICKS, 1, false, true, true));
    }

    /**
     * 玩家是否处在任意一只觉醒态的怨恨领域内（供道具使用拦截调用）。
     */
    public static boolean isInsideAnyField(Player player) {
        return !player.level()
                .getEntitiesOfClass(
                        AwakenedGrievewraithEntity.class,
                        player.getBoundingBox().inflate(FIELD_RADIUS),
                        wraith -> wraith.isAlive())
                .isEmpty();
    }
}
