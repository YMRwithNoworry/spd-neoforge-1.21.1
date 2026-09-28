package com.example.spd.client.vfx;

import com.example.spd.Spd;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 屏幕层演出（client-only）。
 *
 * <p>博士级技能（恨意领域、黑色日蚀、凝视、神经网络）需要在屏幕上表现“压迫感”，但绝不能把玩家
 * 晃瞎或者让屏幕生硬地闪。这里实现的是<b>带平滑淡入淡出的、可叠加且有权重上限</b>的屏幕效果：</p>
 * <ul>
 *   <li>黑色 vignette（屏幕边缘压暗）——用多层由外向内衰减的半透明色带近似径向渐变，
 *       不依赖额外的后处理 shader，也不会和玩家自己的光影包冲突。</li>
 *   <li>暗红脉冲（少量红色，随时间脉动）。</li>
 *   <li>色偏 / 扭曲的“感知”版本：以低强度红黑闪烁表示，强度被硬性钳制。</li>
 * </ul>
 *
 * <p>所有效果都是<b>每帧连续变化</b>的，不存在 0/1 跳变；多个技能同时生效时按权重融合并封顶，
 * 所以多人同时放大招也不会把画面糊死。</p>
 */
public final class VfxPostFx {

    /** 权重上限：超过之后不再叠加（防止多技能叠加把屏幕盖满）。 */
    private static final float MAX_TOTAL_WEIGHT = 1.0F;
    /** 同时生效的屏幕效果条目上限：超过就丢弃新的，避免几十只怪同时开大把屏幕糊死。 */
    private static final int MAX_REQUESTS = 3;
    /** 单个请求的淡入/淡出速度（每秒）。 */
    private static final float FADE_IN_PER_TICK = 0.06F;
    private static final float FADE_OUT_PER_TICK = 0.05F;

    private static final List<Request> REQUESTS = new ArrayList<>();

    /** 当前这一帧的合成强度（0～1，已封顶）。 */
    private static float vignette;
    private static float pulse;
    /** 一次性的黑闪（凝视瞬移）。 */
    private static float blink;

    private VfxPostFx() {
    }

    /** 一个技能对屏幕的持续影响。 */
    private static final class Request {
        private final String skillId;
        private final float targetWeight;
        private final float pulseSpeed;
        private final Vec3 origin;
        private final int lifeTicks;
        private float weight;
        private int age;
        private boolean fading;

        private Request(String skillId, float targetWeight, float pulseSpeed, Vec3 origin, int lifeTicks) {
            this.skillId = skillId;
            this.targetWeight = targetWeight;
            this.pulseSpeed = pulseSpeed;
            this.origin = origin;
            this.lifeTicks = lifeTicks;
        }
    }

    /** 技能开始：登记一条屏幕效果；已存在同名技能时提升权重而不是叠加新条目。 */
    public static void begin(com.example.spd.client.vfx.VfxSkill skill, Vec3 origin, @Nullable Vec3 target, float power) {
        if (!VfxLayerConfig.isEnabled(VfxLayerConfig.LAYER_POST)) {
            return;
        }
        float weight = 0.0F;
        float pulseSpeed = 0.0F;
        if (skill.hasPhase(com.example.spd.client.vfx.VfxSkill.Phase.CHARGE)) {
            weight += 0.35F;
        }
        if (skill.id().contains("eclipse") || skill.id().contains("neural") || skill.id().contains("hatred")) {
            weight += 0.35F;
            pulseSpeed = 0.08F;
        }
        if (skill.id().contains("gaze")) {
            weight += 0.25F;
            pulseSpeed = 0.05F;
        }
        weight = Math.min(1.0F, weight * Math.max(0.2F, power));
        if (weight <= 0.0F) {
            return;
        }
        for (Request request : REQUESTS) {
            if (request.skillId.equals(skill.id())) {
                return;
            }
        }
        if (REQUESTS.size() >= MAX_REQUESTS) {
            if (VfxLayerConfig.debugLog()) {
                Spd.LOGGER.debug("[spd-vfx] 屏幕效果已有 {} 条，丢弃 {}", REQUESTS.size(), skill.id());
            }
            return;
        }
        REQUESTS.add(new Request(skill.id(), weight, pulseSpeed, origin, 0));
    }

