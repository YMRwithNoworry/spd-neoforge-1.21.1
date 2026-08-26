package com.example.spd.client.renderer;

import com.example.spd.client.model.MoldHuskModel;
import com.example.spd.entity.MoldHuskEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class MoldHuskRenderer extends GeoEntityRenderer<MoldHuskEntity> {
    public MoldHuskRenderer(EntityRendererProvider.Context context) {
        super(context, new MoldHuskModel());
        this.shadowRadius = 0.5F;
    }
}
