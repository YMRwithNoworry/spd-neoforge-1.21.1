package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.bunker.BunkerLift;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class BunkerTransit {
    private static ResourceKey<Level> lastLevel;

    @SubscribeEvent
    public static void rememberLevel(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof ReceivingLevelScreen)) lastLevel = mc.level == null ? null : mc.level.dimension();
    }

    @SubscribeEvent
    public static void drawLift(ScreenEvent.Render.Pre event) {
        var mc = Minecraft.getInstance();
        if (!(event.getScreen() instanceof ReceivingLevelScreen) || mc.level == null) return;
        if (lastLevel != BunkerLift.DIMENSION && mc.level.dimension() != BunkerLift.DIMENSION) return;
        event.setCanceled(true);
        var graphics = event.getGuiGraphics();
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2;
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xFF0F1416);
        graphics.fill(x - 2, 0, x + 2, graphics.guiHeight(), 0xFF050709);
        graphics.fill(x - 30, y - 8, x + 30, y + 8, 0xFF050709);
        int step = (int) (System.currentTimeMillis() / 180 % 5);
        for (int i = 0; i < 5; i++) {
            int left = x - 23 + i * 10;
            graphics.fill(left, y - 3, left + 6, y + 3, i == step ? 0xFFFFB43D : 0xFF614120);
        }
    }
}
