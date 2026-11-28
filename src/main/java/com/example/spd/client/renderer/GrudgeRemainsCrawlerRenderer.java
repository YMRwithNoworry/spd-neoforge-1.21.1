package com.example.spd.client.renderer;

import com.example.spd.client.model.GrudgeRemainsCrawlerModel;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renders the Crimson Core model and its supplied emissive crystal mask. */
public final class GrudgeRemainsCrawlerRenderer extends GeoEntityRenderer<GrudgeRemainsCrawlerEntity> {

    public GrudgeRemainsCrawlerRenderer(EntityRendererProvider.Context context) {
        super(context, new GrudgeRemainsCrawlerModel());
        this.shadowRadius = 0.3F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
