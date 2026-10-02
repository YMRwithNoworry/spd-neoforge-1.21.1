package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.effect.BleedEffect;
import com.example.spd.effect.GrudgeGazeEffect;
import com.example.spd.effect.MindErosionEffect;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import com.example.spd.sound.SpdSounds;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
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
 * <p>核心机制是「<b>对视</b>」：它先把自己挪到玩家的视线正前方，逼玩家看见它；玩家一旦真的看住它
 * 并持续 5 秒，它才动手。它默认<b>不</b>因为「看见玩家」就敌视玩家。</p>
 * <ul>
 *   <li>{@link GazeGoal 怨恨对视}（优先级 2，<b>无旗标</b>）：判定「玩家是否正在看它」，对视期间
 *       逐级累积「怨念侵蚀」（{@link GrudgeGazeEffect}，屏幕血红扭曲 + 掉血）并同步
 *       {@code DATA_GAZING}（客户端红眼点燃）；满 5 秒时把玩家设为目标并
 *       {@link #performExecute}。</li>
 *   <li>{@link SeekGazeGoal 对视走位}（优先级 3，只占 MOVE）：沿玩家视线正前方找落脚点并走过去，
 *       让玩家「一抬头就看见它」；找不到 / 走不到就退化成直线追击。</li>
 *   <li>{@link BlinkGoal 怨恨闪现}：12 格内的瞬移，优先落在目标背后或侧方；原地留下怨渍块，
 *       落点放出一圈击退冲击波。</li>
 *   <li>三阶段近战轮换在 {@link #doHurtTarget} 里实现：镰刃横斩（8 点 + 流血）与怨恨突刺
 *       （6 点，用魔法伤害绕过盾牌）交替。</li>
 *   <li>{@link DiveGoal 怨恨俯冲}：从高处滑翔突进，落地造成范围伤害并生成怨渍块。</li>
 *   <li>{@link CollectRemainsGoal 怨恨拾骨}：捡拾怨凝粒 / 怨绒 / 骨头，最多叠 3 层，每层 +2 攻击或 +6 生命。</li>
 * </ul>
 *
 * <p>目标：玩家只有在①对视满 5 秒被处决，或②主动攻击它（{@link #hurt} 立刻还手）时才会成为它的目标；
 * 非本模组生物仍由 {@link SpdPreyTargetGoal} 负责。<b>创造模式的玩家同样适用</b>（只有旁观者被排除）：
 * 否则「对视」这条唯一的敌对路径在创造模式里等于不存在 —— 表现为它盯着你一眼也不动手，
 * 而且创造模式的无敌让伤害本来就进不去，玩家能看到的只剩「瞪完就走」。</p>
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

    /** Combat targets are deliberately bounded so a stale target cannot hold the wraith forever. */
    private static final double COMBAT_TARGET_RANGE = FOLLOW_RANGE;
    private static final int WEAPON_DISRUPTION_COOLDOWN_TICKS = 20;

    /**
     * 对视判定：玩家视线与「玩家眼 → 怨骸眼」方向的点积下限（≈ 41° 半角锥）。
     *
     * <p>原版末影人用的是 {@code dot > 1 - 0.025 / 距离} 这种随距离收紧的窄锥，这里不能照搬：
     * 怨骸末影<b>模型的眼睛在脚底上方约 3.10 格</b>（见 {@link #EYE_HEIGHT}），站在 2～4 格外时
     * 「眼对眼」的方向要把视角抬高 30°～50°，窄锥会变成「必须抬头望天」才算对视。
     * 所以改成与距离无关的固定余弦并放宽到 41°：手感是「大致看着它」就能建立对视，
     * 真正的门槛是接下来那一段对视时长（普通档 5 秒，见 {@link #gazeExecuteTicks()}）不能移开视线。
     * 调大 = 更严格（1.0 表示必须精确对准眼睛）。</p>
     */
    private static final double PLAYER_GAZE_CONE_COS = 0.75D;

    /**
     * 对视建立多少 tick 后开始累积「怨念侵蚀」（屏幕血红扭曲 + 每秒掉血）。
     *
     * <p>这三个数（起步 / 每级间隔 / 处决时长）都<b>按世界难度取</b>，见
     * {@link SpdDifficulty#gazeErosionStartTicks()} 等：超简单档要盯满 3 秒才动手、侵蚀也来得晚，
     * 最难档盯满 10 秒才动手，而侵蚀从第 10 tick 就开始一路加深。取的是方法而不是常量，
     * 因为玩家中途改档后应当立刻按新档位结算。</p>
     */
    private static int gazeErosionStartTicks() {
        return SpdDifficultyState.current().gazeErosionStartTicks();
    }

    /** 怨念侵蚀每多少 tick 提升一级（对视期间等级一路爬到 {@link GrudgeGazeEffect#MAX_AMPLIFIER}）。 */
    private static int gazeErosionStepTicks() {
        return SpdDifficultyState.current().gazeErosionStepTicks();
    }

    /**
     * 对视满该 tick 数即发动处决（{@link #performExecute}）。
     *
     * <p>用户要求把触发条件从「怨骸末影盯住目标 5 秒」翻转成「<b>玩家</b>盯住怨骸末影 5 秒」
     * （普通档就是 5 秒），所以这个计数现在累计的是玩家看它的时长；侵蚀不再像过去那样
     * 「5 秒时才第一次挂上」，而是从 {@link #gazeErosionStartTicks()} 起逐级累积。
     * 时长本身随难度变化，见 {@link SpdDifficulty#gazeExecuteTicks()}。</p>
     */
    private static int gazeExecuteTicks() {
        return SpdDifficultyState.current().gazeExecuteTicks();
    }

    /** 候选玩家的重扫间隔（tick）：两个对视行为目标共用同一份缓存，避免每 tick 查实体。 */
    private static final int GAZE_CANDIDATE_SCAN_TICKS = 10;

    /**
     * 对视射线检测间隔（tick）。
     *
     * <p>每一轮检测都要做 {@code 玩家→怨骸末影} 与 {@code 怨骸末影→玩家} 两次 {@code hasLineOfSight}
     * 射线检测；5 秒对视期间原来是每 tick 两次。改为每 2 tick 检测一次、每次把
     * {@link #gazeTicks} 加上间隔即可保持 5 秒的总时长，同时把射线开销减半。玩家移开视线的
     * 反馈最坏延迟 0.1 秒，手感几乎无差异。</p>
     */
    private static final int GAZE_CHECK_INTERVAL_TICKS = 2;

    /**
     * 视线断开多久才真的把对视计时清零（tick）。
     *
     * <p>一次判定失败就立刻清零太脆：{@code hasLineOfSight} 的射线只要被路过的生物、粒子或玩家
     * 一瞬间的手抖挡掉一 tick，玩家攒了 4 秒的进度就白费，累积起来就是「它一直盯着我却不还手」。
     * 所以先给 {@value} tick 的宽限（0.25 秒，肉眼无感），宽限内继续保留进度与红眼，
     * 过期才按「玩家移开了视线」处理（发「断线」成就、清零、熄火）。</p>
     */
    private static final int GAZE_LOST_GRACE_TICKS = 5;

    // ---------- 走位：把自己挪进玩家视野 ----------

    /** 目标落点在玩家视线正前方多远（格）。 */
    private static final double VIEW_SPOT_DISTANCE = 4.0D;

    /** 玩家正对着墙时沿视线往回退的下限（格）：退到墙前也算「进了它的视野」。 */
    private static final double VIEW_SPOT_MIN_DISTANCE = 1.5D;

    /** 每次回退的步长（格）。 */
    private static final double VIEW_SPOT_BACKSTEP = 0.75D;

    /** 落点的纵向搜索范围：从视线点往上找，再一路往下找「脚下有地、身体两格空」的格子。 */
    private static final int VIEW_SPOT_SCAN_UP = 2;
    private static final int VIEW_SPOT_SCAN_DOWN = 4;

    /** 走位时的移动速度修正（与 MeleeAttackGoal 的 1.3 相近）。 */
    private static final double VIEW_SPOT_SPEED = 1.25D;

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

    /** 攻击判定箱在垂直方向的额外膨胀（格）：让悬停在目标上方的觉醒态也够得着。 */
    private static final double VERTICAL_REACH = 2.0D;

    /**
     * 眼睛在模型空间中的最终世界位置，由模型几何量得（不是猜的）：
     * 头骨 cube 2 的 y 为 48～56 单位、前表面 z = −11 单位；但头和 cube 都带有 22.5° 的 X 轴旋转，
     * 所以眼睛中心实际落在脚底上方约 3.10 格、身前约 0.84 格处（不是未旋转的 3.25 / 0.66）。
     * 这里再多给约 0.1 格前向余量，避免粒子与脸部三角面在深度测试下打架；同时动画期间头部还会前后俯仰，
     * 余量也能保证红眼不会被头骨遮住。两眼左右各偏 0.16 格。客户端播放 Photon2 红眼特效时按这三个常量定位。
     */
    public static final double EYE_HEIGHT = 3.10D;
    public static final double EYE_FORWARD = 0.95D;
    public static final double EYE_HALF_SPACING = 0.16D;

    /**
     * 是否正在凝视锁定。
     *
     * <p>必须走同步数据：红眼特效由 Photon2 在<b>客户端</b>渲染，服务端的普通字段客户端读不到。</p>
     */
    private static final EntityDataAccessor<Boolean> DATA_GAZING =
            SynchedEntityData.defineId(GrievewraithEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("roar");
    /** 展翅：一次性播完并停在最后一帧（对应动画文件里的 {@code hold_on_last_frame}）。 */
    protected static final RawAnimation WING_SPREAD = RawAnimation.begin().thenPlayAndHold("wing_spread");
    /** 振翅：循环播放，飞行移动时使用。 */
    protected static final RawAnimation WING_FLAP = RawAnimation.begin().thenLoop("wing_flap");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 对视累计 tick（玩家持续看着它的时长；断视线 / 被反击立即清零）。 */
    private int gazeTicks;

    /** 视线已经断了多久（tick）；超过 {@link #GAZE_LOST_GRACE_TICKS} 才真的清零对视进度。 */
    private int gazeLostTicks;

    /** 当前对视的候选玩家（见 {@link #gazeCandidate()}）；两个对视行为目标共用。 */
    @Nullable
    private Player gazeCandidate;

    /** 上次真正查询候选玩家的 tick（初值让第一次查询立刻发生，而不是等 10 tick）。 */
    private int gazeCandidateScanTick = -GAZE_CANDIDATE_SCAN_TICKS;

    /** 同一 tick 内 {@link #gazeCandidate()} 已被调用过：直接返回缓存，避免 Gaze/Seek 重复工作。 */
    private int gazeCandidateCallTick = -1;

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
        builder.define(DATA_GAZING, false);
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

    /**
     * 陆地感染群系的默认变种。
     *
     * <p>按用户要求返回 {@link #VARIANT_DEFAULT}：<b>普通个体一律使用原始贴图，不做任何改色</b>。
     * 之前这里返回的是 {@code VARIANT_VINERIDDEN}（藤怨），于是怨林里正常刷出来的怨骸末影
     * 也顶着绿色的改色贴图。</p>
     */
    protected int defaultLandVariant() {
        return VARIANT_DEFAULT;
    }

    public int getBoneStacks() {
        return this.boneStacks;
    }

    // ---------- 目标与行为 ----------

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        // 对视：判定 + 侵蚀 + 处决。**故意不声明任何 Goal.Flag**，见 GazeGoal 的注释。
        this.goalSelector.addGoal(2, new GazeGoal(this));
        // 对视走位：只在「没有目标」时运行，因此不会压住 MeleeAttackGoal(4)，见 SeekGazeGoal 的注释。
        this.goalSelector.addGoal(3, new SeekGazeGoal(this));
        this.goalSelector.addGoal(3, new BlinkGoal(this));
        this.goalSelector.addGoal(3, new DiveGoal(this));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.3D, false));
        this.goalSelector.addGoal(5, new CollectRemainsGoal(this));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0D, 60));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // 这里**不再**有 NearestAttackableTargetGoal<Player>：怨骸末影默认对玩家中立，
        // 玩家只有在①对视满 5 秒（GazeGoal 在那一刻 setTarget）或②主动攻击它（hurt 立刻还手）
        // 时才会成为目标；被攻击后的追踪由 HurtByTargetGoal 按原版 TargetGoal 的距离规则收尾。
        // 非本模组生物仍然敌对（优先级 3，只占 TARGET 旗标，不碰 GazeGoal / MeleeAttackGoal(4) 的次序）。
        this.targetSelector.addGoal(3, new SpdPreyTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            spawnAmbientParticles();
            // 红眼特效（Photon2）已按需求整体移除，客户端只剩原版粒子与音效。
            return;
        }
        if (this.roarTicks > 0) {
            this.roarTicks--;
        }
        // 对视 / 挨打拿到的玩家目标，原版没有目标 AI 帮忙维护：跑远了就失去兴趣（见方法注释）。
        disengageLostPlayerTarget();
        validateCombatTarget();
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
        if (!tryTeleportBehind(target) || !isValidCombatTarget(target)) {
            this.setTarget(null);
            return;
        }
        if (target instanceof ServerPlayer serverPlayer) {
            SpdAdvancements.award(serverPlayer, SpdAdvancements.EXECUTED);
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        this.roarTicks = 30;
        // 处决的「感染爆发」技能演出随 Photon2 一起移除，伤害与效果照旧。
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

    /**
     * Find a usable execution/blink destination around the target. The random teleport API only checks
     * collision, so we additionally reject fluids, exposed rain, suffocating blocks and hot blocks.
     */
    @Nullable
    protected Vec3 findSafeTeleportPosition(LivingEntity target) {
        if (!isValidCombatTarget(target) || !(this.level() instanceof ServerLevel)) {
            return null;
        }
        Vec3 first = behindPosition(target);
        Vec3 look = target.getLookAngle();
        Vec3 back = new Vec3(-look.x, 0.0D, -look.z);
        if (back.lengthSqr() < 1.0E-4D) {
            back = new Vec3(0.0D, 0.0D, -1.0D);
        } else {
            back = back.normalize();
        }
        Vec3 side = new Vec3(-back.z, 0.0D, back.x);
        double[] angles = {-Math.PI / 4.0D, Math.PI / 4.0D, 0.0D, -Math.PI / 2.0D, Math.PI / 2.0D};
        double[] heights = {0.0D, -1.0D, 1.0D};
        for (double height : heights) {
            Vec3 candidate = first.add(0.0D, height, 0.0D);
            if (isSafeTeleportDestination(candidate)) {
                return candidate;
            }
        }
        for (double angle : angles) {
            Vec3 horizontal = back.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
            for (double height : heights) {
                Vec3 candidate = target.position().add(horizontal.scale(1.5D)).add(0.0D, height, 0.0D);
                if (isSafeTeleportDestination(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /** Teleport only after both target and destination have passed the server-side safety checks. */
    protected boolean tryTeleportBehind(LivingEntity target) {
        Vec3 destination = findSafeTeleportPosition(target);
        return destination != null && this.randomTeleport(destination.x, destination.y, destination.z, true);
    }

    private boolean isSafeTeleportDestination(Vec3 destination) {
        if (!(this.level() instanceof ServerLevel serverLevel)
                || !serverLevel.getWorldBorder().isWithinBounds(destination.x, destination.z)) {
            return false;
        }
        BlockPos feet = BlockPos.containing(destination);
        BlockPos head = feet.above();
        if (this.level().isRainingAt(feet)
                || !this.level().getFluidState(feet).isEmpty()
                || !this.level().getFluidState(head).isEmpty()) {
            return false;
        }
        if (isHarmfulTeleportBlock(feet) || isHarmfulTeleportBlock(head)) {
            return false;
        }
        AABB destinationBox = this.getBoundingBox().move(
                destination.x - this.getX(), destination.y - this.getY(), destination.z - this.getZ());
        return this.level().noCollision(this, destinationBox);
    }

    private boolean isHarmfulTeleportBlock(BlockPos pos) {
        var state = this.level().getBlockState(pos);
        return state.isSuffocating(this.level(), pos)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE);
    }

    /** A bounded target contract shared by goals, execution and weapon disruption. */
    protected boolean isValidCombatTarget(@Nullable LivingEntity target) {
        return target != null
                && target != this
                && target.isAlive()
                && !target.isRemoved()
                && target.level() == this.level()
                && !target.isInvulnerable()
                && (!(target instanceof Player player) || !player.isSpectator())
                && this.distanceToSqr(target) <= COMBAT_TARGET_RANGE * COMBAT_TARGET_RANGE;
    }

    private void validateCombatTarget() {
        LivingEntity target = this.getTarget();
        if (target == null || isValidCombatTarget(target)) {
            return;
        }
        this.setTarget(null);
        this.gazeTicks = 0;
        this.gazeLostTicks = 0;
        this.setGazing(false);
    }

    /** Called by the custom sword to give players a reliable way to break the wraith's attack rhythm. */
    public void disruptByGrudgeForgedWeapon(LivingEntity attacker) {
        if (this.level().isClientSide || !this.isAlive()) {
            return;
        }
        this.gazeTicks = 0;
        this.gazeLostTicks = 0;
        this.setGazing(false);
        this.blinkReadyTick = Math.max(this.blinkReadyTick, this.tickCount + WEAPON_DISRUPTION_COOLDOWN_TICKS);
        if (isValidCombatTarget(attacker)) {
            this.setTarget(attacker);
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.CRIT, this.getX(), this.getEyeY(), this.getZ(), 8, 0.35D, 0.35D, 0.35D, 0.08D);
        }
        playWraithSound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.35F);
    }

    public void playWraithSound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), event, SoundSource.HOSTILE, volume, pitch);
    }

    public boolean isGazing() {
        return this.entityData.get(DATA_GAZING);
    }

    private void setGazing(boolean value) {
        this.entityData.set(DATA_GAZING, value);
        // DATA_GAZING 仍然同步给客户端（它记录"这只末影正在对视"这个事实），
        // 原先消费它的红眼 Photon2 特效已按需求移除，现在没有客户端消费者。
    }

    // ---------- 对视：候选玩家与「玩家是否在看我」 ----------

    /**
     * 是否正忙着「逼玩家对视」：当前有对视候选玩家。
     *
     * <p>给 {@code SpdPreyTargetGoal} 用的让位开关：那个目标每次索敌都会把最近的猎物直接
     * {@code setTarget} 下去，而凝视只要有目标就结束（{@link GazeGoal} 要求 {@code getTarget() == null}），
     * 于是一只路过的牛 / 羊就能把玩家攒到一半的 5 秒对视打断 —— 表现同样是「它盯着我却不动手」。</p>
     */
    public boolean isBusyGazing() {
        return gazeCandidate() != null;
    }

    /**
     * 该实体能否进入「对视 → 处决」这条链：玩家、活着、同维度、<b>不是旁观者</b>。
     *
     * <p><b>这里刻意不排除创造模式</b>（原版「生物不主动招惹创造玩家」的惯例不适用）：对视是
     * 怨骸末影<b>唯一</b>的目标来源，把创造玩家挡在门外等于让整个核心机制在创造模式里不存在 ——
     * 玩家只会看到「它盯着我看，却永远不动手」，调试、录像时全都会撞上这一条。
     * 凝视本身必须是玩家主动对上的（站着不理它什么事都不会发生），所以放开创造模式是安全的；
     * 创造模式的无敌照旧由原版 {@code Player.hurt} 保证，伤害仍然进不去。</p>
     */
    private boolean canBeGazed(Entity candidate) {
        return candidate instanceof Player player
                && player.isAlive()
                && !player.isRemoved()
                && !player.isSpectator()
                && player.level() == this.level();
    }

    /**
     * 当前「对视」的候选玩家：{@link #FOLLOW_RANGE} 内、怨骸末影看得见、且符合 {@link #canBeGazed} 的最近玩家。
     *
     * <p>结果缓存 {@value #GAZE_CANDIDATE_SCAN_TICKS} tick 由 {@link GazeGoal} 与 {@link SeekGazeGoal}
     * 共用：两边都要这份数据，而实体查询本身没必要每 tick 做一次。两次重扫之间只做廉价的
     * 存活 / 距离检查；玩家躲到墙后最坏延迟 {@value #GAZE_CANDIDATE_SCAN_TICKS} tick 才失去候选，
     * 随后两个目标结束，行为交还给原版的那套。</p>
     */
    @Nullable
    private Player gazeCandidate() {
        // GazeGoal 与 SeekGazeGoal 会在一 tick 内各问一次；同一 tick 直接复用结果。
        if (this.tickCount == this.gazeCandidateCallTick) {
            return this.gazeCandidate;
        }
        this.gazeCandidateCallTick = this.tickCount;

        if (this.tickCount - this.gazeCandidateScanTick >= GAZE_CANDIDATE_SCAN_TICKS) {
            this.gazeCandidateScanTick = this.tickCount;
            Player nearest = this.level()
                    .getNearestPlayer(
                            this.getX(), this.getY(), this.getZ(), FOLLOW_RANGE, this::canBeGazed);
            this.gazeCandidate = nearest != null && isValidGazeCandidate(nearest) ? nearest : null;
            return this.gazeCandidate;
        }

        // 两次重扫之间只做“活着 / 距离 / 维度”这类零射线检测的廉价校验。视线遮挡最坏晚
        // GAZE_CANDIDATE_SCAN_TICKS tick 才发现，换掉的是每 tick 的无谓 hasLineOfSight 射线。
        if (this.gazeCandidate != null && !isCheaplyValidGazeCandidate(this.gazeCandidate)) {
            this.gazeCandidate = null;
        }
        return this.gazeCandidate;
    }

    /** 只做无射线检测的廉价有效性检查。 */
    private boolean isCheaplyValidGazeCandidate(Player player) {
        return canBeGazed(player) && this.distanceToSqr(player) <= FOLLOW_RANGE * FOLLOW_RANGE;
    }

    /** 候选玩家是否仍然有效：通过廉价检查后，再确认怨骸末影看得见它。 */
    private boolean isValidGazeCandidate(Player player) {
        return isCheaplyValidGazeCandidate(player) && this.getSensing().hasLineOfSight(player);
    }

    /**
     * 玩家是否正在「看着」怨骸末影（对视的一半）。
     *
     * <p>按「距离 → 视线锥 → 双向视线」的顺序做最省钱的判定：距离用
     * {@link #FOLLOW_RANGE} 限界，视线锥用 {@link #PLAYER_GAZE_CONE_COS}（方向取
     * 「玩家眼 → 怨骸眼」，与原版末影人判定同源），最后才做两次射线检测 ——
     * 两个方向都要通：玩家看得见它（否则只是隔着墙对着方向），它也看得见玩家
     * （它是知道有人在看它才开始「对瞪」的）。</p>
     */
    private boolean isPlayerLookingAtMe(Player player) {
        if (this.distanceToSqr(player) > FOLLOW_RANGE * FOLLOW_RANGE) {
            return false;
        }
        Vec3 toMyEyes = this.getEyePosition().subtract(player.getEyePosition());
        if (toMyEyes.lengthSqr() > 1.0E-4D
                && player.getLookAngle().dot(toMyEyes.normalize()) < PLAYER_GAZE_CONE_COS) {
            return false;
        }
        return player.hasLineOfSight(this) && this.getSensing().hasLineOfSight(player);
    }

    /**
     * 对视成为目标之后的收尾。
     *
     * <p>原版 {@code TargetGoal#canContinueToUse} 会在目标跑出 FOLLOW_RANGE 时放弃并
     * {@code setTarget(null)}，而这里的目标是 {@link GazeGoal} 直接设上去的，没有那条规则 ——
     * 不补的话玩家一旦被对视盯上就被永生追杀。所以自己补一次：玩家跑出 FOLLOW_RANGE、死亡、
     * 进旁观或换维度就失去兴趣，回到「寻找对视」状态；玩家下次再靠近会重新开始对视。</p>
     *
     * <p>判断用的是 {@link #canBeGazed} 而<b>不是</b> {@code canAttack}：后者对创造模式和和平难度
     * 一律返回 false，于是处决刚打完、下一 tick 就被这里清掉目标，表现是「它瞪完我一眼又变回雕像」。
     * 创造玩家现在会一直留在它的目标列表里，被它追、被它挥刀（伤害照旧被原版创造无敌吞掉）。</p>
     *
     * <p>玩家主动打过它就<b>不</b>在这里清：那种目标由 {@code HurtByTargetGoal}（继承原版
     * {@code TargetGoal} 的距离规则）负责维护与收尾，这里插手只会两边互相打架。</p>
     */
    private void disengageLostPlayerTarget() {
        if (!(this.getTarget() instanceof Player player)) {
            return;
        }
        if (this.getLastHurtByMob() == player) {
            return;
        }
        if (isValidCombatTarget(player)) {
            return;
        }
        this.setTarget(null);
        this.gazeTicks = 0;
        this.setGazing(false);
    }

    /**
     * 在玩家视线正前方找一个「站得住」的落点。
     *
     * <p>从玩家眼睛沿视线取 {@value #VIEW_SPOT_DISTANCE} 格处的点，再从它所在的那一格往上 / 往下找
     * 第一个「脚下有碰撞体、本格与上一格都空」的格子 —— 水平视线取整后正好落在玩家脚边的格子附近，
     * 所以向下扫就能落到地面上，不会把落点算在脚底板里。玩家正对着墙时那个点在墙体内，
     * 就沿视线往回退 {@value #VIEW_SPOT_BACKSTEP} 格重试，退到 {@value #VIEW_SPOT_MIN_DISTANCE} 格为止
     * （于是贴着墙站也算「进了视野」，而不是原地打转）。</p>
     *
     * <p>一次调用最多约 5 × 7 × 3 ≈ 100 次方块查询，而调用方每
     * {@code SeekGazeGoal#SPOT_RECOMPUTE_INTERVAL} tick 才调一次，因此不会每 tick 扫方块。</p>
     */
    @Nullable
    private BlockPos findViewSpot(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (double distance = VIEW_SPOT_DISTANCE;
                distance >= VIEW_SPOT_MIN_DISTANCE;
                distance -= VIEW_SPOT_BACKSTEP) {
            BlockPos base = BlockPos.containing(eye.add(look.scale(distance)));
            for (int dy = VIEW_SPOT_SCAN_UP; dy >= -VIEW_SPOT_SCAN_DOWN; dy--) {
                BlockPos candidate = base.offset(0, dy, 0);
                if (isStandingSpot(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /** 该格能不能站：脚下有碰撞形状，本格与上一格都是空的（用碰撞形状判定，台阶 / 半砖也算地面）。 */
    private boolean isStandingSpot(BlockPos pos) {
        Level level = this.level();
        return !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
    }

    /**
     * 玩家视线正中央的落点：闪现进视野用。
     *
     * <p>优先用 {@link #findViewSpot} 的地面落点（看得见、站得住）；玩家在飞、或者正对着一堵墙时
     * 那段视线上下都扫不到地面，就退而给出视线上的一个空中点 —— 原版 {@code randomTeleport}
     * 自己会把落点往下贴到最近的地面，所以「闪现到你眼前」这件事仍然成立，也绝不会把它塞进方块里。</p>
     */
    @Nullable
    private Vec3 findViewCenter(Player player) {
        BlockPos ground = findViewSpot(player);
        if (ground != null) {
            return Vec3.atBottomCenterOf(ground);
        }
        return player.getEyePosition().add(player.getLookAngle().scale(VIEW_SPOT_MIN_DISTANCE));
    }

    /**
     * 闪现到玩家的视线正中央，并立刻转头（含身体朝向）盯住玩家。
     *
     * <p>这是「逼玩家看见它」的手段：玩家一旦移开视线，它不再慢吞吞地走过去，而是直接
     * {@code randomTeleport} 到视线正中，转身正对玩家 —— 于是「不看它就没事」这条退路被堵死，
     * 玩家要么看它、要么一直被它闪现贴脸。原地会留一块怨渍块，落点有闪现音效。</p>
     *
     * <p>两条刻意的克制：这次闪现只在「玩家此刻没在看它」时发生（见 {@link SeekGazeGoal}），
     * 所以正常对视期间它不会乱动；{@code lookAt(...)} 传 360 表示一 tick 转到位，而不是慢慢扭头，
     * 免得刚闪现出来还背对着玩家。</p>
     *
     * @return 是否真的闪过去了；落点被判为不安全（例如正对墙、方块内）时返回 false，由调用方退回走位
     */
    private boolean blinkIntoView(Player player) {
        if (!canBeGazed(player)) {
            return false;
        }
        Vec3 center = findViewCenter(player);
        if (center == null || !isSafeTeleportDestination(center)) {
            return false;
        }
        if (!this.randomTeleport(center.x, center.y, center.z, true)) {
            return false;
        }
        // 只有瞬移成功才留下怨渍，避免失败尝试凭空消耗资源。
        depositStigma(1);
        this.lookAt(player, 360.0F, 360.0F);
        this.getLookControl().setLookAt(player, 360.0F, 360.0F);
        playWraithSound(SpdSounds.GRIEVEWRAITH_BLINK.get(), 1.0F, 0.6F);
        return true;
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
        // 垂直方向也要膨胀：原来只膨胀 X/Z，判定箱与目标的碰撞箱必须相交才算够得着，而觉醒态是
        // **悬停在目标上方**的，垂直落差直接把判定吃掉了——表现就是「它贴着你转却怎么也打不中」。
        return this.getBoundingBox().inflate(reach, VERTICAL_REACH, reach);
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
        // 俯冲落地的「黑潮」演出随 Photon2 一起移除，冲击波伤害与怨痕沉积照旧。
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
        // 挨打打断对视：只有「正在被它盯着的那位」还手才算打断。
        //
        // 原来这里是任何一次 hurt 都清零，而怨骸末影自己就会周期性受伤 —— 白天被阳光烫
        // （每 20 tick 2 点）、溺怨变种离水（每 20 tick 1 点）、站在怨棘上（每秒 1 点），
        // 任何一条都会让玩家的 5 秒计时每 20 tick 被打回 0，于是核心机制看起来完全失效：
        // 「它一直盯着我，却从不还手」。环境伤害、别的生物打的，都不该算玩家打断了凝视。
        if (attacker != null && attacker == this.gazeCandidate) {
            this.gazeTicks = 0;
            this.setGazing(false);
        }
        // 反击：谁打我我就立刻打回去，不用等 5 秒对视。
        // 判断同样放宽到 canBeGazed（创造模式的玩家也能把它打醒），其余生物照旧走原版 canAttack。
        if (attacker instanceof LivingEntity living
                && living != this
                && living.isAlive()
                && (this.canAttack(living) || canBeGazed(living))) {
            this.setTarget(living);
        }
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
     * 怨恨对视：判定「玩家是否正在看它」，并把对视维持成 5 秒的倒计时。
     *
     * <p><b>本目标刻意不声明任何 {@code Goal.Flag}</b>（这是承重设计）：不声明旗标，它就不会经
     * {@code GoalSelector} 的 lockedFlags 抢走 MOVE / LOOK。早先在这里声明 LOOK 曾把优先级 4 的
     * {@code MeleeAttackGoal} 永久挡在门外（它需要 MOVE + LOOK，而当时的凝视只要目标非空就一直
     * 满足 canUse，属于「低优先级的旗标被高优先级目标长期占住」），表现就是怨骸末影只会闪现 /
     * 处决、从不近战。对视这里只是「看 + 计时 + 施加侵蚀」，直接调 {@code getLookControl()}
     * 就够；真正需要 MOVE 旗标的走位交给优先级 3 的 {@link SeekGazeGoal}。</p>
     *
     * <p>节奏：玩家开始看它的第 1 tick 放凝视音效并把 {@code DATA_GAZING} 置真（客户端红眼
     * 因此点燃，false→true 的那一瞬还会爆燃一次）；按当前难度到点后挂上「怨念侵蚀」并逐级加深；
     * 盯满当前难度要求的时长（见 {@link #gazeExecuteTicks()}，普通档 5 秒）时把玩家设为目标
     * 并 {@link GrievewraithEntity#performExecute}。视线一断就清零、红眼熄回余烬。</p>
     */
    private static final class GazeGoal extends Goal {
        private final GrievewraithEntity wraith;

        private GazeGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            // 故意不调用 setFlags：理由见类注释。
        }

        /**
         * 只在「还没有目标」时进行对视。
         *
         * <p>这条判断同时是 <b>MeleeAttackGoal(4) 不会被饿死</b>的保证：一旦有了目标（猎物、
         * 打过它的玩家、或对视达成后的玩家），本目标立刻退出，不占任何旗标。</p>
         */
        @Override
        public boolean canUse() {
            return this.wraith.getTarget() == null && this.wraith.gazeCandidate() != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            this.wraith.gazeTicks = 0;
            this.wraith.gazeLostTicks = 0;
            this.wraith.setGazing(false);
        }

        @Override
        public void tick() {
            // 每 GAZE_CHECK_INTERVAL_TICKS 才做一次昂贵的方向锥 + 双向射线检测；
            // gazeTicks 按实际经过的 tick 数累加，因此“5 秒对视”的阈值不变。
            if ((this.wraith.tickCount + this.wraith.getId()) % GAZE_CHECK_INTERVAL_TICKS != 0) {
                return;
            }
            Player player = this.wraith.gazeCandidate();
            if (player == null) {
                return;
            }
            // 对视是双向的：它也一直盯着玩家。
            this.wraith.getLookControl().setLookAt(player, 30.0F, 30.0F);
            if (!this.wraith.isPlayerLookingAtMe(player)) {
                // 视线断了，但先给 GAZE_LOST_GRACE_TICKS 的宽限：原版 hasLineOfSight 的射线会被
                // 路过的生物 / 粒子 / 玩家一瞬间的手抖打断一 tick，立刻清零会让 5 秒永远攒不满
                // （表现就是「它一直盯着我却不还手」）。宽限内保留进度与红眼，过期才真的打断。
                this.wraith.gazeLostTicks += GAZE_CHECK_INTERVAL_TICKS;
                if (this.wraith.gazeLostTicks < GAZE_LOST_GRACE_TICKS) {
                    return;
                }
                if (this.wraith.gazeTicks > 0 && player instanceof ServerPlayer serverPlayer) {
                    SpdAdvancements.award(serverPlayer, SpdAdvancements.GAZE_BREAK);
                }
                this.wraith.gazeTicks = 0;
                this.wraith.gazeLostTicks = 0;
                this.wraith.setGazing(false);
                return;
            }
            this.wraith.gazeLostTicks = 0;
            this.wraith.gazeTicks += GAZE_CHECK_INTERVAL_TICKS;
            // 对视进行中：眼中的恨火点燃（客户端 Photon2 特效据此播放）。
            this.wraith.setGazing(true);
            if (this.wraith.gazeTicks <= GAZE_CHECK_INTERVAL_TICKS) {
                // 刚对上眼就播放心跳/嗡鸣（音频约 7.8 秒，覆盖普通档的 5 秒对视并在处决后有余韵）；
                // 移开视线会清零计时，重新对上眼时重放。
                this.wraith.playWraithSound(SpdSounds.GRIEVEWRAITH_GAZE.get(), 1.0F, 1.0F);
            }
            applyErosion(player);
            if (this.wraith.gazeTicks >= gazeExecuteTicks()) {
                // 对视时长攒满（普通档 5 秒）：这一刻才把玩家变成目标，并立刻兑现处决 / 怨恨收割。
                this.wraith.gazeTicks = 0;
                this.wraith.setGazing(false);
                if (this.wraith.isValidCombatTarget(player)) {
                    this.wraith.setTarget(player);
                    this.wraith.performExecute(player);
                } else {
                    this.wraith.gazeTicks = 0;
                    this.wraith.setGazing(false);
                }
            }
        }

        /** 对视期间持续加深「怨念侵蚀」：驱动屏幕血红扭曲与每秒掉血。 */
        private void applyErosion(Player player) {
            int step = gazeErosionStepTicks();
            int elapsed = this.wraith.gazeTicks - gazeErosionStartTicks();
            if (elapsed < 0 || elapsed % step != 0) {
                return;
            }
            int amplifier = Math.min(GrudgeGazeEffect.MAX_AMPLIFIER, elapsed / step);
            player.addEffect(new MobEffectInstance(
                    Spd.GRUDGE_GAZE, GrudgeGazeEffect.REFRESH_TICKS, amplifier, false, true, true));
        }
    }

    /**
     * 对视走位：让玩家「一抬头就看见它」—— 玩家没在看它时，直接闪现到玩家视线正中央并转身盯住玩家；
     * 闪现落点不安全（正对墙、没有安全落脚点）时才退回原来的走位，走到视线正前方去。
     *
     * <p><b>为什么它可以持有 MOVE 旗标</b>（上一版正是栽在旗标上，这里逐条说明）：</p>
     * <ul>
     *   <li>它只在 {@code getTarget() == null} 时运行，而 {@code MeleeAttackGoal}(4)、
     *       {@code BlinkGoal}(3)、{@code DiveGoal}(3) <b>全部以「有目标」为前提</b>，
     *       所以它运行期间这三位根本不可能在跑 —— 不存在「优先级 3 的 MOVE 压死优先级 4 的近战」。</li>
     *   <li>它只占 MOVE，不占 LOOK：朝向由 {@link GazeGoal} 用 {@code getLookControl()} 直接写。</li>
     *   <li>一旦有了目标（对视达成 / 挨打 / 猎物 AI 选中别的生物），下一 tick 的清理阶段就会
     *       结束它并释放 MOVE，而 {@code GoalSelector} 的清理阶段排在更新阶段之前，
     *       所以 {@code MeleeAttackGoal} 能在同一 tick 立刻接管。</li>
     *   <li>对视已经建立（{@link GrievewraithEntity#isGazing()}）时它<b>继续运行但站定不动</b>：
     *       MOVE 旗标一直被占着，{@code RandomStrollGoal}(6) 就没法在「对瞪」的时候把它领走。</li>
     * </ul>
     *
     * <p><b>「一直尝试与我对视」</b>：每 {@value #SPOT_RECOMPUTE_INTERVAL} tick 重算一次，
     * 只要玩家此刻没在看它（{@code isPlayerLookingAtMe} 为假），就再闪一次到视线正中 ——
     * 玩家越躲视线，它越往眼前钻；玩家一旦对上眼，它就站定把 5 秒计时跑完。
     * 旧版的「连续失败 8 次就放弃精确走位、改成直线扑人」已经删掉：那条退路会让它去追人而不是
     * 继续逼视，与现在的需求相反；闪现本身就是兜底（它不需要路）。</p>
     */
    private static final class SeekGazeGoal extends Goal {
        /** 隔多少 tick 重算一次落点（也是扫方块 / 闪现的节奏，避免每 tick 扫描与瞬移）。 */
        private static final int SPOT_RECOMPUTE_INTERVAL = 20;
        /** 距离落点多近算「已经站进它的视野」。 */
        private static final double SPOT_REACHED_SQR = 2.25D;

        private final GrievewraithEntity wraith;

        /** 当前盯着的落点（只用于走位兜底）。 */
        @Nullable
        private BlockPos spot;

        /** 上次重算落点的 tick。 */
        private int lastSpotTick;

        private SeekGazeGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            // 有目标就让位给近战 / 闪现 / 俯冲（这是不饿死 MeleeAttackGoal(4) 的关键）。
            return this.wraith.getTarget() == null && this.wraith.gazeCandidate() != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void stop() {
            this.spot = null;
            this.wraith.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player player = this.wraith.gazeCandidate();
            if (player == null) {
                return;
            }
            if (this.wraith.isGazing()) {
                // 对视已经建立：站定对瞪（继续占着 MOVE，别让游荡行为把它带走）。
                this.wraith.getNavigation().stop();
                return;
            }
            seek(player);
        }

        private void seek(Player player) {
            // 没到重算时间就什么都不做：要么刚闪过去站着，要么还在走向落点。
            if (this.wraith.tickCount - this.lastSpotTick < SPOT_RECOMPUTE_INTERVAL) {
                return;
            }
            this.lastSpotTick = this.wraith.tickCount;

            // 玩家此刻正看着它（视线锥 + 双向视线都通）：站着别动，让 5 秒计时跑完。
            // 任何走位 / 闪现都只会把它自己带出玩家视线、把进度打回 0，所以这一步排在最前面。
            if (this.wraith.isPlayerLookingAtMe(player)) {
                this.spot = null;
                this.wraith.getNavigation().stop();
                return;
            }

            // 玩家没在看它（或者刚移开视线）：直接闪现到视线正中央，逼玩家「一抬头就看见它」。
            // 这是「它会一直尝试与我对视」的实现 —— 每 SPOT_RECOMPUTE_INTERVAL tick 重试一次，
            // 玩家越是躲视线，它越是往你眼前钻。
            if (this.wraith.blinkIntoView(player)) {
                this.spot = null;
                return;
            }

            // 闪现不出去（落点不安全 / 目标维度没区块）：退回原来的走位逻辑。
            BlockPos previous = this.spot;
            BlockPos fresh = this.wraith.findViewSpot(player);
            if (fresh == null) {
                this.spot = null;
                return;
            }
            this.spot = fresh;
            if (this.wraith.position().distanceToSqr(Vec3.atBottomCenterOf(fresh)) <= SPOT_REACHED_SQR) {
                // 已经站进玩家视野：原地等它抬头即可。
                return;
            }
            // 落点没变且当前路径还在走：不要每 20 tick 重跑一次 A*，等路径结束或目标落点变化。
            if (this.wraith.getNavigation().isDone() || previous == null || !previous.equals(fresh)) {
                this.wraith.getNavigation().moveTo(fresh.getX() + 0.5D, fresh.getY(), fresh.getZ() + 0.5D, VIEW_SPOT_SPEED);
            }
        }
    }

    /** 怨恨闪现：目标较远时瞬移到其背后或侧方，原地留怨渍块、落点放冲击波。 */
    private static final class BlinkGoal extends Goal {
        private final GrievewraithEntity wraith;
        @Nullable
        private Vec3 destination;

        private BlinkGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.wraith.getTarget();
            if (!this.wraith.isValidCombatTarget(target)
                    || this.wraith.tickCount < this.wraith.blinkReadyTick
                    || this.wraith.distanceToSqr(target) <= 16.0D
                    || this.wraith.distanceToSqr(target) > BLINK_RANGE * BLINK_RANGE) {
                this.destination = null;
                return false;
            }
            this.destination = this.wraith.findSafeTeleportPosition(target);
            return this.destination != null;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            LivingEntity target = this.wraith.getTarget();
            Vec3 destination = this.destination;
            this.destination = null;
            if (!this.wraith.isValidCombatTarget(target)
                    || destination == null
                    || !(this.wraith.level() instanceof ServerLevel server)
                    || !this.wraith.randomTeleport(destination.x, destination.y, destination.z, true)) {
                return;
            }
            // 只有瞬移成功才留下液态金属残留并进入冷却。
            this.wraith.depositStigma(1);
            this.wraith.blinkReadyTick = this.wraith.tickCount + BLINK_COOLDOWN_TICKS;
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
            return this.wraith.isValidCombatTarget(target)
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
            if (!this.wraith.isValidCombatTarget(target)) {
                this.wraith.setDiving(false);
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
