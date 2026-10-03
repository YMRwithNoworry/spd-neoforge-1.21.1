package com.example.spd.client.renderer;

import com.example.spd.client.model.AcidGelSlimeModel;
import com.example.spd.entity.AcidGelSlimeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * 污海守卫渲染器。
 *
 * <p>挂一层 {@link AutoGlowingGeoLayer} 用用户提供的发光贴图做自发光（酸液式的荧光点）。</p>
 *
 * <p><b>那张掩膜必须叫 {@code acid_gel_slime_glowmask.png}，不能随手叫 {@code _glow.png}：</b>
 * GeckoLib 的 {@code AutoGlowingTexture.APPENDIX} 是写死的 {@value #GLOW_SUFFIX}，它直接在基础贴图路径后面
 * 拼这个后缀去找掩膜（getEmissiveResource 里就是 ldc "_glowmask" + appendToPath）。名字对不上时掩膜
 * 打不开、发光层照样按整张模型绘制 —— 表现就是"生物是黑的"（本次实测的成因）。</p>
 *
 * <p>掩膜只读 <b>alpha</b>：alpha &gt; 0 的像素用基础贴图自身颜色自发光，所以掩膜可以只有寥寥几个点。
 * 掩膜尺寸必须与基础贴图一致，且至少要有一个非零像素，否则 GeckoLib 会抛
 * {@code IllegalStateException("Invalid glow layer texture provided, must have at least one pixel!")}。</p>
 */
public final class AcidGelSlimeRenderer extends GeoEntityRenderer<AcidGelSlimeEntity> {

    /** GeckoLib 固定使用的自发光掩膜后缀（写错文件名会让整只生物渲染成全黑）。 */
    private static final String GLOW_SUFFIX = "_glowmask";

    public AcidGelSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new AcidGelSlimeModel());
        this.shadowRadius = 0.6F;
        // 掩膜文件 = textures/entity/acid_gel_slime + "_glowmask" + .png
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
