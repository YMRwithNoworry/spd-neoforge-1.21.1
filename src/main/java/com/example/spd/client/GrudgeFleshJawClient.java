package com.example.spd.client;

import com.example.spd.Spd;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, value = Dist.CLIENT)
public final class GrudgeFleshJawClient {
    private static final ResourceLocation POST_EFFECT = new ResourceLocation(
            Spd.MOD_ID,
            "shaders/post/grudge_flesh_jaw.json");
    private static final ResourceLocation THIRST_POST_EFFECT = new ResourceLocation(
            Spd.MOD_ID,
            "shaders/post/thirst.json");
    private static final ResourceLocation DROWNING_GRUDGE_POST_EFFECT = new ResourceLocation(
            Spd.MOD_ID,
            "shaders/post/drowning_grudge.json");
    private static final ResourceLocation GRUDGE_GAZE_POST_EFFECT = new ResourceLocation(
            Spd.MOD_ID,
            "shaders/post/grudge_gaze.json");
    private static ResourceLocation activeEffect;

    private GrudgeFleshJawClient() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean standingOnJaw = player != null
                && minecraft.level != null
                && minecraft.level.getBlockState(player.getOnPos()).is(Spd.GRUDGE_FLESH_JAW.get());
        // 后处理优先级：干渴 > 溺怨满级 > 怨念侵蚀 > 噬怨肉颚。
        ResourceLocation desiredEffect = player == null || minecraft.level == null
                ? null
                : player.hasEffect(Spd.THIRST.get())
                        ? THIRST_POST_EFFECT
                        : hasMaxDrowningGrudge(player)
                                ? DROWNING_GRUDGE_POST_EFFECT
                                : player.hasEffect(Spd.GRUDGE_GAZE.get())
                                        ? GRUDGE_GAZE_POST_EFFECT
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

    /** 只有溺怨满级才会出现幻觉画面。 */
    private static boolean hasMaxDrowningGrudge(LocalPlayer player) {
        var effect = player.getEffect(Spd.DROWNING_GRUDGE.get());
        return effect != null && effect.getAmplifier() >= com.example.spd.effect.DrowningGrudgeEffect.MAX_AMPLIFIER;
    }
}
