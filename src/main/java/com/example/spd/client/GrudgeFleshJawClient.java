package com.example.spd.client;

import com.example.spd.Spd;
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
    private static boolean effectActive;

    private GrudgeFleshJawClient() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean standingOnJaw = player != null
                && minecraft.level != null
                && minecraft.level.getBlockState(player.getOnPos()).is(Spd.GRUDGE_FLESH_JAW.get());

        if (standingOnJaw && !effectActive) {
            minecraft.gameRenderer.loadEffect(POST_EFFECT);
            effectActive = true;
        } else if (!standingOnJaw && effectActive) {
            minecraft.gameRenderer.shutdownEffect();
            effectActive = false;
        }
    }
}
