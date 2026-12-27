package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.ForgingGazeEntity.Action;
import com.example.spd.entity.gaze.GazePart;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public final class ForgingGazeRenderer extends GeoEntityRenderer<ForgingGazeEntity> {
    public ForgingGazeRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        shadowRadius = 4;
        withScale(GazePart.SCALE);
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected void applyRotations(ForgingGazeEntity boss, PoseStack pose, float age, float yaw, float partial, float scale) {
        // 固定朝南，头部旋转单独应用到骨骼。与服务端碰撞箱共用坐标系。
        super.applyRotations(boss, pose, age, 180F, partial, scale);
    }

    private static final class Model extends GeoModel<ForgingGazeEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/forging_gaze.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/forging_gaze.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/forging_gaze.animation.json");
        @Override public ResourceLocation getModelResource(ForgingGazeEntity entity) { return MODEL; }
        @Override public ResourceLocation getTextureResource(ForgingGazeEntity entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(ForgingGazeEntity entity) { return ANIMATION; }

        @Override
        public void setCustomAnimations(ForgingGazeEntity boss, long id, AnimationState<ForgingGazeEntity> state) {
            super.setCustomAnimations(boss, id, state);
            float partial = state.getPartialTick();
            float time = boss.elapsed() + partial;
            float squeeze = boss.action() == Action.PRESS ? Mth.clamp(time / 60, 0, 1) : 0;
            getBone("Black_reliquary").ifPresent(bone -> bone.setRotY(boss.headAngle()));
            getBone("Ivory_oculus").ifPresent(bone -> {
                bone.setScaleY(boss.blinking() ? .06F : boss.exposed() ? 1.09F : 1);
                bone.setScaleX(boss.exposed() ? 1.09F : 1);
            });
            getBone("Gravitational_anchor").ifPresent(bone -> {
                float pulse = boss.overloaded() ? .055F * Mth.sin((boss.tickCount + partial) * .45F) : 0;
                bone.setScaleX(1 - squeeze * .16F + pulse);
                bone.setScaleY(1 + squeeze * .1F + pulse);
                bone.setScaleZ(1 + pulse);
            });
            getBone("Bearer_1").ifPresent(bone -> bone.setRotZ(-.05F * squeeze));
            getBone("Bearer_-1").ifPresent(bone -> bone.setRotZ(.05F * squeeze));
            for (var arm : GazePart.Arm.values()) {
                getBone(arm.bone).ifPresent(bone -> bone.setRotZ(boss.armAngle(arm, partial)));
                if (arm.kind == GazePart.Kind.SHEARS) {
                    float open = boss.action() == Action.SHEARS ? Mth.sin(Math.min(1, time / 24) * Mth.PI) * .34F : 0;
                    getBone(arm.bone + "_0").ifPresent(bone -> bone.setRotZ(open));
                    getBone(arm.bone + "_1").ifPresent(bone -> bone.setRotZ(-open));
                }
            }
            for (int i = 0; i < 4; i++) {
                boolean broken = !boss.crystalAlive(i);
                getBone("Garnet_" + i).ifPresent(bone -> bone.setHidden(broken));
            }
        }
    }
}
