package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.MoldZombieEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class MoldZombieModel extends GeoModel<MoldZombieEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "geo/mold_zombie.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "textures/entity/mold_zombie.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "animations/mold_zombie.animation.json");

    @Override
    public ResourceLocation getModelResource(MoldZombieEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(MoldZombieEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(MoldZombieEntity animatable) {
        return ANIMATION;
    }
}
