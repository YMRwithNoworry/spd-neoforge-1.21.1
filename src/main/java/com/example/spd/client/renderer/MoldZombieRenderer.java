package com.example.spd.client.renderer;

import com.example.spd.client.model.MoldZombieModel;
import com.example.spd.entity.MoldZombieEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class MoldZombieRenderer extends GeoEntityRenderer<MoldZombieEntity> {
    public MoldZombieRenderer(EntityRendererProvider.Context context) {
        super(context, new MoldZombieModel());
        this.shadowRadius = 0.5F;
    }
}
