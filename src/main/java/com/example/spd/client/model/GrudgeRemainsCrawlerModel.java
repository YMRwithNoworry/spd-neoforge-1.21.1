package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 怨骸爬噬者的 GeckoLib 模型，只负责指向骨骼、贴图与动画三份资源。
 *
 * <p>动画文件中的动作键为 {@code idle} 与 {@code walk}。</p>
 */
public final class GrudgeRemainsCrawlerModel extends GeoModel<GrudgeRemainsCrawlerEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "geo/grudge_remains_crawler.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "textures/entity/grudge_remains_crawler.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "animations/grudge_remains_crawler.animation.json");

    @Override
    public ResourceLocation getModelResource(GrudgeRemainsCrawlerEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GrudgeRemainsCrawlerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(GrudgeRemainsCrawlerEntity animatable) {
        return ANIMATION;
    }
}
