package com.example.spd.client.renderer;

import com.example.spd.Spd;
import com.example.spd.entity.GrudgeFlameTornadoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** 绘制尖锐收束于地面的弯曲火焰漏斗，以及向上翻卷的像素化云冠。 */
public final class GrudgeFlameTornadoRenderer extends EntityRenderer<GrudgeFlameTornadoEntity> {
    private static final int SIDES = 24;
    private static final int FIRE_STEPS = 48;
    private static final float FUNNEL_HEIGHT = 6.2F;
    private static final ResourceLocation SMOKE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "textures/entity/effects/grudge_tornado_smoke.png");
    private static final ResourceLocation FIRE = ResourceLocation.fromNamespaceAndPath(
            Spd.MOD_ID, "textures/entity/effects/grudge_tornado_fire.png");
    private static final float[][] PROFILE = {
            {0.00F, 0.11F}, {0.20F, 0.13F}, {0.55F, 0.16F}, {1.00F, 0.18F},
            {1.50F, 0.20F}, {2.10F, 0.24F}, {2.70F, 0.29F}, {3.25F, 0.36F},
            {3.70F, 0.48F}, {4.05F, 0.72F}, {4.35F, 1.10F}, {4.65F, 1.55F},
            {4.90F, 2.00F}, {5.13F, 2.34F}, {5.38F, 2.44F}, {5.63F, 2.30F},
            {5.86F, 1.88F}, {6.04F, 1.27F}, {6.16F, 0.62F}, {6.20F, 0.08F}
    };

    public GrudgeFlameTornadoRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(GrudgeFlameTornadoEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return frustum.isVisible(entity.getBoundingBox().inflate(3.0D, 3.8D, 3.0D));
    }

    @Override
    protected int getBlockLightLevel(GrudgeFlameTornadoEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public void render(GrudgeFlameTornadoEntity entity, float yaw, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int packedLight) {
        float time = entity.tickCount + partialTick;
        float spin = time * 0.075F;
        PoseStack.Pose pose = poses.last();

        drawShell(buffers.getBuffer(RenderType.entityTranslucent(SMOKE)), pose, time, spin, 1.00F);
        drawShell(buffers.getBuffer(RenderType.entityTranslucent(SMOKE)), pose, time, spin + 1.8F, 0.72F);
        drawFireSpiral(buffers.getBuffer(RenderType.entityTranslucent(FIRE)), pose, time, spin,
                       0.30F, 0.87F, 0.29F);
        drawFireSpiral(buffers.getBuffer(RenderType.entityTranslucent(FIRE)), pose, time, spin,
                       0.15F, 1.00F, 0.80F);
        super.render(entity, yaw, partialTick, poses, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(GrudgeFlameTornadoEntity entity) {
        return SMOKE;
    }

    private static void drawShell(VertexConsumer vertices, PoseStack.Pose pose, float time, float spin, float scale) {
        for (int row = 0; row < PROFILE.length - 1; row++) {
            float[] lower = PROFILE[row];
            float[] upper = PROFILE[row + 1];
            for (int side = 0; side < SIDES; side++) {
                float startAngle = side / (float) SIDES;
                float endAngle = (side + 1.0F) / SIDES;
                int alpha = 210 + (int) ((Math.sin(side * 2.4F + row * 1.7F + time * 0.11F) + 1.0F) * 18.0F);
                boolean cloud = lower[0] >= 4.2F;
                int red = cloud ? 160 : 175;
                int green = cloud ? 169 : 157;
                int blue = cloud ? 176 : 145;
                int color = ((Math.min(alpha, 245)) << 24) | (red << 16) | (green << 8) | blue;
                float u0 = startAngle * 4.0F + spin * 0.12F;
                float u1 = endAngle * 4.0F + spin * 0.12F;
                addTexturedVertex(vertices, pose, lower, scale, side, time, u0, lower[0] * 0.16F - time * 0.01F, color);
                addTexturedVertex(vertices, pose, lower, scale, side + 1, time, u1, 1.0F - lower[0] * 0.48F, color);
                addTexturedVertex(vertices, pose, upper, scale, side + 1, time, u1, upper[0] * 0.16F - time * 0.01F, color);
                addTexturedVertex(vertices, pose, upper, scale, side, time, u0, 1.0F - upper[0] * 0.48F, color);
            }
        }
    }

    private static void drawFireSpiral(VertexConsumer vertices, PoseStack.Pose pose, float time, float spin,
                                      float halfWidth, float opacity, float colorMix) {
        for (int strand = 0; strand < 3; strand++) {
            for (int step = 0; step < FIRE_STEPS; step++) {
                float t0 = step / (float) FIRE_STEPS;
                float t1 = (step + 1.0F) / FIRE_STEPS;
                float y0 = 0.10F + t0 * 4.95F;
                float y1 = 0.10F + t1 * 4.95F;
                float angle0 = t0 * (float) (Math.PI * 6.0D) - spin * 1.8F + strand * (float) (Math.PI * 2.0D / 3.0D);
                float angle1 = t1 * (float) (Math.PI * 6.0D) - spin * 1.8F + strand * (float) (Math.PI * 2.0D / 3.0D);
                float radius0 = Math.min(1.45F, radiusAt(y0) * 0.57F + 0.04F);
                float radius1 = Math.min(1.45F, radiusAt(y1) * 0.57F + 0.04F);
                float width = halfWidth * (0.82F + 0.18F * (float) Math.sin(t0 * Math.PI));
                float v0 = 1.0F - t0 * 0.97F;
                float v1 = 1.0F - t1 * 0.97F;
                int red = 255;
                int green = (int) (88.0F + 142.0F * colorMix);
                int blue = (int) (31.0F + 72.0F * colorMix);
                int alpha = (int) (255.0F * opacity);

                addFireVertex(vertices, pose, y0, radius0, angle0, width, -1.0F, v0, red, green, blue, alpha, time);
                addFireVertex(vertices, pose, y0, radius0, angle0, width, 1.0F, v0, red, green, blue, alpha, time);
                addFireVertex(vertices, pose, y1, radius1, angle1, width, 1.0F, v1, red, green, blue, alpha, time);
                addFireVertex(vertices, pose, y1, radius1, angle1, width, -1.0F, v1, red, green, blue, alpha, time);
            }
        }
    }

    private static void addTexturedVertex(VertexConsumer vertices, PoseStack.Pose pose, float[] ring, float scale,
                                          int side, float time, float u, float v, int color) {
        float angle = side / (float) SIDES * (float) (Math.PI * 2.0D) + time * 0.075F - ring[0] * 0.19F;
        float x = centerX(ring[0], time) + (float) Math.cos(angle) * ring[1] * scale;
        float z = centerZ(ring[0], time) + (float) Math.sin(angle) * ring[1] * scale;
        vertex(vertices, pose, x, ring[0], z, u, v, color, (float) Math.cos(angle), 0.18F, (float) Math.sin(angle));
    }

    private static void addFireVertex(VertexConsumer vertices, PoseStack.Pose pose, float y, float radius,
                                      float angle, float width, float side, float v, int red, int green,
                                      int blue, int alpha, float time) {
        float angularWidth = Math.min(width / Math.max(radius, 0.15F), 0.9F) * side;
        float vertexAngle = angle + angularWidth;
        float x = centerX(y, time) + (float) Math.cos(vertexAngle) * radius;
        float z = centerZ(y, time) + (float) Math.sin(vertexAngle) * radius;
        int color = (alpha << 24) | (red << 16) | (green << 8) | blue;
        vertex(vertices, pose, x, y, z, side > 0 ? 1.0F : 0.0F, v, color,
               (float) Math.cos(vertexAngle), 0.1F, (float) Math.sin(vertexAngle));
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int color, float nx, float ny, float nz) {
        vertices.addVertex(pose, x, y, z)
                .setColor((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, (color >>> 24) & 0xFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    private static float radiusAt(float height) {
        for (int i = 1; i < PROFILE.length; i++) {
            if (height <= PROFILE[i][0]) {
                float t = (height - PROFILE[i - 1][0]) / (PROFILE[i][0] - PROFILE[i - 1][0]);
                return PROFILE[i - 1][1] + (PROFILE[i][1] - PROFILE[i - 1][1]) * t;
            }
        }
        return PROFILE[PROFILE.length - 1][1];
    }

    private static float centerX(float y, float time) {
        return (float) Math.sin(y * 1.15F - time * 0.018F) * (y / FUNNEL_HEIGHT) * 0.42F;
    }

    private static float centerZ(float y, float time) {
        return (float) Math.sin(y * 0.70F - time * 0.014F) * (y / FUNNEL_HEIGHT) * 0.15F;
    }
}
