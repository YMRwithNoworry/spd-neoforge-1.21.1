package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.block.LiquidPipeBlock;
import com.example.spd.block.entity.LiquidPipeBlockEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public final class LiquidPipeModel extends GeoModel<LiquidPipeBlockEntity> {
    @Override
    public ResourceLocation getModelResource(LiquidPipeBlockEntity animatable) {
        String path = animatable.getBlockState().getValue(LiquidPipeBlock.CONNECTIONS).isElbow()
                ? "geo/liquid_pipe_elbow.geo.json"
                : "geo/liquid_pipe_straight.geo.json";
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, path);
    }

    @Override
    public ResourceLocation getTextureResource(LiquidPipeBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/liquid_pipe.png");
    }

    @Override
    public ResourceLocation getAnimationResource(LiquidPipeBlockEntity animatable) {
        return ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/liquid_pipe.animation.json");
    }

    @Override
    public void setCustomAnimations(LiquidPipeBlockEntity animatable, long instanceId,
            AnimationState<LiquidPipeBlockEntity> animationState) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        float fillRatio = animatable.getBlockState().getValue(LiquidPipeBlock.WATER_LEVEL) / 3.0F;
        String liquidBone = animatable.getBlockState().getValue(LiquidPipeBlock.CONNECTIONS).isElbow()
                ? "liquid_flow"
                : "liquid_level";
        getBone(liquidBone).ifPresent(bone -> bone.setScaleY(fillRatio));
    }
}
