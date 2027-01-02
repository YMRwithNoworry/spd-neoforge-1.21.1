package com.example.spd.client.mixin;

import com.example.spd.block.GeneratorCarry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class GeneratorHandsMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void spd$hideItems(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity,
                               float walk, float speed, float partial, float age, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof Player player && GeneratorCarry.carrying(player)) ci.cancel();
    }
}
