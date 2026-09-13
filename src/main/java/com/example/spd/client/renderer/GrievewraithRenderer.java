package com.example.spd.client.renderer;

import com.example.spd.client.model.GrievewraithModel;
import com.example.spd.entity.GrievewraithEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 怨骸末影渲染器。体型缩放不在这里做，见 {@link AwakenedGrievewraithRenderer} 的说明。
 */
public final class GrievewraithRenderer extends GeoEntityRenderer<GrievewraithEntity> {

    public GrievewraithRenderer(EntityRendererProvider.Context context) {
        super(context, new GrievewraithModel());
        this.shadowRadius = 0.5F;
    }
}
