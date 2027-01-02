package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.StrangeMosquitoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class StrangeMosquitoRenderer extends GeoEntityRenderer<StrangeMosquitoEntity> {
    public StrangeMosquitoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        withScale(.45F);
        shadowRadius = 0.15F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void applyRotations(StrangeMosquitoEntity mosquito, PoseStack pose, float age, float yaw,
                                  float partialTick, float scale) {
        Direction face = mosquito.restingFace();
        if (face.getAxis().isHorizontal() && mosquito.isAlive()) {
            // Move the feet to the wall, then rotate the local up axis along the face normal.
            pose.translate(-face.getStepX() * .31, .325, -face.getStepZ() * .31);
            pose.mulPose(Axis.YP.rotationDegrees(-face.toYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(90));
        } else {
            super.applyRotations(mosquito, pose, age, yaw, partialTick, scale);
        }
    }

    private static final class Model extends GeoModel<StrangeMosquitoEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "geo/violet_stinger.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/entity/violet_stinger.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "animations/violet_stinger.animation.json");

        @Override
        public ResourceLocation getModelResource(StrangeMosquitoEntity mosquito) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(StrangeMosquitoEntity mosquito) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(StrangeMosquitoEntity mosquito) {
            return ANIMATION;
        }
    }
}
