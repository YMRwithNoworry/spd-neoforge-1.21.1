package com.example.spd.client;

import com.example.spd.menu.ReactionVesselMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** 无额外 UI 库，保留双输入、四乘四输出与实时进度。 */
public final class ReactionVesselScreen extends AbstractContainerScreen<ReactionVesselMenu> {
    public ReactionVesselScreen(ReactionVesselMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 186;
        imageHeight = 198;
        inventoryLabelY = 102;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xFF171719);
        graphics.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF29272A);
        for (var slot : menu.slots) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF0C0C0F);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xFF454047);
        }
        graphics.fill(x + 43, y + 48, x + 93, y + 56, 0xFF101013);
        int width = Math.min(50, Math.max(0, menu.getProgress() * 50 / 200));
        graphics.fill(x + 43, y + 48, x + 43 + width, y + 56, 0xFF9C2738);
        if (menu.getFuelTime() > 0) graphics.fill(x + 36, y + 61, x + 40, y + 70, 0xFFFFAC51);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
