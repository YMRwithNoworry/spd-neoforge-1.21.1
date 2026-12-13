package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.block.LiquidStorageTankBlock;
import com.example.spd.block.entity.LiquidStorageTankBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class LiquidStorageTankModel extends GeoModel<LiquidStorageTankBlockEntity> {
    @Override
    public ResourceLocation getModelResource(LiquidStorageTankBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/fluid_vessel.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(LiquidStorageTankBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/fluid_vessel.png");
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
        int waterLevel = animatable.getBlockState().getValue(LiquidStorageTankBlock.WATER_LEVEL);
        getBone("liquid").ifPresent(bone -> bone.setScaleY(waterLevel / 3.0F));
    }
}
