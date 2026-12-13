package com.example.spd.client.renderer;

import com.example.spd.client.model.LiquidStorageTankModel;
import com.example.spd.block.entity.LiquidStorageTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.MultiBufferSource;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class LiquidStorageTankRenderer extends GeoBlockRenderer<LiquidStorageTankBlockEntity> {
    public LiquidStorageTankRenderer(BlockEntityRendererProvider.Context context) {
        super(new LiquidStorageTankModel());
    }

    @Override
    public void render(
            LiquidStorageTankBlockEntity animatable,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