    /** 血雨在屏幕效果表里的条目 id（不是技能，所以用一个不可能与技能重名的前缀）。 */
    private static final String RAIN_REQUEST_ID = "$spd:blood_rain";

    /**
     * 血雨：常驻、极缓的暗红压边。
     *
     * <p>走的是与技能同一套条目表，所以多技能同时开大时照样按权重融合、封顶 —— 血雨只是"一直存在的
     * 那一条"，不会把玩家晃瞎（权重上限 0.55，比日蚀/领域还低）。</p>
     */
    public static void beginRain(float intensity) {
        if (!VfxLayerConfig.isEnabled(VfxLayerConfig.LAYER_POST)) {
            return;
        }
        for (Request request : REQUESTS) {
            if (request.skillId.equals(RAIN_REQUEST_ID)) {
                // 已经是常驻状态：把它从淡出里拉回来（服务端会周期性重发状态）
                request.fading = false;
                return;
            }
        }
        if (REQUESTS.size() >= MAX_REQUESTS) {
            return;
        }
        float weight = Math.min(0.55F, 0.28F + 0.22F * intensity);
        REQUESTS.add(new Request(RAIN_REQUEST_ID, weight, 0.03F, Vec3.ZERO, 0));
    }

    /** 血雨结束：让它平滑淡出。 */
    public static void stopRain() {
        for (Request request : REQUESTS) {
            if (request.skillId.equals(RAIN_REQUEST_ID)) {
                request.fading = true;
            }
        }
    }

    /** 技能结束：让对应的屏幕效果平滑淡出。 */
    public static void stopSkill(String skillId) {
        for (Request request : REQUESTS) {
            if (request.skillId.equals(skillId)) {
                request.fading = true;
            }
        }
    }

    /** 触发一次极短的黑闪（凝视瞬移用）。 */
    public static void blink(float strength) {
        blink = Math.max(blink, Math.min(1.0F, strength));
    }

    /** 客户端每 tick 更新权重。 */
    public static void tick() {
        Iterator<Request> it = REQUESTS.iterator();
        while (it.hasNext()) {
            Request request = it.next();
            request.age++;
            if (request.fading) {
                request.weight -= FADE_OUT_PER_TICK;
                if (request.weight <= 0.0F) {
                    it.remove();
                    continue;
                }
            } else if (request.age > request.lifeTicks && request.lifeTicks > 0) {
                request.fading = true;
            } else {
                request.weight = Math.min(request.targetWeight, request.weight + FADE_IN_PER_TICK);
            }
        }
        // 合成：全部累加后封顶，保证多技能叠加时是“更暗”而不是“全黑”。
        float total = 0.0F;
        float pulseTotal = 0.0F;
        for (Request request : REQUESTS) {
            float t = request.age / 20.0F;
            float modulation = 0.85F + 0.15F * (float) Math.sin(t * Math.PI * 2.0 * Math.max(0.04F, request.pulseSpeed) * 20.0);
            total += request.weight * modulation;
            pulseTotal += request.weight * request.pulseSpeed;
        }
        vignette += (Math.min(MAX_TOTAL_WEIGHT, total) - vignette) * 0.25F;
        pulse += (Math.min(1.0F, pulseTotal) - pulse) * 0.25F;
        blink = Math.max(0.0F, blink - 0.08F);
    }

    /** 退出世界时清空。 */
    public static void clear() {
        REQUESTS.clear();
        vignette = 0.0F;
        pulse = 0.0F;
        blink = 0.0F;
    }

    public static float vignetteStrength() {
        return vignette;
    }

    /** 中心保持完全透明的半径比例：这一段永远不着色，玩家一定看得清脚下与准星。 */
    private static final float CLEAR_RADIUS = 0.45F;
    /** 边缘最深处的不透明度上限（0～1）。两层叠加后约 0.35，刚好“压暗”而不会糊住画面。 */
    private static final float MAX_EDGE_ALPHA = 0.26F;

