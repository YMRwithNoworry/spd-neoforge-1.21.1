package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.AcidGelSlimeEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 污海守卫的模型。
 *
 * <p>三段资源都由用户提供：骨骼 {@code geo/acid_gel_slime.geo.json}（38 根骨骼）、
 * 动画 {@code animations/acid_gel_slime.animation.json}（idle / move / attack / roar / spawn / death）、
 * 贴图 {@code textures/entity/acid_gel_slime.png}（128×128，另有同名 {@code _glow} 发光层）。</p>
 *
 * <p>贴图在渲染器里做发光层叠加，所以这里只负责给出基础贴图。</p>
 */
public final class AcidGelSlimeModel extends GeoModel<AcidGelSlimeEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/acid_gel_slime.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/acid_gel_slime.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/acid_gel_slime.animation.json");

    @Override
    public ResourceLocation getModelResource(AcidGelSlimeEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AcidGelSlimeEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AcidGelSlimeEntity animatable) {
        return ANIMATION;
    }
}
