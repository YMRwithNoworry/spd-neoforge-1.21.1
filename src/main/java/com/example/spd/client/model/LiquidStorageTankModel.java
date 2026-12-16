package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.block.entity.LiquidStorageTankBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class LiquidStorageTankModel extends GeoModel<LiquidStorageTankBlockEntity> {
    private static final float LIQUID_BOTTOM_Y = -5.78F;

    @Override
    public ResourceLocation getModelResource(LiquidStorageTankBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/amethyst_glass_cube.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(LiquidStorageTankBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/amethyst_glass_cube.png");
    }

    @Override
    public ResourceLocation getAnimationResource(LiquidStorageTankBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/fluid_vessel.animation.json");
    }

    @Override
    public void setCustomAnimations(
            LiquidStorageTankBlockEntity animatable,
            long instanceId,
            AnimationState<LiquidStorageTankBlockEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        float fillRatio = animatable.getFillRatio();
        getBone("紫色液体").ifPresent(bone -> {
            bone.setScaleY(fillRatio);
            bone.setPosY(LIQUID_BOTTOM_Y * (1.0F - fillRatio));
        });
    }
}
