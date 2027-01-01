package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.SaltSkeletonEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class SaltSkeletonRenderer extends GeoEntityRenderer<SaltSkeletonEntity> {
    public SaltSkeletonRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .35F;
    }

    @Override
    protected void applyRotations(SaltSkeletonEntity archer, PoseStack pose, float age, float yaw,
                                  float partialTick, float scale) {
        // 后撤时保持弓朝向目标。
        var target = archer.level().getEntity(archer.aimId());
        if (target != null && target.isAlive()) {
            var delta = target.getPosition(partialTick).subtract(archer.getPosition(partialTick));
            if (delta.horizontalDistanceSqr() > .01) yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        }
        // 导出模型的正面与 GeckoLib 默认朝向相反，只校正渲染角度。
        super.applyRotations(archer, pose, age, yaw + 180F, partialTick, scale);
    }

    private static final class Model extends GeoModel<SaltSkeletonEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "geo/rime_archer.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/entity/rime_archer.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "animations/rime_archer.animation.json");

        @Override
        public ResourceLocation getModelResource(SaltSkeletonEntity archer) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SaltSkeletonEntity archer) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SaltSkeletonEntity archer) {
            return ANIMATION;
        }
    }
}
