package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.EnumSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class NewbornEntity extends Monster implements GeoEntity {
    public static final String NAME_KEY = "entity.spd.newborn";
    private static final String ANIMATION_CONTROLLER = "body";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.ghost_girl.idle");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.ghost_girl.attack");
    private static final RawAnimation DODGE = RawAnimation.begin().thenPlay("animation.ghost_girl.dodge");
    private static final TagKey<Item> SPD_WEAPONS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_weapons"));
    private static final float OTHER_DAMAGE_MULTIPLIER = 0.05F;
    private static final int DODGE_ANIMATION_TICKS = 23;
    private static final int CAST_INTERVAL = 100;
    private static final double CAST_RANGE = 24.0D;

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable(NAME_KEY),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private boolean encounterSpawn;
    private int dodgeTicks;
    private long nextCastAt;
    private NewbornCageEntity cage;

    public NewbornEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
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

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new CageGoal());
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true,
                target -> level().getDifficulty() != Difficulty.PEACEFUL));
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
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
        super.customServerAiStep();
        if (dodgeTicks > 0) {
            dodgeTicks--;
        }
        bossBar.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (isAlive()) {
            bossBar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        bossBar.removeAllPlayers();
        super.die(source);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean reduced = amount > 0.0F && !source.is(DamageTypes.GENERIC_KILL) && !isSpdWeaponDamage(source);
        boolean hurt = super.hurt(source, reduced ? amount * OTHER_DAMAGE_MULTIPLIER : amount);
        if (hurt && reduced && !level().isClientSide && isAlive() && dodgeTicks == 0) {
            dodge(source);
        }
        return hurt;
    }

    private static boolean isSpdWeaponDamage(DamageSource source) {
        if (source.is(GrudgeFlameTornadoEntity.TORNADO_DAMAGE)) {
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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, ANIMATION_CONTROLLER, 3, state -> state.setAndContinue(IDLE))
                .triggerableAnim("attack", ATTACK)
                .triggerableAnim("dodge", DODGE));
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
            return level().getDifficulty() != Difficulty.PEACEFUL && target != null && canAttack(target);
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
            if (dodgeTicks > 0) {
                getNavigation().stop();
                return;
            }
            if (distanceToSqr(target) > CAST_RANGE * CAST_RANGE || !getSensing().hasLineOfSight(target)) {
                if (pathRefresh-- <= 0) {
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
                    triggerAnim(ANIMATION_CONTROLLER, "attack");
                }
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            pathRefresh = 0;
        }
    }
}
