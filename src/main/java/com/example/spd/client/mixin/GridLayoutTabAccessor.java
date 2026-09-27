package com.example.spd.client.mixin;

import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.layouts.GridLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 拿到 {@link GridLayoutTab} 的 {@code protected GridLayout layout}。
 *
 * <p><b>为什么需要单独一个接口 mixin</b>：{@code CreateWorldScreen$GameTab} 自己<b>没有</b>
 * {@code layout} 字段，它继承自 {@code GridLayoutTab}；而 Mixin 的 {@code @Shadow} 只在目标类本身找字段，
 * 找不到就直接 {@code InvalidMixinException} 把客户端崩掉（这是实测踩过的坑）。接口 accessor 加在
 * 字段真正所在的 {@code GridLayoutTab} 上，子类天然继承这个接口，于是
 * {@code (GridLayoutTabAccessor) (Object) gameTab} 就能拿到布局。</p>
 *
 * <p>配置里同样只登记在 {@code "client"} 列表，专用服务器不会加载。</p>
 */
@Mixin(GridLayoutTab.class)
public interface GridLayoutTabAccessor {

    /** 页签的网格布局。 */
    @Accessor("layout")
    GridLayout layout();
}
