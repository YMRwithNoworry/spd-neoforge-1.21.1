package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.block.entity.GeneratorBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class GeneratorRenderer extends GeoBlockRenderer<GeneratorBlockEntity> {
    public GeneratorRenderer() {
        super(new Model());
    }

    private static final class Model extends GeoModel<GeneratorBlockEntity> {
        @Override
        public ResourceLocation getModelResource(GeneratorBlockEntity generator) {
            return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/generator.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(GeneratorBlockEntity generator) {
            return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/block/generator.png");
        }

        @Override
        public ResourceLocation getAnimationResource(GeneratorBlockEntity generator) {
            return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/generator.animation.json");
        }
    }
}
