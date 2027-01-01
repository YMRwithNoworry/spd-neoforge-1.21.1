package com.example.spd.entity.ai;

import com.example.spd.entity.GrievewraithEntity;
import com.example.spd.Spd;
import com.example.spd.entity.OriginEntity;
import com.example.spd.entity.BranchEntity;
import com.example.spd.entity.NewbornEntity;
import com.example.spd.entity.NewbornSummons;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.ForgeSpawnEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 号令附近感染生物短暂追击玩家，结束后交还原本 AI。 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class InfectedReinforcements {
    public static final int MAX_NEARBY_ALLIES = 3;
    public static final int PLAYER_RECRUIT_COOLDOWN_TICKS = 240;
    private static final int RECRUITMENT_DURATION_TICKS = 300;
    private static final int RECRUITMENT_RANGE = 12;
    private static final String PLAYER_COOLDOWN = "SpdDreamReinforceAt";
    private static final String AID_TARGET = "SpdDreamAidTarget";
    private static final String AID_UNTIL = "SpdDreamAidUntil";
    private static final Map<Mob, Boolean> INSTALLED_GOALS = new WeakHashMap<>();
    private InfectedReinforcements() {}

    public static Mob randomMob(ServerLevel level) {
        List<EntityType<? extends Mob>> pool = List.of(Spd.MOLD_ZOMBIE.get(), Spd.MOLD_HUSK.get(),
                Spd.ABYSSAL_DROWNED.get(), Spd.GRUDGE_GUARDIAN.get(), Spd.GRIEVEWRAITH.get(), Spd.CRIMSON_RIPPER.get());
        return pool.get(level.random.nextInt(pool.size())).create(level);
    }

    public static int recruit(ServerLevel level, GrievewraithEntity dreamer, Player target) {
        if (!DreamerCombat.isAttackable(target, level)) return 0;
        long now = level.getGameTime();
        if (target.getPersistentData().getLong(PLAYER_COOLDOWN) > now) return 0;
        // 同一玩家周围的梦人共用召集间隔，防止多只同时搬运一整片生物。
        target.getPersistentData().putLong(PLAYER_COOLDOWN, now + PLAYER_RECRUIT_COOLDOWN_TICKS);
        int nearby = level.getEntitiesOfClass(Mob.class, target.getBoundingBox().inflate(12), mob ->
                mob != dreamer && isRecruitable(mob) && mob.isAlive()).size();
        int wanted = Math.min(MAX_NEARBY_ALLIES - nearby, 1 + level.random.nextInt(2));
        if (wanted <= 0) return 0;
        var candidates = new ArrayList<>(level.getEntitiesOfClass(Mob.class,
                dreamer.getBoundingBox().inflate(RECRUITMENT_RANGE, 8, RECRUITMENT_RANGE),
                mob -> mob != dreamer && isRecruitable(mob)
                        && !mob.isAlliedTo(target) && mob.getPersistentData().getLong(AID_UNTIL) <= now));
        // 洗牌由世界随机源驱动，避免每次都只号令同一种生物。
        for (int index = candidates.size() - 1; index > 0; index--) Collections.swap(candidates, index, level.random.nextInt(index + 1));
        int recruited = 0;
        int examined = 0;
        for (Mob ally : candidates) {
            if (++examined > 24 || recruited >= wanted) break;
            assignAlly(ally, target, now + RECRUITMENT_DURATION_TICKS);
            recruited++;
        }
        return recruited;
    }

    /** Move one existing hostile ally per pulse. Never pull bosses, bound minions or player allies. */
    public static void blinkAlly(ServerLevel level, GrievewraithEntity caller, Player player) {
        long now = level.getGameTime();
        Mob closest = null;
        double best = 24 * 24;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, caller.getBoundingBox().inflate(24, 8, 24))) {
            double distance = caller.distanceToSqr(mob);
            if (distance > best || !isRecruitable(mob) || mob instanceof ForgingGazeEntity
                    || mob instanceof NewbornEntity || mob instanceof BranchEntity || mob instanceof ForgeSpawnEntity
                    || NewbornSummons.isBoundAlly(mob) || mob.isAlliedTo(player)
                    || mob.getPersistentData().getLong(AID_UNTIL) > now) continue;
            closest = mob;
            best = distance;
        }
        if (closest != null && DreamerCombat.acquireTeleportBudget(level)
                && DreamerCombat.blinkAround(level, closest, player, 3)) {
            assignAlly(closest, player, now + RECRUITMENT_DURATION_TICKS);
        }
    }

    private static boolean isRecruitable(Mob mob) {
        return mob instanceof net.minecraft.world.entity.monster.Enemy
                && !(mob instanceof OriginEntity)
                && !(mob instanceof GrievewraithEntity)
                && SpdPrey.isSpdEntity(mob) && mob.isAlive() && !mob.isRemoved()
                && !mob.isNoAi() && !mob.isPassenger() && !mob.isVehicle();
    }

    private static void assignAlly(Mob ally, Player player, long until) {
        ally.getPersistentData().putUUID(AID_TARGET, player.getUUID());
        ally.getPersistentData().putLong(AID_UNTIL, until);
        installGoal(ally);
        ally.setTarget(player);
    }

    private static void installGoal(Mob ally) {
        if (INSTALLED_GOALS.putIfAbsent(ally, Boolean.TRUE) == null) ally.goalSelector.addGoal(0, new AssistanceGoal(ally));
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob && isRecruitable(mob)
                && mob.getPersistentData().hasUUID(AID_TARGET)) installGoal(mob);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        clearCooldown(event.getEntity());
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        clearCooldown(event.getEntity());
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onPlayerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        clearCooldown(event.getEntity());
    }

    private static void clearCooldown(Player player) {
        player.getPersistentData().remove(PLAYER_COOLDOWN);
    }

    public static boolean isAssignedTo(Mob ally, Player player) {
        return !ally.isAlliedTo(player) && ally.getPersistentData().hasUUID(AID_TARGET)
                && ally.getPersistentData().getUUID(AID_TARGET).equals(player.getUUID())
                && ally.getPersistentData().getLong(AID_UNTIL) > ally.level().getGameTime();
    }

    private static final class AssistanceGoal extends Goal {
        private final Mob ally;
        private Player player;
        private int pathCooldown;
        private int attackCooldown;
        AssistanceGoal(Mob ally) {
            this.ally = ally;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }
        @Override public boolean canUse() {
            if (!ally.getPersistentData().hasUUID(AID_TARGET)) return false;
            UUID id = ally.getPersistentData().getUUID(AID_TARGET);
            player = ally.level().getPlayerByUUID(id);
            if (!DreamerCombat.isAttackable(player, ally.level()) || !isAssignedTo(ally, player)) {
                ally.getPersistentData().remove(AID_TARGET);
                ally.getPersistentData().remove(AID_UNTIL);
                return false;
            }
            ally.setTarget(player);
            return true;
        }
        @Override public boolean canContinueToUse() {
            return DreamerCombat.isAttackable(player, ally.level()) && isAssignedTo(ally, player);
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { ally.setAggressive(true); pathCooldown = 0; attackCooldown = 0; }
        @Override public void tick() {
            if (!DreamerCombat.isAttackable(player, ally.level())) return;
            ally.setTarget(player);
            ally.getLookControl().setLookAt(player, 30, 30);
            if (--pathCooldown <= 0) {
                pathCooldown = 10;
                ally.getNavigation().moveTo(player, 1.35D);
            }
            if (attackCooldown > 0) attackCooldown--;
            if (attackCooldown <= 0 && ally.isWithinMeleeAttackRange(player) && ally.getSensing().hasLineOfSight(player)) {
                ally.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                ally.doHurtTarget(player);
                attackCooldown = 20;
            }
        }
        @Override public void stop() {
            ally.setAggressive(false);
            ally.getNavigation().stop();
            if (ally.getTarget() == player) ally.setTarget(null);
            ally.getPersistentData().remove(AID_TARGET);
            ally.getPersistentData().remove(AID_UNTIL);
            player = null;
        }
    }
}
