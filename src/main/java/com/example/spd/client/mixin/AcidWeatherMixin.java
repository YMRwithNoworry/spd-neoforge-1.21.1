package com.example.spd.client.mixin;

import com.example.spd.client.weather.RainWeatherClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class AcidWeatherMixin {
    @Inject(method = {"renderClouds", "renderSnowAndRain", "tickRain"}, at = @At("HEAD"), cancellable = true)
    private void spd$replaceWeather(CallbackInfo callback) {
        if (RainWeatherClient.active(Minecraft.getInstance())) callback.cancel();
    }
}
