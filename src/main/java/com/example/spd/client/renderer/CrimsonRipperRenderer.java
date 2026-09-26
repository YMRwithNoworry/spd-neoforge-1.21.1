package com.example.spd.client.renderer;

import com.example.spd.client.model.CrimsonRipperModel;
import com.example.spd.entity.CrimsonRipperEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 赤臂裂口者渲染器。
 */
public final class CrimsonRipperRenderer extends GeoEntityRenderer<CrimsonRipperEntity> {

    public CrimsonRipperRenderer(EntityRendererProvider.Context context) {
        super(context, new CrimsonRipperModel());
        this.shadowRadius = 0.9F;
    }
}
