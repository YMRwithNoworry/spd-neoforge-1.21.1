package com.example.spd.client.renderer;

import com.example.spd.client.model.AcidGelSlimeModel;
import com.example.spd.entity.AcidGelSlimeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 污海守卫渲染器。
 *
 * <p>挂一层 {@link AutoGlowingGeoLayer} 用用户提供的 {@code acid_gel_slime_glow.png} 做自发光
 * （酸液与水母式的荧光点）—— 这也是那张 128×128 发光贴图的用途。</p>
 */
public final class AcidGelSlimeRenderer extends GeoEntityRenderer<AcidGelSlimeEntity> {

    public AcidGelSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new AcidGelSlimeModel());
        this.shadowRadius = 0.6F;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
