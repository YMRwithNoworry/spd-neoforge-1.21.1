package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class DarkErosionReactionVesselModel extends GeoModel<DarkErosionReactionVesselBlockEntity> {
    @Override
    public ResourceLocation getModelResource(DarkErosionReactionVesselBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/abyssal_heart_forge.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(DarkErosionReactionVesselBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID,
                "textures/block/dark_erosion_reaction_vessel.png");
    }

    @Override
    public ResourceLocation getAnimationResource(DarkErosionReactionVesselBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID,
                "animations/abyssal_heart_forge.animation.json");
    }
}
