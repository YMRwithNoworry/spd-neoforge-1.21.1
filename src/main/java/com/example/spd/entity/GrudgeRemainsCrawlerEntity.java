package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.effect.GrudgeInjectionEffect;
import com.example.spd.entity.ai.DevourCarrionGoal;
import com.example.spd.entity.ai.FleeForeignCreaturesGoal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 怨骸爬噬者：在残骸堆里长大的小型清道夫。
 *
 * <p>行为被拆成五段：</p>
 * <ul>
 *   <li><b>残骸趋性</b>：{@link DevourCarrionGoal} 让它主动爬向怨渍块、怨绒与死亡生物的掉落物并吞噬，
 *       每次吞噬升一阶（最多 {@link #MAX_TIER} 阶）并回满血。</li>
 *   <li><b>躲避模外活体</b>：{@link FleeForeignCreaturesGoal} 让它跑开<b>一切不属于 {@code spd}
 *       命名空间的活体</b>（原版动物 / 原版怪物 / 其它模组的生物，以及玩家）。它<b>没有任何主动索敌</b>：
 *       目标选择器里只剩「被打之后还手」，所以永远不会主动发起战斗。</li>
 *   <li><b>群体融合</b>：两只未融满的个体靠近时有概率合并成更高一阶的一只——
 *       <b>不看体型</b>，一阶可以和二阶、三阶合并，结果取两者中较高的一阶 +1；融合瞬间短暂无敌
 *       并放出范围怨恨脉冲。</li>
 *   <li><b>进化</b>：融合满<b>当前难度</b>要求的次数（超简单 5 次 ～ 最难档 1 次）后进入进化前摇，
 *       「比较高级」的感染生物，见 {@link #EVOLUTION_POOL}。</li>
 *   <li><b>还手</b>：撕咬附加 {@code spd:grudge_injection}（持续掉血 + 维持怨恨状态）。这是它唯一
 *       的攻击手段，且只在被别的生物打中之后才会发生。</li>
 * </ul>
 */
public final class GrudgeRemainsCrawlerEntity extends Monster implements GeoEntity {

    // ---------- 基础属性 ----------

    /** 最高阶数（＝三个融合等级的上限）。 */
    public static final int MAX_TIER = 3;

    /** 一阶的生命值上限，每升一阶 +4。 */
    public static final int BASE_HEALTH = 4;

    /** 移动速度：原版蠹虫是 0.25，这里取 0.28（"比蠹虫快一点"）。 */
    private static final double MOVEMENT_SPEED = 0.28D;

    /** 攻击力 2 点。它不主动出击，这个数值只用于「被打之后还手」。 */
    private static final double ATTACK_DAMAGE = 2.0D;

    /** 体型倍率：一 / 二 / 三阶 = 0.85 / 1.15 / 1.45（每融合一次都能看出变大）。 */
    private static final double SCALE_PER_TIER = 0.3D;

    private static final String NBT_TIER = "SpdTier";
    private static final String NBT_FUSION_COUNT = "SpdFusionCount";
    private static final String NBT_EVOLVE_TICKS = "SpdEvolveTicks";

    // ---------- 进食 ----------

    private static final int CARRION_SEARCH_HORIZONTAL = 8;
    /** 垂直搜索范围：爬噬者贴着地面走，怨渍块埋在脚下一格以上就挖不到，因此只需要 ±1。 */
    private static final int CARRION_SEARCH_VERTICAL = 1;
    private static final float DEVOUR_HEAL = BASE_HEALTH / 2.0F;

    // ---------- 躲避 ----------

    /** 发现模组外活体的横向距离（格）。 */
    private static final double FLEE_TRIGGER_RANGE = 8.0D;

    /** 逃到该距离之外就停下来（格）。比触发距离大，避免在边界上反复起停。 */
    private static final double FLEE_KEEP_DISTANCE = 14.0D;

    /** 逃跑时的寻路速度倍率（基础移速 0.28，乘 1.3 明显快过平时的漫游）。 */
    private static final double FLEE_SPEED = 1.3D;

    // ---------- 融合 ----------

    private static final int FUSION_CHECK_INTERVAL_TICKS = 40;
    private static final double FUSION_RANGE = 2.5D;
    private static final int FUSION_INVULNERABLE_TICKS = 60;
    private static final double FUSION_PULSE_RADIUS = 4.0D;
    private static final int FUSION_PULSE_GRUDGE_TICKS = 6 * 20;

    // ---------- 进化 ----------

    /**
     * 融合多少次之后进化 —— <b>按当前难度取</b>（见 {@link SpdDifficulty#crawlerFusionsToEvolve()}）。
     *
     * <p>从超简单的 5 次一路降到最难档的 1 次（融合一次就进化），所以这个方法在每次判定时现取，
     * 不能在构造时缓存：玩家中途改档后，已经在场上的爬噬者应当立刻按新档位结算。</p>
     */
    private static int fusionsToEvolve() {
        return SpdDifficultyState.current().crawlerFusionsToEvolve();
    }

    /**
     * 融合次数的上限，用于读档时的 clamp。
     *
     * <p>取全档最大值而不是当前档的值：存档里的次数是在<b>当时那一档</b>下攒的，从超简单（要融 5 次）
     * 调回普通档时，一只已经融了 4 次的爬噬者不该因为上界变成 3 就被抹掉进度。</p>
     */
    private static final int MAX_FUSIONS = SpdDifficulty.maxFusionsToEvolve();

    /** 进化前摇：这段时间本体定住、无敌，只在原地"吸"粒子。 */
    private static final int EVOLVE_CHARGE_TICKS = 30;

    /**
     * 新生个体的加成：<b>30 秒抗性 II</b>。
     *
     * <p>公开是给开发期自检用的：{@code CrawlerSelfTest} 会真的把融合链跑到底，再按这两个常量
     * 断言新生个体身上的效果等级与剩余时长，避免"数值改了一边、文档和自检还写着旧值"。</p>
     */
    public static final int EVOLVED_RESISTANCE_TICKS = 30 * 20;

    /** 新生个体的加成：<b>1 分钟力量 II</b>。 */
    public static final int EVOLVED_STRENGTH_TICKS = 60 * 20;

    /** 新生加成的等级：II 级 = amplifier 1（原版 amplifier 从 0 起算）。 */
    public static final int EVOLVED_BUFF_AMPLIFIER = 1;

    /** 进化前摇期间的粒子间隔（tick）。 */
    private static final int EVOLVE_CHARGE_PARTICLE_INTERVAL = 4;

    /**
     * 进化结果池：只收「比爬噬者高一级」的感染生物，权重写在数据里方便调平衡。
     *
     * <p>刻意不收的两类：<b>觉醒态</b>（150 点生命的 Boss，不该由一只食腐生物随机刷出来）与
     * <b>怨骸僵尸 / 怨烬尸壳</b>（基础感染生物，算不上"比较高级"）。想把觉醒态做成稀有结果，
     * 往这张表里加一条即可。</p>
     */
    private static final List<EvolutionChoice> EVOLUTION_POOL = List.of(
            new EvolutionChoice(Spd.GRIEVEWRAITH::get, 30),
            new EvolutionChoice(Spd.CRIMSON_RIPPER::get, 30),
            new EvolutionChoice(Spd.GRUDGE_GUARDIAN::get, 20),
            new EvolutionChoice(Spd.ABYSSAL_DROWNED::get, 20));

    /** 一种进化结果：实体类型 + 权重（权重越大越常见）。 */
    private record EvolutionChoice(Supplier<EntityType<? extends Mob>> type, int weight) {
    }

    /**
     * 进化结果池里的实体类型，顺序与权重表一致。
     *
     * <p>「这只爬噬者有可能进化成什么」属于内容的一部分，不该只存在于一个私有常量里：开发期自检要按它
     * 判定进化结果是否合法，将来的图鉴 / 展示也应当能读到同一份名单，而不是各写一份副本。</p>
     */
    public static List<EntityType<? extends Mob>> evolutionTypes() {
        List<EntityType<? extends Mob>> types = new ArrayList<>();
        for (EvolutionChoice choice : EVOLUTION_POOL) {
            EntityType<? extends Mob> type = choice.type().get();
            if (type != null) {
                types.add(type);
            }
        }
        return List.copyOf(types);
    }

    // ---------- 战斗 ----------

    // 原本这里还有「血肉碎块」喷发相关的常量（受击溅射概率/数量、死亡崩解数量、抛射散度）。
    // 该机制已按用户要求整体移除，常量一并删掉，避免留下会误导人的死代码。
    private static final int BITE_INJECTION_TICKS = GrudgeInjectionEffect.DURATION_TICKS;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 当前阶数：1～{@link #MAX_TIER}。 */
    private int tier = 1;

    /** 已经融合过多少次：0～{@link #MAX_FUSIONS}。融合满当前难度要求的次数即进化。 */
    private int fusionCount;

    /** 融合后的无敌剩余时间。 */
    private int fusionInvulnerableTicks;

    /** 进化前摇剩余时间；大于 0 表示正处于进化中（此时本体定住且无敌）。 */
    private int evolveChargeTicks;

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

    /** 已经融合过的次数（0～{@link #MAX_FUSIONS}）。 */
    public int getFusionCount() {
        return this.fusionCount;
    }

    /**
     * 设置阶数：同步更新生命值上限、体型，并回满血。
     */
    public void setTier(int newTier) {
        this.tier = Mth.clamp(newTier, 1, MAX_TIER);
        applyTierAttributes();
        this.setHealth(this.getMaxHealth());
        this.refreshDimensions();
        if (this.tier >= MAX_TIER && !this.level().isClientSide) {
            SpdAdvancements.awardNearby(
                    this.level(), this.getX(), this.getY(), this.getZ(), 32.0D, SpdAdvancements.CRAWLER_TIER3);
        }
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
        return 0.85D + SCALE_PER_TIER * (this.tier - 1);
    }

    /**
     * 体型随阶数放大：一阶 0.85、二阶 1.15、三阶 1.45。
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
        // 只保留「被打之后还手」：没有任何主动索敌目标（原来的 SenseGrudgeTargetGoal 已删除），
        // 所以它在没有被攻击时永远不会有 getTarget()，也就永远不会主动开战。
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0D, false));
        // 躲避一切模组外活体（含玩家）。比进食（5）优先：逃跑时不会顺路捡垃圾。
        this.goalSelector.addGoal(
                4, new FleeForeignCreaturesGoal(this, FLEE_TRIGGER_RANGE, FLEE_KEEP_DISTANCE, FLEE_SPEED));
        this.goalSelector.addGoal(
                5,
                new DevourCarrionGoal(
                        this, 1.0D, CARRION_SEARCH_HORIZONTAL, CARRION_SEARCH_VERTICAL));
        // 60 tick（原版 RandomStrollGoal 默认 120）：漫游只是填充行为，进食由 DevourCarrionGoal
        // 独立驱动；间隔太小会让每只爬噬者每几 tick 就跑一次 getPos + A* 寻路。
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0D, 60));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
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

        // 进化前摇期间本体定住不动（setNoAi 会挡掉全部行为目标），只推进前摇。
        if (this.evolveChargeTicks > 0) {
            tickEvolutionCharge();
            return;
        }

        // 玩家靠近清道夫即可解锁“残骸中的清道夫”，不需要真的攻击它。
        if (this.tickCount % 20 == 0) {
            SpdAdvancements.awardNearby(
                    this.level(), this.getX(), this.getY(), this.getZ(), 24.0D, SpdAdvancements.CRAWLER_SEEN);
        }

        if (this.fusionCount < fusionsToEvolve()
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

    /**
     * 与附近任意一只「还没融满」的同类合并。
     *
     * <p>两条规则都来自需求：<b>融合不看体型</b>——一阶可以和二阶、三阶合并，结果取两者中较高的
     * 一阶再 +1（所以小个体"吞掉"大个体同样成立）；以及<b>融合满当前难度要求的次数后
     * 进化</b>——第 3 次融合不再产出爬噬者，而是原地进入进化前摇。</p>
     */
    private void tryFuse() {
        List<GrudgeRemainsCrawlerEntity> partners = this.level()
                .getEntitiesOfClass(
                        GrudgeRemainsCrawlerEntity.class,
                        this.getBoundingBox().inflate(FUSION_RANGE),
                        other -> other != this
                                && other.isAlive()
                                && !other.consumedByFusion
                                && other.evolveChargeTicks <= 0
                                && other.fusionCount < fusionsToEvolve()
                                // 只让 UUID 较小的一方发起，避免两只同时结算
                                && other.getUUID().compareTo(this.getUUID()) > 0);
        if (partners.isEmpty()) {
            return;
        }
        if (this.random.nextFloat() >= SpdDifficultyState.current().crawlerFusionChance()) {
            return;
        }

        GrudgeRemainsCrawlerEntity partner = partners.get(0);
        int fusedTier = Math.min(MAX_TIER, Math.max(this.tier, partner.tier) + 1);
        int requiredFusions = fusionsToEvolve();
        int fusedFusions = Math.min(requiredFusions, Math.max(this.fusionCount, partner.fusionCount) + 1);
        Vec3 middle = this.position().add(partner.position()).scale(0.5D);

        GrudgeRemainsCrawlerEntity fused = Spd.GRUDGE_REMAINS_CRAWLER.get().create(this.level());
        if (fused == null) {
            return;
        }

        this.consumedByFusion = true;
        partner.consumedByFusion = true;

        fused.moveTo(middle.x, middle.y, middle.z, this.getYRot(), 0.0F);
        fused.setTier(fusedTier);
        fused.fusionCount = fusedFusions;
        fused.fusionInvulnerableTicks = FUSION_INVULNERABLE_TICKS;
        fused.setInvulnerable(true);

        this.level().addFreshEntity(fused);
        fused.releaseGrudgePulse();
        SpdAdvancements.awardNearby(
                this.level(), middle.x, middle.y, middle.z, 32.0D, SpdAdvancements.CRAWLER_FUSION);

        if (fusedFusions >= requiredFusions) {
            fused.beginEvolution();
        }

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
            if (living.hasEffect(Spd.GRUDGE.get())) {
                continue;
            }
            living.addEffect(new MobEffectInstance(
                    Spd.GRUDGE.get(), FUSION_PULSE_GRUDGE_TICKS, 0, false, true, true));
        }
    }

    // ---------- 进化 ----------

    /**
     * 进入进化前摇：定住、无敌，随后由 {@link #tickEvolutionCharge()} 结算。
     *
     * <p>{@code setNoAi(true)} 是"定住"的手段：它同时挡掉全部行为目标与寻路，避免进化到一半还在
     * 逃跑或捡垃圾。因此这个状态必须能被存档正确恢复（否则读档会留下一只永远不动的爬噬者），
     * 前摇剩余时间一并写进 NBT。</p>
     */
    private void beginEvolution() {
        this.evolveChargeTicks = EVOLVE_CHARGE_TICKS;
        this.setInvulnerable(true);
        this.setNoAi(true);
        this.setDeltaMovement(Vec3.ZERO);
        this.level()
                .playSound(
                        null, this.blockPosition(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 1.1F, 0.6F);
    }

    /** 前摇每 tick 一次：粒子越吸越宽，读数归零时正式进化。 */
    private void tickEvolutionCharge() {
        this.evolveChargeTicks--;
        if (this.level() instanceof ServerLevel server
                && this.evolveChargeTicks % EVOLVE_CHARGE_PARTICLE_INTERVAL == 0
                && this.evolveChargeTicks > 0) {
            double progress = 1.0D - (double) this.evolveChargeTicks / EVOLVE_CHARGE_TICKS;
            double radius = 0.4D + 1.2D * progress;
            server.sendParticles(
                    ParticleTypes.SCULK_SOUL,
                    this.getX(),
                    this.getY() + 0.2D,
                    this.getZ(),
                    10,
                    radius,
                    0.15D,
                    radius,
                    0.0D);
            server.sendParticles(
                    ParticleTypes.ASH,
                    this.getX(),
                    this.getY() + 0.4D,
                    this.getZ(),
                    12,
                    radius,
                    0.3D,
                    radius,
                    0.02D);
        }
        if (this.evolveChargeTicks <= 0) {
            evolve();
        }
    }

    /**
     * 进化结算：按 {@link #EVOLUTION_POOL} 权重随机换成一只高级感染生物。
     *
     * <p>兜底很重要：任何一种结果创建失败时，都把这只三阶爬噬者原样留在原地（解除无敌、恢复 AI），
     * 而不是让两只融合体凭空消失。</p>
     */
    private void evolve() {
        this.evolveChargeTicks = 0;
        this.setNoAi(false);
        if (!(this.level() instanceof ServerLevel server)) {
            this.discard();
            return;
        }

        Mob evolved = createEvolvedMob(server);
        if (evolved == null) {
            this.setInvulnerable(false);
            this.fusionInvulnerableTicks = FUSION_INVULNERABLE_TICKS;
            return;
        }

        BlockPos pos = this.blockPosition();
        evolved.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        // 进化出来的个体是「事件产物」，不参与自然消失，否则玩家赶到时就只剩一堆粒子了。
        evolved.setPersistenceRequired();
        evolved.finalizeSpawn(server, server.getCurrentDifficultyAt(pos), MobSpawnType.TRIGGERED, null, null);
        // 加成在入世界之前就挂上：它"一出生就是这副样子"，而不是落地后过一 tick 才变强。
        applyNewbornBuffs(evolved);
        server.addFreshEntity(evolved);

        // 新身体在原地成型：粒子与音效照旧（Photon2 的"血肉重构"演出已按需求移除）。
        server.sendParticles(
                ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 0.4D, this.getZ(), 60, 0.6D, 0.4D, 0.6D, 0.05D);
        server.sendParticles(
                ParticleTypes.ASH, this.getX(), this.getY() + 0.4D, this.getZ(), 40, 0.6D, 0.4D, 0.6D, 0.06D);
        server.playSound(null, pos, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.0F, 1.0F);
        SpdAdvancements.awardNearby(
                this.level(), this.getX(), this.getY(), this.getZ(), 32.0D, SpdAdvancements.CRAWLER_TIER3);

        this.discard();
    }

    /**
     * 给刚诞生（进化出来）的个体挂上新生加成：30 秒抗性 II + 1 分钟力量 II。
     *
     * <p>这是整条融合链的"产出兑现"：两只爬噬者一路融合到最后换来的这一只，落地时短暂攻守兼备。
     * 抗性给 30 秒是让它成型期间不至于被一发伤害打断，力量给满 1 分钟才是这一段真正的威胁。</p>
     */
    private static void applyNewbornBuffs(Mob evolved) {
        evolved.addEffect(new MobEffectInstance(
                MobEffects.DAMAGE_RESISTANCE,
                EVOLVED_RESISTANCE_TICKS,
                EVOLVED_BUFF_AMPLIFIER,
                false,
                true,
                true));
        evolved.addEffect(new MobEffectInstance(
                MobEffects.DAMAGE_BOOST, EVOLVED_STRENGTH_TICKS, EVOLVED_BUFF_AMPLIFIER, false, true, true));
    }

    /** 按权重随机挑一种高级感染生物并创建；类型还没注册好时返回 null（由调用方兜底）。 */
    @Nullable
    private Mob createEvolvedMob(ServerLevel server) {
        int totalWeight = 0;
        for (EvolutionChoice choice : EVOLUTION_POOL) {
            totalWeight += choice.weight();
        }
        int roll = this.random.nextInt(Math.max(1, totalWeight));
        for (EvolutionChoice choice : EVOLUTION_POOL) {
            roll -= choice.weight();
            if (roll < 0) {
                EntityType<? extends Mob> type = choice.type().get();
                return type == null ? null : type.create(server);
            }
        }
        return null;
    }

    // ---------- 战斗 ----------

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && !this.level().isClientSide && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(
                    Spd.GRUDGE_INJECTION.get(), BITE_INJECTION_TICKS, 0, false, true, true));
        }
        return hurt;
    }

    /*
     * 这里原本有两个「血肉碎块」喷发点：受击时按概率溅射 1～2 个、死亡时崩解 2～4 个，
     * 碎块落地 5 秒后会重新聚合成一只一阶爬噬者——也就是「打死它反而多出一只」的循环。
     * 按用户要求，这条循环已整体移除：爬噬者不再喷出任何碎块，因此也不会再生。
     */

    // ---------- 存档 ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_TIER, this.tier);
        tag.putInt(NBT_FUSION_COUNT, this.fusionCount);
        tag.putInt(NBT_EVOLVE_TICKS, this.evolveChargeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(NBT_TIER)) {
            this.tier = Mth.clamp(tag.getInt(NBT_TIER), 1, MAX_TIER);
            applyTierAttributes();
        }
        if (tag.contains(NBT_FUSION_COUNT)) {
            this.fusionCount = Mth.clamp(tag.getInt(NBT_FUSION_COUNT), 0, MAX_FUSIONS);
        }
        if (tag.contains(NBT_EVOLVE_TICKS)) {
            this.evolveChargeTicks = Math.max(0, tag.getInt(NBT_EVOLVE_TICKS));
        }
        // 前摇中存档的个体：把"定住 + 无敌"一并恢复，否则重新载入后会带着 NoAI 却不再进化。
        if (this.evolveChargeTicks > 0) {
            this.setInvulnerable(true);
            this.setNoAi(true);
        }
    }

    // ---------- 生成 ----------

    public static boolean checkSpawnRules(
            EntityType<GrudgeRemainsCrawlerEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        return SpdSpawnRules.monsterSpawnRules(entityType, level, spawnType, pos, random);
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
