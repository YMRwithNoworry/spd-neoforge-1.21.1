package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** 死干扰梦人保留原模型、动画及默认贴图。 */
public final class AwakenedGrievewraithModel extends GeoModel<AwakenedGrievewraithEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(
            Spd.MOD_ID,
            "geo/grievewraith.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            Spd.MOD_ID,
            "textures/entity/grievewraith.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(
            Spd.MOD_ID,
            "animations/grievewraith.animation.json");

    @Override
    public ResourceLocation getModelResource(AwakenedGrievewraithEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AwakenedGrievewraithEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AwakenedGrievewraithEntity animatable) {
        return ANIMATION;
    }
}
