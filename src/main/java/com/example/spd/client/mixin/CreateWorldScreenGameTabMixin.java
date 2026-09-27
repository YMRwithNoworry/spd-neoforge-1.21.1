package com.example.spd.client.mixin;

import com.example.spd.client.SpdDifficultyWorldOption;
import net.minecraft.client.gui.layouts.GridLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在建世界界面的「游戏」页签里补一行「SPD 难度」。
 *
 * <p>原版没给模组留扩展点：{@code CreateWorldScreen.GameTab} 是包内私有的内部类，它的
 * {@link GridLayout} 也拿不到。所以这里用 Mixin 在 {@code GameTab} 构造完成时（{@code @At("TAIL")}）
 * 自己开一行，把 {@link SpdDifficultyWorldOption#createButton()} 造出来的按钮加进去 —— 与前面几行
 * （游戏模式 / 难度 / 允许作弊）用的是同一个 {@code createRowHelper(1)} 写法，因此宽度、间距、
 * 居中方式全都跟着原版走，窗口缩放时也会一起重排。</p>
 *
 * <p>布局字段在父类 {@code GridLayoutTab} 上，{@code @Shadow} 拿不到（Mixin 只在目标类本身找），
 * 所以走 {@link GridLayoutTabAccessor}。配置里本 mixin 只登记在 {@code "client"} 列表
 * （见 {@code spd.mixins.json}），专用服务器上不会被加载。</p>
 */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public abstract class CreateWorldScreenGameTabMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void spd$addDifficultyRow(CallbackInfo callbackInfo) {
        GridLayout layout = ((GridLayoutTabAccessor) (Object) this).layout();
        GridLayout.RowHelper rows = layout.rowSpacing(8).createRowHelper(1);
        rows.addChild(SpdDifficultyWorldOption.createButton());
    }
}
