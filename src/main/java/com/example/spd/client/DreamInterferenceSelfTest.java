package com.example.spd.client;

import com.example.spd.Spd;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** 开发参数 -PdreamSelfTest：渲染三个受击档位并保存实际帧缓冲截图。 */
@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class DreamInterferenceSelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("spd.dream.selfTest");
    private static int ticks;
    private static boolean opened;
    @SubscribeEvent public static void tick(ClientTickEvent event) {
        if (!ENABLED || event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (!opened && minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null) {
            opened = true;
            minecraft.setScreen(new Preview());
        }
        if (!opened) return;
        if (++ticks == 130) {
            Spd.LOGGER.info("[dream-visual-test] PASS rendered 1, 4 and 8 strike stages");
            minecraft.stop();
        }
    }
    private static final class Preview extends Screen {
        private int captured;
        Preview() { super(Component.literal("Dream interference preview")); }
        @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            // 高对比背景用于观察红色强度和横条；调用与实战相同的渲染函数。
            graphics.fillGradient(0, 0, width, height, 0xFF4575A4, 0xFFCDCEB1);
            graphics.fill(0, height / 2, width, height, 0xFF48603E);
            for (int x = 20; x < width; x += 60) graphics.fill(x, height / 3, x + 20, height * 3 / 4, 0xFF383B40);
            int stage = ticks < 60 ? 1 : ticks < 90 ? 4 : 8;
            graphics.drawString(font, "Interference strikes: " + stage + " / 8", 16, 16, 0xFFFFFF);
            DreamInterferenceClient.renderInterference(graphics, width, height, stage / 8.0F, ticks);
            int capture = ticks >= 100 ? 3 : ticks >= 70 ? 2 : ticks >= 40 ? 1 : 0;
            if (capture > captured) {
                captured = capture;
                Screenshot.grab(minecraft.gameDirectory, "dream-interference-" + stage + ".png", minecraft.getMainRenderTarget(),
                        message -> Spd.LOGGER.info("[dream-visual-test] {}", message.getString()));
            }
        }
    }
}
