package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornCageEntity;
import com.example.spd.entity.NewbornEntity;
import com.example.spd.network.NewbornCageStruggle;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FXHelper;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class NewbornCageClient {
    private static final ResourceLocation WARNING = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_sigil");
    private static final ResourceLocation CAGE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "newborn_cage");
    private static final Map<NewbornCageEntity, ActiveEffect> EFFECTS = new IdentityHashMap<>();

    private NewbornCageClient() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        EFFECTS.entrySet().removeIf(entry -> {
            var cage = entry.getKey();
            if (cage.isRemoved() || cage.level() != level || cage.isActive() != entry.getValue().cage()) {
                entry.getValue().stop();
                return true;
            }
            return false;
        });
        if (level != null) {
            for (var entity : level.entitiesForRendering()) {
                if (entity instanceof NewbornCageEntity cage && !cage.isRemoved()) {
                    EFFECTS.computeIfAbsent(cage, NewbornCageClient::startEffect);
                } else if (entity instanceof NewbornEntity boss && boss.isAlive() && !boss.isCompanion()) {
                    NewbornCombatFx.update(boss);
                }
            }
        }
        NewbornCombatFx.finishTick();
    }

    private static ActiveEffect startEffect(NewbornCageEntity cage) {
        var id = cage.isActive() ? CAGE : WARNING;
        var fx = FXHelper.getFX(id);
        if (fx == null) {
            Spd.LOGGER.warn("Missing Photon2 effect {}", id);
            return new ActiveEffect(cage.isActive(), null);
        }
        var executor = new EntityEffectExecutor(fx, cage.level(), cage, EntityEffectExecutor.AutoRotate.NONE);
        executor.setAllowMulti(true);
        executor.start();
        return new ActiveEffect(cage.isActive(), executor);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            EFFECTS.values().forEach(ActiveEffect::stop);
            EFFECTS.clear();
            NewbornCombatFx.clear();
        }
    }

    @SubscribeEvent
    public static void mousePressed(InputEvent.MouseButton.Pre event) {
        var mc = Minecraft.getInstance();
        if (event.getAction() == InputConstants.PRESS && mc.options.keyAttack.matchesMouse(event.getButton())
                && sendPress(mc)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void keyPressed(InputEvent.Key event) {
        var mc = Minecraft.getInstance();
        if (event.getAction() == InputConstants.PRESS && mc.options.keyAttack.matches(event.getKey(), event.getScanCode())) {
            sendPress(mc);
        }
    }

    @SubscribeEvent
    public static void suppressAttack(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && captiveCage(Minecraft.getInstance()) != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    private static boolean sendPress(Minecraft mc) {
        var cage = mc.screen == null && mc.getOverlay() == null && mc.mouseHandler.isMouseGrabbed()
                ? captiveCage(mc) : null;
        if (cage == null) {
            return false;
        }
        PacketDistributor.sendToServer(new NewbornCageStruggle(cage.getId()));
        return true;
    }

    private static NewbornCageEntity captiveCage(Minecraft mc) {
        return mc.player == null ? null : NewbornCageEntity.findCaptiveCage(mc.player);
    }

    @SubscribeEvent
    public static void drawProgress(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        var cage = captiveCage(mc);
        if (cage == null || mc.options.hideGui) {
            return;
        }
        int progress = cage.escapeProgress(mc.player.getId());
        var gui = event.getGuiGraphics();
        int center = gui.guiWidth() / 2;
        int y = gui.guiHeight() / 2 + 21;
        var label = Component.translatable("hud.spd.newborn_cage", mc.options.keyAttack.getTranslatedKeyMessage(),
                progress, NewbornCageEntity.ESCAPE_PRESSES);
        int halfWidth = (mc.font.width(label) + 13) / 2;
        gui.fill(center - halfWidth, y - 3, center + halfWidth, y + 19, 0xD515060C);
        gui.drawCenteredString(mc.font, label, center, y, 0xFFF3D5D9);
        int x = center - 39;
        for (int i = 0; i < NewbornCageEntity.ESCAPE_PRESSES; i++, x += 8) {
            gui.fill(x, y + 12, x + 6, y + 15, i < progress ? 0xFFF05368 : 0xFF632332);
        }
    }

    private record ActiveEffect(boolean cage, EntityEffectExecutor executor) {
        void stop() {
            if (executor != null && executor.getRuntime() != null && executor.getRuntime().isValid()) {
                executor.getRuntime().destroy(true);
            }
        }
    }
}