    /**
     * 在 GUI 之前绘制：边缘压暗 + 暗红脉冲 + 一次性黑闪。
     *
     * <p><b>这里绝不整屏铺色</b>：{@link #drawVignette} 只画中心以外的一圈环带，中心
     * {@link #CLEAR_RADIUS} 之内完全不画。之前整屏着色导致「整个屏幕全红」，是在真机上
     * 实拍发现并修掉的，改动这里务必跑一次视觉自检。</p>
     */
    public static void render(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float strength = Math.min(1.0F, vignette) * MAX_EDGE_ALPHA;
        if (strength > 0.005F) {
            // 外圈偏黑、内圈带一点暗红：整体呈“暗红感染”而不是纯黑
            drawVignette(graphics, width, height, strength, 0x000502);
            drawVignette(graphics, width, height, strength * 0.5F, 0x2A0507);
        }
        if (pulse > 0.005F) {
            // 危险脉冲同样是“边缘一圈”，不是整屏
            drawVignette(graphics, width, height, Math.min(0.18F, pulse * 0.14F), 0x5A0A10);
        }
        if (blink > 0.01F) {
            // 凝视瞬移的那一下黑闪是唯一允许整屏着色的效果，且必须极短
            int alpha = (int) (Math.min(1.0F, blink) * 255.0F);
            graphics.fill(0, 0, width, height, (alpha << 24));
        }
    }

    /**
     * 用一圈由外向内衰减的色带近似径向渐变。
     *
     * <p>中心 {@link #CLEAR_RADIUS} 之内完全不画，玩家永远看得见脚下和准星附近 —— 这是
     * 「不要过度影响视野」的硬约束。</p>
     *
     * <p><b>为什么是 64 条而不是 8 条</b>：每一条都是一次纯色 {@code fill}，条与条之间是硬边。
     * 8 条时相邻两级的 alpha 差大约 8～10，在明亮天空背景下会看出明显的同心矩形轮廓
     * （真机实拍确认，一度被误判成拖尾渲染错误）。64 条把每级差压到 1～2，视觉上就是连续渐变。</p>
     */
    private static void drawVignette(GuiGraphics graphics, int width, int height, float strength, int rgb) {
        final int bands = 64;
        float halfW = width / 2.0F;
        float halfH = height / 2.0F;
        float span = 1.0F - CLEAR_RADIUS;
        for (int i = 0; i < bands; i++) {
            // outer/inner 都是「相对屏幕半宽的半径比例」：1.0 = 屏幕边缘，CLEAR_RADIUS = 中心净空边界
            float outer = 1.0F - span * (i / (float) bands);
            float inner = 1.0F - span * ((i + 1) / (float) bands);
            // t: 0 = 净空边界（完全透明）, 1 = 屏幕边缘（最深）。
            //
            // 注意方向：半径比例是「越大越靠外」，所以 (mid - CLEAR_RADIUS) / span 才是 0→1。
            // 曾经写成 (1 - mid) / span，方向刚好反了 —— 结果最暗的一圈贴在中心净空边界上，
            // 在中心画出一个清晰的矩形暗框（而屏幕四边反而是亮的）。实拍确认过。
            float t = ((outer + inner) * 0.5F - CLEAR_RADIUS) / span;
            float falloff = t * t;
            int alpha = (int) (strength * falloff * 255.0F);
            if (alpha <= 1) {
                continue;
            }
            int left = Math.round(halfW - halfW * outer);
            int top = Math.round(halfH - halfH * outer);
            int right = Math.round(halfW + halfW * outer);
            int bottom = Math.round(halfH + halfH * outer);
            int innerLeft = Math.round(halfW - halfW * inner);
            int innerTop = Math.round(halfH - halfH * inner);
            int innerRight = Math.round(halfW + halfW * inner);
            int innerBottom = Math.round(halfH + halfH * inner);
            int color = (alpha << 24) | rgb;
            // 只画“回”字形环带：上/下/左/右四条，中心永远不画
            graphics.fill(left, top, right, innerTop, color);
            graphics.fill(left, innerBottom, right, bottom, color);
            graphics.fill(left, innerTop, innerLeft, innerBottom, color);
            graphics.fill(innerRight, innerTop, right, innerBottom, color);
        }
    }
}
