package com.example.spd.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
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

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable(NAME_KEY),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private boolean encounterSpawn;
    private int attackWindup;
    private int dodgeCooldown;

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
        goalSelector.addGoal(1, new LungeGoal());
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
        if (dodgeCooldown > 0) {
            dodgeCooldown--;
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
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive() && attackWindup == 0 && dodgeCooldown == 0
                && source.getEntity() instanceof LivingEntity attacker) {
            Vec3 away = position().subtract(attacker.position()).multiply(1, 0, 1).normalize();
            Vec3 side = new Vec3(-away.z, 0, away.x).scale(random.nextBoolean() ? 0.65 : -0.65);
            if (side.lengthSqr() > 0 && level().noCollision(this, getBoundingBox().move(side))) {
                setDeltaMovement(getDeltaMovement().add(side));
                dodgeCooldown = 45;
                triggerAnim(ANIMATION_CONTROLLER, "dodge");
            }
        }
        return hurt;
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

    private final class LungeGoal extends MeleeAttackGoal {
        private LungeGoal() {
            super(NewbornEntity.this, 1.1, true);
        }

        @Override
        public void tick() {
            if (attackWindup == 0) {
                super.tick();
                return;
            }
            LivingEntity target = getTarget();
            if (target != null) {
                getLookControl().setLookAt(target, 30, 30);
                if (attackWindup == 1 && target.isAlive()
                        && isWithinMeleeAttackRange(target) && getSensing().hasLineOfSight(target)) {
                    doHurtTarget(target);
                }
            }
            attackWindup--;
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (canPerformAttack(target)) {
                resetAttackCooldown();
                getNavigation().stop();
                attackWindup = 9;
                triggerAnim(ANIMATION_CONTROLLER, "attack");
            }
        }

        @Override
        protected int getAttackInterval() {
            return 30;
        }

        @Override
        public void stop() {
            attackWindup = 0;
            super.stop();
        }
    }
}
