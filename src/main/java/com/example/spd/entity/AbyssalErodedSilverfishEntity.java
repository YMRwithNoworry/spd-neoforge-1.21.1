package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.entity.ai.SpdPreyTargetGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.ClimbOnTopOfPowderSnowGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.ForgeEventFactory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class AbyssalErodedSilverfishEntity extends Silverfish implements GeoEntity {

    /**
     * 怨蚀蠹虫的总开关 —— <b>已按需求禁用</b>。
     *
     * <p>{@code false} 时它彻底不再自己出现、也不再改变世界：</p>
     * <ul>
     *   <li>{@link #checkSpawnRules} 一律返回 false（自然生成 / 结构生成都进不来）；</li>
     *   <li>{@link #tick} 不侵蚀岩石，因此不会再造出新的孕怨蚀岩；</li>
     *   <li>{@link #hurt} 不引爆孕怨蚀岩，因此也不会再增殖出虫群。</li>
     * </ul>
     *
     * <p><b>保留</b>的东西：实体注册、刷怪蛋、模型 / 贴图 / 动画 / 掉落表，以及下面整套机制代码
     * —— 用刷怪蛋或 {@code /summon} 仍然能放出一只（只有基础蠹虫行为），方便验证与反悔。</p>
     *
     * <p><b>怎么恢复</b>：把这里改成 {@code true}，并把
     * {@code data/spd/neoforge/biome_modifier/add_abyssal_eroded_silverfish.json} 那份刷怪注入加回来
     * （两座感染群系的刷怪表条目与 {@code GrudgeConversionEvents} 里的「蠹虫 → 怨蚀蠹虫」对应条目
     * 一并在 git 历史里）。</p>
     */
    public static final boolean ENABLED = false;

    private static final int EROSION_INTERVAL_TICKS = 40;
    private static final int EROSION_RADIUS = 2;
    private static final int CYST_BLAST_RADIUS = 8;
    private static final int MAX_SWARM_SIZE = 64;
    /**
     * 两次爆囊之间的最短间隔（tick）。
     *
     * <p>{@link #detonateNearbyCysts()} 要扫 (2×8+1)³ = <b>4913</b> 格方块状态，是整个世界最贵的
     * 单次操作之一。原先每次受击都会扫一遍，而怨恨效果会让一群蠹虫在同一 tick 里互相打成一团
     * （受击事件成批触发），再加上每次爆囊还会增殖 1～2 只新蠹虫，很容易把 TPS 直接压下去。
     * 加 1 秒冷却后，单只蠹虫的爆囊频率被钉死在 1 次/秒；被扫到的孕怨蚀岩本来就已经被移除，
     * 所以重复扫描也扫不出新东西，实际表现几乎不变。</p>
     */
    private static final int DETONATE_COOLDOWN_TICKS = 20;
    /** 可被侵蚀成孕怨蚀岩的方块：原版石头，以及感染群系的怨蚀岩与怨渊板岩。 */
    private static final TagKey<Block> ERODIBLE_BLOCKS = BlockTags.create(
            new ResourceLocation(Spd.MOD_ID, "erodible_blocks"));
    private static final RawAnimation MOVEMENT = RawAnimation.begin().thenLoop("ru dong");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("si wang");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    /** 上一次爆囊时的 {@code tickCount}，用冷却把 4913 格的扫描限流到 1 次/秒。 */
    private int lastDetonateTick = -DETONATE_COOLDOWN_TICKS;

    public AbyssalErodedSilverfishEntity(EntityType<? extends Silverfish> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Silverfish.createAttributes();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(1, new ClimbOnTopOfPowderSnowGoal(this, this.level()));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0D, false));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D, 10));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        // 默认敌视一切非本模组生物（优先级 3，排在玩家之后）。
        this.targetSelector.addGoal(3, new SpdPreyTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!ENABLED) {
            // 已禁用：连侵蚀都不做，免得世界里凭空多出没人能引爆的孕怨蚀岩。
            return;
        }
        if (!this.level().isClientSide
                && this.tickCount % EROSION_INTERVAL_TICKS == 0
                && net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(this.level(), this)) {
            erodeNearbyStone();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (!ENABLED) {
            // 已禁用：不再引爆孕怨蚀岩。爆囊本来就是为了孵出虫群，没有虫群可孵时它只会
            // 把世界上的石头白白拆掉，所以整条一起停掉。
            return hurt;
        }
        if (hurt && !this.level().isClientSide
                && this.tickCount - this.lastDetonateTick >= DETONATE_COOLDOWN_TICKS) {
            this.lastDetonateTick = this.tickCount;
            detonateNearbyCysts();
        }
        return hurt;
    }

    private void erodeNearbyStone() {
        BlockPos origin = blockPosition();
        RandomSource random = getRandom();
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos target = origin.offset(
                    random.nextInt(EROSION_RADIUS * 2 + 1) - EROSION_RADIUS,
                    random.nextInt(EROSION_RADIUS * 2 + 1) - EROSION_RADIUS,
                    random.nextInt(EROSION_RADIUS * 2 + 1) - EROSION_RADIUS);
            if (level().getBlockState(target).is(ERODIBLE_BLOCKS)) {
                level().setBlockAndUpdate(target, Spd.CYST.get().defaultBlockState());
                return;
            }
        }
    }

    private void detonateNearbyCysts() {
        BlockPos origin = blockPosition();
        RandomSource random = getRandom();
        int spawned = 0;
        boolean detonated = false;

        for (int x = -CYST_BLAST_RADIUS; x <= CYST_BLAST_RADIUS; x++) {
            for (int y = -CYST_BLAST_RADIUS; y <= CYST_BLAST_RADIUS; y++) {
                for (int z = -CYST_BLAST_RADIUS; z <= CYST_BLAST_RADIUS; z++) {
                    BlockPos cystPos = origin.offset(x, y, z);
                    BlockState cystState = level().getBlockState(cystPos);
                    if (!cystState.is(Spd.CYST.get())) {
                        continue;
                    }

                    detonated = true;
                    level().setBlock(cystPos, Blocks.AIR.defaultBlockState(), 3);
                    level().levelEvent(2001, cystPos, Block.getId(cystState));

                    int swarmCount = 1 + random.nextInt(2);
                    for (int i = 0; i < swarmCount && spawned < MAX_SWARM_SIZE; i++) {
                        AbyssalErodedSilverfishEntity swarmMember =
                                Spd.ABYSSAL_ERODED_SILVERFISH.get().create(level());
                        if (swarmMember == null) {
                            continue;
                        }
                        swarmMember.moveTo(
                                cystPos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D,
                                cystPos.getY() + 0.1D,
                                cystPos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D,
                                random.nextFloat() * 360.0F,
                                0.0F);
                        swarmMember.setDeltaMovement(
                                (random.nextDouble() - 0.5D) * 0.2D,
                                0.1D + random.nextDouble() * 0.15D,
                                (random.nextDouble() - 0.5D) * 0.2D);
                        level().addFreshEntity(swarmMember);
                        spawned++;
                    }
                }
            }
        }

        if (detonated) {
            level().playSound(
                    null,
                    origin,
                    SoundEvents.SILVERFISH_HURT,
                    SoundSource.HOSTILE,
                    1.5F,
                    1.8F);
            if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ParticleTypes.POOF,
                        getX(),
                        getY() + 0.3D,
                        getZ(),
                        24,
                        1.5D,
                        1.0D,
                        1.5D,
                        0.08D);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (this.isDeadOrDying()) {
                state.setAndContinue(DEATH);
            } else {
                state.setAndContinue(MOVEMENT);
            }
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    public static boolean checkSpawnRules(
            EntityType<AbyssalErodedSilverfishEntity> entityType,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random) {
        if (!ENABLED) {
            // 已禁用：自然生成与结构生成都进不来（刷怪蛋 / /summon 不受影响）。
            return false;
        }
        // 同 MoldZombieEntity：与感染方块解绑，改成普通地面怪的刷法（感染地形上无视亮度）。
        return SpdSpawnRules.monsterSpawnRules(entityType, level, spawnType, pos, random);
    }
}
