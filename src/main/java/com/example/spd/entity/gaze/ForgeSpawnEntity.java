package com.example.spd.entity.gaze;

import com.example.spd.Spd;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class ForgeSpawnEntity extends Monster implements GeoEntity {
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("animation.crimson_core.wriggle");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.crimson_core.idle");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID quarry;

    public ForgeSpawnEntity(EntityType<? extends ForgeSpawnEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 18)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, .34);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, true));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (quarry != null && tickCount % 10 == 0) {
            Player player = level().getPlayerByUUID(quarry);
            if (player != null && canAttack(player) && distanceToSqr(player) < 64 * 64) setTarget(player);
            else quarry = null;
        }
    }

    static void summon(ForgingGazeEntity boss, ServerPlayer player, int count) {
        var level = player.serverLevel();
        var origin = boss.orb().add(0, -1.6, 1.7);
        level.sendParticles(ParticleTypes.SQUID_INK, origin.x, origin.y, origin.z, 32, 1, .4, 1, .08);
        for (int i = 0; i < count; i++) {
            var spawn = Spd.FORGE_SPAWN.get().create(level);
            if (spawn == null) continue;
            double side = i - (count - 1) * .5;
            spawn.moveTo(origin.add(side * 1.6, 0, 0));
            spawn.setDeltaMovement(side * .24, .08, .38);
            spawn.quarry = player.getUUID();
            spawn.setTarget(player);
            level.addFreshEntity(spawn);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (quarry != null) tag.putUUID("Quarry", quarry);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Quarry")) quarry = tag.getUUID("Quarry");
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 2, s -> s.setAndContinue(s.isMoving() ? MOVE : IDLE)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
