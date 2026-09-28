package com.example.spd.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 血雨的"气氛"（client-only）：雾气、天光压暗与屏幕压边。
 *
 * <p>雨本身（{@link BloodRainRenderer}）负责"看得见水"，这一层负责"喘不上气"：</p>
 * <ul>
 *   <li><b>雾</b>：颜色换成极暗的干血色，并把雾的起点与终点一起往镜头方向拉 —— 远处的世界被泡在暗红里，
 *       这是最有效的压抑手段，而且完全走原版的雾事件，不吃性能、也不与光影包打架；</li>
 *   <li><b>屏幕压边</b>：只在画面四周加深（中心留空），强度随时间极缓慢地脉动，
 *       让"正在下"这件事一直有存在感，但绝不挡视线。</li>
 * </ul>
 *
 * <p>中心不画东西是硬约束：血雨是环境，不是技能演出，玩家必须始终看得清准星与脚下。</p>
 */
public final class BloodRainAtmosphere {

    /** 雾的目标颜色（暗红，接近干涸的血）。 */
    private static final float FOG_R = 0.095F;
    private static final float FOG_G = 0.018F;
    private static final float FOG_B = 0.028F;
    /** 屏幕边缘最深的不透明度（0～1）：中心永远不画，所以这是"压迫感"而不是"糊屏"。 */
    private static final float MAX_EDGE_ALPHA = 0.30F;
    /** 中心保持透明的半径比例。 */
    private static final float CLEAR_RADIUS = 0.52F;

    private static float pulse;
    private static long tickClock;

    private BloodRainAtmosphere() {
    }

    /** 客户端每 tick 一次：算脉动。 */
    public static void tick() {
        tickClock++;
        if (!BloodRainClient.isActive()) {
            pulse *= 0.94F;
            return;
        }
        // 周期约 9 秒的一次缓慢起伏，幅度很小 —— 只是让画面"活着"。
        float wave = (float) Math.sin(tickClock * 0.0115D) * 0.5F + 0.5F;
        pulse += (wave - pulse) * 0.02F;
    }

