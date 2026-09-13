package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.effect.GrudgeInjectionEffect;
import com.example.spd.entity.ai.DevourCarrionGoal;
import com.example.spd.entity.ai.SenseGrudgeTargetGoal;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 怨骸爬噬者：在残骸堆里长大的小型清道夫。
 *
 * <p>被拆成四段行为：</p>
 * <ul>
 *   <li><b>残骸趋性</b>：{@link DevourCarrionGoal} 让它主动爬向怨渍块、怨绒与死亡生物的掉落物并吞噬，
 *       每次吞噬升一阶（最多 {@link #MAX_TIER} 阶）并回满血。</li>
 *   <li><b>仇恨感知</b>：{@link SenseGrudgeTargetGoal} 不看视觉，只按 {@link GrudgeSense} 里玩家累积的
 *       怨恨值/是否携带感染材料决定敌对；玩家平静时它会保持中立并缓慢远离。</li>
 *   <li><b>群体融合</b>：两只未满阶的个体靠近时有概率合并成更高一阶的一只，融合瞬间短暂无敌并放出
 *       范围怨恨脉冲。</li>
 *   <li><b>战斗</b>：撕咬附加 {@code spd:grudge_injection}（持续掉血 + 维持怨恨状态）；自身受击时
 *       有概率甩出血肉碎块；死亡时不掉尸体，而是炸裂成 2～4 个血肉碎块。</li>
 * </ul>
 */
public final class GrudgeRemainsCrawlerEntity extends Monster implements GeoEntity {

    // ---------- 基础属性 ----------

    /** 最高阶数。 */
    public static final int MAX_TIER = 3;

    /** 一阶的生命值上限，每升一阶 +4。 */
    public static final int BASE_HEALTH = 4;

    /** 移动速度：原版蠹虫是 0.25，这里取 0.28（"比蠹虫快一点"）。 */
    private static final double MOVEMENT_SPEED = 0.28D;

    /** 攻击力 2 点。 */
    private static final double ATTACK_DAMAGE = 2.0D;

    private static final String NBT_TIER = "SpdTier";

    // ---------- 进食 ----------

    private static final int CARRION_SEARCH_HORIZONTAL = 8;
    /** 垂直搜索范围：爬噬者贴着地面走，怨渍块埋在脚下一格以上就挖不到，因此只需要 ±1。 */
    private static final int CARRION_SEARCH_VERTICAL = 1;
    private static final float DEVOUR_HEAL = BASE_HEALTH / 2.0F;

    // ---------- 融合 ----------

    private static final int FUSION_CHECK_INTERVAL_TICKS = 40;
    private static final double FUSION_RANGE = 2.5D;
    private static final float FUSION_CHANCE = 0.3F;
    private static final int FUSION_INVULNERABLE_TICKS = 60;
    private static final double FUSION_PULSE_RADIUS = 4.0D;
    private static final int FUSION_PULSE_GRUDGE_TICKS = 6 * 20;

    // ---------- 战斗 ----------

    private static final float SPLATTER_CHANCE = 0.35F;
    private static final int SPLATTER_MIN = 1;
    private static final int SPLATTER_MAX = 2;
    private static final int DEATH_CHUNK_MIN = 2;
    private static final int DEATH_CHUNK_MAX = 4;
    private static final double CHUNK_SPREAD = 0.22D;
    private static final int BITE_INJECTION_TICKS = GrudgeInjectionEffect.DURATION_TICKS;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 当前阶数：1～{@link #MAX_TIER}。 */
    private int tier = 1;

    /** 融合后的无敌剩余时间。 */
    private int fusionInvulnerableTicks;

    /** 已经被融合消耗掉的标记，避免同一只被结算两次。 */
    private boolean consumedByFusion;

    public GrudgeRemainsCrawlerEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, BASE_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    // ---------- 阶数 ----------

    public int getTier() {
        return this.tier;
    }

    /**
     * 设置阶数：同步更新生命值上限、体型，并回满血。
     */
    public void setTier(int newTier) {
        this.tier = Mth.clamp(newTier, 1, MAX_TIER);
        applyTierAttributes();
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
    }

    /**
     * 只更新属性，不回血 —— 读档时用，避免覆盖存档里的当前血量。
     */
    private void applyTierAttributes() {
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue((double) BASE_HEALTH * this.tier);
        }
    }

    private double tierScale() {
        return 0.85D + 0.15D * (this.tier - 1);
    }

    /**
     * 体型随阶数放大：一阶 0.85、二阶 1.0、三阶 1.15。
     *
     * <p>必须覆写 {@code getScale()} 而不是 {@code getDimensions(Pose)} —— 后者在
     * {@code LivingEntity} 里是 {@code final}，且它的实现本身就是
     * {@code getDefaultDimensions(pose).scale(this.getScale())}。覆写 {@code getScale()} 一处即可同时
     * 影响碰撞箱、视高，以及 GeckoLib（{@code GeoEntityRenderer} 在渲染路径里同样乘这个值），
     * 所以渲染器里<b>不要</b>再叠加一次缩放，否则会双重放大。</p>
     */
    @Override
    public float getScale() {
        return (float) tierScale();
    }

    // ---------- 目标与行为 ----------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(
                5,
                new DevourCarrionGoal(
                        this, 1.0D, CARRION_SEARCH_HORIZONTAL, CARRION_SEARCH_VERTICAL));
        // 60 tick（原版 RandomStrollGoal 默认 120）：漫游只是填充行为，进食由 DevourCarrionGoal
        // 独立驱动；间隔太小会让每只爬噬者每几 tick 就跑一次 getPos + A* 寻路。
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0D, 60));
        // 玩家平静时缓慢远离（比追击慢得多，所以只是"保持距离"而不是逃跑）
        this.goalSelector.addGoal(
                7,
                new AvoidEntityGoal<>(
                        this,
                        Player.class,
                        8.0F,
                        1.0D,
                        1.2D,
                        entity -> entity instanceof Player player && GrudgeSense.isCalm(player)));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new SenseGrudgeTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.fusionInvulnerableTicks > 0) {
            this.fusionInvulnerableTicks--;
            if (this.fusionInvulnerableTicks == 0) {
                this.setInvulnerable(false);
            }
        }

        if (this.tier < MAX_TIER
                && !this.consumedByFusion
                && this.isAlive()
                && this.tickCount % FUSION_CHECK_INTERVAL_TICKS == 0) {
            tryFuse();
        }
    }

    /**
     * 吞噬一份残骸：升一阶（最多三阶）并回血。
     */
    public void onDevour() {
        if (this.level().isClientSide) {
            return;
        }
        if (this.tier < MAX_TIER) {
            setTier(this.tier + 1);
        } else {
            this.heal(DEVOUR_HEAL);
        }
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(
                    ParticleTypes.ASH,
                    this.getX(),
                    this.getY() + 0.2D,
                    this.getZ(),
                    14,
                    0.3D,
                    0.2D,
                    0.3D,
                    0.02D);
        }
        this.level()
                .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        SoundEvents.HONEY_DRINK,
                        SoundSource.HOSTILE,
                        0.7F,
                        0.6F);
    }

    // ---------- 群体融合 ----------

    private void tryFuse() {
        List<GrudgeRemainsCrawlerEntity> partners = this.level()
                .getEntitiesOfClass(
                        GrudgeRemainsCrawlerEntity.class,
                        this.getBoundingBox().inflate(FUSION_RANGE),
                        other -> other != this
                                && other.isAlive()
                                && !other.consumedByFusion
                                && other.tier < MAX_TIER
                                // 只让 UUID 较小的一方发起，避免两只同时结算
                                && other.getUUID().compareTo(this.getUUID()) > 0);
        if (partners.isEmpty()) {
            return;
        }
        if (this.random.nextFloat() >= FUSION_CHANCE) {
            return;
        }

        GrudgeRemainsCrawlerEntity partner = partners.get(0);
        int fusedTier = Math.min(MAX_TIER, Math.max(this.tier, partner.tier) + 1);
        Vec3 middle = this.position().add(partner.position()).scale(0.5D);

        GrudgeRemainsCrawlerEntity fused = Spd.GRUDGE_REMAINS_CRAWLER.get().create(this.level());
        if (fused == null) {
            return;
        }

        this.consumedByFusion = true;
        partner.consumedByFusion = true;

        fused.moveTo(middle.x, middle.y, middle.z, this.getYRot(), 0.0F);
        fused.setTier(fusedTier);
        fused.fusionInvulnerableTicks = FUSION_INVULNERABLE_TICKS;
        fused.setInvulnerable(true);

        this.level().addFreshEntity(fused);
        fused.releaseGrudgePulse();

        this.discard();
        partner.discard();
    }

    /**
     * 范围怨恨脉冲：粒子 + 音效 + 给附近生物挂上怨恨。
     */
    private void releaseGrudgePulse() {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(
                    ParticleTypes.SCULK_SOUL,
                    this.getX(),
                    this.getY() + 0.3D,
                    this.getZ(),
                    40,
                    2.0D,
                    0.6D,
                    2.0D,
                    0.02D);
            server.sendParticles(
                    ParticleTypes.ASH,
                    this.getX(),
                    this.getY() + 0.3D,
                    this.getZ(),
                    30,
                    2.0D,
                    0.6D,
                    2.0D,
                    0.03D);
        }
        this.level()
                .playSound(
                        null,
                        this.blockPosition(),
                        SoundEvents.SCULK_SHRIEKER_SHRIEK,
                        SoundSource.HOSTILE,
                        1.2F,
                        0.7F);

        AABB area = this.getBoundingBox().inflate(FUSION_PULSE_RADIUS);
        for (LivingEntity living : this.level()
                .getEntitiesOfClass(LivingEntity.class, area, candidate -> candidate != this && candidate.isAlive())) {
            // 已经带着怨恨的个体不必再分配一次实例（注意不能把同一个实例共享给多个实体）。
            if (living.hasEffect(Spd.GRUDGE)) {
                continue;
            }
            living.addEffect(new MobEffectInstance(
                    Spd.GRUDGE, FUSION_PULSE_GRUDGE_TICKS, 0, false, true, true));
        }
    }

    // ---------- 战斗 ----------

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && !this.level().isClientSide && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(
                    Spd.GRUDGE_INJECTION, BITE_INJECTION_TICKS, 0, false, true, true));
        }
        return hurt;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt
                && !this.level().isClientSide
                && this.random.nextFloat() < SPLATTER_CHANCE) {
            spawnFleshChunks(SPLATTER_MIN + this.random.nextInt(SPLATTER_MAX - SPLATTER_MIN + 1));
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level().isClientSide) {
            spawnFleshChunks(DEATH_CHUNK_MIN + this.random.nextInt(DEATH_CHUNK_MAX - DEATH_CHUNK_MIN + 1));
        }
        super.die(source);
    }

    private void spawnFleshChunks(int count) {
        for (int i = 0; i < count; i++) {
            GrudgeFleshChunkEntity chunk = Spd.GRUDGE_FLESH_CHUNK.get().create(this.level());
            if (chunk == null) {
                continue;
            }
            chunk.moveTo(this.getX(), this.getY() + 0.3D, this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
            chunk.setDeltaMovement(
                    (this.random.nextDouble() - 0.5D) * CHUNK_SPREAD * 2.0D,
                    0.18D + this.random.nextDouble() * CHUNK_SPREAD,
                    (this.random.nextDouble() - 0.5D) * CHUNK_SPREAD * 2.0D);
            this.level().addFreshEntity(chunk);
        }
    }

    // ---------- 存档 ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_TIER, this.tier);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(NBT_TIER)) {
            this.tier = Mth.clamp(tag.getInt(NBT_TIER), 1, MAX_TIER);
            applyTierAttributes();
        }
    }

    // ---------- 生成 ----------

    public static boolean checkSpawnRules(
            EntityType<GrudgeRemainsCrawlerEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    // ---------- 动画 ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            state.setAndContinue(state.isMoving() ? WALK : IDLE);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }
}
