package com.example.spd.entity;

import com.example.spd.Spd;
import com.example.spd.network.BloodRainPayloads;
import com.example.spd.network.DreamInterferencePayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.PacketDistributor;

/** 只有服务器确认真正受到梦人伤害后，才累积屏幕干扰。 */
@EventBusSubscriber(modid = Spd.MOD_ID)
public final class DreamInterferenceEvents {
    public static final int MAX_STRIKES = 8;
    public static final int HOLD_TICKS = 100;
    public static final int FADE_TICKS_PER_STRIKE = 40;
    private static final String STRIKES = "SpdDreamStrikes";
    private static final String LAST_HIT = "SpdDreamLastHit";
    private DreamInterferenceEvents() {}

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0
                || !(event.getSource().getEntity() instanceof GrievewraithEntity)) return;
        int strikes = recordHit(player.getPersistentData(), player.level().getGameTime());
        BloodRainPayloads.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new DreamInterferencePayload(strikes));
    }

    public static int recordHit(CompoundTag data, long now) {
        long elapsed = Math.max(0L, now - data.getLong(LAST_HIT) - HOLD_TICKS);
        int faded = (int) Math.min(MAX_STRIKES, elapsed / FADE_TICKS_PER_STRIKE);
        int strikes = Math.min(MAX_STRIKES, Math.max(0, data.getInt(STRIKES) - faded) + 1);
        data.putInt(STRIKES, strikes);
        data.putLong(LAST_HIT, now);
        return strikes;
    }

    private static void clear(Player player) {
        player.getPersistentData().remove(STRIKES);
        player.getPersistentData().remove(LAST_HIT);
        player.getPersistentData().remove("SpdDreamReinforceAt");
    }
    @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event.getEntity()); }
    @SubscribeEvent public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { clear(event.getEntity()); }
    @SubscribeEvent public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) { clear(event.getEntity()); }
}
