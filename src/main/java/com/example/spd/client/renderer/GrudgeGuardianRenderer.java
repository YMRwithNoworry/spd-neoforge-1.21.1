package com.example.spd.client.renderer;

import com.example.spd.client.model.GrudgeGuardianModel;
import com.example.spd.entity.GrudgeGuardianEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class GrudgeGuardianRenderer extends DisguisableMobRenderer<GrudgeGuardianEntity> {
    public GrudgeGuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new GrudgeGuardianModel(), 0.6F);
    }
}
