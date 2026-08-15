package com.example.spd.client.renderer;

import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import com.example.spd.client.model.DarkErosionReactionVesselModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class DarkErosionReactionVesselRenderer
        extends GeoBlockRenderer<DarkErosionReactionVesselBlockEntity> {
    public DarkErosionReactionVesselRenderer(BlockEntityRendererProvider.Context context) {
        super(new DarkErosionReactionVesselModel());
    }

    @Override
    public void render(
            DarkErosionReactionVesselBlockEntity animatable,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        if (animatable.getLevel() != null) {
            BlockPos vesselPos = animatable.getBlockPos();
            packedLight = brightestLight(animatable.getLevel(), vesselPos, packedLight);
        }
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public RenderType getRenderType(
            DarkErosionReactionVesselBlockEntity animatable,
            ResourceLocation texture,
            MultiBufferSource bufferSource,
            float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    private static int brightestLight(
            BlockAndTintGetter level, BlockPos vesselPos, int packedLight) {
        int brightestSky = LightTexture.sky(packedLight);
        int brightestBlock = LightTexture.block(packedLight);
        for (Direction direction : Direction.values()) {
            int neighborLight = LevelRenderer.getLightColor(level, vesselPos.relative(direction));
            brightestSky = Math.max(brightestSky, LightTexture.sky(neighborLight));
            brightestBlock = Math.max(brightestBlock, LightTexture.block(neighborLight));
        }
        return brightestSky << 20 | brightestBlock << 4;
    }
}
