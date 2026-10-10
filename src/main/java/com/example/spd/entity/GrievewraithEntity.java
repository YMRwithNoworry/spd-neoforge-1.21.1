package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.advancement.SpdAdvancements;
import com.example.spd.difficulty.SpdDifficulty;
import com.example.spd.difficulty.SpdDifficultyState;
import com.example.spd.effect.BleedEffect;
import com.example.spd.effect.GrudgeGazeEffect;
import com.example.spd.effect.MindErosionEffect;
import com.example.spd.entity.ai.GrievewraithState;
import com.example.spd.entity.ai.GrievewraithTeleportPlanner;
import com.example.spd.entity.ai.HatredProfile;
import com.example.spd.entity.ai.HatredTracker;
import com.example.spd.sound.SpdSounds;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.entity.Mob;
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
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 怨骸末影（感染末影人）：被液态金属与怨恨吞掉的末影人。
 *
 * <p><b>这一版的核心是「仇恨」而不是「对视」。</b>旧版它默认对玩家中立，要先把自己挪进玩家视线、
 * 逼玩家看它 5 秒才动手 —— 那套行为读起来像"仪式"，不像"憎恨"。现在它是一只会<b>主动、持续、
 * 越来越疯</b>地追杀目标的感染末影人：目标由一套独立的仇恨值决定，行为由一个状态机驱动，
 * 而"怎么走、怎么打"仍然全部交给原版 Goal 与寻路。</p>
 *
 * <h3>仇恨（{@link HatredTracker} / {@link HatredProfile}）</h3>
 * <p>仇恨不是距离函数：看得见目标缓慢累积、<b>被打一下大幅累积（伤害越高加得越多）</b>、
 * 附近有生物死亡时累积、长时间接近不了目标时累积。累积之后先有一段完全不衰减的静默期
 * （需求："短时间内不会自然消失"），过期才慢慢掉。因此"目标跑远"只会停止累积，<b>不会立刻解除锁定</b>。</p>
 *
 * <h3>状态机（{@link GrievewraithState}）</h3>
 * <p>{@code IDLE → TARGET_SCAN → TARGET_LOCK → STARE → CHASE → POSITIONING / TELEPORT_ATTACK /
 * MELEE_ATTACK / EVADE}，{@code ENRAGED} 与 {@code DESPERATE} 是叠加在它们之上的愤怒层。
 * 转移条件集中在 {@link #updateState()} 一处，方便读懂也方便调参。</p>
 *
 * <h3>瞬移（{@link GrievewraithTeleportPlanner}）</h3>
 * <p>五类：追击拦截（预测目标前方）、侧翼（破绕圈）、背刺（背后伏击并立刻攻击）、
 * 躲避（挨重击后拉开）、狂暴（低血量绕圈压迫）。落点统一过一遍安全检查：不进方块、不进虚空、
 * 优先可站立、优先还能打到目标；并且有<b>硬冷却 + 连击惩罚 + 每 tick 搜索名额</b>三道闸，
 * 保证"不会无限瞬移"、多只同屏也不会把方块查询堆爆。</p>
 *
 * <h3>保留的旧内容</h3>
 * <p>模型 / 贴图 / 动画 / 四种变种 / 掉落 / 免疫（摔落、中毒、流血）/ 可燃（火伤加成）/
 * 溺怨的缺水缺血 / 烬怨的免疫火与落地引燃 / 怨恨拾骨 / 高空俯冲 / 镰刃与突刺的三段攻击节奏，
 * 以及"处决闪现"（{@link #performExecute}）与觉醒态（{@link AwakenedGrievewraithEntity}）都照旧。</p>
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
    /** 旧版存档里的对视计时；现在只用来读旧档，不再写回。 */
    private static final String NBT_LEGACY_GAZE_TICKS = "SpdGazeTicks";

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

    /** 瞬移落点冲击波半径与击退强度。 */
    private static final double BLINK_SHOCKWAVE_RADIUS = 3.0D;
    private static final double BLINK_SHOCKWAVE_PUSH = 0.7D;

    /** 被"怨铸剑"打断后的额外瞬移冷却（tick）。 */
    private static final int WEAPON_DISRUPTION_COOLDOWN_TICKS = 20;

    /** 拾骨：最多 3 层。 */
    private static final int MAX_BONE_STACKS = 3;
    private static final float BONE_HEAL = 6.0F;

    /**
     * 原版 {@code Mob.getAttackBoundingBox} 用固定常量 {@code DEFAULT_ATTACK_REACH}（= √2.04 − 0.6 ≈ 0.83）
     * 膨胀碰撞箱，等价于"中心到中心约 1.43 格"。设计稿要求怨骸末影的镰刀有 3.5 格，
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
     * 余量也能保证红眼不会被头骨遮住。两眼左右各偏 0.16 格。
     */
    public static final double EYE_HEIGHT = 3.10D;
    public static final double EYE_FORWARD = 0.95D;
    public static final double EYE_HALF_SPACING = 0.16D;

    /**
     * 是否正在"锁定 / 注视"某个目标。
     *
     * <p>走同步数据是因为它代表一个有观感意义的瞬时状态（将来要挂客户端表现时直接读它）；
     * 原先消费它的红眼 Photon2 特效已按需求移除。</p>
     */
    private static final EntityDataAccessor<Boolean> DATA_LOCKING =
            SynchedEntityData.defineId(GrievewraithEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("roar");
    /** 展翅：一次性播完并停在最后一帧（对应动画文件里的 {@code hold_on_last_frame}）。 */
    protected static final RawAnimation WING_SPREAD = RawAnimation.begin().thenPlayAndHold("wing_spread");
    /** 振翅：循环播放，飞行移动时使用。 */
    protected static final RawAnimation WING_FLAP = RawAnimation.begin().thenLoop("wing_flap");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    // ---------- 仇恨 AI 的运行时状态 ----------

    /** 独立仇恨值。 */
    private final HatredTracker hatred = new HatredTracker();

    /** 当前状态机的状态。 */
    private GrievewraithState state = GrievewraithState.IDLE;

    /** 当前状态已经持续了多少 tick。 */
    private int stateTicks;

    /** 本次锁定 / 注视总共要持续多少 tick（进入状态时随机决定）。 */
    private int stateDuration;

    /** 下一次允许瞬移的 tick。 */
    private int blinkReadyTick;

    /** 连续瞬移了几次（达到 {@link HatredProfile#BLINK_CHAIN_LIMIT} 后强制走一次近战）。 */
    private int blinkChain;

    /** 下一次允许"远距离追击瞬移"的 tick。 */
    private int longBlinkReadyTick;

    /** 下一次允许躲避瞬移的 tick。 */
    private int evadeReadyTick;

    /** 距离上次成功接近目标已经过了多少 tick（用于"长时间无法接近"加恨）。 */
    private int stallTicks;

    /** 连续没打中的次数（用于"连续攻击失败就换个角度接近"）。 */
    private int failedAttacks;

    /** 命中之后主动拉开的剩余 tick（形成"打一下 → 退开 → 再来"的节奏）。 */
    private int retreatTicks;

    /** 走位绕行时选的绕行方向（±1），避免每次都往同一边绕。 */
    private int circleDirection = 1;

    /** 已嵌入骨架的残骸层数。 */
    private int boneStacks;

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
                .add(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get(), INTERACTION_RANGE);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_VARIANT, VARIANT_DEFAULT);
        this.entityData.define(DATA_LOCKING, false);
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
     * <p>按用户要求返回 {@link #VARIANT_DEFAULT}：<b>普通个体一律使用原始贴图，不做任何改色</b>。</p>
     */
    protected int defaultLandVariant() {
        return VARIANT_DEFAULT;
    }

    public int getBoneStacks() {
        return this.boneStacks;
    }

    /**
     * 给外部（自检、指令、事件监听器）读仇恨与状态用。
     *
     * <p>暴露这两个只读入口是有意的：这套 AI 的行为几乎全是"数值 → 手感"，出问题时第一件要做的事
     * 就是看它现在的仇恨与状态，而不是猜。</p>
     */
    public HatredTracker hatredTracker() {
        return this.hatred;
    }

    /**
     * 当前状态机的<b>对外</b>状态。
     *
     * <p>愤怒层（{@link GrievewraithState#ENRAGED} / {@link GrievewraithState#DESPERATE}）是叠加在
     * 基础状态之上的，所以这里按优先级把它们作为对外可见的状态报出去
     * （DESPERATE &gt; ENRAGED &gt; 基础状态）。这样"状态机有几个状态"与需求里那张列表对得上，
     * 日志与自检也能一眼看出"它现在是不是疯了"；而"到底在追还是在打"仍然由 {@link #state} 决定，
     * 两件事不混。</p>
     */
    public GrievewraithState aiState() {
        if (this.desperateSkin) {
            return GrievewraithState.DESPERATE;
        }
        if (this.enragedSkin) {
            return GrievewraithState.ENRAGED;
        }
        return this.state;
    }

    // ==================================================================
    // 状态机：唯一决定"它现在打算做什么"
    // ==================================================================

    /**
     * 每 tick 推进状态机。整个仇恨 AI 的"大脑"就是这一个方法，所有状态转移都写在这里，
     * 而不是散在若干 Goal 的 canUse 里 —— 那样最难过的是"为什么它忽然不追我了"。
     */
    private void updateState() {
        LivingEntity target = this.getTarget();
        boolean hasValidTarget = isValidCombatTarget(target);

        // 目标失效：只有"确实不该再追了"才清仇恨（死亡 / 换维度 / 被移除）。
        // 单纯跑远<b>不</b>清 —— 需求明确要求"目标逃跑不应快速丢失目标"。
        if (target != null && !hasValidTarget) {
            if (!target.isAlive() || target.isRemoved() || target.level() != this.level()) {
                this.hatred.onTargetLost(HatredProfile.TARGET_DEATH_BONUS);
                this.setTarget(null);
                target = null;
                hasValidTarget = false;
            }
        }

        // 仇恨自然衰减到 0 且目标已不可达：回到 IDLE。
        if (!hasValidTarget && !this.hatred.isHunting() && this.hatred.value() <= 0.0D) {
            // 彻底放弃追击：注视进度也一并归零（下一次锁定时从头开始）。
            this.stareTicks = 0;
            transitionTo(GrievewraithState.IDLE);
            return;
        }

        // 状态迁移。
        switch (this.state) {
            case IDLE -> {
                // 低频扫描交给 HatredTargetGoal；这里只等它把目标设进来。
                if (hasValidTarget) {
                    transitionTo(GrievewraithState.TARGET_SCAN);
                }
            }
            case TARGET_SCAN -> {
                if (!hasValidTarget) {
                    transitionTo(GrievewraithState.IDLE);
                } else {
                    transitionTo(GrievewraithState.TARGET_LOCK);
                }
            }
            case TARGET_LOCK -> {
                // 锁定凝视：站定 + 完全转身 + 音效，0.2～0.6 秒后进入追杀。
                faceTarget(target);
                if (!hasValidTarget) {
                    transitionTo(GrievewraithState.IDLE);
                } else if (this.stateTicks >= this.stateDuration) {
                    transitionTo(GrievewraithState.CHASE);
                }
            }
            case STARE -> {
                // 近距离仇恨注视：面向目标 + 轻微抖动 + 低沉声音，0.5～1.5 秒后突然动手。
                faceTarget(target);
                applyStareTremble();
                tickStareSound();
                applyStareErosion(target);
                if (!hasValidTarget) {
                    transitionTo(GrievewraithState.IDLE);
                } else if (this.stateTicks >= this.stateDuration) {
                    // "突然"：注视结束的这一刻直接尝试瞬移打击，而不是慢悠悠走过去。
                    transitionTo(GrievewraithState.TELEPORT_ATTACK);
                }
            }
            case CHASE, POSITIONING -> {
                if (!hasValidTarget) {
                    transitionTo(GrievewraithState.IDLE);
                    return;
                }
                // 贴脸了就走近战；被打了就交给 EVADE（见 hurt 里的转移）。
                // retreatTicks > 0 表示"刚打完、正在后撤"：这段时间不进入近战，交给 RetreatGoal 走位。
                if (this.retreatTicks > 0) {
                    return;
                } else if (distanceTo(target) <= meleeRange(target)) {
                    transitionTo(GrievewraithState.MELEE_ATTACK);
                } else if (shouldEnterStare(target)) {
                    enterStare();
                } else if (this.state == GrievewraithState.CHASE && shouldUseTeleport(target)) {
                    transitionTo(GrievewraithState.TELEPORT_ATTACK);
                }
            }
            case TELEPORT_ATTACK -> {
                // 瞬移是一次性的动作：执行完立刻回到追杀 / 近战。
                if (!hasValidTarget) {
                    transitionTo(GrievewraithState.IDLE);
                } else if (this.stateTicks >= 2) {
                    transitionTo(distanceTo(target) <= meleeRange(target)
                            ? GrievewraithState.MELEE_ATTACK
                            : GrievewraithState.CHASE);
                }
            }
            case MELEE_ATTACK -> {
                if (!hasValidTarget) {
                    transitionTo(GrievewraithState.IDLE);
                } else if (distanceTo(target) > meleeRange(target) * 1.6D) {
                    transitionTo(GrievewraithState.CHASE);
                } else if (this.stateTicks > 100) {
                    // 贴身僵持太久（互相卡位）：换个角度重新接近。
                    transitionTo(GrievewraithState.POSITIONING);
                }
            }
            case EVADE -> {
                if (this.stateTicks >= this.stateDuration) {
                    transitionTo(hasValidTarget ? GrievewraithState.CHASE : GrievewraithState.IDLE);
                }
            }
            case ENRAGED, DESPERATE -> {
                // 防御性兜底。正常路径下 `state` 永远不会是这两个值：愤怒层由 refreshRageLayer()
                // 记在 enragedSkin / desperateSkin 上，只通过 aiState() 对外报出（见该方法）。
                // 万一将来有人直接改了 state，这里把它拉回正常行为，而不是让它永远卡在愤怒层分支里。
                transitionTo(hasValidTarget ? GrievewraithState.CHASE : GrievewraithState.IDLE);
            }
        }
    }

    /**
     * 把愤怒层叠到状态机上。
     *
     * <p>愤怒不是独立的行为状态，而是"改阈值"的叠加层，所以这里按优先级选一个对外可见的状态名
     * （DESPERATE &gt; ENRAGED），实际的数值缩放发生在 {@link #speedMultiplier()} 等地方。</p>
     */
    private void refreshRageLayer() {
        boolean desperate = this.hatred.isDesperate()
                || this.getHealth() < this.getMaxHealth() * HatredProfile.ENRAGE_HEALTH_FRACTION * 0.5F;
        boolean enraged = desperate
                || this.hatred.isEnraged()
                || this.getHealth() < this.getMaxHealth() * HatredProfile.ENRAGE_HEALTH_FRACTION;
        setEnragedSkin(enraged, desperate);
    }

    /** 愤怒层的可见状态（供日志 / 自检 / 将来的客户端表现读取）。 */
    private boolean enragedSkin;
    private boolean desperateSkin;

    private void setEnragedSkin(boolean enraged, boolean desperate) {
        this.enragedSkin = enraged;
        this.desperateSkin = desperate;
        if (desperate) {
            this.entityData.set(DATA_LOCKING, true);
        }
    }

    /** 是否处于"仇恨暴走"（生命 &lt; 30% 或仇恨过高）。 */
    public boolean isEnragedSkin() {
        return this.enragedSkin;
    }

    /** 是否处于垂死反扑。 */
    public boolean isDesperateSkin() {
        return this.desperateSkin;
    }

    // ---------- 状态转移工具 ----------

    private void transitionTo(GrievewraithState next) {
        if (this.state == next) {
            this.stateTicks++;
            return;
        }
        exitState(this.state);
        this.state = next;
        this.stateTicks = 0;
        enterState(next);
    }

    private void enterState(GrievewraithState next) {
        switch (next) {
            case TARGET_LOCK -> {
                // 0.2～0.6 秒的锁定凝视：这段时间站定不动，只转身 + 放音效。
                this.stateDuration = randomDuration(HatredProfile.LOCK_MIN_TICKS, HatredProfile.LOCK_MAX_TICKS);
                this.getNavigation().stop();
                setLocking(true);
                // "发现目标"的音效：低沉、扭曲的末影人音，让锁定这件事被听见。
                playWraithSound(SoundEvents.ENDERMAN_STARE, 1.2F, 0.55F);
            }
            case STARE -> {
                this.stateDuration = randomDuration(HatredProfile.STARE_MIN_TICKS, HatredProfile.STARE_MAX_TICKS);
                this.getNavigation().stop();
                setLocking(true);
            }
            case EVADE -> {
                this.stateDuration = 12;
                performTeleport(GrievewraithTeleportPlanner.Style.EVADE);
            }
            case TELEPORT_ATTACK -> {
                setLocking(false);
                executeTeleportAttack();
            }
            default -> {
            }
        }
    }

    private void exitState(GrievewraithState previous) {
        switch (previous) {
            case TARGET_LOCK, STARE -> {
                setLocking(false);
                this.failedAttacks++;
            }
            default -> {
            }
        }
    }

    /** 取 [min, max] 闭区间里的一个随机时长（tick）。锁定与注视的时长都走这里。 */
    private int randomDuration(int min, int max) {
        return min + this.random.nextInt(Math.max(1, max - min + 1));
    }

    // ==================================================================
    // 目标选择：由仇恨值决定，而不是由距离决定
    // ==================================================================

    /**
     * 扫描并选出"最该恨"的目标。
     *
     * <p>选择依据不是最近的，而是<b>仇恨分最高</b>的：距离只作为一项惩罚参与打分
     * （{@link HatredProfile#DISTANCE_PENALTY_PER_BLOCK}），所以一只近处的牛未必比远处
     * 打过它一次的玩家更值得恨。这正是需求里"仇恨不仅由距离决定"的实现。</p>
     *
     * <p>已经有目标时不会随便换：只有当候选的分数比当前高出
     * {@link HatredProfile#SWITCH_TARGET_MARGIN} 才切，避免在两个目标之间来回抖。</p>
     */
    private void scanForTarget() {
        if (!isScanTick()) {
            return;
        }
        LivingEntity current = this.getTarget();
        double currentScore = current != null && isValidCombatTarget(current)
                ? scoreCandidate(current)
                : Double.NEGATIVE_INFINITY;

        LivingEntity best = current != null && isValidCombatTarget(current) ? current : null;
        double bestScore = currentScore;

        AABB area = this.getBoundingBox().inflate(scanRange(), HatredProfile.SCAN_VERTICAL_RANGE, scanRange());
        for (LivingEntity candidate : this.level().getEntitiesOfClass(LivingEntity.class, area, this::isHateable)) {
            double score = scoreCandidate(candidate);
            if (score > bestScore + (best == null ? 0.0D : HatredProfile.SWITCH_TARGET_MARGIN)) {
                best = candidate;
                bestScore = score;
            }
        }

        if (best != null && best != current) {
            this.setTarget(best);
            // 换目标等于"重新锁定"：先凝视，再追。
            transitionTo(GrievewraithState.TARGET_SCAN);
        }
    }

    /**
     * 候选资格：活着、同维度、非旁观者的活体。
     *
     * <p>与旧版最大的区别是这里<b>没有</b>"是不是玩家 / 是不是同类"的过滤 —— 需求要求它能攻击
     * 玩家、村民、动物、其他普通怪物，<b>也包括其他末影人</b>。玩家在创造模式下也照样会被恨上
     * （创造无敌由原版保证伤害进不去），只有旁观者被排除。</p>
     */
    private boolean isHateable(LivingEntity candidate) {
        if (candidate == this
                || !candidate.isAlive()
                || candidate.isRemoved()
                || candidate.level() != this.level()
                || candidate.isInvulnerable()) {
            return false;
        }
        if (candidate instanceof Player player) {
            return !player.isSpectator();
        }
        return true;
    }

    /**
     * 候选的仇恨分：基础敌意 − 距离惩罚 + 已有仇恨 + "它就在我眼前"的加成。
     *
     * <p>被攻击过的目标（{@code lastHurtByMob}）会拿到额外分数 —— 这就是"被攻击后立即获得
     * 极高仇恨"在选择阶段的体现（数值上的大头在 {@link HatredTracker#onHurt} 里）。</p>
     */
    private double scoreCandidate(LivingEntity candidate) {
        double distance = distanceTo(candidate);
        double score = HatredProfile.BASE_HOSTILITY
                - distance * HatredProfile.DISTANCE_PENALTY_PER_BLOCK
                + this.hatred.value();
        if (this.getLastHurtByMob() == candidate) {
            score += HatredProfile.HURT_BASE_HATRED;
        }
        if (this.getSensing().hasLineOfSight(candidate)) {
            score += HatredProfile.VISIBLE_GAIN_PER_TICK * 20.0D;
        }
        return score;
    }

    /** 扫描相位错开：用实体 id 让同一批刷出来的末影人不要同 tick 查询实体。 */
    private boolean isScanTick() {
        return (this.tickCount + this.getId()) % HatredProfile.SCAN_INTERVAL_TICKS == 0;
    }

    /** 仇恨范围：暴走时更远（需求："仇恨范围增加"）。 */
    private double scanRange() {
        double range = HatredProfile.SCAN_RANGE;
        if (this.enragedSkin) {
            range *= HatredProfile.ENRAGED_SCAN_RANGE_MULTIPLIER;
        }
        return Math.max(range, this.getAttributeValue(Attributes.FOLLOW_RANGE));
    }

    // ==================================================================
    // 注视 / 面向 / 抖动
    // ==================================================================

    /** 完全转向目标：360 表示一 tick 转到位，而不是慢慢扭头。 */
    private void faceTarget(@Nullable LivingEntity target) {
        if (target == null) {
            return;
        }
        this.getLookControl().setLookAt(target, 360.0F, 360.0F);
        this.lookAt(target, 360.0F, 360.0F);
    }

    /** 注视期间的轻微抖动：幅度极小，只是让它"绷着"，不是原地乱晃。 */
    private void applyStareTremble() {
        double tremble = HatredProfile.STARE_TREMBLE;
        this.setDeltaMovement(
                this.getDeltaMovement().x + (this.random.nextDouble() - 0.5D) * tremble,
                this.getDeltaMovement().y,
                this.getDeltaMovement().z + (this.random.nextDouble() - 0.5D) * tremble);
    }

    /** 注视期间每隔几 tick 放一次低沉扭曲的声音。 */
    private void tickStareSound() {
        if (this.stateTicks % HatredProfile.STARE_SOUND_INTERVAL_TICKS != 0) {
            return;
        }
        playWraithSound(SoundEvents.ENDERMAN_AMBIENT, 1.0F, 0.5F);
    }

    /**
     * 注视期间贴脸就挂"怨念侵蚀"，并按难度累计到"处决"。
     *
     * <p>为什么注视要接回处决：{@code SpdDifficulty} 里的"对视处决时长 / 侵蚀起步 / 侵蚀节奏"
     * 三个数值本来就是为这套演出准备的（超简单 3 秒、普通 5 秒、最难档 10 秒），
     * 新版 AI 只是把它的<b>触发条件</b>从"玩家盯着它"换成了"它一直盯着你" ——
     * 数值与难度联动原样保留，{@link #performExecute} 也就不会变成一段够不着的死代码。</p>
     *
     * <p>等级一路爬到 {@link GrudgeGazeEffect#MAX_AMPLIFIER}，给玩家一个"它盯得越久越危险"的读数。</p>
     */
    private void applyStareErosion(@Nullable LivingEntity target) {
        if (!(target instanceof Player player)
                || !isValidCombatTarget(player)
                || distanceTo(player) > HatredProfile.STARE_EROSION_RANGE) {
            return;
        }
        this.stareTicks += HatredProfile.STARE_SOUND_INTERVAL_TICKS;
        if (this.stareTicks < gazeErosionStartTicks()) {
            return;
        }
        int step = Math.max(1, gazeErosionStepTicks());
        int elapsed = this.stareTicks - gazeErosionStartTicks();
        int amplifier = Math.min(GrudgeGazeEffect.MAX_AMPLIFIER, elapsed / step);
        player.addEffect(new MobEffectInstance(
                Spd.GRUDGE_GAZE.get(), GrudgeGazeEffect.REFRESH_TICKS, amplifier, false, true, true));
        // 盯满当前难度要求的时长 → 兑现处决。这是"仇恨注视"这条链的终点。
        if (this.stareTicks >= gazeExecuteTicks()) {
            this.stareTicks = 0;
            performExecute(player);
        }
    }

    /** 本次"仇恨注视"已经持续了多少 tick（跨多次 STARE 累积，和难度里的处决时长对齐）。 */
    private int stareTicks;

    /** 处决时长 / 侵蚀节奏都按当前世界难度取（唯一真相来源仍是 SpdDifficulty）。 */
    private static int gazeExecuteTicks() {
        return SpdDifficultyState.current().gazeExecuteTicks();
    }

    private static int gazeErosionStartTicks() {
        return SpdDifficultyState.current().gazeErosionStartTicks();
    }

    private static int gazeErosionStepTicks() {
        return SpdDifficultyState.current().gazeErosionStepTicks();
    }

    /** 判定要不要进入近距离注视：目标够近、能看见、并且这次不是刚打完。 */
    private boolean shouldEnterStare(LivingEntity target) {
        return distanceTo(target) <= HatredProfile.STARE_RANGE
                && this.getSensing().hasLineOfSight(target)
                && this.stateTicks > 20;
    }

    private void enterStare() {
        transitionTo(GrievewraithState.STARE);
    }

    // ==================================================================
    // 瞬移
    // ==================================================================

    /** 现在该不该瞬移：冷却到了、连击没超限、而且确实有理由（够远 / 狂暴层）。 */
    private boolean shouldUseTeleport(LivingEntity target) {
        if (this.tickCount < this.blinkReadyTick) {
            return false;
        }
        if (this.blinkChain >= HatredProfile.BLINK_CHAIN_LIMIT) {
            // 连瞬移太多：强制走一段近战，把节奏扳回"接近 → 打 → 拉开"。
            return false;
        }
        double distance = distanceTo(target);
        if (distance < HatredProfile.CHASE_BLINK_MIN_RANGE) {
            return false;
        }
        if (distance > HatredProfile.CHASE_BLINK_MAX_RANGE) {
            // 太远了：走普通追击（或者由远距离瞬移单独处理）。
            return false;
        }
        return true;
    }

    /** 瞬移打击：选一种风格 → 找安全落点 → 落地 → 立刻尝试攻击。 */
    private void executeTeleportAttack() {
        LivingEntity target = this.getTarget();
        if (!isValidCombatTarget(target)) {
            return;
        }
        if (!(this.level() instanceof ServerLevel server)
                || !GrievewraithTeleportPlanner.tryAcquireBudget(server)) {
            return;
        }
        GrievewraithTeleportPlanner.Style style = chooseTeleportStyle(target);
        Vec3 destination = GrievewraithTeleportPlanner.findDestination(this, target, style);
        if (destination == null) {
            return;
        }
        if (!performTeleportTo(destination)) {
            return;
        }
        // 瞬移成功：冷却 + 连击计数（连击越多下一次冷却越长，见 blinkCooldown()）。
        this.blinkReadyTick = this.tickCount + blinkCooldown();
        this.blinkChain++;
        this.failedAttacks = 0;
        faceTarget(target);

        // 背刺 / 狂暴：落地立刻打一下，形成"忽然出现在背后挨一刀"的压迫感。
        if (style == GrievewraithTeleportPlanner.Style.BACKSTAB
                || style == GrievewraithTeleportPlanner.Style.BERSERK) {
            if (distanceTo(target) <= INTERACTION_RANGE + 1.0D) {
                if (doHurtTarget(target)) {
                    this.retreatTicks = HatredProfile.RETREAT_AFTER_HIT_TICKS;
                }
            }
        }
    }

    /** 按仇恨 / 生命 / 目标状态挑瞬移风格。 */
    private GrievewraithTeleportPlanner.Style chooseTeleportStyle(LivingEntity target) {
        double backstabChance = backstabChance();
        if (this.desperateSkin) {
            // 垂死：不计代价地贴脸压迫。
            return GrievewraithTeleportPlanner.Style.BERSERK;
        }
        if (this.random.nextDouble() < backstabChance) {
            return GrievewraithTeleportPlanner.Style.BACKSTAB;
        }
        if (this.random.nextDouble() < HatredProfile.FLANK_CHANCE) {
            return GrievewraithTeleportPlanner.Style.FLANK;
        }
        return GrievewraithTeleportPlanner.Style.CHASE;
    }

    /** 背刺概率（暴走时更高）。 */
    private double backstabChance() {
        double chance = HatredProfile.BACKSTAB_CHANCE;
        if (this.enragedSkin) {
            chance *= HatredProfile.ENRAGED_BACKSTAB_MULTIPLIER;
        }
        return Math.min(0.9D, chance);
    }

    /** 瞬移冷却：基础值 ×（连击惩罚）× 暴走倍率。 */
    private int blinkCooldown() {
        int base = HatredProfile.BLINK_COOLDOWN_TICKS
                + HatredProfile.BLINK_CHAIN_PENALTY_TICKS * Math.max(0, this.blinkChain - 1);
        double multiplier = 1.0D;
        if (this.enragedSkin) {
            multiplier *= HatredProfile.ENRAGED_BLINK_COOLDOWN_MULTIPLIER;
        }
        if (this.desperateSkin) {
            multiplier *= HatredProfile.DESPERATE_BLINK_COOLDOWN_MULTIPLIER;
        }
        return Math.max(4, (int) Math.round(base * multiplier));
    }

    /** 落点是否安全（转发给规划器，供外部与规划器共用同一套判定）。 */
    protected boolean isSafeTeleportDestination(Vec3 destination) {
        return this.level() instanceof ServerLevel server
                && GrievewraithTeleportPlanner.isSafe(this, server, destination);
    }

    /**
     * 执行一次瞬移：只有原版 {@code randomTeleport} 成功才算数。
     *
     * <p>{@code randomTeleport} 内部还会自己找一次落点（沿 Y 轴贴地 / 避免卡墙），所以它是
     * "最后一公里"的兜底；我们在它之前已经用规划器筛过一遍，于是绝大多数情况下它落在我们
     * 想要的位置上。</p>
     */
    private boolean performTeleportTo(Vec3 destination) {
        if (!this.randomTeleport(destination.x, destination.y, destination.z, true)) {
            return false;
        }
        // 只有真的瞬移成功才留下残留：失败的尝试不该凭空消耗资源。
        depositStigma(1);
        playWraithSound(SpdSounds.GRIEVEWRAITH_BLINK.get(), 1.0F, 0.6F);
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SQUID_INK,
                    this.getX(), this.getY() + 1.0D, this.getZ(),
                    20, 1.0D, 1.0D, 1.0D, 0.05D);
            releaseBlinkShockwave(server);
        }
        return true;
    }

    /** 落点冲击波：小范围击退，给"瞬移到你脸上"一个物理反馈。 */
    private void releaseBlinkShockwave(ServerLevel server) {
        AABB area = this.getBoundingBox().inflate(BLINK_SHOCKWAVE_RADIUS);
        for (LivingEntity living : server.getEntitiesOfClass(
                LivingEntity.class, area, candidate -> candidate != this && candidate.isAlive())) {
            Vec3 push = living.position().subtract(this.position());
            if (push.lengthSqr() > 1.0E-4D) {
                Vec3 dir = push.normalize().scale(BLINK_SHOCKWAVE_PUSH);
                living.push(dir.x, 0.35D, dir.z);
            }
        }
    }

    /** 按风格执行一次瞬移（供 EVADE 等状态直接调用）。 */
    private boolean performTeleport(GrievewraithTeleportPlanner.Style style) {
        LivingEntity target = this.getTarget();
        if (!isValidCombatTarget(target) || !(this.level() instanceof ServerLevel server)) {
            return false;
        }
        if (!GrievewraithTeleportPlanner.tryAcquireBudget(server)) {
            return false;
        }
        Vec3 destination = GrievewraithTeleportPlanner.findDestination(this, target, style);
        if (destination == null || !performTeleportTo(destination)) {
            return false;
        }
        this.blinkReadyTick = this.tickCount + blinkCooldown();
        this.blinkChain++;
        faceTarget(target);
        return true;
    }

    // ==================================================================
    // 每 tick：仇恨 → 状态 → 由 Goal 执行
    // ==================================================================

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
        if (this.retreatTicks > 0) {
            this.retreatTicks--;
        }
        // 1) 推进仇恨（静默期 / 衰减 / 狂怒计时）。
        this.hatred.tick();
        // 2) 换算愤怒层（生命 < 30% 或仇恨过高），并把速度倍率落到属性上。
        refreshRageLayer();
        refreshMovementSpeed();
        // 3) 视线内的目标持续加恨（这是仇恨的"缓慢自然累积"部分）。
        LivingEntity target = this.getTarget();
        if (isValidCombatTarget(target) && this.getSensing().hasLineOfSight(target)) {
            this.hatred.onVisible(hatredGainMultiplier());
        }
        // 4) 长时间接近不了目标 → 加恨并换一种接近方式（需求里的特殊事件 4）。
        tickStallDetection(target);
        // 5) 远距离追击瞬移（需求里的特殊事件 2）。
        tickLongRangeBlink(target);
        // 6) 状态机推进（唯一决定"现在做什么"的地方）。
        updateState();
        // 7) 怨恨厌恶光明：白天暴露在阳光下持续掉血。
        if (this.tickCount % SUNLIGHT_CHECK_INTERVAL == 0 && isInDirectSunlight()) {
            this.hurt(this.damageSources().magic(), SUNLIGHT_DAMAGE);
        }
        applyVariantTraits();
    }

    /** 仇恨累积倍率：暴走时"越受伤越恨"。 */
    private double hatredGainMultiplier() {
        return this.enragedSkin ? HatredProfile.ENRAGED_HATRED_GAIN_MULTIPLIER : 1.0D;
    }

    /** 长时间无法接近目标：按 {@link HatredProfile#STALL_HATRED_INTERVAL_TICKS} 结算一次。 */
    private void tickStallDetection(@Nullable LivingEntity target) {
        if (!isValidCombatTarget(target)) {
            this.stallTicks = 0;
            return;
        }
        double distance = distanceTo(target);
        if (distance <= meleeRange(target) * 2.0D) {
            // 已经贴上了：计数归零（"接近不了"这件事结束了）。
            this.stallTicks = 0;
            return;
        }
        this.stallTicks++;
        if (this.stallTicks < HatredProfile.STALL_HATRED_INTERVAL_TICKS) {
            return;
        }
        this.stallTicks = 0;
        this.hatred.onStalled();
        // 换了角度再上：进入 POSITIONING 而不是继续沿直线撞墙。
        if (this.state == GrievewraithState.CHASE) {
            this.circleDirection = this.random.nextBoolean() ? 1 : -1;
            transitionTo(GrievewraithState.POSITIONING);
        }
    }

    /**
     * 目标距离过远时的一次性远距离追击瞬移（需求里的特殊事件 2）。
     *
     * <p>与普通瞬移分开的原因：普通瞬移的落点上限是
     * {@link HatredProfile#CHASE_BLINK_MAX_RANGE}，拉不近 20 格以外的目标；这条有<b>独立的、
     * 长得多的冷却</b>，避免变成"无限远程瞬移追人"。</p>
     */
    private void tickLongRangeBlink(@Nullable LivingEntity target) {
        if (!isValidCombatTarget(target) || this.tickCount < this.longBlinkReadyTick) {
            return;
        }
        if (distanceTo(target) < HatredProfile.LONG_RANGE_BLINK_TRIGGER) {
            return;
        }
        if (!(this.level() instanceof ServerLevel server)
                || !GrievewraithTeleportPlanner.tryAcquireBudget(server)) {
            return;
        }
        Vec3 destination = GrievewraithTeleportPlanner.findDestination(
                this, target, GrievewraithTeleportPlanner.Style.CHASE);
        if (destination == null || !performTeleportTo(destination)) {
            return;
        }
        this.longBlinkReadyTick = this.tickCount + HatredProfile.LONG_RANGE_BLINK_COOLDOWN_TICKS;
        this.blinkReadyTick = Math.max(this.blinkReadyTick, this.tickCount + blinkCooldown());
        faceTarget(target);
        transitionTo(GrievewraithState.CHASE);
    }

    /** 把速度倍率落到 MOVEMENT_SPEED 属性上（暴走 / 垂死加速）。 */
    private void refreshMovementSpeed() {
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(SPEED_MODIFIER_ID);
        double bonus = 0.0D;
        if (this.enragedSkin) {
            bonus += HatredProfile.ENRAGED_SPEED_MULTIPLIER - 1.0D;
        }
        if (this.desperateSkin) {
            bonus += HatredProfile.DESPERATE_SPEED_MULTIPLIER - 1.0D;
        }
        if (bonus > 0.0D) {
            speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    SPEED_MODIFIER_ID, "spd wraith speed", bonus, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_BASE));
        }
    }

    private static final java.util.UUID SPEED_MODIFIER_ID = java.util.UUID.nameUUIDFromBytes("spd:grievewraith_enraged_speed".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** 当前是否处于"锁住目标"的观感状态（同步给客户端；原先的红眼特效已移除）。 */
    public boolean isLocking() {
        return this.entityData.get(DATA_LOCKING);
    }

    private void setLocking(boolean value) {
        this.entityData.set(DATA_LOCKING, value);
    }

    /**
     * 一个"还算数"的战斗目标：活着、同维度、没被移除、不是旁观者，并且在脱战距离之内。
     *
     * <p>"目标跑远不立刻丢"这条需求由两个数值共同保证：这里的 {@link HatredProfile#LEASH_RANGE}
     * 只是<b>停止累积 / 停止追击</b>的边界，真正的解除锁定由 {@link HatredTracker} 的仇恨衰减到 0
     * 决定 —— 所以玩家逃出 40 格并不会让它"立刻失忆"。</p>
     */
    protected boolean isValidCombatTarget(@Nullable LivingEntity target) {
        if (target == null
                || target == this
                || !target.isAlive()
                || target.isRemoved()
                || target.level() != this.level()) {
            return false;
        }
        if (target instanceof Player player && player.isSpectator()) {
            return false;
        }
        return this.distanceToSqr(target) <= HatredProfile.LEASH_RANGE * HatredProfile.LEASH_RANGE;
    }

    /**
     * 现在该不该后撤。
     *
     * <p>三个条件缺一不可：命中之后挂了 {@link #retreatTicks}、不在"锁定 / 注视"的站定阶段、
     * 并且没有进入垂死层（垂死层永远不退，见 {@link HatredProfile#DESPERATE_NEVER_RETREAT}）。</p>
     */
    protected boolean shouldRetreat() {
        if (this.retreatTicks <= 0) {
            return false;
        }
        if (this.desperateSkin && HatredProfile.DESPERATE_NEVER_RETREAT) {
            return false;
        }
        return this.state != GrievewraithState.TARGET_LOCK && this.state != GrievewraithState.STARE;
    }

    /** 是否正在战斗（状态机视角，供自检 / 日志用）。 */
    public boolean isFighting() {
        return this.state.isCombatState() || this.state.isRageLayer();
    }

    /** 近战距离：用属性里的交互距离，结算时再放宽一点（需求允许 3.5 格镰刀）。 */
    private double meleeRange(LivingEntity target) {
        return INTERACTION_RANGE + target.getBbWidth() * 0.5D;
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
                // 免疫火焰由 isInvulnerableTo 处理；落地引燃交给 onDiveLanded。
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
        this.level().addParticle(ParticleTypes.POOF, x, y, z, 0.0D, -0.02D, 0.0D);
        this.level().addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR, x, y, z, 0.0D, -0.03D, 0.0D);
    }

    // ==================================================================
    // 攻击
    // ==================================================================

    /**
     * 三段轮换攻击：偶数次镰刃横斩（附加流血），奇数次怨恨突刺（魔法伤害绕过盾牌）。
     *
     * <p>需求要求"基础攻击不需要大幅提高伤害，重点是节奏"。所以这里伤害数值保持原样，
     * 节奏由三处配合：①命中后 {@link HatredProfile#RETREAT_AFTER_HIT_TICKS} 的后撤、
     * ②暴走时的追击连斩（见 {@link #tickEnragedFollowUp}）、③瞬移背刺。</p>
     */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean slashing = this.tickCount % 2 == 0;
        boolean hit;
        if (slashing) {
            hit = super.doHurtTarget(target);
            if (hit && target instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(
                        Spd.BLEED.get(), BleedEffect.DURATION_TICKS, 0, false, true, true));
            }
        } else {
            hit = target.hurt(this.damageSources().indirectMagic(this, this), THRUST_DAMAGE);
            Vec3 forward = this.getLookAngle().scale(0.6D);
            this.push(forward.x, 0.1D, forward.z);
        }
        if (hit) {
            this.failedAttacks = 0;
            // 连续瞬移的计数在真正打中之后清一半：压迫 → 命中 → 可以再来一轮瞬移。
            this.blinkChain = Math.max(0, this.blinkChain - 1);
            // 打完主动拉开半步，形成"打一下 → 退开 → 再靠近"的节奏（垂死时不退）。
            if (!(this.desperateSkin && HatredProfile.DESPERATE_NEVER_RETREAT)) {
                this.retreatTicks = HatredProfile.RETREAT_AFTER_HIT_TICKS;
            }
            tickEnragedFollowUp(target);
        } else {
            this.failedAttacks++;
            if (this.failedAttacks >= HatredProfile.FAILED_ATTACK_LIMIT) {
                // 连续打不中：换个角度接近，而不是继续直线撞。
                this.failedAttacks = 0;
                this.circleDirection = this.random.nextBoolean() ? 1 : -1;
                transitionTo(GrievewraithState.POSITIONING);
            }
        }
        return hit;
    }

    /**
     * 暴走追加一击。
     *
     * <p>原版 {@code MeleeAttackGoal} 的攻击间隔是<b>写死的 20 tick</b>（不走 ATTACK_SPEED 属性），
     * 所以"暴走时攻击速度提高"在这里实现成<b>命中后紧跟一次追击</b>，而不是去改原版那个常量。
     * 效果上等价于攻击频率提升，而且不会破坏原版的攻击前摇节奏。</p>
     */
    private void tickEnragedFollowUp(Entity target) {
        if (!this.enragedSkin || !(target instanceof LivingEntity living) || !living.isAlive()) {
            return;
        }
        if (this.random.nextDouble() >= Math.min(1.0D, HatredProfile.ENRAGED_ATTACK_SPEED_MULTIPLIER - 1.0D)) {
            return;
        }
        // 下一 tick 再补一刀（同一 tick 连打两次会让受击无敌帧吞掉第二下）。
        var server = this.level().getServer();
        if (server != null) {
            server.execute(() -> {
                if (this.isAlive() && living.isAlive() && distanceTo(living) <= meleeRange(living) + 1.0D) {
                    living.hurt(this.damageSources().mobAttack(this), THRUST_DAMAGE * 0.5F);
                }
            });
        }
    }

    /** 处决闪现：瞬移到目标背后并造成高额伤害 + 心智侵蚀。 */
    public void performExecute(LivingEntity target) {
        if (!isValidCombatTarget(target) || !tryTeleportBehind(target)) {
            this.setTarget(null);
            return;
        }
        if (target instanceof ServerPlayer serverPlayer) {
            SpdAdvancements.award(serverPlayer, SpdAdvancements.EXECUTED);
        }
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        this.roarTicks = 30;
        target.hurt(this.damageSources().mobAttack(this), EXECUTE_DAMAGE);
        target.addEffect(new MobEffectInstance(
                Spd.MIND_EROSION.get(), MindErosionEffect.DURATION_TICKS, 0, false, true, true));
        playWraithSound(SoundEvents.ENDERMAN_SCREAM, 1.0F, 0.6F);
    }

    /** 以背刺风格瞬移到目标背后（处决用；落点检查与战斗瞬移共用同一套）。 */
    protected boolean tryTeleportBehind(LivingEntity target) {
        if (!(this.level() instanceof ServerLevel server)
                || !GrievewraithTeleportPlanner.tryAcquireBudget(server)) {
            return false;
        }
        Vec3 destination = GrievewraithTeleportPlanner.findDestination(
                this, target, GrievewraithTeleportPlanner.Style.BACKSTAB);
        return destination != null && performTeleportTo(destination);
    }

    /**
     * 被"怨铸剑"命中时的打断：清掉当前锁定 / 注视，并把下一次瞬移往后推。
     *
     * <p>玩家用怨铸剑换来的就是这个"反打窗口"：打断节奏，而不是打断伤害。</p>
     */
    public void disruptByGrudgeForgedWeapon(LivingEntity attacker) {
        if (this.level().isClientSide || !this.isAlive()) {
            return;
        }
        // 「断线」：玩家用怨铸剑主动打断了它的锁定 —— 这是新版里"打断凝视"的唯一方式
        // （旧版是"玩家把视线移开"，那条路径随旧 AI 一起删掉了；成就本身保留）。
        if (this.stareTicks > 0 && attacker instanceof ServerPlayer serverPlayer) {
            SpdAdvancements.award(serverPlayer, SpdAdvancements.GAZE_BREAK);
        }
        this.stareTicks = 0;
        setLocking(false);
        transitionTo(GrievewraithState.CHASE);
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

    public void playWraithSound(SoundEvent event, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), event, SoundSource.HOSTILE, volume, pitch);
    }

    // ==================================================================
    // 俯冲 / 拾骨 / 残留（沿用旧版）
    // ==================================================================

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
                if (this.level().isEmptyBlock(pos)
                        && this.level().getBlockState(pos.below()).isSolidRender(this.level(), pos.below())) {
                    this.level().setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
                }
            }
        }
    }

    /** 在自身周围散落怨渍块（瞬移残留与俯冲落地共用）。 */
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

    // ==================================================================
    // 抗性 / 弱点 / 受击
    // ==================================================================

    /** 免疫跌落（翅膀缓冲）、免疫中毒与流血。 */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        var type = effect.getEffect();
        if (type == Spd.BLEED.get() || type == MobEffects.POISON) {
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

    /**
     * 受击：结算伤害修正 → 依据伤害累积仇恨 → 立即锁定攻击者 → 高伤害时触发躲避瞬移。
     *
     * <p>这三步分别对应需求里的"被攻击后立即获得极高仇恨"、"伤害越高仇恨越多"与
     * "受到较高伤害时主动瞬移"。注意<b>不再</b>有旧版"挨打打断对视"那套逻辑：
     * 新 AI 没有需要维持的对视计时，挨打只会让它更恨你。</p>
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        float adjusted = amount;
        if (source.is(DamageTypeTags.IS_FIRE)) {
            adjusted *= FIRE_DAMAGE_MULTIPLIER;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof Player player && player.hasEffect(Spd.PURIFIED.get())) {
            adjusted *= PURIFIED_DAMAGE_MULTIPLIER;
        }

        // 仇恨：固定基数 + 按伤害折算。这一步放在实际结算之前，所以哪怕这一下被打死，
        // 仇恨也已经记上了（"至死都在恨"）。
        this.hatred.onHurt(adjusted, hatredGainMultiplier());

        // 立即锁定攻击者（不必等下一次扫描）。
        if (attacker instanceof LivingEntity living
                && living != this
                && living.isAlive()
                && isHateable(living)) {
            this.setTarget(living);
            if (!this.state.isCombatState()) {
                transitionTo(GrievewraithState.CHASE);
            }
        }

        // 高伤害 → 主动躲避瞬移；暴走时更容易触发（冷却更短）。
        if (adjusted >= this.getMaxHealth() * HatredProfile.EVADE_DAMAGE_FRACTION
                && this.tickCount >= this.evadeReadyTick) {
            this.evadeReadyTick = this.tickCount + (this.enragedSkin
                    ? HatredProfile.EVADE_COOLDOWN_TICKS / 2
                    : HatredProfile.EVADE_COOLDOWN_TICKS);
            if (this.state != GrievewraithState.EVADE) {
                transitionTo(GrievewraithState.EVADE);
            }
        }
        return super.hurt(source, adjusted);
    }

    // ==================================================================
    // 存档
    // ==================================================================

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_VARIANT, getVariant());
        tag.putInt(NBT_BONE_STACKS, this.boneStacks);
        this.hatred.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt(NBT_VARIANT));
        this.boneStacks = Mth.clamp(tag.getInt(NBT_BONE_STACKS), 0, MAX_BONE_STACKS);
        this.hatred.load(tag);
        // 旧档里的对视计时直接丢弃（新 AI 没有这个概念），但要保证读进来不炸。
        if (tag.contains(NBT_LEGACY_GAZE_TICKS)) {
            tag.remove(NBT_LEGACY_GAZE_TICKS);
        }
    }

    // ==================================================================
    // 生成
    // ==================================================================

    public static boolean checkSpawnRules(
            EntityType<? extends GrievewraithEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        // 设计稿：亮度 ≤ 7、Y ≤ 40。
        if (pos.getY() > 40 || level.getRawBrightness(pos, 0) > 7) {
            return false;
        }
        return Monster.checkMonsterSpawnRules(entityType, level, spawnType, pos, random);
    }

    /** 按出生位置决定变种（水里 → 溺怨，恶地/沙漠 → 烬怨，其余 → 默认）。 */
    @Override
    @Nullable
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty,
            MobSpawnType spawnType,
            @Nullable net.minecraft.world.entity.SpawnGroupData spawnGroupData, net.minecraft.nbt.CompoundTag spawnTag) {
        assignVariantForSpawn(level, this.blockPosition());
        return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData, spawnTag);
    }

    // ==================================================================
    // 攻击判定箱 / 音效 / 动画
    // ==================================================================

    /**
     * 攻击判定箱：改用 {@code ENTITY_INTERACTION_RANGE} 属性膨胀，让设计稿的 3.5 格攻击距离真正生效
     * （原版固定常量只有约 1.43 格，见 {@link #HALF_WIDTH_SUM} 的说明）。
     */
    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        return getAttackBoundingBox().intersects(target.getBoundingBox());
    }
    protected AABB getAttackBoundingBox() {
        double reach = Math.max(
                0.0D, this.getAttributeValue(net.minecraftforge.common.ForgeMod.ENTITY_REACH.get()) - HALF_WIDTH_SUM);
        // 垂直方向也要膨胀：觉醒态是悬停在目标上方的，只膨胀 X/Z 会让它"贴着转却打不中"。
        return this.getBoundingBox().inflate(reach, VERTICAL_REACH, reach);
    }

    /** 待机音效：骨骼摩擦 + 液金滴落。 */
    @Override
    protected SoundEvent getAmbientSound() {
        return SpdSounds.GRIEVEWRAITH_IDLE.get();
    }

    /** 死亡音效：骨架崩解 + 释然叹息。 */
    @Override
    protected SoundEvent getDeathSound() {
        return SpdSounds.GRIEVEWRAITH_DEATH.get();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            state.setAndContinue(selectAnimation(state));
            return PlayState.CONTINUE;
        }));
    }

    /** 选出当前该播的动画片段。觉醒态覆写它来切换展翅 / 振翅。 */
    protected RawAnimation selectAnimation(AnimationState<GrievewraithEntity> state) {
        if (this.roarTicks > 0) {
            return ROAR;
        }
        if (this.diving) {
            return WING_SPREAD;
        }
        return state.isMoving() ? WALK : IDLE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    // ==================================================================
    // Goals：状态机负责"决定"，Goal 只负责"执行"
    // ==================================================================

    /**
     * 目标选择契约。
     *
     * <p>需求明确要求"不要让它像普通僵尸一样发现玩家后直接跑过去"，所以这里没有用
     * {@code NearestAttackableTargetGoal}：选谁由 {@link #scanForTarget()}（仇恨分）决定，
     * 选完还要先经历 TARGET_LOCK 的锁定凝视才开始追。</p>
     */
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        // 仇恨注视：锁定 / 注视期间站定不动（占 MOVE，同时不占 LOOK —— 朝向由状态机直接写）。
        this.goalSelector.addGoal(2, new LockGoal(this));
        // 打完主动后撤：形成"打一下 → 退开 → 再靠近"的节奏（垂死时不退，见 shouldRetreat()）。
        this.goalSelector.addGoal(2, new RetreatGoal(this));
        // 绕行 / 拦截：只在 POSITIONING 期间跑。
        this.goalSelector.addGoal(3, new PositioningGoal(this));
        this.goalSelector.addGoal(3, new DiveGoal(this));
        // 近战：原版那套已经调好的追击 + 攻击，这里只负责在合适的时机让它跑起来。
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, HatredProfile.HUNT_SPEED, false));
        this.goalSelector.addGoal(5, new CollectRemainsGoal(this));
        this.goalSelector.addGoal(6, new RandomStrollGoal(this, 1.0D, 60));
        // 目标扫描（不长期占旗标）+ 原版"谁打我我打谁"的兜底还手。
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new HatredScanGoal(this));
    }

    /**
     * 目标扫描：每 {@link HatredProfile#SCAN_INTERVAL_TICKS} tick 调一次
     * {@link #scanForTarget()} 选目标，随后立刻结束（只短暂占用 TARGET 旗标）。
     *
     * <p>不长期占旗标是有意的：换目标时状态机要走一遍 TARGET_LOCK 的锁定凝视，
     * 如果这个 Goal 一直跑着，它会把"锁定期间不许动"的语义搅乱。</p>
     */
    private static final class HatredScanGoal extends Goal {
        private final GrievewraithEntity wraith;

        private HatredScanGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            return this.wraith.isScanTick();
        }

        @Override
        public void start() {
            this.wraith.scanForTarget();
        }

        /** 一次赋值就结束。 */
        @Override
        public boolean canContinueToUse() {
            return false;
        }
    }

    /**
     * 锁定 / 注视：站定、完全面向目标、轻微抖动。
     *
     * <p>占 MOVE 但不占 LOOK：朝向由状态机每 tick 用 {@code getLookControl().setLookAt(..., 360)} 直接写，
     * 这样 {@link MeleeAttackGoal} 不会因为 LOOK 旗标被长期占住而饿死（旧版踩过这个坑）。</p>
     */
    private static final class LockGoal extends Goal {
        private final GrievewraithEntity wraith;

        private LockGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.wraith.state == GrievewraithState.TARGET_LOCK
                    || this.wraith.state == GrievewraithState.STARE;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            this.wraith.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = this.wraith.getTarget();
            if (target != null) {
                this.wraith.faceTarget(target);
            }
            this.wraith.getNavigation().stop();
        }

        @Override
        public void stop() {
            this.wraith.getNavigation().stop();
        }
    }

    /**
     * 打完之后主动后撤：需求要的节奏是"凝视 → 瞬移 → 攻击 → <b>后退/瞬移</b> → 再次接近 → 再攻击"。
     *
     * <p>为什么不能只靠"命中后暂停攻击"：那样它只是站着不动，玩家照样能站着无脑输出。真正拉开
     * 距离才能让玩家重新面对"它又要瞬移过来了"的压力。所以这里用<b>原版寻路</b>往
     * {@link HatredProfile#RETREAT_DISTANCE} 格外的方向退开，退到位或超时就交还状态机。</p>
     *
     * <p>垂死层会直接放弃后撤（{@link HatredProfile#DESPERATE_NEVER_RETREAT}）：那是"不计代价地
     * 贴着你打"的阶段，后退等于给玩家喘息，与需求相反。</p>
     */
    private static final class RetreatGoal extends Goal {
        private static final int MAX_TICKS = HatredProfile.RETREAT_AFTER_HIT_TICKS + 8;

        private final GrievewraithEntity wraith;
        private int ticks;

        private RetreatGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.wraith.shouldRetreat() && this.wraith.isValidCombatTarget(this.wraith.getTarget());
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && this.ticks < MAX_TICKS;
        }

        @Override
        public void start() {
            this.ticks = 0;
            step();
        }

        @Override
        public void tick() {
            this.ticks++;
            if (this.wraith.getNavigation().isDone()) {
                step();
            }
        }

        @Override
        public void stop() {
            this.wraith.getNavigation().stop();
        }

        /** 朝"远离目标"的方向走一步；落点仍交给原版寻路去判断能不能到。 */
        private void step() {
            LivingEntity target = this.wraith.getTarget();
            if (target == null) {
                return;
            }
            Vec3 away = this.wraith.position().subtract(target.position());
            if (away.lengthSqr() < 1.0E-4D) {
                away = this.wraith.getLookAngle().scale(-1.0D);
            }
            Vec3 spot = this.wraith.position().add(away.normalize().scale(HatredProfile.RETREAT_DISTANCE));
            this.wraith.getNavigation().moveTo(spot.x, spot.y, spot.z, HatredProfile.RETREAT_SPEED);
        }
    }

    /**
     * 走位：连续打不中、或长时间接近不了目标时，绕到目标的侧后方再上，而不是继续沿直线撞。
     *
     * <p>实现上仍然用原版寻路：算出目标侧向的一个点，交给
     * {@code getNavigation().moveTo(...)}，到达或超时后交还状态机。</p>
     */
    private static final class PositioningGoal extends Goal {
        private static final int MAX_TICKS = 60;
        private static final double REACHED_SQR = 4.0D;

        private final GrievewraithEntity wraith;
        private int ticks;

        private PositioningGoal(GrievewraithEntity wraith) {
            this.wraith = wraith;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.wraith.state == GrievewraithState.POSITIONING
                    && this.wraith.isValidCombatTarget(this.wraith.getTarget());
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && this.ticks < MAX_TICKS;
        }

        @Override
        public void start() {
            this.ticks = 0;
            moveToSide();
        }

        @Override
        public void tick() {
            this.ticks++;
            LivingEntity target = this.wraith.getTarget();
            if (!this.wraith.isValidCombatTarget(target)) {
                return;
            }
            Vec3 spot = sideSpot(target);
            if (this.wraith.position().distanceToSqr(spot) <= REACHED_SQR
                    || this.wraith.getNavigation().isDone()) {
                this.wraith.transitionTo(GrievewraithState.CHASE);
                return;
            }
            moveToSide();
        }

        @Override
        public void stop() {
            this.wraith.getNavigation().stop();
        }

        private void moveToSide() {
            LivingEntity target = this.wraith.getTarget();
            if (target == null) {
                return;
            }
            Vec3 spot = sideSpot(target);
            this.wraith.getNavigation().moveTo(spot.x, spot.y, spot.z, HatredProfile.HUNT_SPEED);
        }

        /** 目标侧向的一个点：绕行方向由状态机随机决定，避免每次都往同一边绕。 */
        private Vec3 sideSpot(LivingEntity target) {
            Vec3 toMe = this.wraith.position().subtract(target.position());
            Vec3 forward = toMe.lengthSqr() < 1.0E-4D
                    ? new Vec3(0.0D, 0.0D, 1.0D)
                    : toMe.normalize();
            Vec3 side = new Vec3(-forward.z, 0.0D, forward.x).scale(this.wraith.circleDirection);
            return target.position().add(side.scale(HatredProfile.CIRCLE_OFFSET));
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
            // 打架的时候不去捡垃圾（否则会在追击途中被掉落物引走）。
            if (this.wraith.boneStacks >= MAX_BONE_STACKS
                    || this.wraith.state.isCombatState()
                    || this.wraith.state.isRageLayer()) {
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
    @Override
    protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions dimensions) {
        return 2.4F;
    }
}
