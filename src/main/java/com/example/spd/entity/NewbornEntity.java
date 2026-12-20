package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.difficulty.SpdDifficultyEvents;
import com.example.spd.dimension.AfterlifeCommands;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.item.DawnOrbItem;
import java.util.EnumSet;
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
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.ai.goal.Goal;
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
    private static final int CAST_INTERVAL = 100;
    private static final double CAST_RANGE = 24.0D;
    private static final int RAID_MIN_INTERVAL = 5 * 20;
    private static final int RAID_MAX_INTERVAL = 10 * 20;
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
    private long nextCastAt;
    private NewbornCageEntity cage;
    private int raidChargeTicks;
    private Raid raid;
    private long cageAnimationUntil;
    private boolean pendingCageAnimation;
    private DamageSource pendingDodge;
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
        goalSelector.addGoal(1, new CageGoal());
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
        builder.define(SHOW_SOULS, false).define(COMPANION, false);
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
            tickRaid(level, combatTarget(level));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (isAlive() && level() instanceof ServerLevel level) {
            if (isCompanion()) {
                tickCompanionEffects(level);
            } else {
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
        if (isCompanion() && companionOwner != null && companionOwner.equals(other.getUUID())) {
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
            summons.clear();
        }
        super.remove(reason);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean reduced = amount > 0.0F && !source.is(DamageTypes.GENERIC_KILL) && !isSpdWeaponDamage(source);
        boolean hurt = super.hurt(source, reduced ? amount * OTHER_DAMAGE_MULTIPLIER : amount);
        if (hurt && reduced && !level().isClientSide && isAlive() && dodgeTicks == 0) {
            if (raid == null) {
                dodge(source);
            } else {
                pendingDodge = source;
            }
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

    private void tickRaid(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (target != null && raidChargeTicks < RAID_MAX_INTERVAL) {
            raidChargeTicks++;
        }
        if (raid != null) {
            long elapsed = now - raid.startedAt;
            if (elapsed >= RAID_DURATION || level.getDifficulty() == Difficulty.PEACEFUL) {
                raid = null;
            } else {
                tickRaidMovement(level, elapsed);
                return;
            }
        }
        if (pendingCageAnimation) {
            pendingCageAnimation = false;
            playCageAnimation(now);
        }
        if (now < cageAnimationUntil) {
            return;
        }
        if (pendingDodge != null) {
            dodge(pendingDodge);
            pendingDodge = null;
        }
        int interval = Mth.lerpInt(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F),
                RAID_MIN_INTERVAL, RAID_MAX_INTERVAL);
        if (target != null && raidChargeTicks >= interval && distanceToSqr(target) <= CAST_RANGE * CAST_RANGE
                && getSensing().hasLineOfSight(target)) {
            raidChargeTicks = 0;
            raid = new Raid(target, target.position(), now);
            triggerAnim(ANIMATION_CONTROLLER, "raid");
            tickRaidMovement(level, 0);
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

    private void playCageAnimation(long now) {
        cageAnimationUntil = now + 26;
        triggerAnim(ANIMATION_CONTROLLER, "attack");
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

    private final class CageGoal extends Goal {
        private int pathRefresh;

        private CageGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return !isCompanion() && level().getDifficulty() != Difficulty.PEACEFUL
                    && target != null && canAttack(target);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null || !(level() instanceof ServerLevel level)) {
                return;
            }
            getLookControl().setLookAt(target, 30, 30);
            if (dodgeTicks > 0 && raid == null) {
                getNavigation().stop();
                return;
            }
            if (distanceToSqr(target) > CAST_RANGE * CAST_RANGE || !getSensing().hasLineOfSight(target)) {
                if (raid == null && pathRefresh-- <= 0) {
                    getNavigation().moveTo(target, 1.1);
                    pathRefresh = 10;
                }
                return;
            }
            getNavigation().stop();
            long now = level.getGameTime();
            if (now >= nextCastAt && (cage == null || cage.isRemoved())) {
                cage = NewbornCageEntity.cast(level, NewbornEntity.this, target);
                nextCastAt = now + (cage != null ? CAST_INTERVAL : 10);
                if (cage != null) {
                    if (raid == null) {
                        playCageAnimation(now);
                    } else {
                        pendingCageAnimation = true;
                    }
                }
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            pathRefresh = 0;
        }
    }

    private static final class Raid {
        private final LivingEntity target;
        private final Vec3 destination;
        private final long startedAt;
        private boolean hit;
        private boolean stopped;

        private Raid(LivingEntity target, Vec3 destination, long startedAt) {
            this.target = target;
            this.destination = destination;
            this.startedAt = startedAt;
        }
    }
}
