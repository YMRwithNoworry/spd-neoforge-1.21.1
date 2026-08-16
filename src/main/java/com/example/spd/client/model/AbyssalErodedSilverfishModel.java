package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.AbyssalErodedSilverfishEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class AbyssalErodedSilverfishModel extends GeoModel<AbyssalErodedSilverfishEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "geo/abyssal_eroded_silverfish.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "textures/entity/abyssal_eroded_silverfish.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "animations/abyssal_eroded_silverfish.animation.json");

    @Override
    public ResourceLocation getModelResource(AbyssalErodedSilverfishEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AbyssalErodedSilverfishEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AbyssalErodedSilverfishEntity animatable) {
        return ANIMATION;
    }
}
