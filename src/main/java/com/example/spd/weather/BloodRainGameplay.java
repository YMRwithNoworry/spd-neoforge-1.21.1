package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.entity.BloodHandEntity;
import com.example.spd.entity.ai.SpdPrey;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** 血雨的服务端玩法：膜拜冻结、湿地血手和玩家攻击反伤。 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class BloodRainGameplay {
    private static final int WORSHIP_REFRESH_INTERVAL_TICKS = 20;
    private static final int WORSHIP_EFFECT_DURATION_TICKS = 40;
    private static final int HAND_CHECK_INTERVAL = 20;
    private static final int HAND_COOLDOWN = 80;
    private static final float HAND_CHANCE = 0.10F;
    private static final Map<UUID, Integer> HAND_COOLDOWNS = new HashMap<>();
    private static final Set<Mob> WORSHIP_MOBS = Collections.newSetFromMap(new WeakHashMap<>());

    private BloodRainGameplay() {
    }

    public static void tick(MinecraftServer server) {
        if (server.overworld() == null) {
            return;
        }
        if (server.getTickCount() % WORSHIP_REFRESH_INTERVAL_TICKS == 0) {
            refreshTrackedWorship();
        }
        if (server.overworld().getGameTime() % HAND_CHECK_INTERVAL == 0L) {
            tickHands(server);
        }
    }

    /** 扫描一次以初始化；后续维护只访问已登记的模组怪。 */
    public static void enforceWorship(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && SpdPrey.isSpdEntity(mob)) {
                    WORSHIP_MOBS.add(mob);
                    maintainWorship(mob);
                }
            }
        }
    }

    private static void refreshTrackedWorship() {
        Iterator<Mob> iterator = WORSHIP_MOBS.iterator();
        while (iterator.hasNext()) {
            Mob mob = iterator.next();
            if (mob.isRemoved()) {
                iterator.remove();
                continue;
            }
            maintainWorship(mob);
        }
    }

    private static void maintainWorship(Mob mob) {
        MobEffectInstance effect = mob.getEffect(Spd.WORSHIP);
        if (effect == null || effect.getDuration() <= WORSHIP_REFRESH_INTERVAL_TICKS + 1) {
            mob.addEffect(new MobEffectInstance(
                    Spd.WORSHIP, WORSHIP_EFFECT_DURATION_TICKS, 0, false, true, true));
        }
        if (!mob.isNoAi()) {
            mob.setNoAi(true);
        }
        if (mob.getTarget() != null) {
            mob.setTarget(null);
        }
        if (!mob.getNavigation().isDone()) {
            mob.getNavigation().stop();
        }
        if (mob.getDeltaMovement().x != 0.0D || mob.getDeltaMovement().z != 0.0D) {
            mob.setDeltaMovement(0.0D, mob.getDeltaMovement().y, 0.0D);
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!SpdBloodRain.isActive()
                || event.getLevel().isClientSide()
                || !(event.getEntity() instanceof Mob mob)
                || !SpdPrey.isSpdEntity(mob)) {
            return;
        }
        WORSHIP_MOBS.add(mob);
        maintainWorship(mob);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        clearWorship(event.getServer());
    }

    /** 停雨时恢复实体原有的正常行动，并清掉天气效果。 */
    public static void clearWorship(MinecraftServer server) {
        for (Mob mob : WORSHIP_MOBS) {
            if (mob.isRemoved()) {
                continue;
            }
            mob.removeEffect(Spd.WORSHIP);
            if (mob.isNoAi()) {
                mob.setNoAi(false);
            }
        }
        WORSHIP_MOBS.clear();
        HAND_COOLDOWNS.clear();
    }

    /** 玩家对 SPD 生物造成伤害时反射伤害的 30%。 */
    public static void reflectPlayerAttack(LivingEntity victim, Entity attacker, float amount) {
        if (!(attacker instanceof Player player) || !SpdPrey.isSpdEntity(victim)
                || amount <= 0.0F || !SpdBloodRain.isActive() || player.level().isClientSide) {
            return;
        }
        player.hurt(player.damageSources().thorns(victim), amount * 0.30F);
    }

    private static void tickHands(MinecraftServer server) {
        HAND_COOLDOWNS.replaceAll((uuid, ticks) -> ticks - HAND_CHECK_INTERVAL);
        HAND_COOLDOWNS.values().removeIf(ticks -> ticks <= 0);
        ServerLevel level = server.overworld();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != level || !isWalkingOnWetSurface(level, player)) {
                continue;
            }
            if (HAND_COOLDOWNS.containsKey(player.getUUID()) || hasNearbyHand(level, player)) {
                continue;
            }
            if (level.random.nextFloat() >= HAND_CHANCE) {
                continue;
            }
            BlockPos ground = player.blockPosition().below();
            BloodHandEntity hand = new BloodHandEntity(Spd.BLOOD_HAND.get(), level, player, ground);
            level.addFreshEntity(hand);
            HAND_COOLDOWNS.put(player.getUUID(), HAND_COOLDOWN);
        }
    }

    private static boolean isWalkingOnWetSurface(ServerLevel level, ServerPlayer player) {
        if (!player.onGround() || player.isSpectator() || player.isInWaterOrBubble() || player.isInLava()) {
            return false;
        }
        VecMotion motion = new VecMotion(player.getDeltaMovement().x, player.getDeltaMovement().z);
        if (motion.horizontalSpeedSquared() < 0.0004D) {
            return false;
        }
        BlockPos feet = player.blockPosition();
        BlockState ground = level.getBlockState(feet.below());
        return !ground.isAir() && !ground.is(Blocks.LAVA) && level.canSeeSky(feet.above());
    }

    private static boolean hasNearbyHand(ServerLevel level, ServerPlayer player) {
        return !level.getEntitiesOfClass(BloodHandEntity.class,
                player.getBoundingBox().inflate(1.5D), hand -> hand.isAlive()).isEmpty();
    }

    private record VecMotion(double x, double z) {
        double horizontalSpeedSquared() {
            return x * x + z * z;
        }
    }
}
