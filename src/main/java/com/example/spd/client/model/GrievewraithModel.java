package com.example.spd.client.model;

import com.example.spd.Spd;
import com.example.spd.entity.GrievewraithEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 怨骸末影（Grievewraith）的 GeckoLib 模型，只负责指向骨骼、贴图与动画三份资源。
 *
 * <p>动画文件中的动作键为 {@code idle}、{@code walk} 与 {@code roar}。四套贴图共用同一份 UV 布局，
 * 按 {@link GrievewraithEntity#getVariant()} 选择：0 默认、1 溺亡、2 灰烬、3 藤缚。</p>
 */
public final class GrievewraithModel extends GeoModel<GrievewraithEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "geo/grievewraith.geo.json");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID,
            "animations/grievewraith.animation.json");
    private static final ResourceLocation[] TEXTURES = {
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/grievewraith.png"),
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/grievewraith_drowned.png"),
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/grievewraith_ashen.png"),
            ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/grievewraith_vineridden.png"),
    };

    @Override
    public ResourceLocation getModelResource(GrievewraithEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GrievewraithEntity animatable) {
        int variant = animatable.getVariant();
        return variant >= 0 && variant < TEXTURES.length ? TEXTURES[variant] : TEXTURES[0];
    }

    @Override
    public ResourceLocation getAnimationResource(GrievewraithEntity animatable) {
        return ANIMATION;
    }
}
