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

/** 用怨渍方块的黑红材质组合成一只从地里伸出的液态血手。 */
public final class BloodHandRenderer extends EntityRenderer<BloodHandEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public BloodHandRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.25F;
    }

    @Override
    public ResourceLocation getTextureLocation(BloodHandEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(BloodHandEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float progress = entity.riseProgress(partialTick);
        if (progress <= 0.01F) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(1.0F, progress, 1.0F);
        renderBlob(poseStack, bufferSource, packedLight, 0.58F, 0.34F, 0.58F, 0.0F, 0.03F, 0.0F);
        float[] fingers = {-0.22F, -0.11F, 0.0F, 0.11F, 0.22F};
        for (int i = 0; i < fingers.length; i++) {
            float lean = (i - 2) * 0.035F;
            renderBlob(poseStack, bufferSource, packedLight,
                    0.105F, 0.52F + (i % 2) * 0.09F, 0.13F,
                    fingers[i], 0.31F, lean);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void renderBlob(PoseStack poseStack, MultiBufferSource bufferSource, int light,
                            float width, float height, float depth, float x, float y, float z) {
        poseStack.pushPose();
        poseStack.translate(x - width / 2.0F, y, z - depth / 2.0F);
        poseStack.scale(width, height, depth);
        blockRenderer.renderSingleBlock(
                Spd.GRUDGE_STIGMA.get().defaultBlockState(), poseStack, bufferSource,
                light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
