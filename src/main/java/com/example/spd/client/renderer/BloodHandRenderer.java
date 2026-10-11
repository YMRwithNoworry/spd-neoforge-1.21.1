package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.BloodHandEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public final class BloodHandRenderer extends EntityRenderer<BloodHandEntity> {
    private final BlockRenderDispatcher blockRenderer;
    public BloodHandRenderer(EntityRendererProvider.Context context) {
        super(context);
        blockRenderer = context.getBlockRenderDispatcher();
        shadowRadius = 0.25F;
    }
    @Override public ResourceLocation getTextureLocation(BloodHandEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
    @Override public void render(BloodHandEntity entity, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        float progress = entity.riseProgress(partialTick);
        if (progress <= 0.01F) return;
        pose.pushPose();
        pose.scale(1.0F, progress, 1.0F);
        blob(pose, buffers, light, 0.58F, 0.34F, 0.58F, 0.0F, 0.03F, 0.0F);
        float[] fingers = {-0.22F, -0.11F, 0.0F, 0.11F, 0.22F};
        for (int i = 0; i < fingers.length; i++) {
            blob(pose, buffers, light, 0.105F, 0.52F + (i % 2) * 0.09F, 0.13F,
                    fingers[i], 0.31F, (i - 2) * 0.035F);
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }
    private void blob(PoseStack pose, MultiBufferSource buffers, int light, float width, float height,
                      float depth, float x, float y, float z) {
        pose.pushPose();
        pose.translate(x - width / 2.0F, y, z - depth / 2.0F);
        pose.scale(width, height, depth);
        blockRenderer.renderSingleBlock(Spd.GRUDGE_STIGMA.get().defaultBlockState(), pose, buffers,
                light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
