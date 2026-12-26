package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.BranchEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class BranchRenderer extends GeoEntityRenderer<BranchEntity> {
    public BranchRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 1.4F;
    }

    private static final class Model extends GeoModel<BranchEntity> {
        private static final ResourceLocation GEOMETRY =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/branch.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/branch.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/branch.animation.json");

        @Override
        public ResourceLocation getModelResource(BranchEntity branch) {
            return GEOMETRY;
        }

        @Override
        public ResourceLocation getTextureResource(BranchEntity branch) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(BranchEntity branch) {
            return ANIMATION;
        }
    }
}
