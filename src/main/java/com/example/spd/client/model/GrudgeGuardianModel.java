package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeGuardianEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class GrudgeGuardianModel extends GeoModel<GrudgeGuardianEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "geo/mold_drowned.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "textures/entity/grudge_guardian.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "animations/mold_drowned.animation.json");

    @Override
    public ResourceLocation getModelResource(GrudgeGuardianEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GrudgeGuardianEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(GrudgeGuardianEntity animatable) {
        return ANIMATION;
    }
}
