package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.MoldHuskEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class MoldHuskModel extends GeoModel<MoldHuskEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(
            Spd.MOD_ID,
            "geo/mold_husk.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            Spd.MOD_ID,
            "textures/entity/mold_husk.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(
            Spd.MOD_ID,
            "animations/mold_husk.animation.json");

    @Override
    public ResourceLocation getModelResource(MoldHuskEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(MoldHuskEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(MoldHuskEntity animatable) {
        return ANIMATION;
    }
}
