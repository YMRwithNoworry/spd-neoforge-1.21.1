package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficultyEvents;
import com.example.spd.dimension.AfterlifeCommands;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.item.DawnOrbItem;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

@EventBusSubscriber(modid = Spd.MOD_ID)
public final class NewbornEntity extends Monster implements GeoEntity {
    public static final String NAME_KEY = "entity.spd.newborn";
    private static final String ANIMATION_CONTROLLER = "body";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.ghost_girl.idle");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.ghost_girl.attack");
    private static final RawAnimation DODGE = RawAnimation.begin().thenPlay("animation.ghost_girl.dodge");
    private static final RawAnimation RAID = RawAnimation.begin().thenPlay("animation.ghost_girl.raid");
    private static final RawAnimation SOULS = RawAnimation.begin().thenLoop("animation.ghost_girl.souls");
    private static final EntityDataAccessor<Boolean> SHOW_SOULS =
            SynchedEntityData.defineId(NewbornEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> COMPANION =
            SynchedEntityData.defineId(NewbornEntity.class, EntityDataSerializers.BOOLEAN);
    private static final ResourceKey<DamageType> RAID_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_raid"));
    private static final TagKey<Item> SPD_WEAPONS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_weapons"));
    private static final float OTHER_DAMAGE_MULTIPLIER = 0.05F;
    private static final float AFTERLIFE_DAMAGE_MULTIPLIER = 0.5F;
    private static final int AFTERLIFE_BONUS_ARMOR = 30;
    private static final AttributeModifier AFTERLIFE_HEALTH = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_afterlife_health"),
            0.9D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final int DODGE_ANIMATION_TICKS = 23;
    public enum Action { IDLE, PURSUE, CAGE, PULSE, IMPACT, LOCK, DASH, RECOVER }

    private static final Action[] ACTIONS = Action.values();
    public static final int PULSE_DELAY = 26;
    public static final int PULSE_RADIUS = 6;
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(NewbornEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(NewbornEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<BlockPos> ANCHOR =
            SynchedEntityData.defineId(NewbornEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<org.joml.Vector3f> MARK =
            SynchedEntityData.defineId(NewbornEntity.class, EntityDataSerializers.VECTOR3);
    private static final int CAST_RANGE_SQR = 24 * 24;
    private static final int RAID_DURATION = 16;
    private static final int RAID_WINDUP = 3;
    private static final int RAID_MOVE_END = 13;
    private static final double RAID_SPEED = 2.5D;

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable(NAME_KEY),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    final NewbornSummons summons = new NewbornSummons(this);
    private boolean encounterSpawn;
    private int dodgeTicks;
    private NewbornCombat combat;
    private LivingEntity opponent;
    private long nextCage, nextPulse, nextDash, nextDodge;
    private NewbornCageEntity cage;
    private Raid raid;
    private boolean repeatDash;
    private int lockDuration;
    private UUID companionOwner;
    private int companionOwnerHurtTimestamp;
    private int companionOwnerAttackTimestamp;
    private int companionAttackCooldown;
    private long nextCompanionTargetSearchTick;
    private long nextCompanionWanderAt;

    public NewbornEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (level instanceof ServerLevel && isInAfterlife()) {
            getAttribute(Attributes.MAX_HEALTH).addTransientModifier(AFTERLIFE_HEALTH);
            // Set the dimension and difficulty limit before vanilla clamps saved health on load.
            SpdDifficultyEvents.applyScaling(this, true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 180)
                .add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
    }

    private boolean isInAfterlife() {
        return AfterlifeCommands.AFTERLIFE.equals(level().dimension());
    }

    @Override
    public int getArmorValue() {
        // Apply this boss's bonus past the vanilla attribute cap, using normal armor mitigation.
        return super.getArmorValue() + (isInAfterlife() && !isCompanion() ? AFTERLIFE_BONUS_ARMOR : 0);
    }

    @SubscribeEvent
    public static void onAfterlifeDamage(LivingDamageEvent.Pre event) {
        // Armor has already been processed; summon sharing listens at LOWEST.
        if (event.getEntity() instanceof NewbornEntity newborn && newborn.level() instanceof ServerLevel
                && newborn.isInAfterlife() && !newborn.isCompanion()
                && !event.getSource().is(DamageTypes.GENERIC_KILL)) {
            event.setNewDamage(event.getNewDamage() * AFTERLIFE_DAMAGE_MULTIPLIER);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true,
                target -> !isCompanion() && level().getDifficulty() != Difficulty.PEACEFUL));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, true,
                target -> !isCompanion() && level().getDifficulty() != Difficulty.PEACEFUL
                        && SpdPrey.isValidPrey(target)));
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHOW_SOULS, false).define(COMPANION, false)
                .define(ACTION, Action.IDLE.ordinal()).define(START, 0L).define(ANCHOR, BlockPos.ZERO)
                .define(MARK, new org.joml.Vector3f());
    }

    void setShowingSouls(boolean showing) {
        entityData.set(SHOW_SOULS, showing);
    }

    public boolean isShowingSouls() {
        return entityData.get(SHOW_SOULS);
    }

    public boolean isCompanion() {
        return entityData.get(COMPANION);
    }

    public void configureCompanion(ServerPlayer owner) {
        stopCombat();
        companionOwner = owner.getUUID();
        entityData.set(COMPANION, true);
        enforceCompanionAttributes();
        setPersistenceRequired();
        setTarget(null);
        setHealth(getMaxHealth());
    }

    public boolean isOwnedBy(UUID ownerId) {
        return companionOwner != null && companionOwner.equals(ownerId);
    }

    @Nullable
    UUID companionOwnerId() {
        return companionOwner;
    }

    public void prepareForRecall() {
        setTarget(null);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
    }

    public void enforceCompanionAttributes() {
        SpdDifficultyEvents.clearScaling(this);
        var maxHealth = getAttribute(Attributes.MAX_HEALTH);
        maxHealth.removeModifier(AFTERLIFE_HEALTH);
        maxHealth.setBaseValue(40.0D);
        getAttribute(Attributes.ARMOR).setBaseValue(20.0D);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5.0D);
        setHealth(Math.min(getHealth(), getMaxHealth()));
    }

    public void markEncounterSpawn() {
        encounterSpawn = true;
    }

    @Override
    public boolean shouldBeSaved() {
        return !encounterSpawn && super.shouldBeSaved();
    }

    @Override
    protected void customServerAiStep() {
        if (isCompanion() && level() instanceof ServerLevel level) {
            tickCompanionTarget(level);
            super.customServerAiStep();
            tickCompanionCombat(level);
            summons.tick(level, isNoAi() ? null : combatTarget(level));
            return;
        }
        super.customServerAiStep();
        if (dodgeTicks > 0) {
            dodgeTicks--;
        }
        if (level() instanceof ServerLevel level) {
            LivingEntity target = combatTarget(level);
            // A newly spotted mob must not cancel a telegraphed strike or skip recovery.
            if (target != null && opponent != null && action() != Action.PURSUE
                    && opponent.level() == level && opponent.isAlive() && canAttack(opponent)) {
                target = opponent;
            }
            if (target != opponent) {
                stopCombat();
                if (target != null) {
                    opponent = target;
                    combat = new NewbornCombat(this);
                }
            } else if (combat != null) {
                combat.tick();
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (isAlive() && level() instanceof ServerLevel level) {
            if (isCompanion()) {
                tickCompanionEffects(level);
            } else {
                if (isNoAi()) stopCombat();
                summons.tick(level, isNoAi() ? null : combatTarget(level));
                bossBar.setProgress(getHealth() / getMaxHealth());
            }
        }
    }

    private void tickCompanionTarget(ServerLevel level) {
        ServerPlayer owner = companionOwner(level);
        if (owner == null || !owner.isAlive()) {
            setTarget(null);
            return;
        }
        LivingEntity current = getTarget();
        if (isCompanionAttackTarget(owner, current)) {
            return;
        }

        LivingEntity protectedTarget = owner.getLastHurtByMob();
        int ownerHurtTimestamp = owner.getLastHurtByMobTimestamp();
        if (ownerHurtTimestamp != companionOwnerHurtTimestamp
                && isCompanionAttackTarget(owner, protectedTarget)) {
            companionOwnerHurtTimestamp = ownerHurtTimestamp;
            setTarget(protectedTarget);
            return;
        }

        LivingEntity ownerTarget = owner.getLastHurtMob();
        int ownerAttackTimestamp = owner.getLastHurtMobTimestamp();
        if (ownerAttackTimestamp != companionOwnerAttackTimestamp
                && isCompanionAttackTarget(owner, ownerTarget)) {
            companionOwnerAttackTimestamp = ownerAttackTimestamp;
            setTarget(ownerTarget);
            return;
        }
        long gameTime = level.getGameTime();
        if (gameTime < nextCompanionTargetSearchTick) {
            return;
        }
        nextCompanionTargetSearchTick = gameTime + 10L;

        LivingEntity nearest = null;
        double nearestDistance = 16.0D * 16.0D;
        for (LivingEntity candidate : level.getEntitiesOfClass(
                LivingEntity.class,
                getBoundingBox().inflate(16.0D),
                entity -> isCompanionAttackTarget(owner, entity))) {
            double distance = distanceToSqr(candidate);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        setTarget(nearest);
    }

    private void tickCompanionCombat(ServerLevel level) {
        if (companionAttackCooldown > 0) {
            companionAttackCooldown--;
        }
        LivingEntity target = getTarget();
        ServerPlayer owner = companionOwner(level);
        if (owner == null || !owner.isAlive()) {
            setTarget(null);
            getNavigation().stop();
            return;
        }
        if (owner.level() != level) {
            setTarget(null);
            getNavigation().stop();
            return;
        }
        if (distanceToSqr(owner) > 10.0D * 10.0D) {
            setTarget(null);
            tickCompanionFollow(level, owner);
            return;
        }
        if (!isCompanionAttackTarget(owner, target)) {
            setTarget(null);
            tickCompanionFollow(level, owner);
            return;
        }
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (isWithinMeleeAttackRange(target)) {
            getNavigation().stop();
            if (companionAttackCooldown == 0 && doHurtTarget(target)) {
                companionAttackCooldown = 20;
                triggerAnim(ANIMATION_CONTROLLER, "attack");
            }
        } else {
            getNavigation().moveTo(target, 1.15D);
        }
    }

    private void tickCompanionFollow(ServerLevel level, ServerPlayer owner) {
        double distanceSqr = distanceToSqr(owner);
        if (distanceSqr > 10.0D * 10.0D) {
            if (DawnOrbItem.placeNear(level, this, owner)) {
                prepareForRecall();
            } else {
                getNavigation().moveTo(owner, 1.2D);
            }
            return;
        }
        if (distanceSqr > 5.0D * 5.0D) {
            getNavigation().moveTo(owner, 1.1D);
            return;
        }
        if (!getNavigation().isDone()) {
            return;
        }
        if (level.getGameTime() < nextCompanionWanderAt) {
            return;
        }

        Vec3 look = owner.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0.0D, look.z);
        if (forward.lengthSqr() < 1.0E-4D) {
            forward = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            forward = forward.normalize();
        }
        Vec3 side = new Vec3(-forward.z, 0.0D, forward.x);
        double sideDistance = 2.5D + getRandom().nextDouble() * 1.5D;
        if (getRandom().nextBoolean()) {
            sideDistance = -sideDistance;
        }
        double forwardOffset = (getRandom().nextDouble() - 0.5D) * 2.0D;
        Vec3 destination = owner.position().add(side.scale(sideDistance)).add(forward.scale(forwardOffset));
        getNavigation().moveTo(destination.x, destination.y, destination.z, 0.95D);
        nextCompanionWanderAt = level.getGameTime() + 30 + getRandom().nextInt(31);
    }

    private void tickCompanionEffects(ServerLevel level) {
        if (tickCount % 20 != 0) {
            return;
        }
        ServerPlayer owner = companionOwner(level);
        if (owner == null || owner.level() != level || distanceToSqr(owner) > 12.0D * 12.0D) {
            return;
        }
        owner.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1, true, true, true));
        owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0, true, true, true));
        owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100, 0, true, false, true));
    }

    private ServerPlayer companionOwner(ServerLevel level) {
        return companionOwner == null ? null : level.getServer().getPlayerList().getPlayer(companionOwner);
    }

    private boolean isCompanionAttackTarget(ServerPlayer owner, LivingEntity target) {
        return target != null && target != this && target != owner && target.isAlive()
                && !(target instanceof NewbornEntity newborn && newborn.isCompanion())
                && !target.isAlliedTo(owner) && !owner.isAlliedTo(target);
    }

    private LivingEntity combatTarget(ServerLevel level) {
        LivingEntity target = getTarget();
        return level.getDifficulty() != Difficulty.PEACEFUL
                && target != null && target.level() == level && canAttack(target) ? target : null;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (isAlive() && !isCompanion()) {
            bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public boolean isAlliedTo(net.minecraft.world.entity.Entity other) {
        if (isCompanion() && NewbornSummons.isProtectedTarget(this, other)) {
            return true;
        }
        return super.isAlliedTo(other);
    }

    @Override
    public void die(DamageSource source) {
        boolean wasDead = dead;
        ServerPlayer rewardPlayer = null;
        if (!isCompanion()) {
            if (source.getEntity() instanceof ServerPlayer player) {
                rewardPlayer = player;
            } else if (getKillCredit() instanceof ServerPlayer player) {
                rewardPlayer = player;
            }
        }
        stopCombat();
        bossBar.removeAllPlayers();
        summons.clear();
        super.die(source);
        if (!wasDead && dead && level() instanceof ServerLevel level) {
            if (isCompanion()) {
                DawnOrbItem.onCompanionDeath(level, companionOwner, getUUID());
            } else {
                if (rewardPlayer != null) {
                    DawnOrbItem.rewardPlayer(rewardPlayer);
                }
                NewbornBlackHoleEntity.spawn(level, this);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (isCompanion()) {
            tag.putBoolean("Companion", true);
            if (companionOwner != null) {
                tag.putUUID("CompanionOwner", companionOwner);
            }
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getBoolean("Companion")) {
            entityData.set(COMPANION, true);
            if (tag.hasUUID("CompanionOwner")) {
                companionOwner = tag.getUUID("CompanionOwner");
            }
            enforceCompanionAttributes();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide()) {
            stopCombat();
            summons.clear();
        }
        super.remove(reason);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean reduced = amount > 0.0F && !source.is(DamageTypes.GENERIC_KILL) && !isSpdWeaponDamage(source);
        boolean hurt = super.hurt(source, reduced ? amount * OTHER_DAMAGE_MULTIPLIER : amount);
        if (hurt && reduced && !level().isClientSide && isAlive()
                && (isCompanion() ? dodgeTicks == 0 : action() == Action.PURSUE && tickCount >= nextDodge)) {
            dodge(source);
            nextDodge = tickCount + 80;
        }
        return hurt;
    }

    private static boolean isSpdWeaponDamage(DamageSource source) {
        if (source.is(GrudgeFlameTornadoEntity.TORNADO_DAMAGE) || source.is(NewbornBlackHoleEntity.SPEAR_DAMAGE)) {
            return true;
        }
        if (source.getDirectEntity() instanceof LivingEntity
                && !source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MOB_ATTACK)
                && !source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)) {
            return false;
        }
        ItemStack weapon = source.getWeaponItem();
        return weapon != null && weapon.is(SPD_WEAPONS);
    }

    private void dodge(DamageSource source) {
        dodgeTicks = DODGE_ANIMATION_TICKS;
        triggerAnim(ANIMATION_CONTROLLER, "dodge");
        Vec3 origin = source.getEntity() != null ? source.getEntity().position() : source.getSourcePosition();
        if (origin != null) {
            Vec3 away = position().subtract(origin).multiply(1, 0, 1).normalize();
            Vec3 side = new Vec3(-away.z, 0, away.x).scale(random.nextBoolean() ? 0.65 : -0.65);
            if (!level().noCollision(this, getBoundingBox().move(side))) {
                side = side.reverse();
            }
            if (level().noCollision(this, getBoundingBox().move(side))) {
                setDeltaMovement(getDeltaMovement().add(side));
            }
        }
    }

    public Action action() {
        return ACTIONS[entityData.get(ACTION)];
    }

    public int actionAge() {
        return (int) (level().getGameTime() - entityData.get(START));
    }

    public Vec3 markOffset() {
        return Vec3.atLowerCornerOf(entityData.get(ANCHOR)).add(new Vec3(entityData.get(MARK))).subtract(position());
    }

    private void stopCombat() {
        if (combat == null) return;
        if (cage != null && !cage.isActive()) cage.discard();
        combat.stop();
        combat = null;
        opponent = null;
        raid = null;
        repeatDash = false;
        getNavigation().stop();
        entityData.set(ACTION, Action.IDLE.ordinal());
    }

    boolean ready(Action action) {
        if (dodgeTicks > 0 || !getSensing().hasLineOfSight(opponent)) return false;
        double distance = distanceToSqr(opponent);
        return switch (action) {
            case PULSE -> distance <= 25 && tickCount >= nextPulse;
            case DASH -> repeatDash && distance >= 9 && distance <= CAST_RANGE_SQR;
            case LOCK -> distance >= 16 && distance <= CAST_RANGE_SQR && tickCount >= nextDash;
            case CAGE -> distance <= CAST_RANGE_SQR && tickCount >= nextCage && (cage == null || cage.isRemoved());
            default -> false;
        };
    }

    private boolean enraged() {
        return getHealth() <= getMaxHealth() * .5F;
    }

    void enterAction(Action action) {
        entityData.set(ACTION, action.ordinal());
        entityData.set(START, level().getGameTime());
        if (action != Action.PURSUE) getNavigation().stop();
        switch (action) {
            case CAGE -> {
                cage = NewbornCageEntity.cast((ServerLevel) level(), this, opponent);
                nextCage = tickCount + (cage == null ? 40 : 200);
                triggerAnim(ANIMATION_CONTROLLER, "attack");
            }
            case PULSE -> {
                nextPulse = tickCount + 100;
                triggerAnim(ANIMATION_CONTROLLER, "attack");
                playSound(SoundEvents.WARDEN_HEARTBEAT, 2, .75F);
            }
            case IMPACT -> pulse();
            case LOCK -> {
                lockDuration = enraged() ? 16 : 24;
                repeatDash = enraged() && !repeatDash;
                nextDash = tickCount + 130;
                raid = new Raid(opponent, opponent.position());
                entityData.set(ANCHOR, blockPosition());
                entityData.set(MARK, raid.destination.subtract(Vec3.atLowerCornerOf(blockPosition())).toVector3f());
                playSound(SoundEvents.SCULK_SHRIEKER_SHRIEK, 1, 1.6F);
            }
            case DASH -> {
                triggerAnim(ANIMATION_CONTROLLER, "raid");
                playSound(SoundEvents.PHANTOM_SWOOP, 2, .8F);
            }
            case RECOVER -> {
                raid = null;
                repeatDash = false;
            }
            default -> {}
        }
    }

    boolean advanceAction(Action action) {
        int age = actionAge();
        if (action != Action.DASH) getLookControl().setLookAt(opponent, 30, 30);
        switch (action) {
            case PURSUE -> {
                if (dodgeTicks > 0) getNavigation().stop();
                else if (age == 1) getNavigation().moveTo(opponent, 1.1);
                return age >= 10;
            }
            case CAGE -> {
                return cage == null || cage.isRemoved() || age >= NewbornCageEntity.WARNING_TICKS;
            }
            case PULSE -> {
                return age >= PULSE_DELAY;
            }
            case IMPACT -> {
                return age >= 8;
            }
            case LOCK -> {
                return age >= lockDuration;
            }
            case DASH -> {
                tickRaidMovement((ServerLevel) level(), age);
                return age >= RAID_DURATION;
            }
            case RECOVER -> {
                return age >= (enraged() ? 18 : 28);
            }
            default -> throw new IllegalStateException("Unexpected combat action " + action);
        }
    }

    private void pulse() {
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.3F, .7F);
        var area = getBoundingBox().inflate(PULSE_RADIUS, 1, PULSE_RADIUS);
        for (var victim : level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (victim == this || !canAttack(victim) || isAlliedTo(victim)
                    || !(victim instanceof Player || SpdPrey.isValidPrey(victim))
                    || !hasLineOfSight(victim)) continue;
            Vec3 offset = victim.position().subtract(position());
            if (Math.abs(offset.y) <= .65 && offset.horizontalDistanceSqr() <= PULSE_RADIUS * PULSE_RADIUS
                    && victim.hurt(damageSources().mobAttack(this), 7)) {
                victim.knockback(.9, -offset.x, -offset.z);
            }
        }
    }

    private void tickRaidMovement(ServerLevel level, long elapsed) {
        getNavigation().stop();
        setSpeed(0);
        setXxa(0);
        setYya(0);
        setZza(0);
        setJumping(false);
        setDeltaMovement(Vec3.ZERO);
        Vec3 remaining = raid.destination.subtract(position());
        if (remaining.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) Math.toDegrees(Math.atan2(-remaining.x, remaining.z));
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        if (elapsed < RAID_WINDUP || elapsed >= RAID_MOVE_END || raid.stopped) {
            return;
        }
        Vec3 before = getBoundingBox().getCenter();
        double length = remaining.length();
        if (length > 1.0E-3) {
            Vec3 step = remaining.scale(Math.min(1.0D, RAID_SPEED / length));
            AABB path = getBoundingBox().expandTowards(step);
            if (!level.getWorldBorder().isWithinBounds(path)
                    || !level.hasChunksAt(BlockPos.containing(path.minX, path.minY, path.minZ),
                    BlockPos.containing(path.maxX, path.maxY, path.maxZ))) {
                raid.stopped = true;
                return;
            }
            move(MoverType.SELF, step);
            raid.stopped = horizontalCollision || before.distanceToSqr(getBoundingBox().getCenter()) < 1.0E-6;
        }
        Vec3 after = getBoundingBox().getCenter();
        LivingEntity victim = raid.target;
        if (!raid.hit && victim.level() == level && canAttack(victim)) {
            // Sweep the boss's hitbox along its actual movement, including the part before any wall.
            AABB reach = victim.getBoundingBox().inflate(getBbWidth() / 2 + 0.12D, getBbHeight() / 2,
                    getBbWidth() / 2 + 0.12D);
            Vec3 contact = reach.contains(before) ? before : reach.clip(before, after).orElse(null);
            if (contact != null && level.clip(new ClipContext(contact, victim.getBoundingBox().getCenter(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
                raid.hit = true;
                victim.hurt(level.damageSources().source(RAID_DAMAGE, this), 8.0F);
            }
        }
        if (length <= RAID_SPEED) {
            raid.stopped = true;
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, ANIMATION_CONTROLLER, 3, state -> state.setAndContinue(IDLE))
                .triggerableAnim("attack", ATTACK)
                .triggerableAnim("dodge", DODGE)
                .triggerableAnim("raid", RAID));
        controllers.add(new AnimationController<>(this, "souls", 0,
                state -> isShowingSouls() ? state.setAndContinue(SOULS) : PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    private static final class Raid {
        private final LivingEntity target;
        private final Vec3 destination;
        private boolean hit;
        private boolean stopped;

        private Raid(LivingEntity target, Vec3 destination) {
            this.target = target;
            this.destination = destination;
        }
    }
}
