package com.example.spd.client.renderer;

import com.example.spd.client.model.MoldHuskModel;
import com.example.spd.entity.MoldHuskEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class MoldHuskRenderer extends DisguisableMobRenderer<MoldHuskEntity> {
    public MoldHuskRenderer(EntityRendererProvider.Context context) {
        super(context, new MoldHuskModel(), 0.5F);
    }
}
