package com.example.spd.client.renderer;

import com.example.spd.client.model.GrudgeGuardianModel;
import com.example.spd.entity.GrudgeGuardianEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class GrudgeGuardianRenderer extends GeoEntityRenderer<GrudgeGuardianEntity> {
    public GrudgeGuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new GrudgeGuardianModel());
        this.shadowRadius = 0.6F;
    }
}
