package com.example.spd.client.renderer;

import com.example.spd.client.model.GrudgeRemainsCrawlerModel;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 怨骸爬噬者渲染器。
 *
 * <p>阶数体型缩放<b>不在这里做</b>：{@code LivingEntity.getDimensions(Pose)} 是 final，其实现为
 * {@code getDefaultDimensions(pose).scale(getScale())}，而 GeckoLib 的 {@code GeoEntityRenderer}
 * 在渲染路径里同样会乘 {@code LivingEntity.getScale()}。因此
 * {@link GrudgeRemainsCrawlerEntity#getScale()} 一处覆写即可同时作用到碰撞箱、视高与模型，
 * 渲染器里再缩放一次会变成双重放大。</p>
 */
public final class GrudgeRemainsCrawlerRenderer extends GeoEntityRenderer<GrudgeRemainsCrawlerEntity> {

    public GrudgeRemainsCrawlerRenderer(EntityRendererProvider.Context context) {
        super(context, new GrudgeRemainsCrawlerModel());
        this.shadowRadius = 0.3F;
    }
}
