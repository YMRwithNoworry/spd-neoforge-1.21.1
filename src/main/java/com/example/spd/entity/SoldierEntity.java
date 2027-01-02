package com.example.spd.entity;

import com.example.spd.Spd;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class SoldierEntity extends Monster implements GeoEntity {
    private static final String BOLT = "spd.soldier_bolt";
    private static final String PREFIX = "animation.black_liquid_soldier.";
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop(PREFIX + "walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop(PREFIX + "run");
    private static final RawAnimation GUARD = RawAnimation.begin().thenPlayAndHold(PREFIX + "raise_shield");
    private static final RawAnimation SHOOT = RawAnimation.begin().thenPlay(PREFIX + "shoot_crossbow");
    private static final EntityDataAccessor<Boolean> RAISED =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> AIM_TARGET =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
    private static final ResourceLocation COMMAND = ResourceLocation.fromNamespaceAndPath("spd", "patrol_command");
    private static final ResourceLocation LEADER_SIZE = ResourceLocation.fromNamespaceAndPath("spd", "captain_size");
    private static final AttributeModifier CAPTAIN = bonus(.5);
    private static final AttributeModifier SUPPORT = bonus(.3);
    private static final List<Holder<Attribute>> STATS =
            List.of(Attributes.MAX_HEALTH, Attributes.MAX_ABSORPTION, Attributes.MOVEMENT_SPEED,
                    Attributes.ATTACK_DAMAGE, Attributes.FOLLOW_RANGE);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID captain;
    private UUID actingLeader;
    private int slot;
    private Vec3 forward = new Vec3(0, 0, 1);
    private int nextMarch;
    private int straightLegs;
    private int nextDodge;
    private int nextShot;
    private int release;
    private int lostSight;
    private int missingCaptain;

    public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
        super(type, level);
        setAbsorptionAmount(20);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MAX_ABSORPTION, 20).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.ATTACK_DAMAGE, 4);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RAISED, false);
        builder.define(AIM_TARGET, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (dead && level() instanceof ServerLevel level) SoldierPatrols.killed(level, getUUID());
    }

    void joinPatrol(SoldierEntity leader, int index, Vec3 heading) {
        captain = leader.getUUID();
        slot = index;
        forward = heading;
        nextMarch = 30;
        applyCommand(index == 0 ? CAPTAIN : SUPPORT);
    }

    private static AttributeModifier bonus(double value) {
        return new AttributeModifier(COMMAND, value, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private boolean isCaptain() {
        return slot == 0 && getUUID().equals(captain);
    }

    double combatScale() {
        var modifier = getAttribute(Attributes.ATTACK_DAMAGE).getModifier(COMMAND);
        return modifier == null ? 1 : 1 + modifier.amount();
    }

    boolean inRange(LivingEntity target, double blocks) {
        double range = blocks * combatScale();
        return distanceToSqr(target) <= range * range;
    }

    private void applyCommand(AttributeModifier bonus) {
        if (bonus == CAPTAIN && !getAttribute(Attributes.SCALE).hasModifier(LEADER_SIZE)) {
            getAttribute(Attributes.SCALE).addPermanentModifier(new AttributeModifier(LEADER_SIZE, .2,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            refreshDimensions();
        }
        var previous = getAttribute(Attributes.MAX_HEALTH).getModifier(COMMAND);
        if (Objects.equals(previous, bonus)) return;
        // Preserve damage across captain unloads, deaths and reloads, including depleted absorption.
        float health = getHealth() / getMaxHealth();
        float absorption = getMaxAbsorption() > 0 ? getAbsorptionAmount() / getMaxAbsorption() : 0;
        for (var stat : STATS) {
            var attribute = getAttribute(stat);
            attribute.removeModifier(COMMAND);
            if (bonus != null) attribute.addPermanentModifier(bonus);
        }
        setHealth(health * getMaxHealth());
        setAbsorptionAmount(absorption * getMaxAbsorption());
    }

    @Override
    public void tick() {
        if (captain != null && isAlive() && level() instanceof ServerLevel server) {
            if (isCaptain()) applyCommand(CAPTAIN);
            else {
                // A surviving soldier can lead the march, but cannot replace the original captain's aura.
                boolean commanded = server.getEntity(captain) instanceof SoldierEntity leader
                        && leader.isAlive() && leader.isCaptain();
                if (commanded) actingLeader = null;
                applyCommand(commanded ? SUPPORT : null);
            }
        }
        super.tick();
    }

    public Entity aimTarget() {
        int id = entityData.get(AIM_TARGET);
        return id == 0 ? null : level().getEntity(id);
    }

    public boolean isShieldBearer() {
        return slot == 1 || slot == 2;
    }

    static Vec3 offset(int slot, Vec3 forward, boolean compact) {
        if (slot == 0) return Vec3.ZERO;
        int row = (slot + 1) / 2;
        // Start in a 3x3 square when the egg cannot fit a full marching formation.
        int depth = compact ? (slot == 7 ? -1 : 2 - row) : -2 * row;
        double side = slot == 7 ? 0 : slot % 2 == 1 ? -1 : 1;
        return forward.scale(depth).add(forward.z * side, 0, -forward.x * side);
    }

    @Override
    public boolean canAttack(LivingEntity other) {
        return !CloneEnergy.friendly(this, other) && !(other instanceof SoldierEntity) && super.canAttack(other);
    }

    private boolean enemy(LivingEntity other) {
        return (other instanceof Mob || other instanceof Player) && other.isAlive()
                && !other.isSpectator() && !(other instanceof Player p && p.isCreative())
                && distanceTo(other) <= getAttributeValue(Attributes.FOLLOW_RANGE) && canAttack(other);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null) lostSight = hasLineOfSight(target) ? 0 : lostSight + 1;
        if (target != null && (!enemy(target) || lostSight > 40)) {
            lostSight = 0;
            setTarget(null);
            target = null;
            release = 0;
            getNavigation().stop();
        }
        if (target == null && (tickCount == 1 || (tickCount + getId()) % 8 == 0)) {
            double range = getAttributeValue(Attributes.FOLLOW_RANGE);
            target = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range),
                    e -> enemy(e) && hasLineOfSight(e)).stream()
                    .min(Comparator.comparingDouble(e -> distanceToSqr(e)
                            + (isShieldBearer() && e instanceof Mob m && m.getTarget() instanceof SoldierEntity s
                            && s.isShieldBearer() && s != this ? 1024 : 0))).orElse(null);
            setTarget(target);
            target = getTarget();
            if (target != null) getNavigation().stop();
        }
        setAggressive(target != null);
        entityData.set(AIM_TARGET, target == null ? 0 : target.getId());
        entityData.set(RAISED, isShieldBearer() && target != null && inRange(target, 10));
        if (target == null) {
            if (!isShieldBearer()) {
                if (tickCount < nextDodge) return;
                if (tickCount % 4 == 0) {
                    Vec3 threat = incoming();
                    if (threat != null && evade(threat)) {
                        nextDodge = tickCount + 13;
                        return;
                    }
                }
            }
            march((ServerLevel) level());
            return;
        }
        getLookControl().setLookAt(target, 45, 40);
        lookAt(target, 45, 40);
        if (isShieldBearer()) {
            SoldierCombat.challenge(this, target);
            if (isWithinMeleeAttackRange(target) && lostSight == 0) {
                getNavigation().stop();
                if (tickCount % Math.round(20 / combatScale()) == 0) doHurtTarget(target);
            } else if (tickCount % 5 == 0 || getNavigation().isDone()) {
                getNavigation().moveTo(target, 1.12);
            }
        } else {
            skirmish(target);
        }
    }

    private void march(ServerLevel level) {
        if (tickCount % 5 != 0) return;
        UUID marchLeader = actingLeader != null ? actingLeader : captain;
        if (marchLeader == null || marchLeader.equals(getUUID())) {
            if (tickCount < nextMarch || !getNavigation().isDone()) return;
            nextMarch = tickCount + 35;
            // 连走一段再转弯，避免每到一个路点整支队伍就掉头换位。
            Vec3 point = null;
            if (straightLegs < 3) {
                Vec3 ahead = position().add(forward.scale(12));
                BlockPos feet = BlockPos.containing(ahead);
                if (level.getBlockState(feet.below()).isSolidRender(level, feet.below())
                        && level.noCollision(this, getBoundingBox().move(ahead.subtract(position())))) {
                    point = ahead;
                    straightLegs++;
                }
            }
            if (point == null) {
                straightLegs = 0;
                point = LandRandomPos.getPosTowards(this, 16, 4, position().add(forward.scale(12)));
                if (point == null) point = LandRandomPos.getPos(this, 16, 4);
            }
            if (point != null && point.subtract(position()).horizontalDistanceSqr() > 1
                    && getNavigation().moveTo(point.x, point.y, point.z, .75)) {
                forward = point.subtract(position()).multiply(1, 0, 1).normalize();
                var path = getNavigation().getPath();
                if (path == null || !path.canReach()) straightLegs = 3;
            } else straightLegs = 3;
            return;
        }
        if (!(level.getEntity(marchLeader) instanceof SoldierEntity leader) || !leader.isAlive()) {
            // 短暂卸载不拆队，长期失联后由同队最低序号的幸存者带队。
            if (++missingCaptain >= 20) {
                var members = level.getEntitiesOfClass(SoldierEntity.class, getBoundingBox().inflate(48),
                        s -> s.isAlive() && captain.equals(s.captain));
                var successor = members.stream().min(Comparator.comparingInt(s -> s.slot)).orElse(this);
                for (var member : members) member.actingLeader = successor.getUUID();
                missingCaptain = 0;
            }
            return;
        }
        missingCaptain = 0;
        Vec3 point = leader.position().add(offset(slot, leader.forward, false));
        if (!leader.getNavigation().isDone()) point = point.add(leader.forward.scale(.85));
        double error = distanceToSqr(point);
        if (error > .64) {
            getNavigation().moveTo(point.x, point.y, point.z, error > 12 ? 1.2 : .84);
        } else {
            getNavigation().stop();
            getLookControl().setLookAt(getX() + leader.forward.x * 5, getEyeY(), getZ() + leader.forward.z * 5);
        }
    }

    private void skirmish(LivingEntity target) {
        double distance = distanceToSqr(target);
        if (tickCount >= nextDodge && tickCount % 3 == 0) {
            Vec3 threat = incoming();
            if (threat == null && distance < 36) threat = target.position().subtract(position());
            if (threat != null && evade(threat)) nextDodge = tickCount + 13;
            else if (lostSight > 0 || !inRange(target, 22)) {
                if (tickCount % 9 == 0) getNavigation().moveTo(target, 1.05);
            } else getNavigation().stop();
        }
        if (lostSight > 0 || !inRange(target, 26)) {
            release = 0;
            return;
        }
        if (release == 0 && tickCount >= nextShot) {
            triggerAnim("arms", "shoot");
            release = tickCount + 9;
        }
        if (release != 0 && tickCount >= release) {
            level().addFreshEntity(new SoldierBolt(this, target));
            playSound(SoundEvents.CROSSBOW_SHOOT, 1, .95F + random.nextFloat() * .1F);
            release = 0;
            nextShot = tickCount + (int) Math.round((20 + random.nextInt(41)) / combatScale()) - 9;
        }
    }

    public static boolean isBolt(Entity entity) {
        return entity instanceof Arrow && (entity.getType() == Spd.SOLDIER_BOLT.get() || entity.getTags().contains(BOLT));
    }

    // 预测未来六刻内弹道与身体中心的最近距离，忽略已飞过或落地的箭。
    private Vec3 incoming() {
        for (Projectile p : level().getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(10))) {
            if (isBolt(p) || p.getOwner() == this || p.onGround()) continue;
            Vec3 v = p.getDeltaMovement();
            if (v.lengthSqr() < .04) continue;
            Vec3 delta = getBoundingBox().getCenter().subtract(p.position());
            double time = delta.dot(v) / v.lengthSqr();
            if (time > 0 && time < 6 && delta.subtract(v.scale(time)).lengthSqr() < 1.6) return v.reverse();
        }
        return null;
    }

    private boolean evade(Vec3 threat) {
        Vec3 dir = threat.multiply(1, 0, 1).normalize();
        int side = random.nextBoolean() ? 1 : -1;
        for (int i = 0; i < 2; i++, side = -side) {
            Vec3 point = position().add(dir.z * side * 3, 0, -dir.x * side * 3).subtract(dir.scale(2));
            BlockPos feet = BlockPos.containing(point);
            if (level().getBlockState(feet.below()).isSolidRender(level(), feet.below())
                    && level().noCollision(this, getBoundingBox().move(point.subtract(position())))
                    && getNavigation().moveTo(point.x, point.y, point.z, 1.4)) {
                // 寻路转向需要数刻，先向侧面迈一步，之后沿可通行路径继续撤离。
                if (onGround()) {
                    Vec3 step = point.subtract(position()).normalize().scale(.42);
                    if (level().noCollision(this, getBoundingBox().move(step))) {
                        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
                    }
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (captain != null) tag.putUUID("Captain", captain);
        tag.putInt("PatrolSlot", slot);
        tag.putDouble("MarchX", forward.x);
        tag.putDouble("MarchZ", forward.z);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        captain = tag.hasUUID("Captain") ? tag.getUUID("Captain") : null;
        slot = tag.getInt("PatrolSlot");
        if (tag.contains("MarchZ")) forward = new Vec3(tag.getDouble("MarchX"), 0, tag.getDouble("MarchZ"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "legs", 3, state -> state.isMoving()
                ? state.setAndContinue(isAggressive() ? RUN : WALK) : PlayState.STOP));
        controllers.add(new AnimationController<>(this, "arms", 2, state -> entityData.get(RAISED)
                ? state.setAndContinue(GUARD) : PlayState.STOP).triggerableAnim("shoot", SHOOT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
