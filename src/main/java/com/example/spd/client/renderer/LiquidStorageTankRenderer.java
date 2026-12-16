package com.example.spd.client.renderer;

import com.example.spd.block.LiquidStorageTankBlock;
import com.example.spd.block.entity.LiquidStorageTankBlockEntity;
import com.example.spd.client.model.LiquidStorageTankModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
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
        if (animatable.getLevel() != null) {
            packedLight = brightestLight(animatable.getLevel(), animatable.getBlockPos(), packedLight);
        }
        poseStack.pushPose();
        // The supplied geo is centered around its origin, so lift it half a block above the block base.
        poseStack.translate(0.0, 0.5, 0.0);
        poseStack.scale(
                LiquidStorageTankBlock.MODEL_SCALE,
                LiquidStorageTankBlock.MODEL_SCALE,
                LiquidStorageTankBlock.MODEL_SCALE);
        try {
            super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        } finally {
            poseStack.popPose();
        }
    }

    @Override
    public RenderType getRenderType(
            LiquidStorageTankBlockEntity animatable,
            ResourceLocation texture,
            MultiBufferSource bufferSource,
            float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    private static int brightestLight(BlockAndTintGetter level, BlockPos pos, int packedLight) {
        int skyLight = LightTexture.sky(packedLight);
        int blockLight = LightTexture.block(packedLight);
        for (Direction direction : Direction.values()) {
            int neighborLight = LevelRenderer.getLightColor(level, pos.relative(direction));
            skyLight = Math.max(skyLight, LightTexture.sky(neighborLight));
            blockLight = Math.max(blockLight, LightTexture.block(neighborLight));
        }
        return skyLight << 20 | blockLight << 4;
    }
}
