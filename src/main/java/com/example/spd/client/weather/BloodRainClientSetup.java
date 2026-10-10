package com.example.spd.client.weather;

import com.example.spd.Spd;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;

/**
 * 血雨的客户端装配点（client-only）。
 *
 * <p>只剩两件事：每 tick 推进状态与雨声、退出世界时把状态清空（避免把上一个世界的雨带进下一个）。
 * 原先那几条世界渲染与雾 / GUI 监听器随视觉一起移除了，见 {@link BloodRainClient} 的类注释。</p>
 */
@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BloodRainClientSetup {

    private BloodRainClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MinecraftForge.EVENT_BUS.addListener(BloodRainClientSetup::onClientTick);
            MinecraftForge.EVENT_BUS.addListener((LevelEvent.Unload unload) -> BloodRainClient.clear());
        });
        Spd.LOGGER.info("[spd-weather] 血雨客户端已就绪（世界里的视觉已按需求移除，只剩循环雨声）");
    }

    private static void onClientTick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        BloodRainClient.tick(minecraft);
    }
}
