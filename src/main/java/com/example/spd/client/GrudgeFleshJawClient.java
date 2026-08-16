package com.example.spd.client;

import com.example.spd.Spd;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class GrudgeFleshJawClient {
    private static final ResourceLocation POST_EFFECT = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "shaders/post/grudge_flesh_jaw.json");
    private static final ResourceLocation THIRST_POST_EFFECT = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "shaders/post/thirst.json");
    private static ResourceLocation activeEffect;

    private GrudgeFleshJawClient() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean standingOnJaw = player != null
                && minecraft.level != null
                && minecraft.level.getBlockState(player.getOnPos()).is(Spd.GRUDGE_FLESH_JAW.get());
        ResourceLocation desiredEffect = player != null
                && minecraft.level != null
                && player.hasEffect(Spd.THIRST)
                ? THIRST_POST_EFFECT
                : standingOnJaw ? POST_EFFECT : null;

        if (!Objects.equals(desiredEffect, activeEffect)) {
            if (activeEffect != null) {
                minecraft.gameRenderer.shutdownEffect();
            }
            if (desiredEffect != null) {
                minecraft.gameRenderer.loadEffect(desiredEffect);
            }
            activeEffect = desiredEffect;
        }
    }
}
