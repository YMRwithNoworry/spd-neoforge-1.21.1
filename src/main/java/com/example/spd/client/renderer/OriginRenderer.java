package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.OriginEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class OriginRenderer extends GeoEntityRenderer<OriginEntity> {
    public OriginRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.55F;
    }

    private static final class Model extends GeoModel<OriginEntity> {
        private static final ResourceLocation GEOMETRY =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/shadow_wing_serpent.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/shadow_wing_serpent.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/shadow_wing_serpent.animation.json");

        @Override
        public ResourceLocation getModelResource(OriginEntity origin) {
            return GEOMETRY;
        }

        @Override
        public ResourceLocation getTextureResource(OriginEntity origin) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(OriginEntity origin) {
            return ANIMATION;
        }

        @Override
        public void setCustomAnimations(OriginEntity origin, long instanceId, AnimationState<OriginEntity> state) {
            if (origin.isLashing()) return; // The supplied keyframes own the entire strike pose.
            getBone("root").ifPresent(bone -> bone.setRotX(-origin.getXRot() * Mth.DEG_TO_RAD));
            if (origin.isVehicle()) {
                // The rest pose points the tail back; rotate it down and follow the same spring as the rider.
                Vec3 local = origin.tailOffset().yRot((origin.yBodyRot - 180.0F) * Mth.DEG_TO_RAD);
                getBone("tail_base").ifPresent(bone -> {
                    bone.setRotX(1.53F - (float) local.z * 0.4F);
                    bone.setRotY(0.0F);
                    bone.setRotZ(0.21F + (float) local.x * 0.4F);
                });
            }
        }
    }
}
