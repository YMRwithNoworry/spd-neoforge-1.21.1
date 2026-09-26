package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.CrimsonRipperEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 赤臂裂口者的 GeckoLib 模型，指向用户提供的骨骼、动画与占位贴图。
 */
public final class CrimsonRipperModel extends GeoModel<CrimsonRipperEntity> {

    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/crimson_ripper.geo.json");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/crimson_ripper.animation.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/crimson_ripper.png");

    @Override
    public ResourceLocation getModelResource(CrimsonRipperEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(CrimsonRipperEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(CrimsonRipperEntity animatable) {
        return ANIMATION;
    }
}
