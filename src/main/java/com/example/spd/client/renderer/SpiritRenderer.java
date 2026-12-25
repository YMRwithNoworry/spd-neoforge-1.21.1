package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.SpiritEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class SpiritRenderer extends GeoEntityRenderer<SpiritEntity> {
    public SpiritRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 0.15F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    private static final class Model extends GeoModel<SpiritEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "geo/spirit.geo.json");
        private static final ResourceLocation IDLE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/entity/spirit.png");
        private static final ResourceLocation AWAKE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/entity/spirit_awake.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "animations/spirit.animation.json");

        @Override
        public ResourceLocation getModelResource(SpiritEntity spirit) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SpiritEntity spirit) {
            return spirit.isWatching() ? AWAKE : IDLE;
        }

        @Override
        public ResourceLocation getAnimationResource(SpiritEntity spirit) {
            return ANIMATION;
        }
    }
}
