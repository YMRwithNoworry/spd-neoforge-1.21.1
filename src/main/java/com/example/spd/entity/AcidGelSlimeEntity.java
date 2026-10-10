package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Slime;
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
 * 污海守卫：怨渊海边缘的酸冻史莱姆。
 *
 * <p>行为基调是<b>小史莱姆式的跳动</b>：直接继承原版 {@link Slime}，于是跳跃移动、落地压扁、
 * 挤压动画节奏、接触伤害那一整套都由 {@code SlimeMoveControl} / {@code SlimeKeepOnJumpingGoal}
 * / {@code playerTouch} 提供 —— 不自己写一套跳动逻辑。</p>
 *
 * <p>它比原版史莱姆多了三件事：</p>
 * <ol>
 *   <li><b>固定体型与数值</b>：生命 8 点、攻击 1 点，不随体型缩放（原版 {@code setSize} 会把
 *       生命设成 size²，所以这里覆写 {@link #setSize} 把数值钉死，见方法注释）。</li>
 *   <li><b>攻击动画</b>：每秒最多打一下（{@value #ATTACK_INTERVAL_TICKS} tick），出手时播
 *       {@code attack} 动画；原版史莱姆是"碰到就掉血"的被动伤害，这里改成有节奏的主动出手。</li>
 *   <li><b>roar 技能</b>：每 {@value #ROAR_INTERVAL_TICKS} tick 吼一次，播放 {@code roar} 动画，
 *       并在身边召唤一只<b>只有半血</b>的同类。只有<b>半血以上</b>的个体才有这个技能 ——
 *       被召唤出来的半血个体因此不会再无限复制自己，这条是需求明确要求的自限。</li>
 * </ol>
 *
 * <p>生成：主要出现在怨渊海（{@code spd:abyssal_grudge_sea}）的<b>边缘</b>——也就是靠近陆地、
 * 水不深的地方，见 {@link #checkSpawnRules}。</p>
 */
public final class AcidGelSlimeEntity extends Slime implements GeoEntity {

    /** 固定生命值（点）。 */
    public static final float MAX_HEALTH_VALUE = 8.0F;

    /** 固定攻击力（点）。 */
    public static final float ATTACK_DAMAGE_VALUE = 1.0F;

    /** 攻击间隔：20 tick = 每秒一下（需求："攻击频率每1s1下"）。 */
    public static final int ATTACK_INTERVAL_TICKS = 20;

    /** roar 技能间隔：200 tick = 每 10 秒一次（需求）。 */
    public static final int ROAR_INTERVAL_TICKS = 200;

    /** 只有生命值不低于最大生命的这个比例时才能 roar（需求："只有半血以上"。 */
    public static final float ROAR_HEALTH_THRESHOLD = 0.5F;

    /** roar 动画时长（tick），与动画文件里的 1.6 秒对齐；这段时间内不移动、不重复 roar。 */
    private static final int ROAR_LOCK_TICKS = 32;

    /**
     * 召唤出来的个体只留"半血"。
     *
     * <p><b>取一半再往下让一点</b>（{@value #SUMMONED_HEALTH_FRACTION} 的一半减去
     * {@value #SUMMONED_HEALTH_EPSILON} 点）：需求说"召唤一个只有半血的""只有半血以上的才有 roar"，
     * 两条字面叠加会让被召唤的那只正好卡在门槛上，于是它也能吼、也再召唤一只 —— 10 秒翻一倍，
     * 很快就把世界塞满。所以这里把它压到门槛<b>之下</b>一点点：血量条看上去仍是半血，
     * 但它在规则上不具备 roar 技能，整条召唤链到第二代就停住。</p>
     */
    private static final float SUMMONED_HEALTH_FRACTION = 0.5F;

    /** 让召唤体严格低于 roar 门槛的余量（点）。 */
    private static final float SUMMONED_HEALTH_EPSILON = 0.5F;

    /** 召唤位置：围绕自己随机找一格（水平半径），并做安全检测。 */
    private static final double SUMMON_RADIUS = 3.0D;

    private static final String NBT_ROAR_READY = "SpdRoarReadyTick";
    private static final String NBT_SUMMONED = "SpdSummoned";

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("move");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlay("roar");
    private static final RawAnimation SPAWN = RawAnimation.begin().thenPlay("spawn");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("death");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 下一次可以出手的 tick（实现"每秒一下"）。 */
    private int attackReadyTick;

    /** 下一次可以 roar 的 tick。 */
    private int roarReadyTick;

    /** roar 动画锁定的剩余 tick：这段时间里站住不动。 */
    private int roarLockTicks;

    /** 是否播过出场动画（只在第一次 tick 播一次）。 */
    private boolean spawnAnimationPlayed;

    /** 是不是被 roar 召唤出来的个体（召唤出来的只有半血，并且一次性标记用于日志/调参）。 */
    private boolean summoned;

    public AcidGelSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // 原版史莱姆的属性表来自 Monster.createMonsterAttributes()（DefaultAttributes 里就是这么挂的），
        // 这里在它的基础上把生命 / 攻击钉成需求给的 8 / 1。
        return net.minecraft.world.entity.monster.Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH_VALUE)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE_VALUE);
    }

    /**
     * 钉死数值：原版 {@code Slime#setSize} 会把生命设成 {@code size²}、攻击设成 {@code size}，
     * 而需求要的是固定的 8 / 1。所以这里只让父类去改碰撞箱与同步值，改完立刻把两个属性写回常量。
     *
     * <p>注意<b>不能</b>简单地不调用父类：{@code refreshDimensions()} 与实体数据都靠它。</p>
     */
    @Override
    public void setSize(int size, boolean updateHealth) {
        super.setSize(size, updateHealth);
        var health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(MAX_HEALTH_VALUE);
        }
        var damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.setBaseValue(ATTACK_DAMAGE_VALUE);
        }
        // 需求要的是一只会跳的小史莱姆，体型固定在第 2 档（不是最小的 1，否则原版 isTiny() 会让它不造成伤害）。
        if (this.getHealth() > MAX_HEALTH_VALUE) {
            this.setHealth(MAX_HEALTH_VALUE);
        }
    }

    @Override
    protected void registerGoals() {
        // 先继承原版那套"跳着追、跳着游"的骨架（SlimeFloatGoal / SlimeAttackGoal /
        // SlimeRandomDirectionGoal / SlimeKeepOnJumpingGoal + 原版的目标选择器）。
        super.registerGoals();
        // 有节奏的主动出手：原版史莱姆只有"接触伤害"，本类要的是"每 1 秒咬一下 + attack 动画"。
        this.goalSelector.addGoal(3, new BiteGoal(this));
        // roar 技能循环：只占 MOVE，不占 JUMP，所以"吼的时候站定"不会把跳动控制整个关掉。
        this.goalSelector.addGoal(4, new RoarGoal(this));
        // 模组约定：本模组的怪物敌视一切非 spd 生物（史莱姆原本只打玩家与铁傀儡）。
        this.targetSelector.addGoal(3, new SpdPreyTargetGoal(this));
    }

    /**
     * 保留原版的"激进"判定（它决定跳跃频率与朝向），但不让**接触**结算伤害。
     *
     * <p>原版史莱姆的伤害完全来自 {@code playerTouch} / {@code push} → {@link #dealDamage}，
     * 是"碰到就掉血"；本类要的是"每 1 秒主动出手一次 + 播 attack 动画"，所以把
     * {@code dealDamage} 覆写成空操作，改由 {@link BiteGoal} 调 {@link #doHurtTarget}。</p>
     */
    @Override
    protected boolean isDealsDamage() {
        return true;
    }

    /**
     * 接触伤害关闭：原版 {@code playerTouch}/{@code push} 会走这里，本类改成有节奏的主动出手。
     *
     * <p>不能靠把 {@code isDealsDamage()} 改成 false 来关它 —— 那个方法同时被
     * {@code SlimeMoveControl} 用来判断"激不激进"（决定跳得勤不勤），关掉会让它变成一只
     * 慢吞吞的史莱姆。</p>
     */
    @Override
    protected void dealDamage(LivingEntity target) {
        // 故意的空实现：伤害交给 BiteGoal 的节奏化出手。
    }

    /**
     * 固定体型：原版 {@code Slime#finalizeSpawn} 会随机把 size 设成 1/2/4/8，
     * 而 size 又直接决定生命与攻击（{@code setSize} 里设的）—— 那会让我们钉死的 8 / 1 失效，
     * 而且体型会忽大忽小。这里覆写掉，只保留父类的其余初始化。
     */
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty,
            MobSpawnType spawnType,
            @Nullable net.minecraft.world.entity.SpawnGroupData spawnGroupData, net.minecraft.nbt.CompoundTag spawnTag) {
        // 注意顺序：父类 finalizeSpawn 自己就会 setSize(随机 1/2/4/8)，所以必须**先**让它跑完，
        // 再把体型钉回来；反过来写会被父类覆盖掉。
        net.minecraft.world.entity.SpawnGroupData data =
                super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData, spawnTag);
        // 固定成第 2 档体型：视觉上就是需求要的"小史莱姆"。
        setSize(FIXED_SIZE, true);
        return data;
    }

    /** 固定体型档位（原版语义：size=2 是"小史莱姆"那一档）。 */
    private static final int FIXED_SIZE = 2;

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (!this.spawnAnimationPlayed) {
            // 出场动画：第一次 tick 播一次（原版没有 spawn 概念，这里给"从酸液里凝出来"一个交代）。
            this.spawnAnimationPlayed = true;
            this.triggerAnim("main", "spawn");
        }
        if (this.roarLockTicks > 0) {
            // roar 期间站定：既符合"吼叫"的观感，也避免动画被打断。
            this.roarLockTicks--;
            this.getNavigation().stop();
        }
    }

    /**
     * 出手：每秒最多一次，命中时播 {@code attack} 动画。
     *
     * <p>原版 {@code MeleeAttackGoal} 会用固定的 20 tick 间隔调用这里，本方法只额外做两件事：
     * 用 {@link #attackReadyTick} 保证"每 1 秒一下"不被其它调用路径绕过，以及把动画放出去。</p>
     */
    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        if (this.tickCount < this.attackReadyTick) {
            return false;
        }
        if (this.roarLockTicks > 0) {
            return false;
        }
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.attackReadyTick = this.tickCount + ATTACK_INTERVAL_TICKS;
            this.triggerAnim("main", "attack");
        }
        return hit;
    }

    /**
     * roar：播动画 + 在身边召唤一只半血同类。
     *
     * @return 是否真的吼出来了（没到冷却 / 血量不足 / 找不到落点都返回 false）
     */
    public boolean performRoar() {
        if (!(this.level() instanceof ServerLevel server) || !canRoar()) {
            return false;
        }
        this.roarReadyTick = this.tickCount + ROAR_INTERVAL_TICKS;
        this.roarLockTicks = ROAR_LOCK_TICKS;
        this.triggerAnim("main", "roar");
        this.playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.6F);
        // 一圈酸液粒子，让"它吼了一声"在视觉上立得住。
        server.sendParticles(
                ParticleTypes.ITEM_SLIME,
                this.getX(),
                this.getY() + 0.4D,
                this.getZ(),
                24,
                0.8D,
                0.4D,
                0.8D,
                0.05D);
        summonHalfHealthGuardian(server);
        return true;
    }

    /** 血量在半血以上才有 roar 技能（需求明确）。 */
    public boolean canRoar() {
        return this.isAlive()
                && this.getHealth() >= this.getMaxHealth() * ROAR_HEALTH_THRESHOLD
                && this.tickCount >= this.roarReadyTick
                && this.roarLockTicks <= 0;
    }

    /** 在周围找一格安全位置召唤一只半血同类。 */
    private void summonHalfHealthGuardian(ServerLevel server) {
        AcidGelSlimeEntity child = Spd.ACID_GEL_SLIME.get().create(server);
        if (child == null) {
            return;
        }
        var spot = findSummonSpot(server);
        if (spot == null) {
            return;
        }
        child.moveTo(spot.x, spot.y, spot.z, this.random.nextFloat() * 360.0F, 0.0F);
        child.setSummoned(true);
        child.finalizeSpawn(
                server,
                server.getCurrentDifficultyAt(net.minecraft.core.BlockPos.containing(spot)),
                MobSpawnType.MOB_SUMMONED,
                null, null);
        server.addFreshEntity(child);
        // 半血：必须在入世界之后再设，否则 finalizeSpawn / 难度缩放会把血量顶回满。
        // 放在 addFreshEntity **之后**：入世界时 SpdDifficultyEvents 会按难度重算血量，
        // 先设会被它顶回满血（这也是"召唤出来是半血"必须写在这里的原因）。
        child.setHealth(Math.max(1.0F,
                child.getMaxHealth() * SUMMONED_HEALTH_FRACTION - SUMMONED_HEALTH_EPSILON));
        server.sendParticles(
                ParticleTypes.SPLASH,
                child.getX(),
                child.getY() + 0.3D,
                child.getZ(),
                18,
                0.4D,
                0.3D,
                0.4D,
                0.02D);
        server.playSound(
                null,
                child.getX(),
                child.getY(),
                child.getZ(),
                SoundEvents.SLIME_JUMP,
                SoundSource.HOSTILE,
                1.0F,
                0.7F);
    }

    /** 围绕自己找一个能站住、且不与方块相交的位置。 */
    @Nullable
    private net.minecraft.world.phys.Vec3 findSummonSpot(ServerLevel server) {
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            double distance = 1.5D + this.random.nextDouble() * (SUMMON_RADIUS - 1.5D);
            net.minecraft.core.BlockPos base = net.minecraft.core.BlockPos.containing(
                    this.getX() + Math.cos(angle) * distance,
                    this.getY(),
                    this.getZ() + Math.sin(angle) * distance);
            for (int dy = 1; dy >= -2; dy--) {
                var pos = base.offset(0, dy, 0);
                if (!server.getFluidState(pos).isEmpty()) {
                    continue;
                }
                boolean ground = !server.getBlockState(pos.below())
                        .getCollisionShape(server, pos.below())
                        .isEmpty();
                boolean clear = server.getBlockState(pos).getCollisionShape(server, pos).isEmpty()
                        && server.getBlockState(pos.above()).getCollisionShape(server, pos.above()).isEmpty();
                if (ground && clear) {
                    return net.minecraft.world.phys.Vec3.atBottomCenterOf(pos);
                }
            }
        }
        return null;
    }

    public boolean isSummoned() {
        return this.summoned;
    }

    private void setSummoned(boolean summoned) {
        this.summoned = summoned;
    }

    // ---------- 存档 ----------

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_ROAR_READY, this.roarReadyTick);
        tag.putBoolean(NBT_SUMMONED, this.summoned);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.roarReadyTick = tag.getInt(NBT_ROAR_READY);
        this.summoned = tag.getBoolean(NBT_SUMMONED);
    }

    // ---------- 生成 ----------

    /**
     * 生成条件：怨渊海的<b>边缘</b>——靠近陆地、水浅的地方。
     *
     * <p>"边缘"的判定用两条：①所在位置是水但水深不超过 {@value #MAX_SHORE_DEPTH} 格（深海里没有它）；
     * ②水平 {@value #SHORE_SEARCH_RADIUS} 格内存在可站立的陆地（说明这里是岸线附近，而不是海心）。</p>
     */
    public static boolean checkSpawnRules(
            EntityType<AcidGelSlimeEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            net.minecraft.core.BlockPos pos,
            RandomSource random) {
        if (!level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)) {
            return false;
        }
        if (waterDepth(level, pos) > MAX_SHORE_DEPTH) {
            return false;
        }
        if (!hasNearbyLand(level, pos)) {
            return false;
        }
        // 注意：不能转发给 Slime.checkSlimeSpawnRules()。
        // 原版那条规则只认「史莱姆区块（Y<40，1/10 概率）」与「沼泽地表（Y 50~70 的月相判定）」——
        // 我们的栖息地是怨渊海的浅水岸线，转发过去等于永远刷不出来（这是最容易漏掉的一步）。
        // 另外也别想用 Monster.checkMonsterSpawnRules：原版 Slime 是 Mood 的子类而不是 Monster。
        // 这里只保留最基本的合法性：难度非和平 + 落点本身合法（脚下是能生成的方块）。
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            return false;
        }
        return net.minecraft.world.entity.Mob.checkMobSpawnRules(entityType, level, spawnType, pos, random);
    }

    /** 从该格往下数还有几格水（0 表示脚底下就是地）。 */
    private static int waterDepth(ServerLevelAccessor level, net.minecraft.core.BlockPos pos) {
        int depth = 0;
        net.minecraft.core.BlockPos.MutableBlockPos cursor = pos.mutable();
        while (depth <= MAX_SHORE_DEPTH + 1 && !level.getFluidState(cursor).isEmpty()) {
            depth++;
            cursor.move(net.minecraft.core.Direction.DOWN);
        }
        return depth;
    }

    /** 附近有没有可站立的陆地：用来把"岸线附近"与"海心"区分开。 */
    private static boolean hasNearbyLand(ServerLevelAccessor level, net.minecraft.core.BlockPos pos) {
        for (int dx = -SHORE_SEARCH_RADIUS; dx <= SHORE_SEARCH_RADIUS; dx += 2) {
            for (int dz = -SHORE_SEARCH_RADIUS; dz <= SHORE_SEARCH_RADIUS; dz += 2) {
                var column = pos.offset(dx, 0, dz);
                if (level.getFluidState(column).isEmpty()
                        && !level.getBlockState(column.below())
                                .getCollisionShape(level, column.below())
                                .isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 水最深到几格（超过就认定是深海，不刷）。 */
    private static final int MAX_SHORE_DEPTH = 4;

    /** 找陆地时的水平半径（格）。 */
    private static final int SHORE_SEARCH_RADIUS = 6;

    // ---------- 动画 ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(DEATH);
            }
            if (this.roarLockTicks > 0) {
                // roar 动画由 triggerAnim 接管；这里返回 CONTINUE 让控制器别抢。
                return PlayState.CONTINUE;
            }
            // 移动时走 move（跳动），静止时 idle；attack 通过 triggerAnim 覆盖播一次后自动回到这里。
            return state.setAndContinue(state.isMoving() ? MOVE : IDLE);
        })
                .triggerableAnim("attack", ATTACK)
                .triggerableAnim("roar", ROAR)
                .triggerableAnim("spawn", SPAWN));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    /**
     * 主动撕咬：每秒一次，够得着就出手并播 {@code attack} 动画。
     *
     * <p>为什么必须有这个 Goal：原版史莱姆<b>没有近战行为目标</b>，它的伤害全部来自
     * {@code playerTouch}（碰到就掉血）。需求要的是"攻击频率每 1s 一下 + 攻击时走攻击动画"，
     * 所以这里补一个自己的出手目标，配合 {@link #dealDamage} 的关闭，把伤害从"被动接触"
     * 改成"主动、有节奏的一口"。</p>
     *
     * <p>只占 LOOK：不抢 MOVE/JUMP，跳动依旧由原版的 {@code SlimeKeepOnJumpingGoal} 与
     * {@code SlimeMoveControl} 驱动 —— 它仍然是一只"跳着过去咬人"的史莱姆。</p>
     */
    private static final class BiteGoal extends Goal {
        private final AcidGelSlimeEntity slime;

        private BiteGoal(AcidGelSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.slime.getTarget();
            return target != null
                    && target.isAlive()
                    && this.slime.tickCount >= this.slime.attackReadyTick
                    && this.slime.roarLockTicks <= 0
                    && this.slime.distanceToSqr(target) <= attackRangeSqr(target);
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            LivingEntity target = this.slime.getTarget();
            if (target != null) {
                this.slime.getLookControl().setLookAt(target, 30.0F, 30.0F);
                this.slime.doHurtTarget(target);
            }
        }

        /** 攻击距离：以自身碰撞箱横向尺寸为准（史莱姆的"嘴"就是整个身体）。 */
        private double attackRangeSqr(LivingEntity target) {
            double reach = 1.2D + target.getBbWidth() * 0.5D;
            return reach * reach;
        }
    }

    /**
     * 每 tick 检查 roar 的技能循环：到点且血量在半血以上就吼。
     *
     * <p>单独做成一个 Goal 而不是塞在 {@code tick()} 里，是为了让它遵守 Goal 的旗标规则：
     * 它只占 MOVE，不占 JUMP，所以"吼的时候站定"不会把原版的跳动控制整个关掉。</p>
     */
    private static final class RoarGoal extends Goal {
        private final AcidGelSlimeEntity slime;

        private RoarGoal(AcidGelSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.slime.canRoar() && this.slime.getTarget() != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.slime.roarLockTicks > 0;
        }

        @Override
        public void start() {
            this.slime.performRoar();
        }

        @Override
        public void tick() {
            this.slime.getNavigation().stop();
        }
    }
}
