package com.example.spd.client.renderer;

import com.example.spd.client.model.AbyssalErodedSilverfishModel;
import com.example.spd.entity.AbyssalErodedSilverfishEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class AbyssalErodedSilverfishRenderer
        extends GeoEntityRenderer<AbyssalErodedSilverfishEntity> {
    public AbyssalErodedSilverfishRenderer(EntityRendererProvider.Context context) {
        super(context, new AbyssalErodedSilverfishModel());
        this.shadowRadius = 0.25F;
    }
}
