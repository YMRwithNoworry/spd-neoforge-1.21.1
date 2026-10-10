package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.GrievewraithEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** 死干扰梦人保留原模型、动画及默认贴图。 */
public final class GrievewraithModel extends GeoModel<GrievewraithEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(
            Spd.MOD_ID,
            "geo/grievewraith.geo.json");
    private static final ResourceLocation ANIMATION = new ResourceLocation(
            Spd.MOD_ID,
            "animations/grievewraith.animation.json");
    private static final ResourceLocation[] TEXTURES = {
            new ResourceLocation(Spd.MOD_ID, "textures/entity/grievewraith.png"),
            new ResourceLocation(Spd.MOD_ID, "textures/entity/grievewraith_drowned.png"),
            new ResourceLocation(Spd.MOD_ID, "textures/entity/grievewraith_ashen.png"),
            new ResourceLocation(Spd.MOD_ID, "textures/entity/grievewraith_vineridden.png"),
    };

    @Override
    public ResourceLocation getModelResource(GrievewraithEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GrievewraithEntity animatable) {
        return TEXTURES[0];
    }

    @Override
    public ResourceLocation getAnimationResource(GrievewraithEntity animatable) {
        return ANIMATION;
    }
}
