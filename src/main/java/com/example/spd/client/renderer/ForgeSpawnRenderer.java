package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgeSpawnEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class ForgeSpawnRenderer extends GeoEntityRenderer<ForgeSpawnEntity> {
    public ForgeSpawnRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .4F;
    }

    private static final class Model extends GeoModel<ForgeSpawnEntity> {
        private static final ResourceLocation GEOMETRY =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/grudge_remains_crawler.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/grudge_remains_crawler.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/grudge_remains_crawler.animation.json");

        @Override
        public ResourceLocation getModelResource(ForgeSpawnEntity spawn) {
            return GEOMETRY;
        }

        @Override
        public ResourceLocation getTextureResource(ForgeSpawnEntity spawn) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(ForgeSpawnEntity spawn) {
            return ANIMATION;
        }
    }
}
