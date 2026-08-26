package com.example.spd.client.renderer;

import com.example.spd.client.model.AbyssalDrownedModel;
import com.example.spd.entity.AbyssalDrownedEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class AbyssalDrownedRenderer extends GeoEntityRenderer<AbyssalDrownedEntity> {
    public AbyssalDrownedRenderer(EntityRendererProvider.Context context) {
        super(context, new AbyssalDrownedModel());
        this.shadowRadius = 0.5F;
    }

    @Override
    public void preRender(
            PoseStack poseStack,
            AbyssalDrownedEntity animatable,
            BakedGeoModel model,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            int colour) {
        super.preRender(
                poseStack,
                animatable,
                model,
                bufferSource,
                buffer,
                isReRender,
                partialTick,
                packedLight,
                packedOverlay,
                colour);
        if (!isReRender) {
            // The exported drowned geometry is one block behind its entity origin.
            poseStack.translate(0.0D, 0.0D, 1.0D);
        }
    }
}
