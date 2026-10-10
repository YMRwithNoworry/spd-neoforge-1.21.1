package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.DreamInterferenceEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** 血红与电视故障横条独立叠加，不抢占其他效果使用的原版后处理链。 */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class DreamInterferenceClient {
    private static float strength;
    private static float displayedStrength;
    private static int ticksSinceHit;
    private static int clock;
    private static ClientLevel lastLevel;
    private static LocalPlayer lastPlayer;
    private DreamInterferenceClient() {}

    public static void onHit(int strikes) {
        Minecraft minecraft = Minecraft.getInstance();
        lastLevel = minecraft.level;
        lastPlayer = minecraft.player;
        strength = Mth.clamp(strikes, 0, DreamInterferenceEvents.MAX_STRIKES) / (float) DreamInterferenceEvents.MAX_STRIKES;
        ticksSinceHit = 0;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !minecraft.player.isAlive()
                || minecraft.level != lastLevel || minecraft.player != lastPlayer) {
            strength = 0;
            displayedStrength = 0;
            lastLevel = minecraft.level;
            lastPlayer = minecraft.player;
            return;
        }
        clock++;
        if (++ticksSinceHit > DreamInterferenceEvents.HOLD_TICKS) {
            strength = Math.max(0, strength - 1.0F / (DreamInterferenceEvents.MAX_STRIKES * DreamInterferenceEvents.FADE_TICKS_PER_STRIKE));
        }
        displayedStrength = Mth.lerp(0.2F, displayedStrength, strength);
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        if (displayedStrength < 0.002F) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.player.isAlive()) return;
        renderInterference(event.getGuiGraphics(), minecraft.getWindow().getGuiScaledWidth(),
                minecraft.getWindow().getGuiScaledHeight(), displayedStrength, clock);
    }

    /** 有界的矩形绘制：无纹理下载、无每帧全屏像素遍历。 */
    public static void renderInterference(GuiGraphics graphics, int width, int height, float intensity, int frame) {
        float strength = Mth.clamp(intensity, 0, 1);
        if (strength <= 0) return;
        int tintAlpha = (int) (strength * 132);
        graphics.fill(0, 0, width, height, (tintAlpha << 24) | 0xAA000F);
        int edge = Math.max(12, height / 7);
        int edgeAlpha = (int) (strength * 196);
        graphics.fillGradient(0, 0, width, edge, (edgeAlpha << 24) | 0x72000C, 0x0072000C);
        graphics.fillGradient(0, height - edge, width, height, 0x0072000C, (edgeAlpha << 24) | 0x72000C);
        // 固定数量的移动条带，受击越多，越宽、越明显；不做整屏频闪。
        int bands = 3 + (int) (strength * 10);
        for (int index = 0; index < bands; index++) {
            int seed = noise(index * 117 + frame / 2 * 43);
            int y = Math.floorMod(seed, Math.max(1, height));
            int bandHeight = 1 + Math.floorMod(seed >>> 5, 2 + (int) (strength * 8));
            int alpha = (int) (strength * (28 + Math.floorMod(seed >>> 11, 78)));
            graphics.fill(0, y, width, Math.min(height, y + bandHeight), (alpha << 24) | (index % 3 == 0 ? 0xE57D85 : 0x12080B));
            int x = Math.floorMod(seed >>> 3, Math.max(1, width));
            int length = Math.max(8, width / 4);
            graphics.fill(x, y, Math.min(width, x + length), Math.min(height, y + 1), ((alpha + 25) << 24) | 0xE2CBCB);
        }
        int scanAlpha = (int) (strength * 18);
        for (int y = frame % 4; y < height; y += Math.max(4, height / 80)) {
            graphics.fill(0, y, width, y + 1, (scanAlpha << 24) | 0x050005);
        }
    }

    private static int noise(int seed) {
        seed ^= seed >>> 16;
        seed *= 0x45D9F3B;
        seed ^= seed >>> 16;
        return seed;
    }
}
