package com.example.spd.client.renderer;

import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import com.example.spd.client.model.DarkErosionReactionVesselModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class DarkErosionReactionVesselRenderer
        extends GeoBlockRenderer<DarkErosionReactionVesselBlockEntity> {
    public DarkErosionReactionVesselRenderer(BlockEntityRendererProvider.Context context) {
        super(new DarkErosionReactionVesselModel());
    }

    @Override
    public RenderType getRenderType(
            DarkErosionReactionVesselBlockEntity animatable,
            ResourceLocation texture,
            MultiBufferSource bufferSource,
            float partialTick) {
        return RenderType.entityTranslucent(texture);
    }
}
