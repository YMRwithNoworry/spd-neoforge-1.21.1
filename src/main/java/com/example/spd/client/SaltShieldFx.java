package com.example.spd.client;

import com.example.spd.Spd;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class SaltShieldFx {
    private static final ResourceLocation SHIELD = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "salt_shield");
    private static final Map<Player, EntityEffectExecutor> ACTIVE = new IdentityHashMap<>();

    private SaltShieldFx() {}

    private static boolean active(Player player) {
        return player.isAlive() && !player.isSpectator() && player.hasData(Spd.SALT_SHIELD)
                && player.getData(Spd.SALT_SHIELD);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        ACTIVE.entrySet().removeIf(entry -> {
            var player = entry.getKey();
            var runtime = entry.getValue().getRuntime();
            if (runtime == null || !runtime.isValid()) return true;
            if (player.level() == level && active(player)) return false;
            runtime.root.setSelfVisible(false);
            runtime.destroy(true);
            return true;
        });
        if (level == null) return;
        for (var player : level.players()) {
            if (!active(player)) continue;
            var executor = ACTIVE.get(player);
            if (executor == null) {
                var fx = FXHelper.getFX(SHIELD);
                if (fx == null) return;
                executor = new EntityEffectExecutor(fx, level, player, EntityEffectExecutor.AutoRotate.NONE);
                executor.setAllowMulti(true);
                executor.setForcedDeath(true);
                ACTIVE.put(player, executor);
            }
            executor.setOffset(new Vector3f(0, player.getBbHeight() * .5F - player.getEyeHeight(), 0));
            if (executor.getRuntime() == null) executor.start();
        }
    }
}
