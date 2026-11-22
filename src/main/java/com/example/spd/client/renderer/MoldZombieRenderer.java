package com.example.spd.client.renderer;

import com.example.spd.client.model.MoldZombieModel;
import com.example.spd.entity.MoldZombieEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class MoldZombieRenderer extends DisguisableMobRenderer<MoldZombieEntity> {
    public MoldZombieRenderer(EntityRendererProvider.Context context) {
        super(context, new MoldZombieModel(), 0.5F);
    }
}
