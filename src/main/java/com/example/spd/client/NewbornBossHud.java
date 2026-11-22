package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class NewbornBossHud {
    private static final ResourceLocation FRAME =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/gui/newborn_boss_frame.png");
    private static final int FRAME_WIDTH = 438;
    private static final int FRAME_HEIGHT = 110;
    private static final int MAX_HUD_WIDTH = 224;
    private static final int NAME_OFFSET = 9;
    private static final int ROW_GAP = 6;
    // Bounds of the transparent slot in the cropped frame.
    private static final int SLOT_LEFT = 69;
    private static final int SLOT_RIGHT = 401;
    private static final int SLOT_TOP = 49;
    private static final int SLOT_BOTTOM = 65;

    private NewbornBossHud() {
    }

    @SubscribeEvent
    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = event.getBossEvent();
        if (!(boss.getName().getContents() instanceof TranslatableContents name)
                || !name.getKey().equals(NewbornEntity.NAME_KEY)) {
            return;
        }

        var gui = event.getGuiGraphics();
        int width = Math.min(MAX_HUD_WIDTH, gui.guiWidth() - 12);
        if (width <= 0) {
            return;
        }
        int height = Math.round(width * (float) FRAME_HEIGHT / FRAME_WIDTH);
        int center = gui.guiWidth() / 2;
        int x = center - width / 2;
        int y = event.getY();
        int left = x + Math.round(width * (float) SLOT_LEFT / FRAME_WIDTH);
        int right = x + Math.round(width * (float) SLOT_RIGHT / FRAME_WIDTH);
        int top = y + Math.round(height * (float) SLOT_TOP / FRAME_HEIGHT);
        int bottom = y + Math.round(height * (float) SLOT_BOTTOM / FRAME_HEIGHT);
        int filled = Math.round((right - left) * Mth.clamp(boss.getProgress(), 0F, 1F));

        gui.fill(left, top, right, bottom, 0xFF17070E);
        if (filled > 0) {
            gui.fillGradient(left, top, left + filled, bottom, 0xFFE42D4C, 0xFF64091B);
            gui.fill(left, top, left + filled, top + 1, 0xFFF87081);
        }

        RenderSystem.enableBlend();
        gui.blit(FRAME, x, y, width, height, 0, 0, FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH, FRAME_HEIGHT);
        RenderSystem.disableBlend();
        gui.drawCenteredString(Minecraft.getInstance().font, boss.getName(), center, y - NAME_OFFSET, 0xFFFFDCE2);
        event.setIncrement(height + NAME_OFFSET + ROW_GAP);
        event.setCanceled(true);
    }
}