    /** 雾色：按强度在原本的雾颜色与暗红之间插值。 */
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (!BloodRainClient.isActive()) {
            return;
        }
        float amount = Math.min(0.85F, 0.58F * BloodRainClient.intensity() + 0.12F * pulse);
        event.setRed(lerp(event.getRed(), FOG_R, amount));
        event.setGreen(lerp(event.getGreen(), FOG_G, amount));
        event.setBlue(lerp(event.getBlue(), FOG_B, amount));
    }

    /** 雾距：把远处收近，近处也压一点，形成"雨幕把世界包起来"的感觉。 */
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!BloodRainClient.isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.player.isSpectator()) {
            return;
        }
        float intensity = Math.min(1.5F, BloodRainClient.intensity());
        float pull = 0.55F * intensity;
        float nearPull = 0.22F * intensity;
        event.setNearPlaneDistance(Math.max(0.5F, event.getNearPlaneDistance() * (1.0F - nearPull)));
        event.setFarPlaneDistance(Math.max(8.0F, event.getFarPlaneDistance() * (1.0F - pull)));
    }

    /** 天空罩层用的渲染类型：纯色半透明、无剔除、写颜色不写深度。 */
    private static final net.minecraft.client.renderer.RenderType SKY_VEIL = net.minecraft.client.renderer.RenderType.create(
            "spd_blood_sky",
            com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR,
            com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            net.minecraft.client.renderer.RenderType.CompositeState.builder()
                    .setShaderState(net.minecraft.client.renderer.RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                    .setWriteMaskState(net.minecraft.client.renderer.RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    /**
     * 天空罩层：在天空画完之后盖一张巨大的、正对镜头的暗红面片（放在 180 格外）。
     *
     * <p>这一层在 {@code AFTER_SKY} 阶段画，此时地面还没画，所以它只可能出现在"天空应该出现的地方"；
     * 地面与建筑会在之后覆盖掉它 —— 换言之：<b>只压天，不糊地</b>。血雨的压抑感有一半来自"天是暗红的"。</p>
     */
    public static void renderSkyVeil(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.Camera camera) {
        if (!BloodRainClient.isActive()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        float intensity = Math.min(1.0F, BloodRainClient.intensity());
        int alpha = (int) (255.0F * (0.34F + 0.14F * pulse) * intensity);
        if (alpha <= 3) {
            return;
        }
        var buffer = minecraft.renderBuffers().bufferSource().getBuffer(SKY_VEIL);
        var matrix = poseStack.last().pose();
        float distance = 180.0F;
        float size = 420.0F;
        // 摄像机朝向 = 面片法线：直接用摄像机右向量与上向量拼出四个角。
        org.joml.Vector3f right = new org.joml.Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation()).mul(size);
        org.joml.Vector3f up = new org.joml.Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation()).mul(size);
        var center = camera.getPosition().add(camera.getLookVector().x * distance, camera.getLookVector().y * distance,
                camera.getLookVector().z * distance);
        float cx = (float) (center.x - camera.getPosition().x);
        float cy = (float) (center.y - camera.getPosition().y);
        float cz = (float) (center.z - camera.getPosition().z);
        int r = 46;
        int g = 8;
        int b = 12;
        quad(buffer, matrix, cx, cy, cz, right, up, r, g, b, alpha);
        minecraft.renderBuffers().bufferSource().endBatch(SKY_VEIL);
    }

    private static void quad(
            com.mojang.blaze3d.vertex.VertexConsumer buffer,
            org.joml.Matrix4f matrix,
            float cx, float cy, float cz,
            org.joml.Vector3f right, org.joml.Vector3f up,
            int r, int g, int b, int a) {
        buffer.addVertex(matrix, cx - right.x - up.x, cy - right.y - up.y, cz - right.z - up.z).setColor(r, g, b, a);
        buffer.addVertex(matrix, cx + right.x - up.x, cy + right.y - up.y, cz + right.z - up.z).setColor(r, g, b, a);
        buffer.addVertex(matrix, cx + right.x + up.x, cy + right.y + up.y, cz + right.z + up.z).setColor(r, g, b, a);
        buffer.addVertex(matrix, cx - right.x + up.x, cy - right.y + up.y, cz - right.z + up.z).setColor(r, g, b, a);
    }

    /** 屏幕压边（GUI 阶段，中心不画）。 */
    public static void renderVignette(GuiGraphics graphics) {
        if (!BloodRainClient.isActive()) {
            return;
        }
        float intensity = Math.min(1.0F, BloodRainClient.intensity());
        float strength = MAX_EDGE_ALPHA * intensity * (0.85F + 0.15F * pulse);
        if (strength <= 0.005F) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int bands = 40;
        int maxInset = (int) (Math.min(width, height) * (1.0F - CLEAR_RADIUS) * 0.5F);
        if (maxInset <= 0) {
            return;
        }
        // 一圈一圈画"回"字形环带：环带之间是硬边，所以条数要够多（每级 alpha 差 1～2 才看不出台阶），
        // 且每条环带只画"外圈与内圈之间"那一圈，绝不重复叠色 —— 叠色会让最外层黑成一块。
        // 中心 CLEAR_RADIUS 之内完全不画。
        for (int i = 0; i < bands; i++) {
            float t = i / (float) bands;
            float alpha = strength * (1.0F - t) * (1.0F - t);
            int argb = ((int) (alpha * 255.0F) << 24) | 0x3A0406;
            int outer = (int) (maxInset * t);
            int inner = (int) (maxInset * (i + 1) / (float) bands);
            if (inner <= outer) {
                inner = outer + 1;
            }
            graphics.fill(outer, outer, width - outer, inner, argb);
            graphics.fill(outer, height - inner, width - outer, height - outer, argb);
            graphics.fill(outer, inner, inner, height - inner, argb);
            graphics.fill(width - inner, inner, width - outer, height - inner, argb);
        }
    }

    private static float lerp(float from, float to, float amount) {
        return from + (to - from) * Math.max(0.0F, Math.min(1.0F, amount));
    }
}
