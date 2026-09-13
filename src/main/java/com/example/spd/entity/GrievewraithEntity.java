package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.effect.BleedEffect;
import com.example.spd.effect.GrudgeGazeEffect;
import com.example.spd.effect.MindErosionEffect;
import com.example.spd.sound.SpdSounds;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 怨骸末影：被液态金属与怨恨吞掉的末影人。
 *
 * <p>核心机制是把原版「不要看它」反转成「不要让它看你」：</p>
 * <ul>
 *   <li>{@link GazeGoal 怨恨凝视}：持续锁定目标 2 秒后开始累积「怨念侵蚀」，5 秒后瞬移到目标背后
 *       发动处决斩（{@link MindErosionEffect 心智侵蚀}）。格挡、断视线或反击都会打断锁定。</li>
 *   <li>{@link BlinkGoal 怨恨闪现}：12 格内的瞬移，优先落在目标背后或侧方；原地留下怨渍块，
 *       落点放出一圈击退冲击波。</li>
 *   <li>三阶段近战轮换在 {@link #doHurtTarget} 里实现：镰刃横斩（8 点 + 流血）与怨恨突刺
 *       （6 点，用魔法伤害绕过盾牌）交替。</li>
 *   <li>{@link DiveGoal 怨恨俯冲}：从高处滑翔突进，落地造成范围伤害并生成怨渍块。</li>
 *   <li>{@link CollectRemainsGoal 怨恨拾骨}：捡拾怨凝粒 / 怨绒 / 骨头，最多叠 3 层，每层 +2 攻击或 +6 生命。</li>
 * </ul>
 *
 * <p>变种由同步的 {@code variant} 值区分（0 默认 / 1 溺怨 / 2 烬怨 / 3 藤怨），只有贴图与少量行为不同；
 * 贴图选择在 {@code GrievewraithRenderer} 里完成。觉醒态（Boss）是 {@link AwakenedGrievewraithEntity}。</p>
 */
public class GrievewraithEntity extends Monster implements GeoEntity {

    // ---------- 变种 ----------

    public static final int VARIANT_DEFAULT = 0;
    public static final int VARIANT_DROWNED = 1;
    public static final int VARIANT_ASHEN = 2;
    public static final int VARIANT_VINERIDDEN = 3;
    public static final int VARIANT_COUNT = 4;

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(GrievewraithEntity.class, EntityDataSerializers.INT);

    private static final String NBT_VARIANT = "SpdVariant";
    private static final String NBT_BONE_STACKS = "SpdBoneStacks";
    private static final String NBT_GAZE_TICKS = "SpdGazeTicks";

    // ---------- 数值（设计稿第四节） ----------

    public static final double MAX_HEALTH = 60.0D;
    public static final double ARMOR = 6.0D;
    public static final double ATTACK_DAMAGE = 8.0D;
    public static final double MOVEMENT_SPEED = 0.35D;
    public static final double FOLLOW_RANGE = 24.0D;
    public static final double KNOCKBACK_RESISTANCE = 0.5D;
    /** 设计稿要求 3.5 格攻击距离（原版实体交互距离默认 3.0）。 */
    public static final double INTERACTION_RANGE = 3.5D;

    /** 镰刃横斩 / 怨恨突刺的伤害。 */
    private static final float SLASH_DAMAGE = 8.0F;
    private static final float THRUST_DAMAGE = 6.0F;
    /** 处决闪现的伤害。 */
    private static final float EXECUTE_DAMAGE = 14.0F;
    /** 俯冲斩的伤害与落地震波。 */
    private static final float DIVE_DAMAGE = 10.0F;
    private static final float DIVE_SHOCKWAVE_DAMAGE = 4.0F;
    private static final double DIVE_SHOCKWAVE_RADIUS = 3.0D;

    /** 火焰伤害加成（液态金属导热）。 */
    private static final float FIRE_DAMAGE_MULTIPLIER = 1.5F;
    /** 被「净水」庇护的玩家造成的伤害翻倍。 */
    private static final float PURIFIED_DAMAGE_MULTIPLIER = 2.0F;

    /** 阳光直射每秒扣血（怨恨厌恶光明）。 */
    private static final float SUNLIGHT_DAMAGE = 2.0F;
    private static final int SUNLIGHT_CHECK_INTERVAL = 20;

    /** 闪现：范围与冷却（设计稿 3.2）。 */
    private static final double BLINK_RANGE = 12.0D;
    private static final int BLINK_COOLDOWN_TICKS = 10;
    private static final double BLINK_SHOCKWAVE_RADIUS = 3.0D;

    /**
     * 凝视：锁定到该 tick 数时<b>同时</b>触发「怨念侵蚀」（屏幕血红扭曲）与处决闪现。
     *
     * <p>按用户要求把侵蚀门槛从设计稿的 2 秒改到 5 秒，处决仍是 5 秒，因此两者同时发生；
     * 原先“先扭曲警告、5 秒后处决”的两段节奏不再存在。</p>
     */
    private static final int GAZE_EROSION_TICKS = 5 * 20;
    private static final int GAZE_EXECUTE_TICKS = 5 * 20;

    /** 拾骨：最多 3 层。 */
    private static final int MAX_BONE_STACKS = 3;
    private static final float BONE_HEAL = 6.0F;

    /**
     * 原版 {@code Mob.getAttackBoundingBox} 用固定常量 {@code DEFAULT_ATTACK_REACH}（= √2.04 − 0.6 ≈ 0.83）
     * 膨胀碰撞箱，等价于“中心到中心约 1.43 格”的攻击距离。设计稿要求怨骸末影的镰刀有 3.5 格，
     * 所以 {@link #getAttackBoundingBox()} 改用 {@code ENTITY_INTERACTION_RANGE} 属性，
     * 并按原版同样的换算扣掉双方半宽之和（0.3 + 0.3）。
     */
    private static final double HALF_WIDTH_SUM = 0.6D;

    /**
     * 眼睛在模型空间中的位置，由模型几何量得（不是猜的）：
     * 头骨 cube 2 的 y 为 48～56 单位、前表面 z = −11 单位，即眼睛约在原点上方 3.25 格、身前 0.66 格处。
     */
    private static final double EYE_HEIGHT = 3.25D;
    private static final double EYE_FORWARD = 0.66D;
    private static final double EYE_SPACING = 0.16D;
    /** 眼窝里那两团“恨火”的颜色（暗红）。 */
    private static final Vector3f HATEFIRE_COLOR = new Vector3f(0.85F, 0.08F, 0.10F);
    private static final float GAZE_GLOW_SCALE = 1.2F;
    private static final float IDLE_GLOW_SCALE = 0.7F;

    /** 是否正在凝视锁定（只需服务端：眼睛的“恨火”用服务端粒子表现）。 */
    private boolean gazing;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("roar");
    /** 展翅：一次性播完并停在最后一帧（对应动画文件里的 {@code hold_on_last_frame}）。 */
    protected static final RawAnimation WING_SPREAD = RawAnimation.begin().thenPlayAndHold("wing_spread");
    /** 振翅：循环播放，飞行移动时使用。 */
    protected static final RawAnimation WING_FLAP = RawAnimation.begin().thenLoop("wing_flap");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 凝视锁定累计 tick。 */
    private int gazeTicks;
    /** 已嵌入骨架的残骸层数。 */
    private int boneStacks;
    /** 下一次可以闪现的 tick。 */
    private int blinkReadyTick;
    /** 处决 / 俯冲期间播放 roar 的剩余 tick。 */
    private int roarTicks;
    /** 是否正在俯冲。 */
    private boolean diving;

    public GrievewraithEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE)
                .add(Attributes.ENTITY_INTERACTION_RANGE, INTERACTION_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, VARIANT_DEFAULT);
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(DATA_VARIANT, Mth.clamp(variant, 0, VARIANT_COUNT - 1));
    }

    /** 把变种按生成位置分配：水中 → 溺怨，恶地/沙漠 → 烬怨，其余感染群系 → 藤怨，都不是 → 默认。 */
    public void assignVariantForSpawn(ServerLevelAccessor level, BlockPos pos) {
        if (!level.getFluidState(pos).isEmpty()) {
            setVariant(VARIANT_DROWNED);
            return;
        }
        var biome = level.getBiome(pos);
        if (biome.is(net.minecraft.world.level.biome.Biomes.DESERT)
                || biome.is(net.minecraft.tags.BiomeTags.IS_BADLANDS)) {
            setVariant(VARIANT_ASHEN);
            return;
        }
        setVariant(defaultLandVariant());
    }

    /** 陆地感染群系的默认变种（觉醒态等子类可覆写）。 */
    protected int defaultLandVariant() {
        return VARIANT_VINERIDDEN;
    }

    public int getBoneStacks() {
        return this.boneStacks;
    }

    // ---------- 目标与行为 ----------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new GazeGoal(this));
        this.goalSelector.addGoal(3, new BlinkGoal(this));
        this.goalSelector.addGoal(3, new DiveGoal(this));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(5, new CollectRemainsGoal(this));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0D, 60));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            spawnAmbientParticles();
            return;
        }
        if (this.roarTicks > 0) {
            this.roarTicks--;
        }
        spawnEyeGlow();
        // 怨恨厌恶光明：白天暴露在阳光下持续掉血。
        if (this.tickCount % SUNLIGHT_CHECK_INTERVAL == 0 && isInDirectSunlight()) {
            this.hurt(this.damageSources().magic(), SUNLIGHT_DAMAGE);
        }
        applyVariantTraits();
    }

    /** 变种专属的持续行为。 */
    private void applyVariantTraits() {
        switch (getVariant()) {
            case VARIANT_DROWNED -> {
                // 水遁：在水里缓慢自愈，离水后持续缺血。
                if (this.isInWater()) {
                    if (this.tickCount % 40 == 0 && this.getHealth() < this.getMaxHealth()) {
                        this.heal(2.0F);
                    }
                } else if (this.tickCount % 20 == 0) {
                    this.hurt(this.damageSources().dryOut(), 1.0F);
                }
            }
            case VARIANT_ASHEN -> {
                // 免疫火焰由 isInvulnerableTo 处理；这里补落地引燃交给 DiveGoal。
            }
            default -> {
            }
        }
    }

    private boolean isInDirectSunlight() {
        BlockPos eyePos = BlockPos.containing(this.getX(), this.getEyeY(), this.getZ());
        return this.level().isDay()
                && this.level().canSeeSky(eyePos)
                && !this.level().isRainingAt(eyePos)
                && !this.isInWaterRainOrBubble()
                && this.level().getBrightness(net.minecraft.world.level.LightLayer.SKY, eyePos) >= 14;
    }

    private void spawnAmbientParticles() {
        if (this.random.nextInt(4) != 0) {
            return;
        }
        double x = this.getX() + (this.random.nextDouble() - 0.5D) * 0.8D;
        double y = this.getY() + this.random.nextDouble() * this.getBbHeight();
        double z = this.getZ() + (this.random.nextDouble() - 0.5D) * 0.8D;
        // 血红色烟雾 + 黑色液金滴落，替代原版末影人的紫色粒子。
        this.level().addParticle(ParticleTypes.DUST_PLUME, x, y, z, 0.0D, -0.02D, 0.0D);
        this.level().addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR, x, y, z, 0.0D, -0.03D, 0.0D);
    }

    // ---------- 攻击 ----------

    @Override
    public boolean doHurtTarget(Entity target) {
        // 三阶段轮换：偶数次横斩（附加流血），奇数次突刺（魔法伤害绕过盾牌）。
        boolean slashing = this.tickCount % 2 == 0;
        boolean hit;
        if (slashing) {
            hit = super.doHurtTarget(target);
            if (hit && target instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(
                        Spd.BLEED, BleedEffect.DURATION_TICKS, 0, false, true, true));
            }
        } else {
            hit = target.hurt(this.damageSources().indirectMagic(this, this), THRUST_DAMAGE);
            // 突刺带 3 格前冲。
            Vec3 forward = this.getLookAngle().scale(0.6D);
            this.push(forward.x, 0.1D, forward.z);
        }
        return hit;
    }

    /** 处决闪现：瞬移到目标背后并造成高额伤害 + 心智侵蚀。 */
    public void performExecute(LivingEntity target) {
        Vec3 behind = behindPosition(target);
        if (this.randomTeleport(behind.x, behind.y, behind.z, true)) {
            this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }
        this.roarTicks = 30;
        target.hurt(this.damageSources().mobAttack(this), EXECUTE_DAMAGE);
        target.addEffect(new MobEffectInstance(
                Spd.MIND_EROSION, MindErosionEffect.DURATION_TICKS, 0, false, true, true));
        playWraithSound(SoundEvents.ENDERMAN_SCREAM, 1.0F, 0.6F);
    }

    /** 目标背后（含侧向偏移）的位置，用于处决与闪现落点。 */
    private Vec3 behindPosition(LivingEntity target) {
        Vec3 look = target.getLookAngle();
        double angle = (this.random.nextBoolean() ? 1.0D : -1.0D) * (Math.PI / 4.0D);
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        double dx = -look.x * cos - -look.z * sin;
        double dz = -look.x * sin + -look.z * cos;
        return new Vec3(target.getX() + dx * 1.5D, target.getY(), target.getZ() + dz * 1.5D);
    }

    public void playWraithSound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), event, SoundSource.HOSTILE, volume, pitch);
    }

    public boolean isGazing() {
        return this.gazing;
    }

    /**
     * 在两只眼睛的位置喷出暗红的“恨火”粒子：凝视锁定时又亮又密，平时只是缓慢的余烬。
     *
     * <p>位置是按模型几何算的（见 {@link #EYE_HEIGHT} 等常量），沿实体朝向旋转；左右对称所以垂直方向的
     * 符号不影响结果。</p>
     */
    private void spawnEyeGlow() {
        if (!(this.level() instanceof ServerLevel server)) {
            return;
        }
        int interval = this.gazing ? 3 : 10;
        if (this.tickCount % interval != 0) {
            return;
        }
        DustParticleOptions dust =
                new DustParticleOptions(HATEFIRE_COLOR, this.gazing ? GAZE_GLOW_SCALE : IDLE_GLOW_SCALE);
        double yaw = this.getYRot() * (Math.PI / 180.0D);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);
        double baseX = this.getX() + forwardX * EYE_FORWARD;
        double baseY = this.getY() + EYE_HEIGHT;
        double baseZ = this.getZ() + forwardZ * EYE_FORWARD;
        for (int side = -1; side <= 1; side += 2) {
            server.sendParticles(
                    dust,
                    baseX + rightX * EYE_SPACING * side,
                    baseY,
                    baseZ + rightZ * EYE_SPACING * side,
                    1,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D);
        }
    }

    /**
     * 攻击判定箱：改用 {@code ENTITY_INTERACTION_RANGE} 属性膨胀，让设计稿的 3.5 格攻击距离真正生效
     * （原版固定常量只有约 1.43 格，见 {@link #HALF_WIDTH_SUM} 的说明）。
     */
    @Override
    protected AABB getAttackBoundingBox() {
        double reach = Math.max(
                0.0D, this.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE)
                        - HALF_WIDTH_SUM);
        return this.getBoundingBox().inflate(reach, 0.0D, reach);
    }

    /** 待机音效：骨骼摩擦 + 液金滴落（用户提供的 4 段自定义音频之一）。 */
    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return SpdSounds.GRIEVEWRAITH_IDLE.get();
    }

    /** 死亡音效：骨架崩解 + 释然叹息。 */
    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return SpdSounds.GRIEVEWRAITH_DEATH.get();
    }

    public void setDiving(boolean diving) {
        this.diving = diving;
    }

    public boolean isDiving() {
        return this.diving;
    }

    /** 俯冲落地：范围伤害 + 生成怨渍块（烬怨变种额外引燃）。 */
    public void onDiveLanded(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel server)) {
            return;
        }
        target.hurt(this.damageSources().mobAttack(this), DIVE_DAMAGE);
        AABB area = this.getBoundingBox().inflate(DIVE_SHOCKWAVE_RADIUS);
        for (LivingEntity living : server.getEntitiesOfClass(
                LivingEntity.class, area, candidate -> candidate != this && candidate.isAlive())) {
            living.hurt(this.damageSources().mobAttack(this), DIVE_SHOCKWAVE_DAMAGE);
        }
        server.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.2D, this.getZ(), 8, 1.0D, 0.2D, 1.0D, 0.05D);
        depositStigma(3 + this.random.nextInt(2));
        if (getVariant() == VARIANT_ASHEN) {
            BlockPos center = this.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 1, 3))) {
                if (this.level().isEmptyBlock(pos) && this.level().getBlockState(pos.below()).isSolidRender(this.level(), pos.below())) {
                    this.level().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
                }
            }
        }
    }

    /** 在自身周围散落怨渍块（闪现残留与俯冲落地共用）。 */
    public void depositStigma(int count) {
        for (int i = 0; i < count; i++) {
            BlockPos pos = this.blockPosition().offset(
                    this.random.nextInt(5) - 2, 0, this.random.nextInt(5) - 2);
            BlockPos ground = findGroundBelow(pos);
            if (ground == null) {
                continue;
            }
            var state = this.level().getBlockState(ground);
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                continue;
            }
            this.level().setBlockAndUpdate(ground.above(), Spd.GRUDGE_STIGMA.get().defaultBlockState());
        }
    }

    private BlockPos findGroundBelow(BlockPos start) {
        BlockPos.MutableBlockPos cursor = start.mutable();
        for (int i = 0; i < 4; i++) {
            if (!this.level().isEmptyBlock(cursor)) {
                return cursor.immutable();
            }
            cursor.move(net.minecraft.core.Direction.DOWN);
        }
        return null;
    }

    /** 拾骨成功：交替提升攻击力或恢复生命。 */
    public void onCollectRemains() {
        if (this.boneStacks < MAX_BONE_STACKS) {
            this.boneStacks++;
            var attack = this.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attack != null) {
                attack.setBaseValue(attack.getBaseValue() + 2.0D);
            }
        }
        this.heal(BONE_HEAL);
        playWraithSound(SoundEvents.BONE_BLOCK_BREAK, 0.8F, 0.7F);
    }

    // ---------- 抗性与弱点 ----------

    /** 免疫跌落（翅膀缓冲）、免疫中毒与流血。 */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        var type = effect.getEffect();
        if (type.is(Spd.BLEED) || type.is(MobEffects.POISON)) {
            return false;
        }
        return super.canBeAffected(effect);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        // 烬怨变种免疫火焰。
        if (getVariant() == VARIANT_ASHEN && source.is(DamageTypeTags.IS_FIRE)) {
            return true;
        }
        return super.isInvulnerableTo(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float adjusted = amount;
        if (source.is(DamageTypeTags.IS_FIRE)) {
            adjusted *= FIRE_DAMAGE_MULTIPLIER;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof Player player && player.hasEffect(Spd.PURIFIED)) {
            adjusted *= PURIFIED_DAMAGE_MULTIPLIER;
        }
        // 反击会打断凝视锁定。
        this.gazeTicks = 0;
        return super.hurt(source, adjusted);
    }

    // ---------- 存档 ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_VARIANT, getVariant());
        tag.putInt(NBT_BONE_STACKS, this.boneStacks);
        tag.putInt(NBT_GAZE_TICKS, this.gazeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt(NBT_VARIANT));
        this.boneStacks = Mth.clamp(tag.getInt(NBT_BONE_STACKS), 0, MAX_BONE_STACKS);
        this.gazeTicks = tag.getInt(NBT_GAZE_TICKS);
    }

    // ---------- 生成 ----------

    public static boolean checkSpawnRules(
            EntityType<? extends GrievewraithEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        // 设计稿：感染群系、亮度 ≤ 7、Y ≤ 40。
        if (pos.getY() > 40 || level.getRawBrightness(pos, 0) > 7) {
            return false;
        }
        return Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    /** 按出生位置决定变种（水里 → 溺怨，恶地/沙漠 → 烬怨，其余 → 藤怨）。 */
    @Override
    @org.jetbrains.annotations.Nullable
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty,
            MobSpawnType spawnType,
            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.SpawnGroupData spawnGroupData) {
        assignVariantForSpawn(level, this.blockPosition());
        return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
    }

    // ---------- 动画 ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            state.setAndContinue(selectAnimation(state));
            return PlayState.CONTINUE;
        }));
    }

    /**
     * 选出当前该播的动画片段。觉醒态覆写它来切换展翅/振翅。
     */
    protected RawAnimation selectAnimation(AnimationState<GrievewraithEntity> state) {
        if (this.roarTicks > 0) {
            return ROAR;
        }
        if (this.diving) {
            // 俯冲：展开萎缩的翅膀滑翔而下。
            return WING_SPREAD;
        }
        return state.isMoving() ? WALK : IDLE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    // ==================================================================
    // AI
    // ==================================================================

    /**
     * 怨恨凝视：主动锁定目标，2 秒后开始侵蚀，5 秒后处决。
     *
     * <p>打断方式：目标用盾牌格挡、失去视线、或怨骸末影受到伤害（见 {@link #hurt}）。</p>
     */
    private static final class GazeGoal extends Goal {
        private final GrievewraithEntity wraith;

        private GazeGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            // 故意不声明 Goal.Flag.LOOK。声明了就会把 MeleeAttackGoal（需要 MOVE + LOOK）永久挡在门外：
            // 凝视只要有目标就一直满足 canUse，LOOK 旗标被它长期占用，而 GoalSelector 只允许优先级更高的
            // 目标抢占旗标（见 GoalSelector#tick 的 goalCanBeReplacedForAllFlags），MeleeAttackGoal 的
            // 优先级是 4、比凝视的 2 低，于是永远无法启动——表现就是怨骸末影只会闪现/处决，从不近战。
            // 凝视是并行的被动行为，直接调 getLookControl().setLookAt 就够，不需要独占旗标。
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.wraith.getTarget();
            return target != null
                    && target.isAlive()
                    && this.wraith.distanceToSqr(target) <= FOLLOW_RANGE * FOLLOW_RANGE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            this.wraith.gazeTicks = 0;
        }

        @Override
        public void stop() {
            this.wraith.gazeTicks = 0;
            this.wraith.gazing = false;
        }

        @Override
        public void tick() {
            LivingEntity target = this.wraith.getTarget();
            if (target == null) {
                return;
            }
            this.wraith.getLookControl().setLookAt(target, 30.0F, 30.0F);
            boolean blocked = target.isBlocking();
            boolean visible = this.wraith.getSensing().hasLineOfSight(target);
            if (blocked || !visible) {
                this.wraith.gazeTicks = 0;
                // 锁定被打断：眼中的“恨火”随之暗下去。
                this.wraith.gazing = false;
                return;
            }
            this.wraith.gazeTicks++;
            // 锁定进行中：眼睛发亮（恨火粒子更密更亮）。
            this.wraith.gazing = true;
            if (this.wraith.gazeTicks == 1) {
                // 锁定开始就播放心跳/嗡鸣（音频约 7.8 秒，覆盖 5 秒锁定并在处决后余韵），
                // 提示玩家“它盯上你了”；断线/格挡会清零计时，重新锁定时会重放。
                this.wraith.playWraithSound(SpdSounds.GRIEVEWRAITH_GAZE.get(), 1.0F, 1.0F);
            }
            if (this.wraith.gazeTicks == GAZE_EROSION_TICKS
                    || (this.wraith.gazeTicks > GAZE_EROSION_TICKS
                            && this.wraith.gazeTicks % GrudgeGazeEffect.REFRESH_TICKS == 0)) {
                int amplifier = Math.min(
                        GrudgeGazeEffect.MAX_AMPLIFIER,
                        (this.wraith.gazeTicks - GAZE_EROSION_TICKS) / GAZE_EROSION_TICKS);
                target.addEffect(new MobEffectInstance(
                        Spd.GRUDGE_GAZE, GrudgeGazeEffect.REFRESH_TICKS, amplifier, false, true, true));
            }
            if (this.wraith.gazeTicks >= GAZE_EXECUTE_TICKS) {
                this.wraith.gazeTicks = 0;
                this.wraith.performExecute(target);
            }
        }
    }

    /** 怨恨闪现：目标较远时瞬移到其背后或侧方，原地留怨渍块、落点放冲击波。 */
    private static final class BlinkGoal extends Goal {
        private final GrievewraithEntity wraith;

        private BlinkGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.wraith.getTarget();
            return target != null
                    && target.isAlive()
                    && this.wraith.tickCount >= this.wraith.blinkReadyTick
                    && this.wraith.distanceToSqr(target) > 16.0D
                    && this.wraith.distanceToSqr(target) <= BLINK_RANGE * BLINK_RANGE;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            LivingEntity target = this.wraith.getTarget();
            if (target == null || !(this.wraith.level() instanceof ServerLevel server)) {
                return;
            }
            // 原地留下液态金属残留。
            this.wraith.depositStigma(1);
            Vec3 destination = this.wraith.behindPosition(target);
            if (this.wraith.randomTeleport(destination.x, destination.y, destination.z, true)) {
                this.wraith.getLookControl().setLookAt(target, 30.0F, 30.0F);
                // 落点冲击波：小范围击退。
                AABB area = this.wraith.getBoundingBox().inflate(BLINK_SHOCKWAVE_RADIUS);
                for (LivingEntity living : server.getEntitiesOfClass(
                        LivingEntity.class, area, candidate -> candidate != this.wraith && candidate.isAlive())) {
                    Vec3 push = living.position().subtract(this.wraith.position());
                    if (push.lengthSqr() > 1.0E-4D) {
                        Vec3 dir = push.normalize().scale(0.7D);
                        living.push(dir.x, 0.35D, dir.z);
                    }
                }
                server.sendParticles(ParticleTypes.SQUID_INK,
                        this.wraith.getX(), this.wraith.getY() + 1.0D, this.wraith.getZ(),
                        20, 1.0D, 1.0D, 1.0D, 0.05D);
                this.wraith.playWraithSound(SpdSounds.GRIEVEWRAITH_BLINK.get(), 1.0F, 0.5F);
            }
            this.wraith.blinkReadyTick = this.wraith.tickCount + BLINK_COOLDOWN_TICKS;
        }
    }

    /** 怨恨俯冲：在高处对下方目标滑翔突进，落地造成范围伤害。 */
    private static final class DiveGoal extends Goal {
        private final GrievewraithEntity wraith;

        private DiveGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.wraith.getTarget();
            return target != null
                    && target.isAlive()
                    && !this.wraith.onGround()
                    && this.wraith.getY() - target.getY() >= 4.0D
                    && this.wraith.distanceToSqr(target) <= 20.0D * 20.0D;
        }

        @Override
        public void start() {
            this.wraith.setDiving(true);
            this.wraith.roarTicks = 20;
        }

        @Override
        public void stop() {
            this.wraith.setDiving(false);
        }

        @Override
        public void tick() {
            LivingEntity target = this.wraith.getTarget();
            if (target == null) {
                return;
            }
            Vec3 towards = target.position().subtract(this.wraith.position());
            if (towards.lengthSqr() > 1.0E-4D) {
                Vec3 dir = towards.normalize().scale(0.35D);
                this.wraith.setDeltaMovement(dir.x, -0.25D, dir.z);
            }
            this.wraith.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (this.wraith.onGround()) {
                this.wraith.onDiveLanded(target);
                this.wraith.setDiving(false);
            }
        }
    }

    /** 怨恨拾骨：捡拾怨凝粒 / 怨绒 / 骨头并嵌入骨架（+2 攻击或 +6 生命，最多 3 层）。 */
    private static final class CollectRemainsGoal extends Goal {
        private static final double SEARCH_RANGE = 10.0D;
        private static final double PICKUP_RANGE_SQR = 2.25D;

        private final GrievewraithEntity wraith;
        private ItemEntity target;

        private CollectRemainsGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (this.wraith.boneStacks >= MAX_BONE_STACKS) {
                return false;
            }
            List<ItemEntity> items = this.wraith.level().getEntitiesOfClass(
                    ItemEntity.class,
                    this.wraith.getBoundingBox().inflate(SEARCH_RANGE),
                    item -> isRemains(item.getItem()));
            if (items.isEmpty()) {
                return false;
            }
            this.target = items.get(0);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return this.target != null && this.target.isAlive() && !this.target.getItem().isEmpty();
        }

        @Override
        public void start() {
            if (this.target != null) {
                this.wraith.getNavigation().moveTo(this.target, 1.2D);
            }
        }

        @Override
        public void tick() {
            if (this.target == null) {
                return;
            }
            if (this.wraith.distanceToSqr(this.target) <= PICKUP_RANGE_SQR) {
                this.target.discard();
                this.wraith.onCollectRemains();
                stop();
                return;
            }
            if (this.wraith.getNavigation().isDone()) {
                this.wraith.getNavigation().moveTo(this.target, 1.2D);
            }
        }

        @Override
        public void stop() {
            this.target = null;
            this.wraith.getNavigation().stop();
        }

        private static boolean isRemains(ItemStack stack) {
            return stack.is(Spd.GRUDGE_CONDENSATE.get())
                    || stack.is(Spd.GRUDGE_FLEECE.get())
                    || stack.is(Items.BONE)
                    || stack.is(Items.BONE_MEAL);
        }
    }
}
