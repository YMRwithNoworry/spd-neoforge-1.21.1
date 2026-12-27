package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.SoldierEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class SoldierRenderer extends GeoEntityRenderer<SoldierEntity> {
    public SoldierRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = .42F;
    }

    @Override
    protected void applyRotations(SoldierEntity soldier, PoseStack pose, float age, float yaw,
                                  float partialTick, float scale) {
        // 侧移和后撤时原版身体会转向行进方向，持弩和盾时仍需朝向敌人。
        var target = soldier.aimTarget();
        if (target != null && target.isAlive()) {
            var delta = target.getPosition(partialTick).subtract(soldier.getPosition(partialTick));
            if (delta.horizontalDistanceSqr() > .01) yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        }
        // 导出模型的正面与 GeckoLib 默认朝向相反，只校正渲染角度。
        super.applyRotations(soldier, pose, age, yaw + 180F, partialTick, scale);
    }

    private static final class Model extends GeoModel<SoldierEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "geo/soldier.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "textures/entity/soldier.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
                Spd.MOD_ID, "animations/soldier.animation.json");

        @Override
        public ResourceLocation getModelResource(SoldierEntity soldier) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(SoldierEntity soldier) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(SoldierEntity soldier) {
            return ANIMATION;
        }
    }
}
