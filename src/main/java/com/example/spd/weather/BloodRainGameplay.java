package com.example.spd.weather;

import com.example.spd.Spd;
import com.example.spd.entity.BloodHandEntity;
import com.example.spd.entity.ai.SpdPrey;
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
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 血雨的服务端玩法。 */
public final class BloodRainGameplay {
    private static final int HAND_CHECK_INTERVAL = 20;
    private static final int HAND_COOLDOWN = 80;
    private static final float HAND_CHANCE = 0.10F;
    private static final Map<UUID, Integer> HAND_COOLDOWNS = new HashMap<>();
    private BloodRainGameplay() {}

    public static void tick(MinecraftServer server) {
        enforceWorship(server);
        if (server.overworld().getGameTime() % HAND_CHECK_INTERVAL == 0L) tickHands(server);
    }

    public static void enforceWorship(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && SpdPrey.isSpdEntity(mob)) {
                    mob.addEffect(new MobEffectInstance(Spd.WORSHIP.get(), 40, 0, false, true, true));
                    mob.setTarget(null);
                    mob.getNavigation().stop();
                    mob.setNoAi(true);
                    mob.setDeltaMovement(0.0D, mob.getDeltaMovement().y, 0.0D);
                }
            }
        }
    }

    public static void clearWorship(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && SpdPrey.isSpdEntity(mob)) {
                    mob.removeEffect(Spd.WORSHIP.get());
                    mob.setNoAi(false);
                }
            }
        }
        HAND_COOLDOWNS.clear();
    }

    public static void reflectPlayerAttack(LivingEntity victim, Entity attacker, float amount) {
        if (!(attacker instanceof Player player) || !SpdPrey.isSpdEntity(victim)
                || amount <= 0.0F || !SpdBloodRain.isActive() || player.level().isClientSide) return;
        player.hurt(player.damageSources().thorns(victim), amount * 0.30F);
    }

    private static void tickHands(MinecraftServer server) {
        HAND_COOLDOWNS.replaceAll((uuid, ticks) -> ticks - HAND_CHECK_INTERVAL);
        HAND_COOLDOWNS.values().removeIf(ticks -> ticks <= 0);
        ServerLevel level = server.overworld();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != level || !player.onGround() || player.isSpectator()
                    || player.isInWaterOrBubble() || player.isInLava()
                    || player.getDeltaMovement().horizontalDistanceSqr() < 0.0004D
                    || !level.canSeeSky(player.blockPosition().above())) continue;
            if (!HAND_COOLDOWNS.containsKey(player.getUUID())
                    && level.random.nextFloat() < HAND_CHANCE
                    && level.getEntitiesOfClass(BloodHandEntity.class, player.getBoundingBox().inflate(1.5D),
                    hand -> hand.isAlive()).isEmpty()) {
                level.addFreshEntity(new BloodHandEntity(Spd.BLOOD_HAND.get(), level, player,
                        player.blockPosition().below()));
                HAND_COOLDOWNS.put(player.getUUID(), HAND_COOLDOWN);
            }
        }
    }
}
