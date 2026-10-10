package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.AbyssalDrownedEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class AbyssalDrownedModel extends GeoModel<AbyssalDrownedEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(
            Spd.MOD_ID,
            "geo/mold_drowned.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            Spd.MOD_ID,
            "textures/entity/mold_drowned.png");
    private static final ResourceLocation ANIMATION = new ResourceLocation(
            Spd.MOD_ID,
            "animations/mold_drowned.animation.json");

    @Override
    public ResourceLocation getModelResource(AbyssalDrownedEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AbyssalDrownedEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AbyssalDrownedEntity animatable) {
        return ANIMATION;
    }
}
