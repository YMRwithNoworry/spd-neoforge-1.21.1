package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.ForgingGazeEntity.Action;
import com.example.spd.entity.gaze.GazePart;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;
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
        pose.translate(0, boss.riseOffset(partial) / GazePart.SCALE, 0);
    }

    private static void translate(GeoBone bone, Vec3 blocks) {
        float units = 16 / GazePart.SCALE;
        bone.setPosX((float) -blocks.x * units);
        bone.setPosY((float) blocks.y * units);
        bone.setPosZ((float) blocks.z * units);
    }

    private static final class Model extends GeoModel<ForgingGazeEntity> {
        private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "geo/forging_gaze.geo.json");
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/entity/forging_gaze.png");
        private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "animations/forging_gaze.animation.json");
        @Override public ResourceLocation getModelResource(ForgingGazeEntity entity) { return MODEL; }
        @Override public ResourceLocation getTextureResource(ForgingGazeEntity entity) { return TEXTURE; }
        @Override public ResourceLocation getAnimationResource(ForgingGazeEntity entity) { return ANIMATION; }

        // 独立平移硬质工具，在原触手末端与工具接头之间沿曲线拼接液态金属。
        private void extend(ForgingGazeEntity boss, GazePart.Arm arm, float partial) {
            var path = arm.pose(boss, partial);
            getBone(arm.bone + "_head").ifPresent(head -> {
                head.setRotZ(boss.armAngle(arm, partial));
                translate(head, path.offset());
            });
            boolean hidden = path.offset().lengthSqr() < .01;
            Vec3 from = path.start();
            for (int i = 0; i < 12; i++) {
                var link = getBone(arm.bone + "_link" + i).orElse(null);
                if (link == null) continue;
                link.setHidden(hidden);
                if (hidden) continue;
                Vec3 to = path.curve((i + 1) / 12.);
                Vec3 delta = to.subtract(from);
                translate(link, from.lerp(to, .5));
                link.setRotZ((float) Math.atan2(-delta.x, delta.y));
                link.setRotX((float) Math.atan2(delta.z, Math.hypot(delta.x, delta.y)));
                link.setScaleY((float) (delta.length() / GazePart.SCALE + .18));
                float width = .91F + .11F * Mth.sin(i * 1.5F - (boss.elapsed() + partial) * .65F);
                link.setScaleX(width);
                link.setScaleZ(width);
                from = to;
            }
        }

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
                extend(boss, arm, partial);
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
