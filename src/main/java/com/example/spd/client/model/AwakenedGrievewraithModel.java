package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 怨骸末影·觉醒态（Awakened Grievewraith）的 GeckoLib 模型。
 *
 * <p>觉醒态继承自 {@code GrievewraithEntity}，骨骼与动画资源完全共用。贴图固定为基础贴图
 * {@code textures/entity/grievewraith.png}：觉醒态的 {@code defaultLandVariant()} 返回
 * {@code VARIANT_DEFAULT}（“觉醒态用基础贴图，不参与陆地变种分配”），所以这里<b>不</b>跟随
 * {@code getVariant()}，免得觉醒态被外部改过变种值后换上一张不该用的陆地贴图。</p>
 */
public final class AwakenedGrievewraithModel extends GeoModel<AwakenedGrievewraithEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "geo/grievewraith.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "textures/entity/grievewraith.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "animations/grievewraith.animation.json");

    @Override
    public ResourceLocation getModelResource(AwakenedGrievewraithEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(AwakenedGrievewraithEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(AwakenedGrievewraithEntity animatable) {
        return ANIMATION;
    }
}
