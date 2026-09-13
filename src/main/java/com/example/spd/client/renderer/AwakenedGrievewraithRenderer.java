package com.example.spd.client.renderer;

import com.example.spd.client.model.AwakenedGrievewraithModel;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 怨骸末影·觉醒态渲染器，觉醒态比普通个体大 1.5 倍。
 *
 * <p>1.5 倍体型<b>不在这里做</b>：{@code GeoEntityRenderer} 的父类 {@code EntityRenderer} 上根本没有
 * {@code scale(T, PoseStack, float)} 这种钩子 —— 那个签名只存在于 {@code LivingEntityRenderer}；原版
 * {@code EntityRenderer} 源码里唯一的 scale 调用是名牌渲染中的
 * {@code PoseStack.scale(0.025F, -0.025F, 0.025F)}。</p>
 *
 * <p>GeckoLib 自己会缩放：{@code GeoEntityRenderer#render} 在
 * {@code PoseStack.scale(scale, scale, scale)} 时用的就是 {@code LivingEntity#getScale()}（非生物实体取
 * 1.0），而默认 {@code preRender} 又会把 {@code scaleModelForRender(scaleWidth, scaleHeight, ...)}
 * 乘进同一个 PoseStack。所以在渲染器里再缩放一次会与实体的缩放双重叠加。
 * {@code AwakenedGrievewraithEntity} 已经覆写 {@code getScale()} 返回 {@code AWAKENED_SCALE = 1.5F}
 * （与 {@code GrudgeRemainsCrawlerEntity#getScale()} 完全同一手法），碰撞箱、视高与模型一处搞定，
 * 本渲染器只负责挂上模型与阴影半径。</p>
 */
public final class AwakenedGrievewraithRenderer extends GeoEntityRenderer<AwakenedGrievewraithEntity> {

    public AwakenedGrievewraithRenderer(EntityRendererProvider.Context context) {
        super(context, new AwakenedGrievewraithModel());
        this.shadowRadius = 0.5F;
    }
}
