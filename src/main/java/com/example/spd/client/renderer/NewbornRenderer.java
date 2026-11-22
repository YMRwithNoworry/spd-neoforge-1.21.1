package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.NewbornEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class NewbornRenderer extends GeoEntityRenderer<NewbornEntity> {
    public NewbornRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.4F;
    }

    private static final class Model extends GeoModel<NewbornEntity> {
        private static final ResourceLocation GEOMETRY =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/ghost_girl.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/ghost_girl.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/ghost_girl.animation.json");

        @Override
        public ResourceLocation getModelResource(NewbornEntity entity) {
            return GEOMETRY;
        }

        @Override
        public ResourceLocation getTextureResource(NewbornEntity entity) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(NewbornEntity entity) {
            return ANIMATION;
        }

        @Override
        public void setCustomAnimations(NewbornEntity entity, long instanceId, AnimationState<NewbornEntity> state) {
            super.setCustomAnimations(entity, instanceId, state);
            for (int i = 1; i <= 4; i++) {
                getBone("orbit_soul_" + i).ifPresent(bone -> bone.setHidden(!entity.isShowingSouls()));
            }
        }
    }
}
